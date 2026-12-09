package com.example

import com.example.audio.BluetoothAudioMonitor
import com.example.audio.SoundEffectsEngine
import com.example.model.AudioFxState
import com.example.model.BluetoothDeviceUiState
import com.example.model.DeviceAudioProfile
import org.junit.Assert.*
import org.junit.Test

/**
 * Pure JVM unit tests verifying DSP math, fallback compensation, and device identity logic.
 */
class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun limiterDefaultsOffToPreventThrottlingBassAndVolumeBoost() {
        val fx = AudioFxState()
        val profile = DeviceAudioProfile(deviceId = "bt:AA:BB:CC:DD:EE:FF", deviceName = "Speaker")
        assertFalse(fx.limiterEnabled)
        assertFalse(profile.limiterEnabled)
    }

    @Test
    fun computeHardwareBandLevelsAddsBassAndLoudnessFallbackWithoutClobberingRange() {
        val flat = listOf<Short>(0, 0, 0, 0, 0)
        val result = SoundEffectsEngine.computeHardwareBandLevels(
            baseLevelsMb = flat,
            addBassCompensation = true,
            bassStrength = 1000,
            addLoudnessCompensation = true,
            loudnessGainMb = 1500
        )
        assertEquals(1250.toShort(), result[0])
        assertEquals(950.toShort(), result[1])
        assertEquals(600.toShort(), result[2])
        assertEquals(600.toShort(), result[4])

        val capped = SoundEffectsEngine.computeHardwareBandLevels(
            baseLevelsMb = listOf<Short>(1400, 1400, 1400, 1400, 1400),
            addBassCompensation = true,
            bassStrength = 1000,
            addLoudnessCompensation = true,
            loudnessGainMb = 1500
        )
        assertTrue(capped.all { it <= 1500.toShort() })
    }

    @Test
    fun resolveProfileIdentityPrioritizesMacAddressThenName() {
        val byMac = BluetoothAudioMonitor.resolveProfileIdentity(
            BluetoothDeviceUiState(
                isConnected = true,
                connectedDeviceName = "JBL Flip",
                connectedDeviceAddress = "aa:bb:cc:dd:ee:01"
            )
        )
        assertEquals("bt:AA:BB:CC:DD:EE:01", byMac.first)

        val byName = BluetoothAudioMonitor.resolveProfileIdentity(
            BluetoothDeviceUiState(
                isConnected = true,
                connectedDeviceName = "Sony Speaker",
                connectedDeviceAddress = null
            )
        )
        assertEquals("name:sony speaker", byName.first)
    }

    @Test
    fun backgroundDspKeepAliveDefaultsOnAndAutoModeSelected() {
        val fx = AudioFxState()
        assertTrue(fx.backgroundAutoEqEnabled)
        assertEquals(com.example.model.DspEngineMode.AUTO, fx.dspEngineMode)
    }

    @Test
    fun computeDynamicsDspParamsMapsLoudnessBassEqAndLimiterCorrectly() {
        val params = SoundEffectsEngine.computeDynamicsDspParams(
            eqEnabled = true,
            bandLevelsMb = listOf(400, 100, -100, 300, 600),
            bassEnabled = true,
            bassStrength = 1000,
            loudnessEnabled = true,
            loudnessGainMb = 1200,
            limiterEnabled = false,
            limiterThresholdDb = -2.0f
        )

        assertEquals(12.0f, params.inputGainDb, 0.01f)
        assertTrue(params.postEqEnabled)
        assertEquals(6, params.bandGainsDb.size)
        // 4.0dB + 10.5dB = 14.5dB sub-bass boost
        assertEquals(14.5f, params.bandGainsDb[0], 0.01f)
        // Band 1 punch bass: 4.0*0.45 + 1.0*0.55 + 6.0 = 8.35dB
        assertEquals(8.35f, params.bandGainsDb[1], 0.01f)
        // High treble preserved
        assertEquals(6.0f, params.bandGainsDb[5], 0.01f)
        assertFalse(params.limiterEnabled)

        val disabledAll = SoundEffectsEngine.computeDynamicsDspParams(
            eqEnabled = false,
            bandLevelsMb = listOf(900, 900, 900, 900, 900),
            bassEnabled = false,
            bassStrength = 1000,
            loudnessEnabled = false,
            loudnessGainMb = 1500,
            limiterEnabled = true,
            limiterThresholdDb = -10.0f
        )
        assertEquals(0f, disabledAll.inputGainDb, 0.01f)
        assertFalse(disabledAll.postEqEnabled)
        assertTrue(disabledAll.bandGainsDb.all { it == 0f })
        assertTrue(disabledAll.limiterEnabled)
        assertEquals(-6.0f, disabledAll.limiterThresholdDb, 0.01f)
    }
}

