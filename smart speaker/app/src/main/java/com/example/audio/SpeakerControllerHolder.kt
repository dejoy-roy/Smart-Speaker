package com.example.audio

import android.content.Context
import android.view.KeyEvent
import com.example.data.SpeakerPreferencesRepository
import com.example.data.StoredAudioPreferences
import com.example.firebase.CloudUserSettings
import com.example.model.AppLanguage
import com.example.model.AudioFxState
import com.example.model.AutoAppliedBanner
import com.example.model.BluetoothDeviceUiState
import com.example.model.CleanerMode
import com.example.model.DeviceAudioProfile
import com.example.model.DspEngineMode
import com.example.model.EqBandInfo
import com.example.model.EqPreset
import com.example.model.MediaPlaybackState
import com.example.model.StereoChannel
import com.example.model.TesterCleanerState
import com.example.model.VisualizerStyle
import com.example.model.VisualizerUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class SpeakerControllerHolder private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val prefsRepo = SpeakerPreferencesRepository(appContext)
    private val btMonitor = BluetoothAudioMonitor(appContext)
    private val fxEngine = SoundEffectsEngine(appContext)
    private val acousticGenerator = AcousticGenerator()
    private val visualizerEngine = AudioVisualizerEngine(appContext)

    private val _language = MutableStateFlow(AppLanguage.BENGALI)
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    val bluetoothState: StateFlow<BluetoothDeviceUiState> = btMonitor.bluetoothState

    private val _audioFxState = MutableStateFlow(AudioFxState())
    val audioFxState: StateFlow<AudioFxState> = _audioFxState.asStateFlow()

    private val _mediaState = MutableStateFlow(MediaPlaybackState())
    val mediaState: StateFlow<MediaPlaybackState> = _mediaState.asStateFlow()

    private val _testerCleanerState = MutableStateFlow(TesterCleanerState())
    val testerCleanerState: StateFlow<TesterCleanerState> = _testerCleanerState.asStateFlow()

    val visualizerState: StateFlow<VisualizerUiState> = visualizerEngine.state

    private var savedProfilesMap: MutableMap<String, DeviceAudioProfile> = linkedMapOf()
    private var baselineBandsTemplate: List<EqBandInfo> = AudioFxState.defaultFallbackBands()
    private var volumeBeforeMute: Int = 8
    private var isInitialized = false
    private var lastHandledDeviceId: String? = null
    private var activeLocalSessionId: Int? = null
    private var controlRecoveryAttempts = 0
    @Volatile
    private var cloudBridge: SpeakerCloudBridge? = null

    interface SpeakerCloudBridge {
        fun onSaveProfile(profile: DeviceAudioProfile)
        fun onDeleteProfile(deviceId: String)
        fun onSaveSettings(prefs: StoredAudioPreferences)
    }

    fun setCloudBridge(bridge: SpeakerCloudBridge?) {
        cloudBridge = bridge
    }

    suspend fun currentPreferencesSnapshot(): StoredAudioPreferences =
        prefsRepo.preferencesFlow.first()

    fun getSavedProfilesSnapshot(): List<DeviceAudioProfile> =
        savedProfilesMap.values.toList()

    fun applyCloudUserSettings(settings: CloudUserSettings) {
        scope.launch {
            val targetLang = settings.resolvedLanguage()
            val targetDsp = settings.resolvedDspEngineMode()
            val targetViz = settings.resolvedVisualizerStyle()

            if (_language.value != targetLang) {
                _language.value = targetLang
                prefsRepo.setLanguage(targetLang)
            }
            if (_audioFxState.value.dspEngineMode != targetDsp) {
                applyDspEngineModeInternal(targetDsp, syncToCloud = false)
            }
            if (_audioFxState.value.autoEqOnConnect != settings.autoEqOnConnect) {
                _audioFxState.update { it.copy(autoEqOnConnect = settings.autoEqOnConnect) }
                prefsRepo.setAutoEqOnConnect(settings.autoEqOnConnect)
            }
            if (_audioFxState.value.backgroundAutoEqEnabled != settings.backgroundAutoEqEnabled) {
                _audioFxState.update { it.copy(backgroundAutoEqEnabled = settings.backgroundAutoEqEnabled) }
                prefsRepo.setBackgroundAutoEqEnabled(settings.backgroundAutoEqEnabled)
            }
            if (visualizerState.value.style != targetViz) {
                visualizerEngine.setStyle(
                    style = targetViz,
                    scope = scope,
                    isAudioActive = isAnyAudioRunning(),
                    localSessionId = activeLocalSessionId,
                    fxState = _audioFxState.value
                )
                prefsRepo.setVisualizerStyle(targetViz)
            }
        }
    }

    fun mergeCloudProfiles(cloudProfiles: List<DeviceAudioProfile>) {
        scope.launch {
            var changed = false
            cloudProfiles.forEach { cloudProfile ->
                val local = savedProfilesMap[cloudProfile.deviceId]
                if (local == null || cloudProfile.updatedAtMillis > local.updatedAtMillis + 1500L) {
                    savedProfilesMap[cloudProfile.deviceId] = cloudProfile
                    prefsRepo.saveDeviceProfile(cloudProfile)
                    changed = true
                    if (cloudProfile.deviceId == _audioFxState.value.activeDeviceId) {
                        applyProfileToEngine(
                            profile = cloudProfile,
                            resolvedDeviceId = cloudProfile.deviceId,
                            resolvedDeviceName = cloudProfile.deviceName,
                            showBanner = false,
                            isRestored = true
                        )
                    }
                }
            }
            if (changed) {
                _audioFxState.update { it.copy(savedProfiles = sortedProfilesList()) }
            }
        }
    }

    init {
        fxEngine.onControlStatusChanged = { granted ->
            syncFxAttachmentFlags()
            if (!granted && isInitialized && _mediaState.value.isMusicActive && controlRecoveryAttempts < 2) {
                controlRecoveryAttempts++
                scope.launch {
                    delay(350L)
                    if (_mediaState.value.isMusicActive && !fxEngine.hasGlobalControl) {
                        val refreshed = fxEngine.forceReattachGlobal()
                        if (refreshed.isNotEmpty()) baselineBandsTemplate = refreshed
                        syncFxAttachmentFlags()
                    }
                }
            } else if (granted) {
                controlRecoveryAttempts = 0
            }
        }
        btMonitor.onAudioSessionOpened = { sessionId ->
            fxEngine.onExternalAudioSessionOpened(sessionId)
            syncFxAttachmentFlags()
        }
        btMonitor.onAudioSessionClosed = { sessionId ->
            fxEngine.onExternalAudioSessionClosed(sessionId)
            syncFxAttachmentFlags()
        }
        btMonitor.onPlaybackStarted = {
            controlRecoveryAttempts = 0
            if (activeLocalSessionId == null) {
                val refreshed = fxEngine.refreshForExternalPlayback()
                if (!refreshed.isNullOrEmpty()) baselineBandsTemplate = refreshed
            } else {
                ensureEngineHealthy()
                fxEngine.reapplyAll()
            }
            syncFxAttachmentFlags()
        }
        btMonitor.start()

        scope.launch {
            btMonitor.volumeState.collect { (current, max) ->
                _audioFxState.update { state ->
                    state.copy(
                        masterVolume = current,
                        maxVolume = max,
                        isMuted = current == 0
                    )
                }
            }
        }

        scope.launch {
            btMonitor.isMusicActive.collect { active ->
                _mediaState.update { it.copy(isMusicActive = active) }
                if (!active) {
                    controlRecoveryAttempts = 0
                } else if (isInitialized && activeLocalSessionId == null) {
                    val refreshed = fxEngine.refreshForExternalPlayback()
                    if (!refreshed.isNullOrEmpty()) baselineBandsTemplate = refreshed
                    syncFxAttachmentFlags()
                }
                syncVisualizerSession()
            }
        }

        scope.launch {
            val stored = prefsRepo.preferencesFlow.first()
            _language.value = stored.language
            savedProfilesMap = stored.deviceProfiles.toMutableMap()
            visualizerEngine.setStyle(
                style = stored.visualizerStyle,
                scope = scope,
                isAudioActive = isAnyAudioRunning(),
                localSessionId = activeLocalSessionId,
                fxState = _audioFxState.value
            )

            baselineBandsTemplate = fxEngine.setEngineMode(stored.dspEngineMode)
            val (vol, maxVol) = btMonitor.volumeState.value
            if (vol > 0) volumeBeforeMute = vol

            val (initialDeviceId, initialDeviceName) =
                BluetoothAudioMonitor.resolveProfileIdentity(btMonitor.bluetoothState.value)
            lastHandledDeviceId = initialDeviceId

            val existingProfile = SpeakerPreferencesRepository.findProfileForDevice(
                profiles = savedProfilesMap,
                deviceId = initialDeviceId,
                deviceName = initialDeviceName
            )

            _audioFxState.update {
                it.copy(
                    masterVolume = vol,
                    maxVolume = maxVol,
                    isMuted = vol == 0,
                    activeDeviceId = initialDeviceId,
                    activeDeviceName = initialDeviceName,
                    dspEngineMode = stored.dspEngineMode,
                    autoEqOnConnect = stored.autoEqOnConnect,
                    backgroundAutoEqEnabled = stored.backgroundAutoEqEnabled,
                    savedProfiles = sortedProfilesList()
                )
            }

            if (existingProfile != null) {
                applyProfileToEngine(
                    profile = existingProfile,
                    resolvedDeviceId = initialDeviceId,
                    resolvedDeviceName = initialDeviceName,
                    showBanner = initialDeviceId != AudioFxState.PHONE_SPEAKER_ID,
                    isRestored = true
                )
            } else {
                val fallbackProfile = DeviceAudioProfile(
                    deviceId = initialDeviceId,
                    deviceName = initialDeviceName,
                    equalizerEnabled = stored.equalizerEnabled,
                    selectedPreset = stored.selectedPreset,
                    bandLevelsMb = if (stored.selectedPreset == EqPreset.CUSTOM) {
                        stored.customBandLevelsMb
                    } else {
                        fxEngine.computePresetBands(
                            preset = stored.selectedPreset,
                            currentBands = baselineBandsTemplate,
                            trebleNormalized = stored.trebleNormalized
                        ).map { it.levelMb }
                    },
                    bassEnabled = stored.bassEnabled,
                    bassStrength = stored.bassStrength,
                    trebleNormalized = stored.trebleNormalized,
                    loudnessEnabled = stored.loudnessEnabled,
                    loudnessGainMb = stored.loudnessGainMb,
                    limiterEnabled = stored.limiterEnabled,
                    limiterThresholdDb = stored.limiterThresholdDb
                )
                applyProfileToEngine(
                    profile = fallbackProfile,
                    resolvedDeviceId = initialDeviceId,
                    resolvedDeviceName = initialDeviceName,
                    showBanner = false,
                    isRestored = false
                )
            }

            isInitialized = true
        }

        scope.launch {
            btMonitor.bluetoothState.collect { btState ->
                if (!isInitialized) return@collect
                handleBluetoothDeviceChange(btState)
            }
        }
    }

    internal fun handleBluetoothDeviceChange(btState: BluetoothDeviceUiState) {
        val (deviceId, deviceName) = BluetoothAudioMonitor.resolveProfileIdentity(btState)
        val previousId = lastHandledDeviceId

        if (deviceId == previousId) {
            if (_audioFxState.value.activeDeviceName != deviceName) {
                _audioFxState.update { it.copy(activeDeviceName = deviceName) }
            }
            return
        }

        lastHandledDeviceId = deviceId
        ensureEngineHealthy()

        if (!_audioFxState.value.autoEqOnConnect) {
            _audioFxState.update {
                it.copy(
                    activeDeviceId = deviceId,
                    activeDeviceName = deviceName
                )
            }
            return
        }

        val matchedProfile = SpeakerPreferencesRepository.findProfileForDevice(
            profiles = savedProfilesMap,
            deviceId = deviceId,
            deviceName = deviceName
        )

        if (matchedProfile != null) {
            val migratedProfile = if (matchedProfile.deviceId != deviceId || matchedProfile.deviceName != deviceName) {
                matchedProfile.copy(deviceId = deviceId, deviceName = deviceName).also { updated ->
                    savedProfilesMap.remove(matchedProfile.deviceId)
                    savedProfilesMap[deviceId] = updated
                    scope.launch { prefsRepo.saveDeviceProfile(updated) }
                }
            } else {
                matchedProfile
            }
            applyProfileToEngine(
                profile = migratedProfile,
                resolvedDeviceId = deviceId,
                resolvedDeviceName = deviceName,
                showBanner = deviceId != AudioFxState.PHONE_SPEAKER_ID,
                isRestored = true
            )
        } else {
            // New unconnected / newly-seen device: start safely on clean Normal EQ with Limiter off
            val cleanDefault = DeviceAudioProfile(
                deviceId = deviceId,
                deviceName = deviceName,
                equalizerEnabled = true,
                selectedPreset = EqPreset.NORMAL,
                bandLevelsMb = baselineBandsTemplate.map { 0.toShort() },
                bassEnabled = false,
                bassStrength = 0,
                trebleNormalized = 0f,
                loudnessEnabled = false,
                loudnessGainMb = 0,
                limiterEnabled = false,
                limiterThresholdDb = -2.0f
            )
            applyProfileToEngine(
                profile = cleanDefault,
                resolvedDeviceId = deviceId,
                resolvedDeviceName = deviceName,
                showBanner = deviceId != AudioFxState.PHONE_SPEAKER_ID,
                isRestored = false
            )
        }
    }

    private fun applyProfileToEngine(
        profile: DeviceAudioProfile,
        resolvedDeviceId: String,
        resolvedDeviceName: String,
        showBanner: Boolean,
        isRestored: Boolean
    ) {
        val resolvedBands = if (profile.selectedPreset == EqPreset.CUSTOM) {
            applyBandLevels(baselineBandsTemplate, profile.bandLevelsMb)
        } else {
            fxEngine.computePresetBands(
                preset = profile.selectedPreset,
                currentBands = baselineBandsTemplate,
                trebleNormalized = profile.trebleNormalized
            )
        }

        fxEngine.applyEqualizer(profile.equalizerEnabled, resolvedBands.map { it.levelMb })
        fxEngine.applyBassBoost(profile.bassEnabled, profile.bassStrength)
        fxEngine.applyLoudness(profile.loudnessEnabled, profile.loudnessGainMb)
        fxEngine.applyLimiter(profile.limiterEnabled, profile.limiterThresholdDb)

        val banner = if (showBanner) {
            AutoAppliedBanner(
                deviceName = resolvedDeviceName,
                preset = profile.selectedPreset,
                isRestoredProfile = isRestored
            )
        } else null

        _audioFxState.update {
            it.copy(
                activeDeviceId = resolvedDeviceId,
                activeDeviceName = resolvedDeviceName,
                loudnessBoosterEnabled = profile.loudnessEnabled,
                loudnessGainMb = profile.loudnessGainMb,
                bassBoostEnabled = profile.bassEnabled,
                bassStrength = profile.bassStrength,
                trebleNormalized = profile.trebleNormalized,
                equalizerEnabled = profile.equalizerEnabled,
                selectedPreset = profile.selectedPreset,
                bands = resolvedBands,
                limiterEnabled = profile.limiterEnabled,
                limiterThresholdDb = profile.limiterThresholdDb,
                isLimiterAttached = fxEngine.isLimiterAttached,
                isHardwareFxActive = fxEngine.isHardwareAttached,
                isEqualizerAttached = fxEngine.isEqualizerAttached,
                isBassBoostAttached = fxEngine.isBassBoostAttached,
                isLoudnessAttached = fxEngine.isLoudnessAttached,
                activeGlobalEngineName = fxEngine.activeGlobalEngineName,
                hasGlobalControl = fxEngine.hasGlobalControl,
                savedProfiles = sortedProfilesList(),
                autoAppliedBanner = banner
            )
        }

        if (banner != null) {
            val bannerTs = banner.timestamp
            scope.launch {
                delay(4500)
                _audioFxState.update { state ->
                    if (state.autoAppliedBanner?.timestamp == bannerTs) {
                        state.copy(autoAppliedBanner = null)
                    } else state
                }
            }
        }
    }

    private fun persistActiveDeviceProfile() {
        val state = _audioFxState.value
        val deviceId = state.activeDeviceId
        val deviceName = state.activeDeviceName.ifBlank {
            if (deviceId == AudioFxState.PHONE_SPEAKER_ID) "Phone Speaker" else "Bluetooth Speaker"
        }
        val profile = DeviceAudioProfile(
            deviceId = deviceId,
            deviceName = deviceName,
            equalizerEnabled = state.equalizerEnabled,
            selectedPreset = state.selectedPreset,
            bandLevelsMb = state.bands.map { it.levelMb },
            bassEnabled = state.bassBoostEnabled,
            bassStrength = state.bassStrength,
            trebleNormalized = state.trebleNormalized,
            loudnessEnabled = state.loudnessBoosterEnabled,
            loudnessGainMb = state.loudnessGainMb,
            limiterEnabled = state.limiterEnabled,
            limiterThresholdDb = state.limiterThresholdDb,
            updatedAtMillis = System.currentTimeMillis()
        )
        savedProfilesMap[deviceId] = profile
        _audioFxState.update { it.copy(savedProfiles = sortedProfilesList()) }
        scope.launch {
            prefsRepo.saveDeviceProfile(profile)
            cloudBridge?.onSaveProfile(profile)
        }
    }

    private fun sortedProfilesList(): List<DeviceAudioProfile> {
        val activeId = _audioFxState.value.activeDeviceId
        return savedProfilesMap.values.sortedWith(
            compareByDescending<DeviceAudioProfile> { it.deviceId == activeId }
                .thenByDescending { it.updatedAtMillis }
        )
    }

    fun saveCurrentForActiveDevice() {
        persistActiveDeviceProfile()
    }

    fun applySavedProfile(profile: DeviceAudioProfile) {
        fxEngine.retryGlobalIfNeeded()
        val currentId = _audioFxState.value.activeDeviceId
        val currentName = _audioFxState.value.activeDeviceName
        applyProfileToEngine(
            profile = profile,
            resolvedDeviceId = currentId,
            resolvedDeviceName = currentName,
            showBanner = false,
            isRestored = true
        )
        persistActiveDeviceProfile()
    }

    fun deleteSavedProfile(deviceId: String) {
        savedProfilesMap.remove(deviceId)
        _audioFxState.update { it.copy(savedProfiles = sortedProfilesList()) }
        scope.launch {
            prefsRepo.deleteDeviceProfile(deviceId)
            cloudBridge?.onDeleteProfile(deviceId)
        }
    }

    fun setDspEngineMode(mode: DspEngineMode) {
        applyDspEngineModeInternal(mode, syncToCloud = true)
    }

    private fun applyDspEngineModeInternal(mode: DspEngineMode, syncToCloud: Boolean) {
        val refreshed = fxEngine.setEngineMode(mode)
        if (refreshed.isNotEmpty()) {
            baselineBandsTemplate = refreshed
        }
        val state = _audioFxState.value
        val remappedBands = if (state.selectedPreset == EqPreset.CUSTOM) {
            applyBandLevels(baselineBandsTemplate, state.bands.map { it.levelMb })
        } else {
            fxEngine.computePresetBands(
                preset = state.selectedPreset,
                currentBands = baselineBandsTemplate,
                trebleNormalized = state.trebleNormalized
            )
        }
        fxEngine.applyEqualizer(state.equalizerEnabled, remappedBands.map { it.levelMb })
        fxEngine.applyBassBoost(state.bassBoostEnabled, state.bassStrength)
        fxEngine.applyLoudness(state.loudnessBoosterEnabled, state.loudnessGainMb)
        fxEngine.applyLimiter(state.limiterEnabled, state.limiterThresholdDb)
        _audioFxState.update {
            it.copy(
                dspEngineMode = mode,
                bands = remappedBands
            )
        }
        syncFxAttachmentFlags()
        scope.launch {
            prefsRepo.setDspEngineMode(mode)
            if (syncToCloud) {
                cloudBridge?.onSaveSettings(prefsRepo.preferencesFlow.first())
            }
        }
    }

    fun onAppBackgrounded() {
        if (activeLocalSessionId == null) {
            val refreshed = fxEngine.refreshForExternalPlayback()
            if (!refreshed.isNullOrEmpty()) baselineBandsTemplate = refreshed
        } else {
            ensureEngineHealthy()
            fxEngine.reapplyAll()
        }
        syncFxAttachmentFlags()
    }

    fun resyncGlobalDsp() {
        controlRecoveryAttempts = 0
        val refreshed = fxEngine.forceReattachGlobal()
        if (refreshed.isNotEmpty()) {
            baselineBandsTemplate = refreshed
        }
        syncFxAttachmentFlags()
    }

    fun setAutoEqOnConnect(enabled: Boolean) {
        _audioFxState.update { it.copy(autoEqOnConnect = enabled) }
        scope.launch {
            prefsRepo.setAutoEqOnConnect(enabled)
            cloudBridge?.onSaveSettings(prefsRepo.preferencesFlow.first())
        }
    }

    fun setBackgroundAutoEqEnabled(enabled: Boolean) {
        _audioFxState.update { it.copy(backgroundAutoEqEnabled = enabled) }
        scope.launch {
            prefsRepo.setBackgroundAutoEqEnabled(enabled)
            cloudBridge?.onSaveSettings(prefsRepo.preferencesFlow.first())
        }
    }

    fun dismissAutoAppliedBanner() {
        _audioFxState.update { it.copy(autoAppliedBanner = null) }
    }

    fun toggleLanguage() {
        val next = if (_language.value == AppLanguage.BENGALI) {
            AppLanguage.ENGLISH
        } else {
            AppLanguage.BENGALI
        }
        _language.value = next
        scope.launch {
            prefsRepo.setLanguage(next)
            cloudBridge?.onSaveSettings(prefsRepo.preferencesFlow.first())
        }
    }

    fun onBluetoothPermissionUpdated() {
        btMonitor.onPermissionUpdated()
    }

    fun onAudioPermissionUpdated() {
        visualizerEngine.onPermissionUpdated(
            scope = scope,
            isAudioActive = isAnyAudioRunning(),
            localSessionId = activeLocalSessionId,
            fxState = _audioFxState.value
        )
    }

    fun setVisualizerStyle(style: VisualizerStyle) {
        visualizerEngine.setStyle(
            style = style,
            scope = scope,
            isAudioActive = isAnyAudioRunning(),
            localSessionId = activeLocalSessionId,
            fxState = _audioFxState.value
        )
        scope.launch {
            prefsRepo.setVisualizerStyle(style)
            cloudBridge?.onSaveSettings(prefsRepo.preferencesFlow.first())
        }
    }

    fun cycleVisualizerStyle() {
        val next = when (visualizerState.value.style) {
            VisualizerStyle.SPECTRUM_BARS -> VisualizerStyle.COLOR_WAVE
            VisualizerStyle.COLOR_WAVE -> VisualizerStyle.SPECTRUM_BARS
            VisualizerStyle.OFF -> VisualizerStyle.SPECTRUM_BARS
        }
        setVisualizerStyle(next)
    }

    fun refreshBluetoothStatus() {
        btMonitor.refreshBluetoothStatus()
        ensureEngineHealthy()
        syncFxAttachmentFlags()
        syncVisualizerSession()
    }

    fun setMasterVolume(index: Int) {
        if (index > 0) volumeBeforeMute = index
        btMonitor.setMasterVolume(index)
    }

    fun adjustVolume(delta: Int) {
        val next = (_audioFxState.value.masterVolume + delta).coerceIn(0, _audioFxState.value.maxVolume)
        setMasterVolume(next)
    }

    fun optimizeVolumeForCleaner() {
        val target = (_audioFxState.value.maxVolume * 0.9f).roundToInt().coerceAtLeast(1)
        setMasterVolume(target)
    }

    fun toggleMute() {
        val current = _audioFxState.value.masterVolume
        if (current > 0) {
            volumeBeforeMute = current
            setMasterVolume(0)
        } else {
            val restore = volumeBeforeMute.coerceIn(1, _audioFxState.value.maxVolume)
            setMasterVolume(restore)
        }
    }

    fun setLimiterEnabled(enabled: Boolean) {
        ensureEngineHealthy()
        val threshold = _audioFxState.value.limiterThresholdDb
        fxEngine.applyLimiter(enabled, threshold)
        _audioFxState.update { it.copy(limiterEnabled = enabled) }
        syncFxAttachmentFlags()
        persistActiveDeviceProfile()
    }

    fun setLimiterThreshold(thresholdDb: Float) {
        ensureEngineHealthy()
        val clamped = thresholdDb.coerceIn(-6.0f, -0.5f)
        fxEngine.applyLimiter(true, clamped)
        _audioFxState.update {
            it.copy(limiterEnabled = true, limiterThresholdDb = clamped)
        }
        syncFxAttachmentFlags()
        persistActiveDeviceProfile()
    }

    fun setLoudnessEnabled(enabled: Boolean) {
        ensureEngineHealthy()
        val gain = _audioFxState.value.loudnessGainMb.let { if (enabled && it == 0) 500 else it }
        fxEngine.applyLoudness(enabled, gain)
        _audioFxState.update {
            it.copy(loudnessBoosterEnabled = enabled, loudnessGainMb = gain)
        }
        syncFxAttachmentFlags()
        persistActiveDeviceProfile()
    }

    fun setLoudnessGain(gainMb: Int) {
        ensureEngineHealthy()
        val clamped = gainMb.coerceIn(0, 1500)
        val enabled = clamped > 0
        fxEngine.applyLoudness(enabled, clamped)
        _audioFxState.update {
            it.copy(loudnessBoosterEnabled = enabled, loudnessGainMb = clamped)
        }
        syncFxAttachmentFlags()
        persistActiveDeviceProfile()
    }

    fun setBassBoostEnabled(enabled: Boolean) {
        ensureEngineHealthy()
        val strength = _audioFxState.value.bassStrength.let { if (enabled && it == 0) 450 else it }
        fxEngine.applyBassBoost(enabled, strength)
        _audioFxState.update { it.copy(bassBoostEnabled = enabled, bassStrength = strength) }
        syncFxAttachmentFlags()
        persistActiveDeviceProfile()
    }

    fun setBassStrength(strength: Int) {
        ensureEngineHealthy()
        val clamped = strength.coerceIn(0, 1000)
        val enabled = clamped > 0
        fxEngine.applyBassBoost(enabled, clamped)
        _audioFxState.update {
            it.copy(bassBoostEnabled = enabled, bassStrength = clamped)
        }
        syncFxAttachmentFlags()
        persistActiveDeviceProfile()
    }

    fun setTreble(normalized: Float) {
        ensureEngineHealthy()
        val clamped = normalized.coerceIn(-1f, 1f)
        val currentState = _audioFxState.value
        val updatedBands = fxEngine.applyTrebleToBands(currentState.bands, clamped)
        fxEngine.applyEqualizer(true, updatedBands.map { it.levelMb })
        _audioFxState.update {
            it.copy(
                equalizerEnabled = true,
                trebleNormalized = clamped,
                selectedPreset = EqPreset.CUSTOM,
                bands = updatedBands
            )
        }
        syncFxAttachmentFlags()
        persistActiveDeviceProfile()
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        ensureEngineHealthy()
        val currentState = _audioFxState.value
        fxEngine.applyEqualizer(enabled, currentState.bands.map { it.levelMb })
        _audioFxState.update { it.copy(equalizerEnabled = enabled) }
        syncFxAttachmentFlags()
        persistActiveDeviceProfile()
    }

    fun selectPreset(preset: EqPreset) {
        ensureEngineHealthy()
        val currentState = _audioFxState.value
        val newBands = if (preset == EqPreset.CUSTOM) {
            currentState.bands
        } else {
            fxEngine.computePresetBands(
                preset = preset,
                currentBands = currentState.bands,
                trebleNormalized = currentState.trebleNormalized
            )
        }
        fxEngine.applyEqualizer(true, newBands.map { it.levelMb })
        _audioFxState.update {
            it.copy(
                equalizerEnabled = true,
                selectedPreset = preset,
                bands = newBands
            )
        }
        syncFxAttachmentFlags()
        persistActiveDeviceProfile()
    }

    fun setBandLevel(bandIndex: Int, levelMb: Short) {
        ensureEngineHealthy()
        val currentState = _audioFxState.value
        val updatedBands = currentState.bands.map { band ->
            if (band.index == bandIndex) {
                band.copy(levelMb = levelMb.coerceIn(band.minMb, band.maxMb))
            } else {
                band
            }
        }
        fxEngine.applyEqualizer(true, updatedBands.map { it.levelMb })
        _audioFxState.update {
            it.copy(
                equalizerEnabled = true,
                selectedPreset = EqPreset.CUSTOM,
                bands = updatedBands
            )
        }
        syncFxAttachmentFlags()
        persistActiveDeviceProfile()
    }

    fun sendMediaPrevious() {
        fxEngine.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        recordMediaCommand("Previous")
    }

    fun sendMediaPlayPause() {
        fxEngine.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        recordMediaCommand("Play / Pause")
    }

    fun sendMediaNext() {
        fxEngine.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        recordMediaCommand("Next")
    }

    fun toggleSoundcheckGroove() {
        if (_mediaState.value.isSoundcheckPlaying) {
            stopAcousticJobs()
            return
        }

        _testerCleanerState.update {
            it.copy(
                isCleanerRunning = false,
                isStereoTestRunning = false,
                activeStereoChannel = null,
                leftMeterLevel = 0f,
                rightMeterLevel = 0f
            )
        }
        _mediaState.update { it.copy(isSoundcheckPlaying = true, soundcheckPulse = 0.4f) }

        acousticGenerator.startSoundcheckLoop(
            scope = scope,
            onSessionReady = { sessionId ->
                activeLocalSessionId = sessionId
                fxEngine.attachLocalSession(sessionId)
                syncFxAttachmentFlags()
                syncVisualizerSession()
            },
            onPulse = { pulse ->
                _mediaState.update { it.copy(soundcheckPulse = pulse) }
            },
            onSpectrumFrame = { bars, wave ->
                visualizerEngine.pushInternalFrame(bars, wave, _audioFxState.value)
            },
            onStopped = {
                activeLocalSessionId = null
                fxEngine.detachLocalSession()
                _mediaState.update { it.copy(isSoundcheckPlaying = false, soundcheckPulse = 0f) }
                syncFxAttachmentFlags()
                syncVisualizerSession()
            }
        )
    }

    private fun recordMediaCommand(label: String) {
        _mediaState.update { it.copy(lastCommand = label) }
        scope.launch {
            delay(250)
            btMonitor.refreshPlaybackActive()
            delay(1800)
            _mediaState.update { state ->
                if (state.lastCommand == label) state.copy(lastCommand = null) else state
            }
        }
    }

    fun selectCleanerMode(mode: CleanerMode) {
        val wasRunning = _testerCleanerState.value.isCleanerRunning
        _testerCleanerState.update {
            it.copy(cleanerMode = mode, activeFrequencyHz = mode.targetFreqHz)
        }
        if (wasRunning) {
            startCleaner(mode)
        }
    }

    fun toggleCleaner() {
        if (_testerCleanerState.value.isCleanerRunning) {
            stopAcousticJobs()
        } else {
            startCleaner(_testerCleanerState.value.cleanerMode)
        }
    }

    fun startCleaner(mode: CleanerMode = _testerCleanerState.value.cleanerMode) {
        val duration = 30
        _mediaState.update { it.copy(isSoundcheckPlaying = false, soundcheckPulse = 0f) }
        _testerCleanerState.update {
            it.copy(
                isCleanerRunning = true,
                cleanerMode = mode,
                cleanerTotalSeconds = duration,
                cleanerRemainingSeconds = duration,
                activeFrequencyHz = mode.targetFreqHz,
                cleanerWaveLevel = 0.8f,
                isStereoTestRunning = false,
                activeStereoChannel = null,
                leftMeterLevel = 0f,
                rightMeterLevel = 0f
            )
        }
        syncVisualizerSession()

        acousticGenerator.startCleaner(
            scope = scope,
            mode = mode,
            durationSeconds = duration,
            onProgress = { remaining, freqHz, waveLevel ->
                _testerCleanerState.update {
                    it.copy(
                        cleanerRemainingSeconds = remaining,
                        activeFrequencyHz = freqHz,
                        cleanerWaveLevel = waveLevel
                    )
                }
            },
            onSpectrumFrame = { bars, wave ->
                visualizerEngine.pushInternalFrame(bars, wave, _audioFxState.value)
            },
            onCompleted = {
                _testerCleanerState.update {
                    it.copy(
                        isCleanerRunning = false,
                        cleanerRemainingSeconds = duration,
                        activeFrequencyHz = mode.targetFreqHz,
                        cleanerWaveLevel = 0f
                    )
                }
                syncVisualizerSession()
            }
        )
    }

    fun startStereoTest(channel: StereoChannel) {
        val current = _testerCleanerState.value
        if (current.isStereoTestRunning && current.activeStereoChannel == channel) {
            stopAcousticJobs()
            return
        }

        _mediaState.update { it.copy(isSoundcheckPlaying = false, soundcheckPulse = 0f) }
        _testerCleanerState.update {
            it.copy(
                isCleanerRunning = false,
                cleanerWaveLevel = 0f,
                isStereoTestRunning = true,
                activeStereoChannel = channel
            )
        }
        syncVisualizerSession()

        acousticGenerator.startStereoTest(
            scope = scope,
            channel = channel,
            durationSeconds = 6,
            onLevels = { left, right ->
                _testerCleanerState.update {
                    it.copy(leftMeterLevel = left, rightMeterLevel = right)
                }
            },
            onSpectrumFrame = { bars, wave ->
                visualizerEngine.pushInternalFrame(bars, wave, _audioFxState.value)
            },
            onCompleted = {
                _testerCleanerState.update {
                    it.copy(
                        isStereoTestRunning = false,
                        activeStereoChannel = null,
                        leftMeterLevel = 0f,
                        rightMeterLevel = 0f
                    )
                }
                syncVisualizerSession()
            }
        )
    }

    fun stopAcousticJobs() {
        acousticGenerator.stop()
        activeLocalSessionId = null
        fxEngine.detachLocalSession()
        _mediaState.update { it.copy(isSoundcheckPlaying = false, soundcheckPulse = 0f) }
        _testerCleanerState.update { state ->
            state.copy(
                isCleanerRunning = false,
                cleanerRemainingSeconds = state.cleanerTotalSeconds,
                activeFrequencyHz = state.cleanerMode.targetFreqHz,
                cleanerWaveLevel = 0f,
                isStereoTestRunning = false,
                activeStereoChannel = null,
                leftMeterLevel = 0f,
                rightMeterLevel = 0f
            )
        }
        syncFxAttachmentFlags()
        syncVisualizerSession()
    }

    private fun isAnyAudioRunning(): Boolean {
        return _mediaState.value.isMusicActive ||
            _mediaState.value.isSoundcheckPlaying ||
            _testerCleanerState.value.isCleanerRunning ||
            _testerCleanerState.value.isStereoTestRunning
    }

    private fun syncVisualizerSession() {
        visualizerEngine.syncSession(
            scope = scope,
            isAudioActive = isAnyAudioRunning(),
            localSessionId = activeLocalSessionId,
            fxState = _audioFxState.value
        )
    }

    private fun ensureEngineHealthy() {
        val refreshed = fxEngine.retryGlobalIfNeeded()
        if (!refreshed.isNullOrEmpty()) {
            baselineBandsTemplate = refreshed
        }
    }

    private fun syncFxAttachmentFlags() {
        _audioFxState.update {
            it.copy(
                isLimiterAttached = fxEngine.isLimiterAttached,
                isHardwareFxActive = fxEngine.isHardwareAttached,
                isEqualizerAttached = fxEngine.isEqualizerAttached,
                isBassBoostAttached = fxEngine.isBassBoostAttached,
                isLoudnessAttached = fxEngine.isLoudnessAttached,
                activeGlobalEngineName = fxEngine.activeGlobalEngineName,
                hasGlobalControl = fxEngine.hasGlobalControl
            )
        }
    }

    private fun applyBandLevels(
        template: List<EqBandInfo>,
        storedLevels: List<Short>
    ): List<EqBandInfo> {
        return template.mapIndexed { idx, band ->
            val level = storedLevels.getOrNull(idx) ?: band.levelMb
            band.copy(levelMb = level.coerceIn(band.minMb, band.maxMb))
        }
    }

    companion object {
        @Volatile
        private var instance: SpeakerControllerHolder? = null

        fun getInstance(context: Context): SpeakerControllerHolder {
            return instance ?: synchronized(this) {
                instance ?: SpeakerControllerHolder(context).also { instance = it }
            }
        }
    }
}
