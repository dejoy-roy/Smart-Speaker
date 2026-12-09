package com.example.audio

import android.content.Context
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import android.os.SystemClock
import android.view.KeyEvent
import androidx.annotation.RequiresApi
import com.example.model.AudioFxState
import com.example.model.DspEngineMode
import com.example.model.EqBandInfo
import com.example.model.EqPreset
import kotlin.math.roundToInt

internal data class DynamicsDspParams(
    val inputGainDb: Float,
    val postEqEnabled: Boolean,
    val bandCutoffsHz: FloatArray,
    val bandGainsDb: FloatArray,
    val limiterEnabled: Boolean,
    val limiterThresholdDb: Float
)

private class EffectChain(
    val sessionId: Int,
    private val onControlChanged: ((Boolean) -> Unit)? = null
) {
    var equalizer: Equalizer? = null
    var bassBoost: BassBoost? = null
    var loudnessEnhancer: LoudnessEnhancer? = null
    var dynamicsProcessing: DynamicsProcessing? = null
    var isUsingFullDynamicsPipeline: Boolean = false
        private set

    fun attach(
        engineMode: DspEngineMode,
        attachLimiter: Boolean = false,
        limiterThresholdDb: Float = -2.0f
    ): List<EqBandInfo>? {
        release()
        val tryFullDynamics = shouldUseFullDynamics(engineMode)
        if (tryFullDynamics && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val dp = createFullDynamicsProcessing(
                limiterEnabled = attachLimiter,
                limiterThresholdDb = limiterThresholdDb
            )
            val dpControls = dp != null && runCatching { dp.hasControl() }.getOrDefault(false)
            if (dp != null && (dpControls || engineMode == DspEngineMode.DYNAMICS_PROCESSING)) {
                dynamicsProcessing = dp
                isUsingFullDynamicsPipeline = true
                attachControlListener(dp)
                return AudioFxState.defaultFallbackBands()
            } else {
                // Fallback cleanly to Classic AudioFX if device HAL rejects DynamicsProcessing on this session
                runCatching { dp?.release() }
                dynamicsProcessing = null
            }
        }

        isUsingFullDynamicsPipeline = false
        val bands = createEqualizer()
        createBassBoost()
        createLoudnessEnhancer()
        if (attachLimiter && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            attachLimiterOnlyDynamicsProcessing(enabled = true, thresholdDb = limiterThresholdDb)
        }
        return bands
    }

    /**
     * Re-creates any individual effect that failed earlier or lost audio-focus control
     * (hasControl() == false) when another app or Bluetooth device changed the audio route.
     */
    fun ensureHealthy(
        engineMode: DspEngineMode,
        limiterWanted: Boolean,
        limiterThresholdDb: Float
    ): Pair<Boolean, List<EqBandInfo>?> {
        val wantFullDynamics = shouldUseFullDynamics(engineMode)
        if (wantFullDynamics && !isUsingFullDynamicsPipeline && engineMode == DspEngineMode.DYNAMICS_PROCESSING) {
            val bands = attach(engineMode, limiterWanted, limiterThresholdDb)
            return true to bands
        }
        if (!wantFullDynamics && isUsingFullDynamicsPipeline) {
            val bands = attach(engineMode, limiterWanted, limiterThresholdDb)
            return true to bands
        }

        if (isUsingFullDynamicsPipeline && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val dpAlive = dynamicsProcessing?.let { runCatching { it.hasControl() }.getOrDefault(false) } == true
            if (!dpAlive) {
                val bands = attach(engineMode, limiterWanted, limiterThresholdDb)
                return true to bands
            }
            return false to null
        }

        var reattached = false
        var refreshedBands: List<EqBandInfo>? = null

        val eqAlive = equalizer?.let { runCatching { it.hasControl() }.getOrDefault(false) } == true
        if (!eqAlive) {
            runCatching { equalizer?.release() }
            equalizer = null
            refreshedBands = createEqualizer()
            if (equalizer != null) reattached = true
        }

        val bassAlive = bassBoost?.let { runCatching { it.hasControl() }.getOrDefault(false) } == true
        if (!bassAlive) {
            runCatching { bassBoost?.release() }
            bassBoost = null
            createBassBoost()
            if (bassBoost != null) reattached = true
        }

        val loudAlive = loudnessEnhancer?.let { runCatching { it.hasControl() }.getOrDefault(false) } == true
        if (!loudAlive) {
            runCatching { loudnessEnhancer?.release() }
            loudnessEnhancer = null
            createLoudnessEnhancer()
            if (loudnessEnhancer != null) reattached = true
        }

        if (limiterWanted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val dpAlive = dynamicsProcessing?.let { runCatching { it.hasControl() }.getOrDefault(false) } == true
            if (!dpAlive) {
                releaseDynamics()
                attachLimiterOnlyDynamicsProcessing(enabled = true, thresholdDb = limiterThresholdDb)
                if (dynamicsProcessing != null) reattached = true
            }
        } else if (!limiterWanted && dynamicsProcessing != null) {
            releaseDynamics()
        }

        return reattached to refreshedBands
    }

    private fun shouldUseFullDynamics(engineMode: DspEngineMode): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        return when (engineMode) {
            DspEngineMode.AUTO -> sessionId == 0 && SoundEffectsEngine.isDynamicsProcessingEffectPresent()
            DspEngineMode.DYNAMICS_PROCESSING -> true
            DspEngineMode.CLASSIC_AUDIO_FX -> false
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun createFullDynamicsProcessing(
        limiterEnabled: Boolean,
        limiterThresholdDb: Float
    ): DynamicsProcessing? {
        // Favor time-resolution first for lowest A/V sync latency on YouTube & Bluetooth A2DP,
        // falling back to frequency-resolution if a HAL rejects time-resolution.
        val variants = listOf(
            DynamicsProcessing.VARIANT_FAVOR_TIME_RESOLUTION,
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION
        )
        val priorities = PRIORITY_LADDER

        for (variant in variants) {
            for (priority in priorities) {
                val created = runCatching {
                    val config = DynamicsProcessing.Config.Builder(
                        variant,
                        2,
                        false,
                        0,
                        false,
                        0,
                        true,
                        SoundEffectsEngine.DYNAMICS_BAND_COUNT,
                        true
                    ).build()

                    val eq = DynamicsProcessing.Eq(true, true, SoundEffectsEngine.DYNAMICS_BAND_COUNT)
                    for (i in 0 until SoundEffectsEngine.DYNAMICS_BAND_COUNT) {
                        eq.setBand(
                            i,
                            DynamicsProcessing.EqBand(true, SoundEffectsEngine.DYNAMICS_CUTOFFS_HZ[i], 0f)
                        )
                    }
                    config.setPostEqAllChannelsTo(eq)
                    config.setInputGainAllChannelsTo(0f)
                    config.setLimiterAllChannelsTo(
                        buildLimiterConfig(enabled = limiterEnabled, thresholdDb = limiterThresholdDb)
                    )

                    DynamicsProcessing(priority, sessionId, config).apply {
                        enabled = true
                    }
                }.getOrNull()

                if (created != null) {
                    return created
                }
            }
        }
        return null
    }

    @RequiresApi(Build.VERSION_CODES.P)
    fun applyDynamicsFullPipeline(
        eqEnabled: Boolean,
        bandLevelsMb: List<Short>,
        bassEnabled: Boolean,
        bassStrength: Int,
        loudnessEnabled: Boolean,
        loudnessGainMb: Int,
        limiterEnabled: Boolean,
        limiterThresholdDb: Float
    ) {
        val dp = dynamicsProcessing ?: return
        val params = SoundEffectsEngine.computeDynamicsDspParams(
            eqEnabled = eqEnabled,
            bandLevelsMb = bandLevelsMb,
            bassEnabled = bassEnabled,
            bassStrength = bassStrength,
            loudnessEnabled = loudnessEnabled,
            loudnessGainMb = loudnessGainMb,
            limiterEnabled = limiterEnabled,
            limiterThresholdDb = limiterThresholdDb
        )
        val anyProcessingActive = params.inputGainDb > 0.01f ||
            params.postEqEnabled ||
            params.limiterEnabled

        runCatching {
            dp.setInputGainAllChannelsTo(params.inputGainDb)
            val eq = DynamicsProcessing.Eq(true, params.postEqEnabled, SoundEffectsEngine.DYNAMICS_BAND_COUNT)
            for (i in 0 until SoundEffectsEngine.DYNAMICS_BAND_COUNT) {
                eq.setBand(
                    i,
                    DynamicsProcessing.EqBand(
                        params.postEqEnabled,
                        params.bandCutoffsHz[i],
                        params.bandGainsDb[i]
                    )
                )
            }
            dp.setPostEqAllChannelsTo(eq)
            dp.setLimiterAllChannelsTo(
                buildLimiterConfig(enabled = params.limiterEnabled, thresholdDb = params.limiterThresholdDb)
            )
            dp.enabled = anyProcessingActive
        }.onFailure {
            // Re-attach on failure
            releaseDynamics()
            dynamicsProcessing = createFullDynamicsProcessing(
                limiterEnabled = params.limiterEnabled,
                limiterThresholdDb = params.limiterThresholdDb
            )
        }
    }

    private fun attachControlListener(effect: AudioEffect) {
        if (sessionId != 0 || onControlChanged == null) return
        runCatching {
            effect.setControlStatusListener { _, controlGranted ->
                onControlChanged?.invoke(controlGranted)
            }
        }
    }

    private fun createEqualizer(): List<EqBandInfo>? {
        var bands: List<EqBandInfo>? = null
        val eq = PRIORITY_LADDER.firstNotNullOfOrNull { prio ->
            runCatching { Equalizer(prio, sessionId) }.getOrNull()
        }
        if (eq != null) {
            runCatching {
                eq.enabled = true
                equalizer = eq
                attachControlListener(eq)
                val count = eq.numberOfBands.toInt().coerceAtLeast(1)
                val range = eq.bandLevelRange
                val minMb = range[0]
                val maxMb = range[1]
                bands = (0 until count).map { idx ->
                    val band = idx.toShort()
                    val freqHz = (eq.getCenterFreq(band) / 1000).coerceAtLeast(20)
                    EqBandInfo(
                        index = idx,
                        centerFreqHz = freqHz,
                        label = formatFreq(freqHz),
                        levelMb = eq.getBandLevel(band),
                        minMb = minMb,
                        maxMb = maxMb
                    )
                }
            }.onFailure {
                runCatching { eq.release() }
                equalizer = null
            }
        }
        return bands
    }

    private fun createBassBoost() {
        val bass = PRIORITY_LADDER.firstNotNullOfOrNull { prio ->
            runCatching { BassBoost(prio, sessionId) }.getOrNull()
        }
        if (bass != null) {
            runCatching {
                bass.enabled = true
                bassBoost = bass
            }.onFailure {
                runCatching { bass.release() }
                bassBoost = null
            }
        }
    }

    private fun createLoudnessEnhancer() {
        runCatching {
            loudnessEnhancer = LoudnessEnhancer(sessionId).apply { enabled = false }
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun attachLimiterOnlyDynamicsProcessing(enabled: Boolean, thresholdDb: Float) {
        val dp = PRIORITY_LADDER.firstNotNullOfOrNull { priority ->
            runCatching {
                val config = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_TIME_RESOLUTION,
                    2,
                    false,
                    0,
                    false,
                    0,
                    false,
                    0,
                    true
                ).build()
                config.setLimiterAllChannelsTo(buildLimiterConfig(enabled = enabled, thresholdDb = thresholdDb))
                DynamicsProcessing(priority, sessionId, config).apply {
                    this.enabled = enabled
                }
            }.getOrNull()
        }

        dynamicsProcessing = dp
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun buildLimiterConfig(
        enabled: Boolean,
        thresholdDb: Float
    ): DynamicsProcessing.Limiter {
        return DynamicsProcessing.Limiter(
            true,
            enabled,
            0,      // stereo linked group so L/R never imbalance
            1.5f,   // fast 1.5ms attack to stop transient clipping
            60.0f,  // smooth 60ms release
            10.0f,  // 10:1 peak limiting ratio
            thresholdDb.coerceIn(-6.0f, -0.5f),
            0.0f    // 0 dB post-gain keeps output safely below 0 dBFS
        )
    }

    fun applyLimiter(enabled: Boolean, thresholdDb: Float) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        if (isUsingFullDynamicsPipeline) return
        // Classic mode: release DynamicsProcessing completely when disabled so it never conflicts with BassBoost/EQ.
        if (!enabled) {
            releaseDynamics()
            return
        }
        val clampedThreshold = thresholdDb.coerceIn(-6.0f, -0.5f)
        if (dynamicsProcessing == null) {
            attachLimiterOnlyDynamicsProcessing(enabled = true, thresholdDb = clampedThreshold)
            return
        }
        runCatching {
            dynamicsProcessing?.let { dp ->
                dp.setLimiterAllChannelsTo(buildLimiterConfig(true, clampedThreshold))
                dp.enabled = true
            }
        }.onFailure {
            releaseDynamics()
            attachLimiterOnlyDynamicsProcessing(enabled = true, thresholdDb = clampedThreshold)
        }
    }

    fun applyLoudness(enabled: Boolean, gainMb: Int) {
        if (isUsingFullDynamicsPipeline) return
        val clamped = gainMb.coerceIn(0, 1500)
        val effectiveEnable = enabled && clamped > 0
        runCatching {
            loudnessEnhancer?.let { enhancer ->
                enhancer.setTargetGain(if (effectiveEnable) clamped else 0)
                enhancer.enabled = effectiveEnable
            }
        }
    }

    fun applyBassBoost(enabled: Boolean, strength: Int) {
        if (isUsingFullDynamicsPipeline) return
        val clamped = strength.coerceIn(0, 1000).toShort()
        val effectiveEnable = enabled && clamped > 0
        runCatching {
            bassBoost?.let { bass ->
                bass.enabled = effectiveEnable
                if (bass.strengthSupported) {
                    bass.setStrength(if (effectiveEnable) clamped else 0)
                }
            }
        }
    }

    fun applyEqualizer(
        enabled: Boolean,
        bandLevelsMb: List<Short>,
        bassFallbackEnabled: Boolean = false,
        bassStrength: Int = 0,
        loudnessFallbackEnabled: Boolean = false,
        loudnessGainMb: Int = 0
    ) {
        if (isUsingFullDynamicsPipeline) return

        val bassWorking = bassBoost != null && runCatching {
            bassBoost?.strengthSupported == true && bassBoost?.hasControl() == true
        }.getOrDefault(false)
        val loudWorking = loudnessEnhancer != null && runCatching {
            loudnessEnhancer?.hasControl() == true
        }.getOrDefault(false)

        val needsBassEqFallback = bassFallbackEnabled && bassStrength > 0 && !bassWorking
        val needsLoudEqFallback = loudnessFallbackEnabled && loudnessGainMb > 0 && !loudWorking

        val effectiveEqEnabled = enabled || needsBassEqFallback || needsLoudEqFallback
        val baseLevels = if (enabled) bandLevelsMb else List(bandLevelsMb.size.coerceAtLeast(5)) { 0.toShort() }
        val resolvedLevels = SoundEffectsEngine.computeHardwareBandLevels(
            baseLevelsMb = baseLevels,
            addBassCompensation = needsBassEqFallback,
            bassStrength = bassStrength,
            addLoudnessCompensation = needsLoudEqFallback,
            loudnessGainMb = loudnessGainMb
        )

        runCatching {
            equalizer?.let { eq ->
                eq.enabled = effectiveEqEnabled
                val count = eq.numberOfBands.toInt()
                val range = eq.bandLevelRange
                val minMb = range[0]
                val maxMb = range[1]
                for (i in 0 until minOf(count, resolvedLevels.size)) {
                    val level = resolvedLevels[i].coerceIn(minMb, maxMb)
                    eq.setBandLevel(i.toShort(), level)
                }
            }
        }
    }

    val isControllingOutput: Boolean
        get() = if (isUsingFullDynamicsPipeline) {
            dynamicsProcessing?.let { runCatching { it.hasControl() }.getOrDefault(false) } == true
        } else {
            val eqControl = equalizer?.let { runCatching { it.hasControl() }.getOrDefault(false) } == true
            val bassControl = bassBoost?.let { runCatching { it.hasControl() }.getOrDefault(false) } == true
            val loudControl = loudnessEnhancer?.let { runCatching { it.hasControl() }.getOrDefault(false) } == true
            eqControl || bassControl || loudControl
        }

    val hasPrimaryDsp: Boolean
        get() = isUsingFullDynamicsPipeline && dynamicsProcessing != null ||
            equalizer != null ||
            bassBoost != null ||
            loudnessEnhancer != null

    val hasEqualizerCapability: Boolean
        get() = (isUsingFullDynamicsPipeline && dynamicsProcessing != null) || equalizer != null

    val hasBassCapability: Boolean
        get() = (isUsingFullDynamicsPipeline && dynamicsProcessing != null) || bassBoost != null

    val hasLoudnessCapability: Boolean
        get() = (isUsingFullDynamicsPipeline && dynamicsProcessing != null) || loudnessEnhancer != null

    val hasLimiterCapability: Boolean
        get() = dynamicsProcessing != null

    val activeEngineLabel: String
        get() = when {
            isUsingFullDynamicsPipeline && dynamicsProcessing != null -> "DynamicsDSP"
            equalizer != null || bassBoost != null || loudnessEnhancer != null -> "Classic AudioFX"
            else -> ""
        }

    private fun releaseDynamics() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { dynamicsProcessing?.enabled = false }
            runCatching { dynamicsProcessing?.release() }
        }
        dynamicsProcessing = null
        isUsingFullDynamicsPipeline = false
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { loudnessEnhancer?.release() }
        releaseDynamics()
        equalizer = null
        bassBoost = null
        loudnessEnhancer = null
    }

    fun cycleGlobalEnableToBreakOffload() {
        if (isUsingFullDynamicsPipeline && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            dynamicsProcessing?.let { dp ->
                runCatching {
                    if (dp.enabled) {
                        dp.enabled = false
                        dp.enabled = true
                    }
                }
            }
        } else {
            equalizer?.let { eq ->
                runCatching {
                    if (eq.enabled) {
                        eq.enabled = false
                        eq.enabled = true
                    }
                }
            }
            bassBoost?.let { bass ->
                runCatching {
                    if (bass.enabled) {
                        bass.enabled = false
                        bass.enabled = true
                    }
                }
            }
            loudnessEnhancer?.let { le ->
                runCatching {
                    if (le.enabled) {
                        le.enabled = false
                        le.enabled = true
                    }
                }
            }
        }
    }

    private fun formatFreq(freqHz: Int): String = when {
        freqHz >= 1000 -> {
            val khz = freqHz / 1000f
            if (khz % 1f == 0f) "${khz.toInt()}kHz" else String.format("%.1fkHz", khz)
        }
        else -> "${freqHz}Hz"
    }

    companion object {
        private val PRIORITY_LADDER = listOf(Int.MAX_VALUE, 100000, 1000, 0)
        private const val EFFECT_PRIORITY = 1000
    }
}

class SoundEffectsEngine(context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    var onControlStatusChanged: ((Boolean) -> Unit)? = null

    private val globalChain = EffectChain(0) { granted ->
        onControlStatusChanged?.invoke(granted)
    }
    private var localChain: EffectChain? = null
    private val externalSessionChains = LinkedHashMap<Int, EffectChain>()

    private var engineMode: DspEngineMode = DspEngineMode.AUTO
    private var lastLoudnessEnabled = false
    private var lastLoudnessGainMb = 0
    private var lastBassEnabled = true
    private var lastBassStrength = 450
    private var lastEqEnabled = true
    private var lastBandLevelsMb: List<Short> = emptyList()
    private var lastLimiterEnabled = false
    private var lastLimiterThresholdDb = -2.0f

    val isHardwareAttached: Boolean
        get() = globalChain.hasPrimaryDsp ||
            localChain?.hasPrimaryDsp == true ||
            externalSessionChains.values.any { it.hasPrimaryDsp }

    val isEqualizerAttached: Boolean
        get() = globalChain.hasEqualizerCapability ||
            localChain?.hasEqualizerCapability == true ||
            externalSessionChains.values.any { it.hasEqualizerCapability }

    val isBassBoostAttached: Boolean
        get() = globalChain.hasBassCapability ||
            localChain?.hasBassCapability == true ||
            externalSessionChains.values.any { it.hasBassCapability }

    val isLoudnessAttached: Boolean
        get() = globalChain.hasLoudnessCapability ||
            localChain?.hasLoudnessCapability == true ||
            externalSessionChains.values.any { it.hasLoudnessCapability }

    val isLimiterAttached: Boolean
        get() = globalChain.hasLimiterCapability ||
            localChain?.hasLimiterCapability == true ||
            externalSessionChains.values.any { it.hasLimiterCapability }

    val hasGlobalControl: Boolean
        get() = globalChain.isControllingOutput

    val activeGlobalEngineName: String
        get() = globalChain.activeEngineLabel

    fun initializeGlobal(): List<EqBandInfo> {
        val globalBands = globalChain.attach(
            engineMode = engineMode,
            attachLimiter = lastLimiterEnabled,
            limiterThresholdDb = lastLimiterThresholdDb
        )
        applyCurrentStateToChain(globalChain, bypassIfGlobalActive = false)
        return globalBands ?: AudioFxState.defaultFallbackBands()
    }

    fun setEngineMode(mode: DspEngineMode): List<EqBandInfo> {
        engineMode = mode
        val globalBands = globalChain.attach(
            engineMode = mode,
            attachLimiter = lastLimiterEnabled,
            limiterThresholdDb = lastLimiterThresholdDb
        )
        applyCurrentStateToChain(globalChain, bypassIfGlobalActive = false)

        val globalControls = globalChain.isControllingOutput
        localChain?.let { local ->
            local.attach(
                engineMode = mode,
                attachLimiter = lastLimiterEnabled,
                limiterThresholdDb = lastLimiterThresholdDb
            )
            applyCurrentStateToChain(local, bypassIfGlobalActive = globalControls)
        }
        externalSessionChains.values.forEach { ext ->
            ext.attach(
                engineMode = mode,
                attachLimiter = lastLimiterEnabled,
                limiterThresholdDb = lastLimiterThresholdDb
            )
            applyCurrentStateToChain(ext, bypassIfGlobalActive = globalControls)
        }

        return globalBands ?: AudioFxState.defaultFallbackBands()
    }

    fun attachLocalSession(sessionId: Int) {
        if (sessionId <= 0) return
        if (localChain?.sessionId == sessionId) {
            applyCurrentStateToChain(localChain!!, bypassIfGlobalActive = globalChain.isControllingOutput)
            return
        }
        localChain?.release()
        localChain = EffectChain(sessionId).apply {
            attach(
                engineMode = engineMode,
                attachLimiter = lastLimiterEnabled,
                limiterThresholdDb = lastLimiterThresholdDb
            )
            applyCurrentStateToChain(this, bypassIfGlobalActive = globalChain.isControllingOutput)
        }
    }

    fun detachLocalSession() {
        localChain?.release()
        localChain = null
    }

    fun onExternalAudioSessionOpened(sessionId: Int) {
        if (sessionId <= 0 || sessionId == localChain?.sessionId) return
        val existing = externalSessionChains.remove(sessionId)
        val chain = existing ?: EffectChain(sessionId).also {
            it.attach(
                engineMode = engineMode,
                attachLimiter = lastLimiterEnabled,
                limiterThresholdDb = lastLimiterThresholdDb
            )
        }
        applyCurrentStateToChain(chain, bypassIfGlobalActive = globalChain.isControllingOutput)
        externalSessionChains[sessionId] = chain

        while (externalSessionChains.size > MAX_EXTERNAL_SESSIONS) {
            val oldestKey = externalSessionChains.keys.firstOrNull() ?: break
            externalSessionChains.remove(oldestKey)?.release()
        }
    }

    fun onExternalAudioSessionClosed(sessionId: Int) {
        externalSessionChains.remove(sessionId)?.release()
    }

    fun retryGlobalIfNeeded(): List<EqBandInfo>? {
        var refreshedBands: List<EqBandInfo>? = null
        val (reattached, globalBands) = globalChain.ensureHealthy(
            engineMode = engineMode,
            limiterWanted = lastLimiterEnabled,
            limiterThresholdDb = lastLimiterThresholdDb
        )
        if (globalBands != null) {
            refreshedBands = globalBands
        }
        if (reattached) {
            applyCurrentStateToChain(globalChain, bypassIfGlobalActive = false)
        }

        val globalControls = globalChain.isControllingOutput
        externalSessionChains.values.forEach { chain ->
            val (extReattached, extBands) = chain.ensureHealthy(
                engineMode = engineMode,
                limiterWanted = lastLimiterEnabled,
                limiterThresholdDb = lastLimiterThresholdDb
            )
            if (refreshedBands == null && extBands != null) {
                refreshedBands = extBands
            }
            if (extReattached) {
                applyCurrentStateToChain(chain, bypassIfGlobalActive = globalControls)
            }
        }
        localChain?.let { local ->
            val (localReattached, _) = local.ensureHealthy(
                engineMode = engineMode,
                limiterWanted = lastLimiterEnabled,
                limiterThresholdDb = lastLimiterThresholdDb
            )
            if (localReattached) {
                applyCurrentStateToChain(local, bypassIfGlobalActive = globalControls)
            }
        }
        return refreshedBands
    }

    fun reapplyAll(): List<EqBandInfo>? {
        val refreshed = retryGlobalIfNeeded()
        applyCurrentStateToChain(globalChain, bypassIfGlobalActive = false)
        val globalControls = globalChain.isControllingOutput
        localChain?.let { applyCurrentStateToChain(it, bypassIfGlobalActive = globalControls) }
        externalSessionChains.values.forEach {
            applyCurrentStateToChain(it, bypassIfGlobalActive = globalControls)
        }
        return refreshed
    }

    /**
     * Called when YouTube or another external player opens/switches audio tracks so AudioPolicyManager
     * re-evaluates global session 0 effects and disables compressed offload bypass.
     */
    fun refreshForExternalPlayback(): List<EqBandInfo>? {
        val refreshed = retryGlobalIfNeeded()
        globalChain.cycleGlobalEnableToBreakOffload()
        applyCurrentStateToChain(globalChain, bypassIfGlobalActive = false)
        val globalControls = globalChain.isControllingOutput
        externalSessionChains.values.forEach {
            applyCurrentStateToChain(it, bypassIfGlobalActive = globalControls)
        }
        return refreshed
    }

    fun forceReattachGlobal(): List<EqBandInfo> {
        val bands = globalChain.attach(
            engineMode = engineMode,
            attachLimiter = lastLimiterEnabled,
            limiterThresholdDb = lastLimiterThresholdDb
        )
        applyCurrentStateToChain(globalChain, bypassIfGlobalActive = false)
        val globalControls = globalChain.isControllingOutput
        localChain?.let { applyCurrentStateToChain(it, bypassIfGlobalActive = globalControls) }
        externalSessionChains.values.forEach {
            applyCurrentStateToChain(it, bypassIfGlobalActive = globalControls)
        }
        return bands ?: AudioFxState.defaultFallbackBands()
    }

    fun applyLimiter(enabled: Boolean, thresholdDb: Float) {
        lastLimiterEnabled = enabled
        lastLimiterThresholdDb = thresholdDb.coerceIn(-6.0f, -0.5f)
        applyAllUpdates()
    }

    fun applyLoudness(enabled: Boolean, gainMb: Int) {
        lastLoudnessEnabled = enabled
        lastLoudnessGainMb = gainMb.coerceIn(0, 1500)
        applyAllUpdates()
    }

    fun applyBassBoost(enabled: Boolean, strength: Int) {
        lastBassEnabled = enabled
        lastBassStrength = strength.coerceIn(0, 1000)
        applyAllUpdates()
    }

    fun applyEqualizer(enabled: Boolean, bandLevelsMb: List<Short>) {
        lastEqEnabled = enabled
        lastBandLevelsMb = bandLevelsMb
        applyAllUpdates()
    }

    private fun applyAllUpdates() {
        applyCurrentStateToChain(globalChain, bypassIfGlobalActive = false)
        val globalControls = globalChain.isControllingOutput
        localChain?.let { applyCurrentStateToChain(it, bypassIfGlobalActive = globalControls) }
        externalSessionChains.values.forEach {
            applyCurrentStateToChain(it, bypassIfGlobalActive = globalControls)
        }
    }

    private fun applyCurrentStateToChain(chain: EffectChain, bypassIfGlobalActive: Boolean) {
        // When global session 0 actively controls output mix, avoid double-boosting on local/external tracks
        val effectiveEqEnabled = if (bypassIfGlobalActive) false else lastEqEnabled
        val effectiveBassEnabled = if (bypassIfGlobalActive) false else lastBassEnabled
        val effectiveBassStrength = if (bypassIfGlobalActive) 0 else lastBassStrength
        val effectiveLoudEnabled = if (bypassIfGlobalActive) false else lastLoudnessEnabled
        val effectiveLoudGain = if (bypassIfGlobalActive) 0 else lastLoudnessGainMb
        val effectiveLimiterEnabled = if (bypassIfGlobalActive) false else lastLimiterEnabled

        if (chain.isUsingFullDynamicsPipeline && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            chain.applyDynamicsFullPipeline(
                eqEnabled = effectiveEqEnabled,
                bandLevelsMb = lastBandLevelsMb,
                bassEnabled = effectiveBassEnabled,
                bassStrength = effectiveBassStrength,
                loudnessEnabled = effectiveLoudEnabled,
                loudnessGainMb = effectiveLoudGain,
                limiterEnabled = effectiveLimiterEnabled,
                limiterThresholdDb = lastLimiterThresholdDb
            )
        } else {
            chain.applyLoudness(effectiveLoudEnabled, effectiveLoudGain)
            chain.applyBassBoost(effectiveBassEnabled, effectiveBassStrength)
            chain.applyEqualizer(
                enabled = effectiveEqEnabled,
                bandLevelsMb = lastBandLevelsMb,
                bassFallbackEnabled = effectiveBassEnabled,
                bassStrength = effectiveBassStrength,
                loudnessFallbackEnabled = effectiveLoudEnabled,
                loudnessGainMb = effectiveLoudGain
            )
            chain.applyLimiter(effectiveLimiterEnabled, lastLimiterThresholdDb)
        }
    }

    fun computePresetBands(
        preset: EqPreset,
        currentBands: List<EqBandInfo>,
        trebleNormalized: Float
    ): List<EqBandInfo> {
        if (preset == EqPreset.CUSTOM) return currentBands

        val curve = preset.normalizedCurve
        return currentBands.mapIndexed { idx, band ->
            val curveIdx = if (currentBands.size <= 1) 0 else {
                ((idx.toFloat() / (currentBands.size - 1)) * (curve.size - 1)).roundToInt()
                    .coerceIn(0, curve.lastIndex)
            }
            var normalized = curve[curveIdx]
            if (idx >= currentBands.size - 2) {
                val trebleWeight = if (idx == currentBands.lastIndex) 0.55f else 0.30f
                normalized = (normalized + trebleNormalized * trebleWeight).coerceIn(-1f, 1f)
            }
            val levelMb = normalizedToMb(normalized, band.minMb, band.maxMb)
            band.copy(levelMb = levelMb)
        }
    }

    fun applyTrebleToBands(
        bands: List<EqBandInfo>,
        trebleNormalized: Float
    ): List<EqBandInfo> {
        if (bands.isEmpty()) return bands
        val clamped = trebleNormalized.coerceIn(-1f, 1f)
        return bands.mapIndexed { idx, band ->
            when {
                idx == bands.lastIndex -> {
                    band.copy(levelMb = normalizedToMb(clamped, band.minMb, band.maxMb))
                }
                idx == bands.lastIndex - 1 -> {
                    band.copy(levelMb = normalizedToMb(clamped * 0.65f, band.minMb, band.maxMb))
                }
                else -> band
            }
        }
    }

    fun dispatchMediaKey(keyCode: Int) {
        val now = SystemClock.uptimeMillis()
        val downEvent = KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0)
        val upEvent = KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0)
        audioManager.dispatchMediaKeyEvent(downEvent)
        audioManager.dispatchMediaKeyEvent(upEvent)
    }

    fun release() {
        globalChain.release()
        localChain?.release()
        localChain = null
        externalSessionChains.values.forEach { it.release() }
        externalSessionChains.clear()
    }

    private fun normalizedToMb(normalized: Float, minMb: Short, maxMb: Short): Short {
        val clamped = normalized.coerceIn(-1f, 1f)
        val halfRange = (maxMb - minMb) / 2f
        val center = (maxMb + minMb) / 2f
        return (center + clamped * halfRange).roundToInt()
            .coerceIn(minMb.toInt(), maxMb.toInt())
            .toShort()
    }

    companion object {
        private const val MAX_EXTERNAL_SESSIONS = 4
        internal const val DYNAMICS_BAND_COUNT = 6
        internal val DYNAMICS_CUTOFFS_HZ = floatArrayOf(85f, 180f, 450f, 1800f, 6500f, 20000f)

        fun isDynamicsProcessingEffectPresent(): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
            val descriptors = runCatching { AudioEffect.queryEffects() }.getOrNull()
            if (descriptors.isNullOrEmpty()) return true // Let constructor decide on test/emulated environments
            return descriptors.any { it.type == AudioEffect.EFFECT_TYPE_DYNAMICS_PROCESSING }
        }

        internal fun computeDynamicsDspParams(
            eqEnabled: Boolean,
            bandLevelsMb: List<Short>,
            bassEnabled: Boolean,
            bassStrength: Int,
            loudnessEnabled: Boolean,
            loudnessGainMb: Int,
            limiterEnabled: Boolean,
            limiterThresholdDb: Float
        ): DynamicsDspParams {
            val inputGainDb = if (loudnessEnabled && loudnessGainMb > 0) {
                loudnessGainMb.coerceIn(0, 1500) / 100f
            } else {
                0f
            }

            val eqDb = FloatArray(5) { idx ->
                if (eqEnabled) (bandLevelsMb.getOrElse(idx) { 0 } / 100f) else 0f
            }

            val bassRatio = if (bassEnabled && bassStrength > 0) {
                bassStrength.coerceIn(0, 1000) / 1000f
            } else {
                0f
            }

            val gains = floatArrayOf(
                (eqDb[0] + bassRatio * 10.5f).coerceIn(-15f, 15f),
                (eqDb[0] * 0.45f + eqDb[1] * 0.55f + bassRatio * 6.0f).coerceIn(-15f, 15f),
                (eqDb[1] + bassRatio * 2.0f).coerceIn(-15f, 15f),
                eqDb[2].coerceIn(-15f, 15f),
                eqDb[3].coerceIn(-15f, 15f),
                eqDb[4].coerceIn(-15f, 15f)
            )

            val postEqEnabled = eqEnabled || bassRatio > 0f

            return DynamicsDspParams(
                inputGainDb = inputGainDb,
                postEqEnabled = postEqEnabled,
                bandCutoffsHz = DYNAMICS_CUTOFFS_HZ.copyOf(),
                bandGainsDb = gains,
                limiterEnabled = limiterEnabled,
                limiterThresholdDb = limiterThresholdDb.coerceIn(-6.0f, -0.5f)
            )
        }

        internal fun computeHardwareBandLevels(
            baseLevelsMb: List<Short>,
            addBassCompensation: Boolean,
            bassStrength: Int,
            addLoudnessCompensation: Boolean,
            loudnessGainMb: Int
        ): List<Short> {
            val bassLift0 = if (addBassCompensation && bassStrength > 0) {
                ((bassStrength / 1000f) * 650f).roundToInt()
            } else 0
            val bassLift1 = if (addBassCompensation && bassStrength > 0) {
                ((bassStrength / 1000f) * 350f).roundToInt()
            } else 0
            val loudnessLift = if (addLoudnessCompensation && loudnessGainMb > 0) {
                ((loudnessGainMb / 1500f) * 600f).roundToInt()
            } else 0

            return baseLevelsMb.mapIndexed { idx, base ->
                val extra = when (idx) {
                    0 -> bassLift0 + loudnessLift
                    1 -> bassLift1 + loudnessLift
                    else -> loudnessLift
                }
                (base + extra).coerceIn(-1500, 1500).toShort()
            }
        }
    }
}
