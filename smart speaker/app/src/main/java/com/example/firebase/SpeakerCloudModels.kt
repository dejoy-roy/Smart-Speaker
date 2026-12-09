package com.example.firebase

import androidx.annotation.Keep
import com.example.data.StoredAudioPreferences
import com.example.model.AppLanguage
import com.example.model.DeviceAudioProfile
import com.example.model.DspEngineMode
import com.example.model.EqPreset
import com.example.model.VisualizerStyle
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.MessageDigest

@Keep
@IgnoreExtraProperties
data class CloudUserSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String? = null,
    val language: String = AppLanguage.BENGALI.name,
    val dspEngineMode: String = DspEngineMode.AUTO.name,
    val autoEqOnConnect: Boolean = true,
    val backgroundAutoEqEnabled: Boolean = true,
    val visualizerStyle: String = VisualizerStyle.SPECTRUM_BARS.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedLanguage(): AppLanguage =
        AppLanguage.entries.firstOrNull { it.name == language } ?: AppLanguage.BENGALI

    fun resolvedDspEngineMode(): DspEngineMode =
        DspEngineMode.entries.firstOrNull { it.name == dspEngineMode } ?: DspEngineMode.AUTO

    fun resolvedVisualizerStyle(): VisualizerStyle =
        VisualizerStyle.entries.firstOrNull { it.name == visualizerStyle } ?: VisualizerStyle.SPECTRUM_BARS
}

@Keep
@IgnoreExtraProperties
data class CloudDeviceProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceId: String = "",
    val deviceName: String = "",
    val equalizerEnabled: Boolean = true,
    val selectedPreset: String = EqPreset.NORMAL.name,
    val bandLevelsMb: List<Long> = listOf(0L, 0L, 0L, 0L, 0L),
    val bassEnabled: Boolean = true,
    val bassStrength: Long = 450L,
    val trebleNormalized: Double = 0.15,
    val loudnessEnabled: Boolean = false,
    val loudnessGainMb: Long = 400L,
    val limiterEnabled: Boolean = false,
    val limiterThresholdDb: Double = -2.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomainProfile(): DeviceAudioProfile? {
        if (deviceId.isBlank()) return null
        val preset = EqPreset.entries.firstOrNull { it.name == selectedPreset } ?: EqPreset.NORMAL
        val bands = bandLevelsMb.take(10).map { it.toInt().coerceIn(-3000, 3000).toShort() }
            .ifEmpty { listOf<Short>(0, 0, 0, 0, 0) }
        val updatedMillis = updatedAt?.toDate()?.time
            ?: createdAt?.toDate()?.time
            ?: System.currentTimeMillis()
        return DeviceAudioProfile(
            deviceId = deviceId,
            deviceName = deviceName.ifBlank { deviceId },
            equalizerEnabled = equalizerEnabled,
            selectedPreset = preset,
            bandLevelsMb = bands,
            bassEnabled = bassEnabled,
            bassStrength = bassStrength.toInt().coerceIn(0, 1000),
            trebleNormalized = trebleNormalized.toFloat().coerceIn(-1f, 1f),
            loudnessEnabled = loudnessEnabled,
            loudnessGainMb = loudnessGainMb.toInt().coerceIn(0, 1500),
            limiterEnabled = limiterEnabled,
            limiterThresholdDb = limiterThresholdDb.toFloat().coerceIn(-6.0f, -0.5f),
            updatedAtMillis = updatedMillis
        )
    }
}

object SpeakerCloudMapper {

    fun toFirestoreProfileDocId(rawDeviceId: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(rawDeviceId.toByteArray(Charsets.UTF_8))
        val hash8 = digest.take(4).joinToString("") { "%02x".format(it) }
        val cleanPrefix = rawDeviceId
            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            .trim('_')
            .take(64)
            .ifBlank { "speaker" }
        return "${cleanPrefix}_$hash8"
    }

    @Suppress("UNCHECKED_CAST")
    fun toUserSettingsCreatePayload(
        userId: String,
        displayName: String?,
        prefs: StoredAudioPreferences
    ): Map<String, Any> {
        val sanitizedName = displayName?.trim()?.take(80)?.takeIf { it.isNotEmpty() }
        return mapOf(
            "userId" to userId,
            "displayName" to sanitizedName,
            "language" to prefs.language.name,
            "dspEngineMode" to prefs.dspEngineMode.name,
            "autoEqOnConnect" to prefs.autoEqOnConnect,
            "backgroundAutoEqEnabled" to prefs.backgroundAutoEqEnabled,
            "visualizerStyle" to prefs.visualizerStyle.name,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }

    @Suppress("UNCHECKED_CAST")
    fun toUserSettingsUpdatePayload(
        displayName: String?,
        prefs: StoredAudioPreferences
    ): Map<String, Any> {
        val sanitizedName = displayName?.trim()?.take(80)?.takeIf { it.isNotEmpty() }
        return mapOf(
            "displayName" to sanitizedName,
            "language" to prefs.language.name,
            "dspEngineMode" to prefs.dspEngineMode.name,
            "autoEqOnConnect" to prefs.autoEqOnConnect,
            "backgroundAutoEqEnabled" to prefs.backgroundAutoEqEnabled,
            "visualizerStyle" to prefs.visualizerStyle.name,
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }

    fun toDeviceProfileCreatePayload(
        userId: String,
        profile: DeviceAudioProfile
    ): Map<String, Any> {
        val safeBands = profile.bandLevelsMb.take(10)
            .ifEmpty { listOf<Short>(0, 0, 0, 0, 0) }
            .map { it.toLong() }
        return mapOf(
            "userId" to userId,
            "deviceId" to profile.deviceId.take(200),
            "deviceName" to profile.deviceName.trim().ifBlank { "Speaker" }.take(120),
            "equalizerEnabled" to profile.equalizerEnabled,
            "selectedPreset" to profile.selectedPreset.name,
            "bandLevelsMb" to safeBands,
            "bassEnabled" to profile.bassEnabled,
            "bassStrength" to profile.bassStrength.coerceIn(0, 1000).toLong(),
            "trebleNormalized" to profile.trebleNormalized.coerceIn(-1f, 1f).toDouble(),
            "loudnessEnabled" to profile.loudnessEnabled,
            "loudnessGainMb" to profile.loudnessGainMb.coerceIn(0, 1500).toLong(),
            "limiterEnabled" to profile.limiterEnabled,
            "limiterThresholdDb" to profile.limiterThresholdDb.coerceIn(-6.0f, -0.5f).toDouble(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    fun toDeviceProfileUpdatePayload(profile: DeviceAudioProfile): Map<String, Any> {
        val safeBands = profile.bandLevelsMb.take(10)
            .ifEmpty { listOf<Short>(0, 0, 0, 0, 0) }
            .map { it.toLong() }
        return mapOf(
            "deviceName" to profile.deviceName.trim().ifBlank { "Speaker" }.take(120),
            "equalizerEnabled" to profile.equalizerEnabled,
            "selectedPreset" to profile.selectedPreset.name,
            "bandLevelsMb" to safeBands,
            "bassEnabled" to profile.bassEnabled,
            "bassStrength" to profile.bassStrength.coerceIn(0, 1000).toLong(),
            "trebleNormalized" to profile.trebleNormalized.coerceIn(-1f, 1f).toDouble(),
            "loudnessEnabled" to profile.loudnessEnabled,
            "loudnessGainMb" to profile.loudnessGainMb.coerceIn(0, 1500).toLong(),
            "limiterEnabled" to profile.limiterEnabled,
            "limiterThresholdDb" to profile.limiterThresholdDb.coerceIn(-6.0f, -0.5f).toDouble(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}
