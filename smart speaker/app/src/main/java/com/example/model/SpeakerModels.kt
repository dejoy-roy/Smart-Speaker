package com.example.model

import android.os.Build

enum class AppLanguage {
    BENGALI,
    ENGLISH
}

data class PairedAudioDevice(
    val name: String,
    val address: String,
    val isConnected: Boolean,
    val batteryPercent: Int?
)

data class BluetoothDeviceUiState(
    val hasBluetoothPermission: Boolean = false,
    val isBluetoothEnabled: Boolean = false,
    val isConnected: Boolean = false,
    val connectedDeviceName: String? = null,
    val connectedDeviceAddress: String? = null,
    val deviceTypeLabel: String = "",
    val batteryPercent: Int? = null,
    val pairedDevices: List<PairedAudioDevice> = emptyList()
)

enum class EqPreset(
    val normalizedCurve: List<Float> // 5-band normalized (-1.0f .. 1.0f)
) {
    NORMAL(listOf(0f, 0f, 0f, 0f, 0f)),
    POP(listOf(-0.12f, 0.38f, 0.60f, 0.32f, -0.08f)),
    ROCK(listOf(0.58f, 0.25f, -0.22f, 0.42f, 0.68f)),
    CLASSICAL(listOf(0.45f, 0.16f, -0.10f, 0.36f, 0.54f)),
    BASS_HEAVY(listOf(0.88f, 0.58f, 0.05f, 0.12f, 0.26f)),
    CUSTOM(listOf(0f, 0f, 0f, 0f, 0f))
}

data class EqBandInfo(
    val index: Int,
    val centerFreqHz: Int,
    val label: String,
    val levelMb: Short,
    val minMb: Short,
    val maxMb: Short
) {
    val normalized: Float
        get() {
            val range = (maxMb - minMb).toFloat()
            if (range <= 0f) return 0f
            return (((levelMb - minMb) / range) * 2f - 1f).coerceIn(-1f, 1f)
        }

    val dbValue: Float
        get() = levelMb / 100f
}

data class DeviceAudioProfile(
    val deviceId: String,
    val deviceName: String,
    val equalizerEnabled: Boolean = true,
    val selectedPreset: EqPreset = EqPreset.NORMAL,
    val bandLevelsMb: List<Short> = listOf(0, 0, 0, 0, 0),
    val bassEnabled: Boolean = true,
    val bassStrength: Int = 450,
    val trebleNormalized: Float = 0.15f,
    val loudnessEnabled: Boolean = false,
    val loudnessGainMb: Int = 400,
    val limiterEnabled: Boolean = false,
    val limiterThresholdDb: Float = -2.0f,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class AutoAppliedBanner(
    val deviceName: String,
    val preset: EqPreset,
    val isRestoredProfile: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

enum class DspEngineMode {
    AUTO,
    DYNAMICS_PROCESSING,
    CLASSIC_AUDIO_FX
}

data class AudioFxState(
    val masterVolume: Int = 8,
    val maxVolume: Int = 15,
    val isMuted: Boolean = false,
    val loudnessBoosterEnabled: Boolean = false,
    val loudnessGainMb: Int = 0, // 0..1500 mB (0..15 dB)
    val bassBoostEnabled: Boolean = true,
    val bassStrength: Int = 450, // 0..1000
    val trebleNormalized: Float = 0.15f, // -1f..1f
    val equalizerEnabled: Boolean = true,
    val selectedPreset: EqPreset = EqPreset.NORMAL,
    val bands: List<EqBandInfo> = defaultFallbackBands(),
    val limiterEnabled: Boolean = false,
    val limiterThresholdDb: Float = -2.0f,
    val isLimiterSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P,
    val isLimiterAttached: Boolean = false,
    val isHardwareFxActive: Boolean = false,
    val isEqualizerAttached: Boolean = false,
    val isBassBoostAttached: Boolean = false,
    val isLoudnessAttached: Boolean = false,
    val dspEngineMode: DspEngineMode = DspEngineMode.AUTO,
    val activeGlobalEngineName: String = "",
    val hasGlobalControl: Boolean = false,
    val activeDeviceId: String = PHONE_SPEAKER_ID,
    val activeDeviceName: String = "",
    val autoEqOnConnect: Boolean = true,
    val backgroundAutoEqEnabled: Boolean = true,
    val savedProfiles: List<DeviceAudioProfile> = emptyList(),
    val autoAppliedBanner: AutoAppliedBanner? = null
) {
    val volumePercent: Int
        get() = if (maxVolume > 0) ((masterVolume.toFloat() / maxVolume) * 100).toInt() else 0

    val boostDb: Float
        get() = if (loudnessBoosterEnabled) loudnessGainMb / 100f else 0f

    val isCurrentDeviceSaved: Boolean
        get() = savedProfiles.any { it.deviceId == activeDeviceId }

    companion object {
        const val PHONE_SPEAKER_ID = "device:phone_speaker"

        fun defaultFallbackBands(): List<EqBandInfo> = listOf(
            EqBandInfo(0, 60, "60Hz", 0, -1500, 1500),
            EqBandInfo(1, 230, "230Hz", 0, -1500, 1500),
            EqBandInfo(2, 910, "910Hz", 0, -1500, 1500),
            EqBandInfo(3, 3600, "3.6kHz", 0, -1500, 1500),
            EqBandInfo(4, 14000, "14kHz", 0, -1500, 1500)
        )
    }
}

data class MediaPlaybackState(
    val isMusicActive: Boolean = false,
    val isSoundcheckPlaying: Boolean = false,
    val soundcheckPulse: Float = 0f,
    val lastCommand: String? = null
)

enum class CleanerMode(val targetFreqHz: Int) {
    WAVE_165HZ_CONTINUOUS(165),
    WAVE_165HZ_PULSED(165),
    SWEEP_165_TO_800HZ(165)
}

enum class StereoChannel {
    LEFT,
    RIGHT,
    BOTH,
    PAN_LR
}

data class TesterCleanerState(
    val isCleanerRunning: Boolean = false,
    val cleanerMode: CleanerMode = CleanerMode.WAVE_165HZ_CONTINUOUS,
    val cleanerRemainingSeconds: Int = 30,
    val cleanerTotalSeconds: Int = 30,
    val activeFrequencyHz: Int = 165,
    val cleanerWaveLevel: Float = 0f,
    val activeStereoChannel: StereoChannel? = null,
    val isStereoTestRunning: Boolean = false,
    val leftMeterLevel: Float = 0f,
    val rightMeterLevel: Float = 0f
) {
    val cleanerProgress: Float
        get() = if (cleanerTotalSeconds > 0) {
            1f - (cleanerRemainingSeconds.toFloat() / cleanerTotalSeconds.toFloat())
        } else 0f
}

enum class VisualizerStyle {
    SPECTRUM_BARS,
    COLOR_WAVE,
    OFF
}

data class VisualizerUiState(
    val style: VisualizerStyle = VisualizerStyle.SPECTRUM_BARS,
    val bars: List<Float> = List(24) { 0f },
    val waveform: List<Float> = List(48) { 0f },
    val peakEnergy: Float = 0f,
    val hasAudioPermission: Boolean = false,
    val isHardwareFftActive: Boolean = false,
    val isAudioActive: Boolean = false
)

