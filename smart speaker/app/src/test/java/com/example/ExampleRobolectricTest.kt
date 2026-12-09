package com.example

import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AudioVisualizerEngine
import com.example.audio.BluetoothAudioMonitor
import com.example.audio.SoundEffectsEngine
import com.example.audio.SpeakerControllerHolder
import com.example.data.SpeakerPreferencesRepository
import com.example.firebase.CloudDeviceProfile
import com.example.firebase.CloudUserSettings
import com.example.firebase.SpeakerCloudMapper
import com.example.model.AppLanguage
import com.example.model.AudioFxState
import com.example.model.BluetoothDeviceUiState
import com.example.model.DeviceAudioProfile
import com.example.model.DspEngineMode
import com.example.model.EqPreset
import com.example.model.MediaPlaybackState
import com.example.model.TesterCleanerState
import com.example.model.VisualizerStyle
import com.example.model.VisualizerUiState
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CleanerTesterScreen
import com.example.ui.screens.ControllerScreen
import com.example.ui.screens.EqualizerScreen
import com.example.ui.theme.SmartSpeakerTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Smart Speaker", appName)
    }

    @Test
    fun `bass heavy preset boosts low frequencies more than mid`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = SoundEffectsEngine(context)
        val fallback = AudioFxState.defaultFallbackBands()

        val bassHeavyBands = engine.computePresetBands(
            preset = EqPreset.BASS_HEAVY,
            currentBands = fallback,
            trebleNormalized = 0f
        )

        assertEquals(5, bassHeavyBands.size)
        assertTrue(bassHeavyBands[0].levelMb > bassHeavyBands[2].levelMb)
        engine.release()
    }

    @Test
    fun `treble adjustment updates upper frequency bands`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = SoundEffectsEngine(context)
        val fallback = AudioFxState.defaultFallbackBands()

        val boosted = engine.applyTrebleToBands(fallback, 0.8f)
        assertTrue(boosted.last().levelMb > 0)
        assertTrue(boosted[boosted.lastIndex - 1].levelMb > 0)
        assertEquals(0.toShort(), boosted[0].levelMb)
        engine.release()
    }

    @Test
    fun `device profile encoding and MAC or name lookup works accurately`() {
        val jblProfile = DeviceAudioProfile(
            deviceId = "bt:AA:BB:CC:DD:EE:01",
            deviceName = "JBL Flip 6",
            equalizerEnabled = true,
            selectedPreset = EqPreset.BASS_HEAVY,
            bandLevelsMb = listOf(900, 600, 0, 100, 250),
            bassEnabled = true,
            bassStrength = 850,
            trebleNormalized = 0.2f,
            loudnessEnabled = true,
            loudnessGainMb = 700
        )
        val encoded = SpeakerPreferencesRepository.encodeProfiles(mapOf(jblProfile.deviceId to jblProfile))
        val decoded = SpeakerPreferencesRepository.decodeProfiles(encoded)

        val exactMatch = SpeakerPreferencesRepository.findProfileForDevice(
            profiles = decoded,
            deviceId = "bt:AA:BB:CC:DD:EE:01",
            deviceName = "JBL Flip 6"
        )
        assertNotNull(exactMatch)
        assertEquals(EqPreset.BASS_HEAVY, exactMatch?.selectedPreset)
        assertEquals(850, exactMatch?.bassStrength)

        val nameFallbackMatch = SpeakerPreferencesRepository.findProfileForDevice(
            profiles = decoded,
            deviceId = "name:jbl flip 6",
            deviceName = "JBL Flip 6"
        )
        assertNotNull(nameFallbackMatch)
        assertEquals(700, nameFallbackMatch?.loudnessGainMb)
    }

    @Test
    fun `switching Bluetooth speakers automatically restores each device saved EQ profile`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val holder = SpeakerControllerHolder.getInstance(context)

        // Let initial DataStore read finish on main looper
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(100)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val jblBtState = BluetoothDeviceUiState(
            hasBluetoothPermission = true,
            isBluetoothEnabled = true,
            isConnected = true,
            connectedDeviceName = "JBL Flip 6",
            connectedDeviceAddress = "11:22:33:44:55:AA",
            deviceTypeLabel = "Bluetooth A2DP"
        )
        val sonyBtState = BluetoothDeviceUiState(
            hasBluetoothPermission = true,
            isBluetoothEnabled = true,
            isConnected = true,
            connectedDeviceName = "Sony WH-1000XM5",
            connectedDeviceAddress = "11:22:33:44:55:BB",
            deviceTypeLabel = "Bluetooth A2DP"
        )
        val disconnectedState = BluetoothDeviceUiState(
            hasBluetoothPermission = true,
            isBluetoothEnabled = true,
            isConnected = false
        )

        // 1. Connect JBL Flip 6 and customize to Bass Heavy + 90% Bass + 8.0dB Boost
        holder.handleBluetoothDeviceChange(jblBtState)
        holder.selectPreset(EqPreset.BASS_HEAVY)
        holder.setBassStrength(900)
        holder.setLoudnessGain(800)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        assertEquals("bt:11:22:33:44:55:AA", holder.audioFxState.value.activeDeviceId)
        assertEquals(EqPreset.BASS_HEAVY, holder.audioFxState.value.selectedPreset)

        // 2. Connect Sony WH-1000XM5 -> starts clean, then set Rock + 35% Bass + 0dB Boost
        holder.handleBluetoothDeviceChange(sonyBtState)
        assertEquals("bt:11:22:33:44:55:BB", holder.audioFxState.value.activeDeviceId)
        assertEquals(EqPreset.NORMAL, holder.audioFxState.value.selectedPreset)

        holder.selectPreset(EqPreset.ROCK)
        holder.setBassStrength(350)
        holder.setLoudnessEnabled(false)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(EqPreset.ROCK, holder.audioFxState.value.selectedPreset)

        // 3. Disconnect back to Phone Speaker
        holder.handleBluetoothDeviceChange(disconnectedState)
        assertEquals(AudioFxState.PHONE_SPEAKER_ID, holder.audioFxState.value.activeDeviceId)

        // 4. Reconnect JBL Flip 6 -> must automatically restore Bass Heavy, 900 Bass, 800mB Loudness!
        holder.handleBluetoothDeviceChange(jblBtState)
        val restoredJbl = holder.audioFxState.value
        assertEquals("bt:11:22:33:44:55:AA", restoredJbl.activeDeviceId)
        assertEquals(EqPreset.BASS_HEAVY, restoredJbl.selectedPreset)
        assertEquals(900, restoredJbl.bassStrength)
        assertTrue(restoredJbl.loudnessBoosterEnabled)
        assertEquals(800, restoredJbl.loudnessGainMb)
        assertTrue(restoredJbl.autoAppliedBanner?.isRestoredProfile == true)

        // 5. Switch directly to Sony WH-1000XM5 -> must automatically restore Rock, 350 Bass, Loudness off!
        holder.handleBluetoothDeviceChange(sonyBtState)
        val restoredSony = holder.audioFxState.value
        assertEquals("bt:11:22:33:44:55:BB", restoredSony.activeDeviceId)
        assertEquals(EqPreset.ROCK, restoredSony.selectedPreset)
        assertEquals(350, restoredSony.bassStrength)
        assertEquals(false, restoredSony.loudnessBoosterEnabled)
        assertEquals("Sony WH-1000XM5", restoredSony.autoAppliedBanner?.deviceName)
    }

    @Test
    fun `safe audio limiter clamps threshold, persists in JSON profile, and restores per device`() = runBlocking {
        val profile = DeviceAudioProfile(
            deviceId = "bt:99:88:77:66:55:44",
            deviceName = "Marshall Emberton",
            equalizerEnabled = true,
            selectedPreset = EqPreset.ROCK,
            bandLevelsMb = listOf(400, 200, -100, 300, 500),
            bassEnabled = true,
            bassStrength = 700,
            trebleNormalized = 0.3f,
            loudnessEnabled = true,
            loudnessGainMb = 1200,
            limiterEnabled = false,
            limiterThresholdDb = -4.0f
        )
        val decoded = SpeakerPreferencesRepository.decodeProfiles(
            SpeakerPreferencesRepository.encodeProfiles(mapOf(profile.deviceId to profile))
        )
        val restoredProfile = decoded[profile.deviceId]
        assertNotNull(restoredProfile)
        assertEquals(false, restoredProfile?.limiterEnabled)
        assertEquals(-4.0f, restoredProfile?.limiterThresholdDb ?: 0f, 0.01f)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val holder = SpeakerControllerHolder.getInstance(context)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(100)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val marshallBt = BluetoothDeviceUiState(
            hasBluetoothPermission = true,
            isBluetoothEnabled = true,
            isConnected = true,
            connectedDeviceName = "Marshall Emberton",
            connectedDeviceAddress = "99:88:77:66:55:44",
            deviceTypeLabel = "Bluetooth A2DP"
        )
        val otherBt = BluetoothDeviceUiState(
            hasBluetoothPermission = true,
            isBluetoothEnabled = true,
            isConnected = true,
            connectedDeviceName = "Anker Soundcore",
            connectedDeviceAddress = "99:88:77:66:55:00",
            deviceTypeLabel = "Bluetooth A2DP"
        )

        holder.handleBluetoothDeviceChange(marshallBt)
        holder.setLimiterEnabled(true)
        holder.setLimiterThreshold(-10.0f) // Should clamp to -6.0f
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(-6.0f, holder.audioFxState.value.limiterThresholdDb, 0.01f)
        assertTrue(holder.audioFxState.value.limiterEnabled)

        holder.setLimiterThreshold(2.0f) // Should clamp to -0.5f
        holder.setLimiterEnabled(false)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(-0.5f, holder.audioFxState.value.limiterThresholdDb, 0.01f)
        assertEquals(false, holder.audioFxState.value.limiterEnabled)

        // Switch to another speaker (defaults to limiter off so bass/volume boost never throttled, -2.0 dB)
        holder.handleBluetoothDeviceChange(otherBt)
        assertEquals(false, holder.audioFxState.value.limiterEnabled)
        assertEquals(-2.0f, holder.audioFxState.value.limiterThresholdDb, 0.01f)

        // Enable limiter on Anker, switch away and back -> restores limiterEnabled = true
        holder.setLimiterEnabled(true)
        assertTrue(holder.audioFxState.value.limiterEnabled)

        // Reconnect Marshall -> restores limiter disabled and -0.5 dB ceiling
        holder.handleBluetoothDeviceChange(marshallBt)
        assertEquals(false, holder.audioFxState.value.limiterEnabled)
        assertEquals(-0.5f, holder.audioFxState.value.limiterThresholdDb, 0.01f)
    }

    @Test
    fun `audio visualizer engine processes PCM spectrum frames and cycles styles cleanly`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = AudioVisualizerEngine(context)
        val fx = AudioFxState(masterVolume = 12, maxVolume = 15, bassBoostEnabled = true, bassStrength = 800)

        val rawBars = FloatArray(AudioVisualizerEngine.BAR_COUNT) { 0.8f }
        val rawWave = FloatArray(AudioVisualizerEngine.WAVE_COUNT) { idx -> if (idx % 2 == 0) 0.6f else -0.6f }
        engine.pushInternalFrame(rawBars, rawWave, fx)

        assertTrue(engine.state.value.bars.any { it > 0.1f })
        assertTrue(engine.state.value.peakEnergy > 0.1f)
        assertEquals(AudioVisualizerEngine.WAVE_COUNT, engine.state.value.waveform.size)

        val holder = SpeakerControllerHolder.getInstance(context)
        holder.setVisualizerStyle(VisualizerStyle.SPECTRUM_BARS)
        assertEquals(VisualizerStyle.SPECTRUM_BARS, holder.visualizerState.value.style)
        holder.cycleVisualizerStyle()
        assertEquals(VisualizerStyle.COLOR_WAVE, holder.visualizerState.value.style)
        holder.setVisualizerStyle(VisualizerStyle.OFF)
        assertEquals(VisualizerStyle.OFF, holder.visualizerState.value.style)
        assertEquals(0f, holder.visualizerState.value.peakEnergy, 0.001f)
        engine.release()
    }

    @Test
    fun `hardware EQ fallback compensates bass and loudness cleanly without altering UI sliders`() {
        val base = listOf<Short>(0, 0, 0, 0, 0)
        val compensated = SoundEffectsEngine.computeHardwareBandLevels(
            baseLevelsMb = base,
            addBassCompensation = true,
            bassStrength = 1000,
            addLoudnessCompensation = true,
            loudnessGainMb = 1500
        )
        assertEquals(1250.toShort(), compensated[0]) // +650 bass + +600 loudness
        assertEquals(950.toShort(), compensated[1])  // +350 bass + +600 loudness
        assertEquals(600.toShort(), compensated[2])  // +600 loudness across mids/highs
        assertEquals(600.toShort(), compensated[4])

        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = SoundEffectsEngine(context)
        engine.initializeGlobal()
        engine.onExternalAudioSessionOpened(42)
        engine.onExternalAudioSessionOpened(43)
        engine.onExternalAudioSessionClosed(42)
        engine.onExternalAudioSessionClosed(43)
        engine.release()
    }

    @Test
    fun `dsp engine mode switching and background reapply update state cleanly`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val holder = SpeakerControllerHolder.getInstance(context)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(100)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        holder.setDspEngineMode(com.example.model.DspEngineMode.CLASSIC_AUDIO_FX)
        assertEquals(com.example.model.DspEngineMode.CLASSIC_AUDIO_FX, holder.audioFxState.value.dspEngineMode)

        holder.setDspEngineMode(com.example.model.DspEngineMode.DYNAMICS_PROCESSING)
        assertEquals(com.example.model.DspEngineMode.DYNAMICS_PROCESSING, holder.audioFxState.value.dspEngineMode)

        holder.setDspEngineMode(com.example.model.DspEngineMode.AUTO)
        assertEquals(com.example.model.DspEngineMode.AUTO, holder.audioFxState.value.dspEngineMode)

        holder.onAppBackgrounded()
        assertTrue(holder.audioFxState.value.backgroundAutoEqEnabled)

        holder.resyncGlobalDsp()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(5, holder.audioFxState.value.bands.size)
    }

    @Test
    fun `external playback offload cycling and global force reattach preserve bands safely`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = SoundEffectsEngine(context)

        // Ensure capability probe runs cleanly on SDK 36
        assertTrue(SoundEffectsEngine.isDynamicsProcessingEffectPresent())

        val initialBands = engine.initializeGlobal()
        assertEquals(5, initialBands.size)

        engine.applyBassBoost(enabled = true, strength = 750)
        engine.applyLoudness(enabled = true, gainMb = 900)
        engine.refreshForExternalPlayback()

        val reattachedBands = engine.forceReattachGlobal()
        assertEquals(5, reattachedBands.size)
        engine.release()
    }

    @Test
    fun `material3 expressive controller screen renders cleanly`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val btState = BluetoothDeviceUiState(
            hasBluetoothPermission = true,
            isBluetoothEnabled = true,
            isConnected = true,
            connectedDeviceName = "JBL Flip 6",
            batteryPercent = 85
        )
        val fxState = AudioFxState(
            masterVolume = 10,
            maxVolume = 15,
            bassBoostEnabled = true,
            bassStrength = 700,
            loudnessBoosterEnabled = true,
            loudnessGainMb = 800,
            bands = AudioFxState.defaultFallbackBands()
        )
        val mediaState = MediaPlaybackState(isMusicActive = true)
        val vizState = VisualizerUiState(style = VisualizerStyle.SPECTRUM_BARS)

        composeRule.setContent {
            SmartSpeakerTheme {
                ControllerScreen(
                    bluetoothState = btState,
                    audioFxState = fxState,
                    mediaState = mediaState,
                    visualizerState = vizState,
                    strings = strings,
                    onRequestPermission = {},
                    onRequestAudioPermission = {},
                    onEnableBluetooth = {},
                    onOpenBluetoothSettings = {},
                    onVolumeChange = {},
                    onVolumeStep = {},
                    onToggleMute = {},
                    onLoudnessToggle = {},
                    onLoudnessGainChange = {},
                    onLimiterToggle = {},
                    onLimiterThresholdChange = {},
                    onSelectVisualizerStyle = {},
                    onMediaPrevious = {},
                    onMediaPlayPause = {},
                    onMediaNext = {},
                    onToggleSoundcheck = {},
                    onOpenCleanerTab = {}
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(450L)
        composeRule.onNodeWithText("JBL Flip 6").assertIsDisplayed()
        composeRule.onNodeWithTag("auto_eq_connect_switch").assertDoesNotExist()
        composeRule.onNodeWithTag("background_auto_eq_switch").assertDoesNotExist()
        composeRule.onNodeWithTag("resync_youtube_dsp_button").assertDoesNotExist()
    }

    @Test
    fun `material3 expressive equalizer screen renders cleanly`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val fxState = AudioFxState(
            masterVolume = 10,
            maxVolume = 15,
            bassBoostEnabled = true,
            bassStrength = 700,
            loudnessBoosterEnabled = true,
            loudnessGainMb = 800,
            bands = AudioFxState.defaultFallbackBands()
        )
        val mediaState = MediaPlaybackState(isMusicActive = true)

        composeRule.setContent {
            SmartSpeakerTheme {
                EqualizerScreen(
                    audioFxState = fxState,
                    mediaState = mediaState,
                    strings = strings,
                    onEqEnabledChange = {},
                    onSelectPreset = {},
                    onBassToggle = {},
                    onBassStrengthChange = {},
                    onTrebleChange = {},
                    onBandLevelChange = { _, _ -> },
                    onLimiterToggle = {},
                    onLimiterThresholdChange = {},
                    onToggleSoundcheck = {},
                    onApplySavedProfile = {},
                    onDeleteSavedProfile = {}
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(450L)
        composeRule.onNodeWithTag("eq_soundcheck_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("eq_resync_youtube_dsp_button").assertDoesNotExist()
    }

    @Test
    fun `material3 expressive cleaner screen renders cleanly`() {
        val strings = stringsFor(AppLanguage.ENGLISH)
        val cleanerState = TesterCleanerState(isCleanerRunning = true, cleanerRemainingSeconds = 22)

        composeRule.setContent {
            SmartSpeakerTheme {
                CleanerTesterScreen(
                    state = cleanerState,
                    currentVolumePercent = 70,
                    strings = strings,
                    onOptimizeVolume = {},
                    onSelectCleanerMode = {},
                    onToggleCleaner = {},
                    onStartStereoTest = {},
                    onStopAll = {}
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(450L)
        composeRule.onNodeWithTag("cleaner_orb_button").assertIsDisplayed()
    }

    @Test
    fun `firebase cloud mapper generates rule-valid doc ids and safe enum fallbacks`() {
        val btDocId = SpeakerCloudMapper.toFirestoreProfileDocId("bt:11:22:33:44:55:AA")
        assertTrue(btDocId.matches(Regex("^[a-zA-Z0-9_\\-]+$")))
        assertTrue(btDocId.length <= 128)
        assertEquals(btDocId, SpeakerCloudMapper.toFirestoreProfileDocId("bt:11:22:33:44:55:AA"))

        val profile = DeviceAudioProfile(
            deviceId = "bt:11:22:33:44:55:AA",
            deviceName = "JBL Flip 6",
            equalizerEnabled = true,
            selectedPreset = EqPreset.BASS_HEAVY,
            bandLevelsMb = listOf(900, 500, 0, 100, 200),
            bassEnabled = true,
            bassStrength = 850,
            trebleNormalized = 0.2f,
            loudnessEnabled = true,
            loudnessGainMb = 700,
            limiterEnabled = true,
            limiterThresholdDb = -2.0f
        )
        val createMap = SpeakerCloudMapper.toDeviceProfileCreatePayload("uid_123", profile)
        assertTrue(!createMap.containsKey("id"))
        assertEquals("uid_123", createMap["userId"])
        assertEquals("BASS_HEAVY", createMap["selectedPreset"])

        val updateMap = SpeakerCloudMapper.toDeviceProfileUpdatePayload(profile)
        assertTrue(!updateMap.containsKey("id"))
        assertTrue(!updateMap.containsKey("userId"))
        assertTrue(!updateMap.containsKey("deviceId"))
        assertTrue(!updateMap.containsKey("createdAt"))

        val driftedCloud = CloudDeviceProfile(
            deviceId = "bt:11:22:33:44:55:AA",
            deviceName = "JBL Flip 6",
            selectedPreset = "FUTURE_PRESET"
        )
        assertEquals(EqPreset.NORMAL, driftedCloud.toDomainProfile()?.selectedPreset)

        val driftedSettings = CloudUserSettings(
            userId = "uid_123",
            language = "UNKNOWN_LANG",
            dspEngineMode = "UNKNOWN_DSP",
            visualizerStyle = "UNKNOWN_VIZ"
        )
        assertEquals(AppLanguage.BENGALI, driftedSettings.resolvedLanguage())
        assertEquals(DspEngineMode.AUTO, driftedSettings.resolvedDspEngineMode())
        assertEquals(VisualizerStyle.SPECTRUM_BARS, driftedSettings.resolvedVisualizerStyle())
    }

    @Test
    fun `auth screen renders visible Google Sign-In button and language switcher`() {
        composeRule.setContent {
            SmartSpeakerTheme {
                AuthScreen(
                    language = AppLanguage.ENGLISH,
                    onAuthSuccess = {}
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(450L)
        composeRule.onNodeWithTag("auth_language_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_tab_login").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_tab_signup").assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Sign in with Google").assertIsDisplayed()
    }

    @Test
    fun `auth screen smoothly switches between Login and Sign Up modes`() {
        composeRule.setContent {
            SmartSpeakerTheme {
                AuthScreen(
                    language = AppLanguage.ENGLISH,
                    onAuthSuccess = {}
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(450L)
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Sign in with Google").assertIsDisplayed()

        composeRule.onNodeWithTag("auth_tab_signup").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(550L)
        composeRule.onNodeWithText("Create Your Sound Studio").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Sign up with Google").assertIsDisplayed()

        composeRule.onNodeWithTag("auth_mode_switch_link").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(550L)
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Sign in with Google").assertIsDisplayed()
    }
}



