package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppLanguage
import com.example.model.AudioFxState
import com.example.model.DeviceAudioProfile
import com.example.model.DspEngineMode
import com.example.model.EqPreset
import com.example.model.VisualizerStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.speakerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "smart_speaker_prefs"
)

data class StoredAudioPreferences(
    val language: AppLanguage = AppLanguage.BENGALI,
    val loudnessEnabled: Boolean = false,
    val loudnessGainMb: Int = 400,
    val bassEnabled: Boolean = true,
    val bassStrength: Int = 450,
    val trebleNormalized: Float = 0.15f,
    val equalizerEnabled: Boolean = true,
    val selectedPreset: EqPreset = EqPreset.NORMAL,
    val customBandLevelsMb: List<Short> = listOf(0, 0, 0, 0, 0),
    val limiterEnabled: Boolean = false,
    val limiterThresholdDb: Float = -2.0f,
    val dspEngineMode: DspEngineMode = DspEngineMode.AUTO,
    val autoEqOnConnect: Boolean = true,
    val backgroundAutoEqEnabled: Boolean = true,
    val visualizerStyle: VisualizerStyle = VisualizerStyle.SPECTRUM_BARS,
    val deviceProfiles: Map<String, DeviceAudioProfile> = emptyMap()
)

class SpeakerPreferencesRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("app_language")
        val LOUDNESS_ENABLED = booleanPreferencesKey("loudness_enabled")
        val LOUDNESS_GAIN_MB = intPreferencesKey("loudness_gain_mb")
        val BASS_ENABLED = booleanPreferencesKey("bass_enabled")
        val BASS_STRENGTH = intPreferencesKey("bass_strength")
        val TREBLE_NORMALIZED = floatPreferencesKey("treble_normalized")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val CUSTOM_BANDS = stringPreferencesKey("custom_bands_mb")
        val LIMITER_ENABLED = booleanPreferencesKey("safe_limiter_enabled_v2")
        val LIMITER_THRESHOLD_DB = floatPreferencesKey("limiter_threshold_db")
        val DSP_ENGINE_MODE = stringPreferencesKey("dsp_engine_mode")
        val AUTO_EQ_ON_CONNECT = booleanPreferencesKey("auto_eq_on_connect")
        val BACKGROUND_AUTO_EQ = booleanPreferencesKey("background_dsp_keepalive_v2")
        val VISUALIZER_STYLE = stringPreferencesKey("visualizer_style")
        val DEVICE_PROFILES_JSON = stringPreferencesKey("device_profiles_json")
    }

    val preferencesFlow: Flow<StoredAudioPreferences> = context.speakerDataStore.data.map { prefs ->
        val language = when (prefs[Keys.LANGUAGE]) {
            "en" -> AppLanguage.ENGLISH
            else -> AppLanguage.BENGALI
        }
        val preset = runCatching {
            EqPreset.valueOf(prefs[Keys.EQ_PRESET] ?: EqPreset.NORMAL.name)
        }.getOrDefault(EqPreset.NORMAL)

        val dspMode = runCatching {
            DspEngineMode.valueOf(prefs[Keys.DSP_ENGINE_MODE] ?: DspEngineMode.AUTO.name)
        }.getOrDefault(DspEngineMode.AUTO)

        val customBands = prefs[Keys.CUSTOM_BANDS]
            ?.split(",")
            ?.mapNotNull { it.trim().toShortOrNull() }
            ?.takeIf { it.isNotEmpty() }
            ?: listOf<Short>(0, 0, 0, 0, 0)

        val profilesMap = decodeProfiles(prefs[Keys.DEVICE_PROFILES_JSON])

        StoredAudioPreferences(
            language = language,
            loudnessEnabled = prefs[Keys.LOUDNESS_ENABLED] ?: false,
            loudnessGainMb = (prefs[Keys.LOUDNESS_GAIN_MB] ?: 400).coerceIn(0, 1500),
            bassEnabled = prefs[Keys.BASS_ENABLED] ?: true,
            bassStrength = (prefs[Keys.BASS_STRENGTH] ?: 450).coerceIn(0, 1000),
            trebleNormalized = (prefs[Keys.TREBLE_NORMALIZED] ?: 0.15f).coerceIn(-1f, 1f),
            equalizerEnabled = prefs[Keys.EQ_ENABLED] ?: true,
            selectedPreset = preset,
            customBandLevelsMb = customBands,
            limiterEnabled = prefs[Keys.LIMITER_ENABLED] ?: false,
            limiterThresholdDb = (prefs[Keys.LIMITER_THRESHOLD_DB] ?: -2.0f).coerceIn(-6.0f, -0.5f),
            dspEngineMode = dspMode,
            autoEqOnConnect = prefs[Keys.AUTO_EQ_ON_CONNECT] ?: true,
            backgroundAutoEqEnabled = prefs[Keys.BACKGROUND_AUTO_EQ] ?: true,
            visualizerStyle = runCatching {
                VisualizerStyle.valueOf(prefs[Keys.VISUALIZER_STYLE] ?: VisualizerStyle.SPECTRUM_BARS.name)
            }.getOrDefault(VisualizerStyle.SPECTRUM_BARS),
            deviceProfiles = profilesMap
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.speakerDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = if (language == AppLanguage.ENGLISH) "en" else "bn"
        }
    }

    suspend fun setDspEngineMode(mode: DspEngineMode) {
        context.speakerDataStore.edit { prefs ->
            prefs[Keys.DSP_ENGINE_MODE] = mode.name
        }
    }

    suspend fun setAutoEqOnConnect(enabled: Boolean) {
        context.speakerDataStore.edit { prefs ->
            prefs[Keys.AUTO_EQ_ON_CONNECT] = enabled
        }
    }

    suspend fun setBackgroundAutoEqEnabled(enabled: Boolean) {
        context.speakerDataStore.edit { prefs ->
            prefs[Keys.BACKGROUND_AUTO_EQ] = enabled
        }
    }

    suspend fun setVisualizerStyle(style: VisualizerStyle) {
        context.speakerDataStore.edit { prefs ->
            prefs[Keys.VISUALIZER_STYLE] = style.name
        }
    }

    suspend fun saveDeviceProfile(profile: DeviceAudioProfile) {
        context.speakerDataStore.edit { prefs ->
            val currentMap = decodeProfiles(prefs[Keys.DEVICE_PROFILES_JSON]).toMutableMap()

            // If a temporary name-only key existed for this same device name, migrate it cleanly
            if (profile.deviceId.startsWith("bt:") && profile.deviceName.isNotBlank()) {
                val legacyNameKey = "name:${profile.deviceName.trim().lowercase()}"
                if (legacyNameKey != profile.deviceId) {
                    currentMap.remove(legacyNameKey)
                }
            }

            currentMap[profile.deviceId] = profile.copy(updatedAtMillis = System.currentTimeMillis())
            prefs[Keys.DEVICE_PROFILES_JSON] = encodeProfiles(currentMap)

            // Also mirror active state to fallback global keys
            prefs[Keys.LOUDNESS_ENABLED] = profile.loudnessEnabled
            prefs[Keys.LOUDNESS_GAIN_MB] = profile.loudnessGainMb.coerceIn(0, 1500)
            prefs[Keys.BASS_ENABLED] = profile.bassEnabled
            prefs[Keys.BASS_STRENGTH] = profile.bassStrength.coerceIn(0, 1000)
            prefs[Keys.TREBLE_NORMALIZED] = profile.trebleNormalized.coerceIn(-1f, 1f)
            prefs[Keys.EQ_ENABLED] = profile.equalizerEnabled
            prefs[Keys.EQ_PRESET] = profile.selectedPreset.name
            prefs[Keys.CUSTOM_BANDS] = profile.bandLevelsMb.joinToString(",")
            prefs[Keys.LIMITER_ENABLED] = profile.limiterEnabled
            prefs[Keys.LIMITER_THRESHOLD_DB] = profile.limiterThresholdDb.coerceIn(-6.0f, -0.5f)
        }
    }

    suspend fun deleteDeviceProfile(deviceId: String) {
        context.speakerDataStore.edit { prefs ->
            val currentMap = decodeProfiles(prefs[Keys.DEVICE_PROFILES_JSON]).toMutableMap()
            currentMap.remove(deviceId)
            prefs[Keys.DEVICE_PROFILES_JSON] = encodeProfiles(currentMap)
        }
    }

    companion object {
        fun findProfileForDevice(
            profiles: Map<String, DeviceAudioProfile>,
            deviceId: String,
            deviceName: String
        ): DeviceAudioProfile? {
            // 1. Exact hardware MAC / profile key match
            profiles[deviceId]?.let { return it }

            // 2. Fallback name match if MAC was temporarily unresolved or migrated
            if (deviceId != AudioFxState.PHONE_SPEAKER_ID && deviceName.isNotBlank()) {
                val normalizedName = deviceName.trim()
                profiles.values.firstOrNull {
                    it.deviceId != AudioFxState.PHONE_SPEAKER_ID &&
                        it.deviceName.trim().equals(normalizedName, ignoreCase = true)
                }?.let { return it }
            }
            return null
        }

        internal fun encodeProfiles(profiles: Map<String, DeviceAudioProfile>): String {
            val array = JSONArray()
            profiles.values.forEach { p ->
                val obj = JSONObject().apply {
                    put("deviceId", p.deviceId)
                    put("deviceName", p.deviceName)
                    put("equalizerEnabled", p.equalizerEnabled)
                    put("selectedPreset", p.selectedPreset.name)
                    put("bandLevelsMb", JSONArray(p.bandLevelsMb.map { it.toInt() }))
                    put("bassEnabled", p.bassEnabled)
                    put("bassStrength", p.bassStrength)
                    put("trebleNormalized", p.trebleNormalized.toDouble())
                    put("loudnessEnabled", p.loudnessEnabled)
                    put("loudnessGainMb", p.loudnessGainMb)
                    put("limiterEnabled", p.limiterEnabled)
                    put("limiterThresholdDb", p.limiterThresholdDb.toDouble())
                    put("updatedAtMillis", p.updatedAtMillis)
                }
                array.put(obj)
            }
            return array.toString()
        }

        internal fun decodeProfiles(json: String?): Map<String, DeviceAudioProfile> {
            if (json.isNullOrBlank()) return emptyMap()
            return runCatching {
                val array = JSONArray(json)
                val map = linkedMapOf<String, DeviceAudioProfile>()
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val deviceId = obj.optString("deviceId").takeIf { it.isNotBlank() } ?: continue
                    val deviceName = obj.optString("deviceName", deviceId)
                    val preset = runCatching {
                        EqPreset.valueOf(obj.optString("selectedPreset", EqPreset.NORMAL.name))
                    }.getOrDefault(EqPreset.NORMAL)

                    val bandsJson = obj.optJSONArray("bandLevelsMb")
                    val bands = if (bandsJson != null && bandsJson.length() > 0) {
                        (0 until bandsJson.length()).map { idx ->
                            bandsJson.optInt(idx, 0).toShort()
                        }
                    } else {
                        listOf<Short>(0, 0, 0, 0, 0)
                    }

                    map[deviceId] = DeviceAudioProfile(
                        deviceId = deviceId,
                        deviceName = deviceName,
                        equalizerEnabled = obj.optBoolean("equalizerEnabled", true),
                        selectedPreset = preset,
                        bandLevelsMb = bands,
                        bassEnabled = obj.optBoolean("bassEnabled", true),
                        bassStrength = obj.optInt("bassStrength", 450).coerceIn(0, 1000),
                        trebleNormalized = obj.optDouble("trebleNormalized", 0.15).toFloat().coerceIn(-1f, 1f),
                        loudnessEnabled = obj.optBoolean("loudnessEnabled", false),
                        loudnessGainMb = obj.optInt("loudnessGainMb", 400).coerceIn(0, 1500),
                        limiterEnabled = obj.optBoolean("limiterEnabled", false),
                        limiterThresholdDb = obj.optDouble("limiterThresholdDb", -2.0).toFloat().coerceIn(-6.0f, -0.5f),
                        updatedAtMillis = obj.optLong("updatedAtMillis", 0L)
                    )
                }
                map
            }.getOrDefault(emptyMap())
        }
    }
}
