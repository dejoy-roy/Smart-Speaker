package com.example.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import androidx.core.content.ContextCompat
import com.example.model.AudioFxState
import com.example.model.VisualizerStyle
import com.example.model.VisualizerUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.sin

class AudioVisualizerEngine(private val context: Context) {

    private val _state = MutableStateFlow(
        VisualizerUiState(hasAudioPermission = checkAudioPermission())
    )
    val state: StateFlow<VisualizerUiState> = _state.asStateFlow()

    private var hardwareVisualizer: Visualizer? = null
    private var attachedSessionId: Int = -1
    private var fallbackJob: Job? = null

    private val smoothedBars = FloatArray(BAR_COUNT)
    private val smoothedWave = FloatArray(WAVE_COUNT)
    private var lastInternalFrameMs = 0L

    fun checkAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun setStyle(style: VisualizerStyle, scope: CoroutineScope, isAudioActive: Boolean, localSessionId: Int?, fxState: AudioFxState) {
        _state.update { it.copy(style = style) }
        if (style == VisualizerStyle.OFF) {
            releaseHardwareVisualizer()
            stopFallbackLoop()
            _state.update {
                it.copy(
                    bars = List(BAR_COUNT) { 0f },
                    waveform = List(WAVE_COUNT) { 0f },
                    peakEnergy = 0f,
                    isHardwareFftActive = false
                )
            }
        } else {
            syncSession(
                scope = scope,
                isAudioActive = isAudioActive,
                localSessionId = localSessionId,
                fxState = fxState
            )
        }
    }

    fun onPermissionUpdated(
        scope: CoroutineScope,
        isAudioActive: Boolean,
        localSessionId: Int?,
        fxState: AudioFxState
    ) {
        _state.update { it.copy(hasAudioPermission = checkAudioPermission()) }
        syncSession(
            scope = scope,
            isAudioActive = isAudioActive,
            localSessionId = localSessionId,
            fxState = fxState
        )
    }

    fun syncSession(
        scope: CoroutineScope,
        isAudioActive: Boolean,
        localSessionId: Int?,
        fxState: AudioFxState
    ) {
        val hasPerm = checkAudioPermission()
        val currentStyle = _state.value.style
        _state.update {
            it.copy(
                hasAudioPermission = hasPerm,
                isAudioActive = isAudioActive
            )
        }

        if (currentStyle == VisualizerStyle.OFF || !isAudioActive) {
            releaseHardwareVisualizer()
            stopFallbackLoop()
            if (!isAudioActive) {
                smoothedBars.fill(0f)
                smoothedWave.fill(0f)
                _state.update {
                    it.copy(
                        bars = List(BAR_COUNT) { 0f },
                        waveform = List(WAVE_COUNT) { 0f },
                        peakEnergy = 0f,
                        isHardwareFftActive = false
                    )
                }
            }
            return
        }

        val targetSessionId = localSessionId ?: 0
        if (hasPerm) {
            if (hardwareVisualizer == null || attachedSessionId != targetSessionId) {
                attachHardwareVisualizer(targetSessionId)
            }
        } else {
            releaseHardwareVisualizer()
        }

        // If hardware Visualizer couldn't attach (no permission yet, or OEM blocks session 0),
        // run reactive fallback only while external music is playing and no internal PCM feed is arriving.
        if (hardwareVisualizer == null && localSessionId == null) {
            startReactiveFallbackLoop(scope) { fxState }
        } else {
            stopFallbackLoop()
        }
    }

    /**
     * Called directly by AcousticGenerator when Soundcheck, 165Hz Cleaner, or Stereo Test runs.
     * Works instantaneously with zero microphone permission needed.
     */
    fun pushInternalFrame(rawBars: FloatArray, rawWave: FloatArray, fxState: AudioFxState) {
        if (_state.value.style == VisualizerStyle.OFF) return
        // If real hardware Visualizer is already attached to this local session, let hardware FFT drive bars
        // unless hardware callbacks haven't arrived recently.
        val now = System.currentTimeMillis()
        lastInternalFrameMs = now
        if (_state.value.isHardwareFftActive && hardwareVisualizer != null) return

        val volumeScale = if (fxState.isMuted) 0.1f else {
            0.45f + 0.55f * (fxState.volumePercent / 100f)
        }
        val bassLift = if (fxState.bassBoostEnabled) (fxState.bassStrength / 1000f) * 0.35f else 0f
        val eqBands = fxState.bands

        val shapedBars = FloatArray(BAR_COUNT)
        for (i in 0 until BAR_COUNT) {
            val raw = rawBars.getOrElse(i) { 0f }
            val bandIdx = (i * eqBands.size) / BAR_COUNT
            val eqBoost = if (fxState.equalizerEnabled) {
                1f + (eqBands.getOrNull(bandIdx)?.normalized ?: 0f) * 0.25f
            } else 1f
            val lowExtra = if (i < 6) 1f + bassLift else 1f
            shapedBars[i] = (raw * volumeScale * eqBoost * lowExtra).coerceIn(0f, 1f)
        }

        publishSmoothed(shapedBars, rawWave)
    }

    private fun attachHardwareVisualizer(sessionId: Int) {
        releaseHardwareVisualizer()
        val created = runCatching {
            val range = Visualizer.getCaptureSizeRange()
            val captureSize = range.getOrElse(1) { 256 }.coerceIn(128, 256)
            Visualizer(sessionId).apply {
                this.captureSize = captureSize
                val rate = (Visualizer.getMaxCaptureRate() / 2).coerceIn(8000, 20000)
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            visualizer: Visualizer?,
                            waveform: ByteArray?,
                            samplingRate: Int
                        ) {
                            waveform ?: return
                            if (_state.value.style == VisualizerStyle.OFF) return
                            processHardwareWaveform(waveform)
                        }

                        override fun onFftDataCapture(
                            visualizer: Visualizer?,
                            fft: ByteArray?,
                            samplingRate: Int
                        ) {
                            fft ?: return
                            if (_state.value.style == VisualizerStyle.OFF) return
                            processHardwareFft(fft)
                        }
                    },
                    rate,
                    true,
                    true
                )
                enabled = true
            }
        }.getOrNull()

        if (created != null) {
            hardwareVisualizer = created
            attachedSessionId = sessionId
            _state.update { it.copy(isHardwareFftActive = true) }
        } else {
            attachedSessionId = -1
            _state.update { it.copy(isHardwareFftActive = false) }
        }
    }

    private fun processHardwareWaveform(bytes: ByteArray) {
        if (bytes.isEmpty()) return
        val wave = FloatArray(WAVE_COUNT)
        for (i in 0 until WAVE_COUNT) {
            val idx = (i * bytes.size) / WAVE_COUNT
            val unsigned = (bytes[idx].toInt() and 0xFF) - 128
            wave[i] = (unsigned / 128f).coerceIn(-1f, 1f)
        }
        for (i in 0 until WAVE_COUNT) {
            smoothedWave[i] = smoothedWave[i] * 0.45f + wave[i] * 0.55f
        }
        _state.update { it.copy(waveform = smoothedWave.toList()) }
    }

    private fun processHardwareFft(fft: ByteArray) {
        if (fft.size < 4) return
        val numBins = fft.size / 2
        val rawBars = FloatArray(BAR_COUNT)

        for (bar in 0 until BAR_COUNT) {
            // Logarithmic mapping of FFT bins so bass, mids, and highs each occupy visible bars
            val startFrac = bar.toFloat() / BAR_COUNT
            val endFrac = (bar + 1).toFloat() / BAR_COUNT
            val startBin = (1 + (startFrac * startFrac * (numBins - 2)).toInt()).coerceIn(1, numBins - 1)
            val endBin = (1 + (endFrac * endFrac * (numBins - 2)).toInt()).coerceIn(startBin, numBins - 1)

            var magSum = 0f
            var count = 0
            for (k in startBin..endBin) {
                val re = fft[2 * k].toFloat()
                val im = fft[2 * k + 1].toFloat()
                magSum += hypot(re, im)
                count++
            }
            val avgMag = if (count > 0) magSum / count else 0f
            // Convert magnitude to perceptual normalized scale (0..1)
            val db = if (avgMag > 0.5f) (20.0 * ln(avgMag.toDouble()) / ln(10.0)).toFloat() else 0f
            rawBars[bar] = ((db - 4f) / 38f).coerceIn(0f, 1f)
        }

        publishSmoothed(rawBars, null)
    }

    private fun startReactiveFallbackLoop(
        scope: CoroutineScope,
        fxStateProvider: () -> AudioFxState
    ) {
        if (fallbackJob?.isActive == true) return
        fallbackJob = scope.launch(Dispatchers.Default) {
            var phase = 0f
            while (isActive) {
                val fx = fxStateProvider()
                if (_state.value.style == VisualizerStyle.OFF || !_state.value.isAudioActive || hardwareVisualizer != null) {
                    break
                }
                if (System.currentTimeMillis() - lastInternalFrameMs > 250L) {
                    val bars = FloatArray(BAR_COUNT)
                    val wave = FloatArray(WAVE_COUNT)
                    val volGain = if (fx.isMuted) 0.12f else (0.35f + 0.65f * (fx.volumePercent / 100f))
                    val bassGain = if (fx.bassBoostEnabled) (fx.bassStrength / 1000f) * 0.25f else 0f

                    val beatPulse = 0.55f + 0.45f * abs(sin(phase * 1.35f))
                    for (i in 0 until BAR_COUNT) {
                        val bandFactor = if (i < 6) 1f + bassGain else 1f
                        val harmonic = 0.42f +
                            0.33f * sin(phase * 1.9f + i * 0.45f) +
                            0.25f * sin(phase * 3.1f - i * 0.72f)
                        bars[i] = (harmonic.coerceAtLeast(0.08f) * beatPulse * volGain * bandFactor)
                            .coerceIn(0.05f, 0.96f)
                    }
                    for (i in 0 until WAVE_COUNT) {
                        val x = i.toFloat() / WAVE_COUNT
                        wave[i] = (
                            0.55f * sin(2f * PI.toFloat() * 2f * x + phase * 2.2f) +
                                0.35f * sin(2f * PI.toFloat() * 5f * x - phase * 3.1f)
                            ) * beatPulse * volGain
                    }
                    publishSmoothed(bars, wave)
                }
                phase += 0.18f
                delay(48L)
            }
        }
    }

    private fun publishSmoothed(rawBars: FloatArray, rawWave: FloatArray?) {
        var peak = 0f
        for (i in 0 until BAR_COUNT) {
            val target = rawBars.getOrElse(i) { 0f }.coerceIn(0f, 1f)
            val prev = smoothedBars[i]
            val coeff = if (target > prev) 0.58f else 0.24f
            val next = prev * (1f - coeff) + target * coeff
            smoothedBars[i] = next
            if (next > peak) peak = next
        }

        if (rawWave != null) {
            for (i in 0 until WAVE_COUNT) {
                val target = rawWave.getOrElse(i) { 0f }.coerceIn(-1f, 1f)
                smoothedWave[i] = smoothedWave[i] * 0.45f + target * 0.55f
            }
        }

        _state.update {
            it.copy(
                bars = smoothedBars.toList(),
                waveform = if (rawWave != null) smoothedWave.toList() else it.waveform,
                peakEnergy = peak.coerceIn(0f, 1f)
            )
        }
    }

    private fun releaseHardwareVisualizer() {
        attachedSessionId = -1
        hardwareVisualizer?.let { vis ->
            runCatching { vis.enabled = false }
            runCatching { vis.release() }
        }
        hardwareVisualizer = null
        _state.update { it.copy(isHardwareFftActive = false) }
    }

    private fun stopFallbackLoop() {
        fallbackJob?.cancel()
        fallbackJob = null
    }

    fun release() {
        releaseHardwareVisualizer()
        stopFallbackLoop()
    }

    companion object {
        const val BAR_COUNT = 24
        const val WAVE_COUNT = 48
    }
}
