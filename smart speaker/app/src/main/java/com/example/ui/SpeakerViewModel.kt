package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.SpeakerControllerHolder
import com.example.data.StoredAudioPreferences
import com.example.firebase.SpeakerCloudRepository
import com.example.firebase.unwrapFirestoreErrorMessage
import com.example.model.AppLanguage
import com.example.model.AudioFxState
import com.example.model.BluetoothDeviceUiState
import com.example.model.CleanerMode
import com.example.model.DeviceAudioProfile
import com.example.model.DspEngineMode
import com.example.model.EqPreset
import com.example.model.MediaPlaybackState
import com.example.model.StereoChannel
import com.example.model.TesterCleanerState
import com.example.model.VisualizerStyle
import com.example.model.VisualizerUiState
import com.example.service.AutoEqForegroundService
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

sealed interface CloudSyncUiState {
    data object Syncing : CloudSyncUiState
    data class Synced(val profileCount: Int) : CloudSyncUiState
    data class Error(val message: String) : CloudSyncUiState
}

class SpeakerViewModel(
    appContext: Context,
    private val holder: SpeakerControllerHolder,
    private val cloudRepository: SpeakerCloudRepository,
    private val currentUserId: String,
    private val userDisplayName: String?,
    val userEmail: String?
) : ViewModel() {

    private val app = appContext.applicationContext

    val language: StateFlow<AppLanguage> = holder.language
    val bluetoothState: StateFlow<BluetoothDeviceUiState> = holder.bluetoothState
    val audioFxState: StateFlow<AudioFxState> = holder.audioFxState
    val mediaState: StateFlow<MediaPlaybackState> = holder.mediaState
    val testerCleanerState: StateFlow<TesterCleanerState> = holder.testerCleanerState
    val visualizerState: StateFlow<VisualizerUiState> = holder.visualizerState

    private val _cloudSyncState = MutableStateFlow<CloudSyncUiState>(CloudSyncUiState.Syncing)
    val cloudSyncState: StateFlow<CloudSyncUiState> = _cloudSyncState.asStateFlow()

    val displayName: String = userDisplayName?.takeIf { it.isNotBlank() } ?: userEmail.orEmpty()

    private val syncJobs = mutableListOf<Job>()
    private var isSignedOutOrCleanedUp = false

    private val cloudBridge = object : SpeakerControllerHolder.SpeakerCloudBridge {
        override fun onSaveProfile(profile: DeviceAudioProfile) {
            if (isSignedOutOrCleanedUp) return
            viewModelScope.launch {
                _cloudSyncState.value = CloudSyncUiState.Syncing
                cloudRepository.upsertDeviceProfile(currentUserId, profile)
                    .onSuccess {
                        _cloudSyncState.value = CloudSyncUiState.Synced(holder.getSavedProfilesSnapshot().size)
                    }
                    .onFailure { error ->
                        _cloudSyncState.value = CloudSyncUiState.Error(
                            unwrapFirestoreErrorMessage(error, "Failed to sync speaker profile")
                        )
                    }
            }
        }

        override fun onDeleteProfile(deviceId: String) {
            if (isSignedOutOrCleanedUp) return
            viewModelScope.launch {
                _cloudSyncState.value = CloudSyncUiState.Syncing
                cloudRepository.deleteDeviceProfile(currentUserId, deviceId)
                    .onSuccess {
                        _cloudSyncState.value = CloudSyncUiState.Synced(holder.getSavedProfilesSnapshot().size)
                    }
                    .onFailure { error ->
                        _cloudSyncState.value = CloudSyncUiState.Error(
                            unwrapFirestoreErrorMessage(error, "Failed to delete cloud profile")
                        )
                    }
            }
        }

        override fun onSaveSettings(prefs: StoredAudioPreferences) {
            if (isSignedOutOrCleanedUp) return
            viewModelScope.launch {
                _cloudSyncState.value = CloudSyncUiState.Syncing
                cloudRepository.saveUserSettings(currentUserId, userDisplayName, prefs)
                    .onSuccess {
                        _cloudSyncState.value = CloudSyncUiState.Synced(holder.getSavedProfilesSnapshot().size)
                    }
                    .onFailure { error ->
                        _cloudSyncState.value = CloudSyncUiState.Error(
                            unwrapFirestoreErrorMessage(error, "Failed to sync settings")
                        )
                    }
            }
        }
    }

    init {
        holder.setCloudBridge(cloudBridge)
        startCloudSyncListeners()
    }

    private fun startCloudSyncListeners() {
        syncJobs.forEach { it.cancel() }
        syncJobs.clear()

        syncJobs += viewModelScope.launch {
            cloudRepository.observeUserSettings(currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing user settings", rootError)
                    if (!isSignedOutOrCleanedUp) {
                        _cloudSyncState.value = CloudSyncUiState.Error(
                            unwrapFirestoreErrorMessage(rootError, "Failed to observe cloud settings")
                        )
                    }
                }
                .collect { cloudSettings ->
                    if (isSignedOutOrCleanedUp) return@collect
                    if (cloudSettings == null) {
                        val snapshot = holder.currentPreferencesSnapshot()
                        cloudRepository.saveUserSettings(currentUserId, userDisplayName, snapshot)
                            .onFailure { err ->
                                _cloudSyncState.value = CloudSyncUiState.Error(
                                    unwrapFirestoreErrorMessage(err, "Failed to initialize cloud settings")
                                )
                            }
                    } else {
                        holder.applyCloudUserSettings(cloudSettings)
                    }
                }
        }

        syncJobs += viewModelScope.launch {
            var didUploadInitialLocal = false
            cloudRepository.observeDeviceProfiles(currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing device profiles", rootError)
                    if (!isSignedOutOrCleanedUp) {
                        _cloudSyncState.value = CloudSyncUiState.Error(
                            unwrapFirestoreErrorMessage(rootError, "Failed to observe cloud profiles")
                        )
                    }
                }
                .collect { cloudProfiles ->
                    if (isSignedOutOrCleanedUp) return@collect
                    holder.mergeCloudProfiles(cloudProfiles)
                    if (!didUploadInitialLocal) {
                        didUploadInitialLocal = true
                        val cloudIds = cloudProfiles.map { it.deviceId }.toSet()
                        val localOnly = holder.getSavedProfilesSnapshot().filter { it.deviceId !in cloudIds }
                        for (profile in localOnly) {
                            cloudRepository.upsertDeviceProfile(currentUserId, profile)
                        }
                    }
                    _cloudSyncState.value = CloudSyncUiState.Synced(
                        maxOf(cloudProfiles.size, holder.getSavedProfilesSnapshot().size)
                    )
                }
        }
    }

    fun syncNow() {
        if (isSignedOutOrCleanedUp) return
        viewModelScope.launch {
            _cloudSyncState.value = CloudSyncUiState.Syncing
            val prefs = holder.currentPreferencesSnapshot()
            val settingsResult = cloudRepository.saveUserSettings(currentUserId, userDisplayName, prefs)
            if (settingsResult.isFailure) {
                _cloudSyncState.value = CloudSyncUiState.Error(
                    unwrapFirestoreErrorMessage(
                        settingsResult.exceptionOrNull() ?: IllegalStateException(),
                        "Sync failed"
                    )
                )
                return@launch
            }
            val profiles = holder.getSavedProfilesSnapshot()
            for (profile in profiles) {
                val res = cloudRepository.upsertDeviceProfile(currentUserId, profile)
                if (res.isFailure) {
                    _cloudSyncState.value = CloudSyncUiState.Error(
                        unwrapFirestoreErrorMessage(
                            res.exceptionOrNull() ?: IllegalStateException(),
                            "Sync failed"
                        )
                    )
                    return@launch
                }
            }
            _cloudSyncState.value = CloudSyncUiState.Synced(profiles.size)
        }
    }

    fun prepareForSignOut() {
        isSignedOutOrCleanedUp = true
        holder.setCloudBridge(null)
        syncJobs.forEach { it.cancel() }
        syncJobs.clear()
    }

    override fun onCleared() {
        super.onCleared()
        prepareForSignOut()
    }

    fun toggleLanguage() = holder.toggleLanguage()

    fun onBluetoothPermissionUpdated() = holder.onBluetoothPermissionUpdated()

    fun onAudioPermissionUpdated() = holder.onAudioPermissionUpdated()

    fun setVisualizerStyle(style: VisualizerStyle) = holder.setVisualizerStyle(style)

    fun cycleVisualizerStyle() = holder.cycleVisualizerStyle()

    fun refreshBluetoothStatus() = holder.refreshBluetoothStatus()

    fun setMasterVolume(index: Int) = holder.setMasterVolume(index)

    fun adjustVolume(delta: Int) = holder.adjustVolume(delta)

    fun optimizeVolumeForCleaner() = holder.optimizeVolumeForCleaner()

    fun toggleMute() = holder.toggleMute()

    fun setLoudnessEnabled(enabled: Boolean) = holder.setLoudnessEnabled(enabled)

    fun setLoudnessGain(gainMb: Int) = holder.setLoudnessGain(gainMb)

    fun setLimiterEnabled(enabled: Boolean) = holder.setLimiterEnabled(enabled)

    fun setLimiterThreshold(thresholdDb: Float) = holder.setLimiterThreshold(thresholdDb)

    fun setBassBoostEnabled(enabled: Boolean) = holder.setBassBoostEnabled(enabled)

    fun setBassStrength(strength: Int) = holder.setBassStrength(strength)

    fun setTreble(normalized: Float) = holder.setTreble(normalized)

    fun setEqualizerEnabled(enabled: Boolean) = holder.setEqualizerEnabled(enabled)

    fun selectPreset(preset: EqPreset) = holder.selectPreset(preset)

    fun setBandLevel(bandIndex: Int, levelMb: Short) = holder.setBandLevel(bandIndex, levelMb)

    fun setDspEngineMode(mode: DspEngineMode) = holder.setDspEngineMode(mode)

    fun resyncGlobalDsp() = holder.resyncGlobalDsp()

    fun onAppBackgrounded() = holder.onAppBackgrounded()

    fun setAutoEqOnConnect(enabled: Boolean) = holder.setAutoEqOnConnect(enabled)

    fun setBackgroundAutoEqEnabled(enabled: Boolean) {
        holder.setBackgroundAutoEqEnabled(enabled)
        if (enabled) {
            AutoEqForegroundService.start(app)
        } else {
            AutoEqForegroundService.stop(app)
        }
    }

    fun saveCurrentForActiveDevice() = holder.saveCurrentForActiveDevice()

    fun applySavedProfile(profile: DeviceAudioProfile) = holder.applySavedProfile(profile)

    fun deleteSavedProfile(deviceId: String) = holder.deleteSavedProfile(deviceId)

    fun dismissAutoAppliedBanner() = holder.dismissAutoAppliedBanner()

    fun sendMediaPrevious() = holder.sendMediaPrevious()

    fun sendMediaPlayPause() = holder.sendMediaPlayPause()

    fun sendMediaNext() = holder.sendMediaNext()

    fun toggleSoundcheckGroove() = holder.toggleSoundcheckGroove()

    fun selectCleanerMode(mode: CleanerMode) = holder.selectCleanerMode(mode)

    fun toggleCleaner() = holder.toggleCleaner()

    fun startStereoTest(channel: StereoChannel) = holder.startStereoTest(channel)

    fun stopAcousticJobs() = holder.stopAcousticJobs()

    private companion object {
        const val TAG = "SpeakerVM"
    }
}
