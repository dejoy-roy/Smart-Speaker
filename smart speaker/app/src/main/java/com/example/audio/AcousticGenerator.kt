package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.model.CleanerMode
import com.example.model.StereoChannel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

class AcousticGenerator {

    private var activeJob: Job? = null
    private val activeTrackRef = AtomicReference<AudioTrack?>(null)

    fun startCleaner(
        scope: CoroutineScope,
        mode: CleanerMode,
        durationSeconds: Int = 30,
        onProgress: (remainingSeconds: Int, activeFreqHz: Int, waveLevel: Float) -> Unit,
        onSpectrumFrame: ((bars: FloatArray, waveform: FloatArray) -> Unit)? = null,
        onCompleted: () -> Unit
    ) {
        stop()
        activeJob = scope.launch(Dispatchers.IO) {
            val sampleRate = SAMPLE_RATE
            val bufferFrames = 2048
            val minBufBytes = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(bufferFrames * 4)

            val track = buildStereoTrack(sampleRate, minBufBytes)
            activeTrackRef.set(track)
            val pcmBuffer = ShortArray(bufferFrames * 2)

            var phase = 0.0
            var totalSamplesWritten = 0L
            val totalSamplesTarget = durationSeconds.toLong() * sampleRate
            var lastReportedSecond = durationSeconds

            try {
                track.play()
                onProgress(durationSeconds, mode.targetFreqHz, 0.85f)

                while (isActive && totalSamplesWritten < totalSamplesTarget) {
                    val elapsedSec = totalSamplesWritten.toDouble() / sampleRate

                    val currentFreqHz = when (mode) {
                        CleanerMode.WAVE_165HZ_CONTINUOUS -> 165.0
                        CleanerMode.WAVE_165HZ_PULSED -> 165.0
                        CleanerMode.SWEEP_165_TO_800HZ -> {
                            val cyclePos = (elapsedSec % 3.0) / 3.0
                            165.0 * (800.0 / 165.0).pow(cyclePos)
                        }
                    }

                    var peakWave = 0.0
                    for (frame in 0 until bufferFrames) {
                        val tGlobal = (totalSamplesWritten + frame).toDouble() / sampleRate
                        val freq = when (mode) {
                            CleanerMode.SWEEP_165_TO_800HZ -> {
                                val cyclePos = (tGlobal % 3.0) / 3.0
                                165.0 * (800.0 / 165.0).pow(cyclePos)
                            }
                            else -> 165.0
                        }

                        val fadeIn = (tGlobal / 0.04).coerceIn(0.0, 1.0)
                        val remainingTime = (totalSamplesTarget - (totalSamplesWritten + frame)).toDouble() / sampleRate
                        val fadeOut = (remainingTime / 0.06).coerceIn(0.0, 1.0)

                        val pulseGain = if (mode == CleanerMode.WAVE_165HZ_PULSED) {
                            0.35 + 0.65 * (0.5 + 0.5 * sin(2.0 * PI * 3.5 * tGlobal))
                        } else {
                            1.0
                        }

                        val rawSample = 0.88 * sin(phase) + 0.10 * sin(phase * 2.0)
                        val amplitude = rawSample * 0.90 * fadeIn * fadeOut * pulseGain
                        peakWave = maxOf(peakWave, abs(amplitude))

                        val pcm = (amplitude * Short.MAX_VALUE).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                            .toShort()

                        pcmBuffer[frame * 2] = pcm
                        pcmBuffer[frame * 2 + 1] = pcm

                        phase += 2.0 * PI * freq / sampleRate
                        if (phase > 2.0 * PI * 1000.0) {
                            phase %= (2.0 * PI)
                        }
                    }

                    if (!isActive) break
                    track.write(pcmBuffer, 0, pcmBuffer.size)
                    totalSamplesWritten += bufferFrames

                    val remainingSec = ((totalSamplesTarget - totalSamplesWritten)
                        .coerceAtLeast(0L) / sampleRate).toInt()
                    if (remainingSec != lastReportedSecond || mode == CleanerMode.SWEEP_165_TO_800HZ || mode == CleanerMode.WAVE_165HZ_PULSED) {
                        lastReportedSecond = remainingSec
                        onProgress(remainingSec, currentFreqHz.toInt(), peakWave.toFloat())
                    }
                    onSpectrumFrame?.let { emit ->
                        val wave = extractMonoWave(pcmBuffer, 48)
                        val bars = FloatArray(24)
                        val centerBar = when {
                            currentFreqHz <= 200.0 -> 3
                            currentFreqHz <= 450.0 -> 7
                            else -> 11
                        }
                        for (i in 0 until 24) {
                            val dist = abs(i - centerBar)
                            bars[i] = (peakWave.toFloat() * exp(-dist * 0.45)).toFloat().coerceIn(0f, 1f)
                        }
                        emit(bars, wave)
                    }
                }
            } finally {
                releaseTrack(track)
                onCompleted()
            }
        }
    }

    fun startStereoTest(
        scope: CoroutineScope,
        channel: StereoChannel,
        durationSeconds: Int = 6,
        onLevels: (left: Float, right: Float) -> Unit,
        onSpectrumFrame: ((bars: FloatArray, waveform: FloatArray) -> Unit)? = null,
        onCompleted: () -> Unit
    ) {
        stop()
        activeJob = scope.launch(Dispatchers.IO) {
            val sampleRate = SAMPLE_RATE
            val bufferFrames = 2048
            val minBufBytes = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(bufferFrames * 4)

            val track = buildStereoTrack(sampleRate, minBufBytes)
            activeTrackRef.set(track)
            val pcmBuffer = ShortArray(bufferFrames * 2)

            var totalSamplesWritten = 0L
            val totalSamplesTarget = durationSeconds.toLong() * sampleRate

            try {
                track.play()
                while (isActive && totalSamplesWritten < totalSamplesTarget) {
                    var peakL = 0.0
                    var peakR = 0.0

                    for (frame in 0 until bufferFrames) {
                        val t = (totalSamplesWritten + frame).toDouble() / sampleRate
                        val fadeIn = (t / 0.03).coerceIn(0.0, 1.0)
                        val remaining = (totalSamplesTarget - (totalSamplesWritten + frame)).toDouble() / sampleRate
                        val fadeOut = (remaining / 0.05).coerceIn(0.0, 1.0)

                        val pulsePos = t % 0.75
                        val chimeEnvelope = exp(-pulsePos * 3.5)

                        val baseTone = when (channel) {
                            StereoChannel.RIGHT ->
                                0.65 * sin(2.0 * PI * 523.25 * t) + 0.35 * sin(2.0 * PI * 783.99 * t)
                            else ->
                                0.65 * sin(2.0 * PI * 392.0 * t) + 0.35 * sin(2.0 * PI * 587.33 * t)
                        }

                        val monoVal = baseTone * 0.75 * chimeEnvelope * fadeIn * fadeOut

                        val (gainL, gainR) = when (channel) {
                            StereoChannel.LEFT -> 1.0 to 0.0
                            StereoChannel.RIGHT -> 0.0 to 1.0
                            StereoChannel.BOTH -> 1.0 to 1.0
                            StereoChannel.PAN_LR -> {
                                val pan = 0.5 + 0.5 * sin(2.0 * PI * 0.5 * t - PI / 2.0)
                                cos(pan * PI / 2.0) to sin(pan * PI / 2.0)
                            }
                        }

                        val leftVal = monoVal * gainL
                        val rightVal = monoVal * gainR
                        peakL = maxOf(peakL, abs(leftVal))
                        peakR = maxOf(peakR, abs(rightVal))

                        pcmBuffer[frame * 2] = (leftVal * Short.MAX_VALUE).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                        pcmBuffer[frame * 2 + 1] = (rightVal * Short.MAX_VALUE).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }

                    if (!isActive) break
                    track.write(pcmBuffer, 0, pcmBuffer.size)
                    totalSamplesWritten += bufferFrames
                    onLevels(peakL.toFloat(), peakR.toFloat())
                    onSpectrumFrame?.let { emit ->
                        val wave = extractMonoWave(pcmBuffer, 48)
                        val bars = FloatArray(24)
                        for (i in 0 until 24) {
                            val leftHalf = i < 12
                            val energy = when (channel) {
                                StereoChannel.LEFT -> if (leftHalf) peakL.toFloat() else 0.06f
                                StereoChannel.RIGHT -> if (!leftHalf) peakR.toFloat() else 0.06f
                                StereoChannel.BOTH -> maxOf(peakL, peakR).toFloat()
                                StereoChannel.PAN_LR -> if (leftHalf) peakL.toFloat() else peakR.toFloat()
                            }
                            val bell = 0.55f + 0.45f * sin((i % 12) / 11.0 * PI).toFloat()
                            bars[i] = (energy * bell).coerceIn(0f, 1f)
                        }
                        emit(bars, wave)
                    }
                }
            } finally {
                releaseTrack(track)
                onLevels(0f, 0f)
                onCompleted()
            }
        }
    }

    /**
     * Plays a continuous synthesized bass + chord + hi-hat groove through AudioTrack so users
     * can audition Master Volume, Loudness Enhancer, Bass Boost, Treble, and 5-Band EQ in real time.
     */
    fun startSoundcheckLoop(
        scope: CoroutineScope,
        onSessionReady: (sessionId: Int) -> Unit,
        onPulse: (Float) -> Unit,
        onSpectrumFrame: ((bars: FloatArray, waveform: FloatArray) -> Unit)? = null,
        onStopped: () -> Unit
    ) {
        stop()
        activeJob = scope.launch(Dispatchers.IO) {
            val sampleRate = SAMPLE_RATE
            val bufferFrames = 2048
            val minBufBytes = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(bufferFrames * 4)

            val track = buildStereoTrack(sampleRate, minBufBytes)
            activeTrackRef.set(track)
            val pcmBuffer = ShortArray(bufferFrames * 2)

            onSessionReady(track.audioSessionId)

            var totalSamples = 0L
            // 112 BPM -> beat duration = 0.5357s
            val beatDur = 60.0 / 112.0
            var noiseSeed = 2463534242L

            try {
                track.play()
                while (isActive) {
                    var peak = 0.0
                    var lowPeak = 0.0
                    var midPeak = 0.0
                    var highPeak = 0.0
                    for (frame in 0 until bufferFrames) {
                        val t = (totalSamples + frame).toDouble() / sampleRate
                        val fadeIn = (t / 0.05).coerceIn(0.0, 1.0)

                        val beatIndex = (t / beatDur).toInt()
                        val beatPos = t % beatDur

                        // 1) Punchy Sub-Bass & Kick (tests Bass Boost + 60Hz/230Hz bands)
                        val kickEnv = exp(-beatPos * 11.0)
                        val kickFreq = 52.0 + 75.0 * exp(-beatPos * 28.0)
                        val kick = sin(2.0 * PI * kickFreq * beatPos) * kickEnv * 0.52

                        val bassNoteHz = when ((beatIndex / 2) % 4) {
                            0 -> 55.0   // A1
                            1 -> 65.41  // C2
                            2 -> 73.42  // D2
                            else -> 61.74 // B1
                        }
                        val bassEnv = exp(-((t % (beatDur * 0.5)) * 4.5))
                        val bass = (0.7 * sin(2.0 * PI * bassNoteHz * t) +
                            0.25 * sin(2.0 * PI * bassNoteHz * 2.0 * t)) * bassEnv * 0.34
                        lowPeak = maxOf(lowPeak, abs(kick + bass))

                        // 2) Warm Mid Pad Chord (tests 910Hz & Vocal/Pop EQ)
                        val pad = (sin(2.0 * PI * 220.0 * t) +
                            0.7 * sin(2.0 * PI * 277.18 * t) +
                            0.6 * sin(2.0 * PI * 329.63 * t)) * 0.075
                        midPeak = maxOf(midPeak, abs(pad) * 2.8)

                        // 3) Crisp High-Frequency Hi-Hat & Sparkle (tests Treble & 3.6k/14kHz bands)
                        val hatPos = t % (beatDur * 0.5)
                        val hatEnv = exp(-hatPos * 38.0)
                        noiseSeed = noiseSeed xor (noiseSeed shl 13)
                        noiseSeed = noiseSeed xor (noiseSeed shr 17)
                        noiseSeed = noiseSeed xor (noiseSeed shl 5)
                        val white = ((noiseSeed and 0xFFFF).toDouble() / 32768.0) - 1.0
                        val hat = (white * 0.5 + sin(2.0 * PI * 7200.0 * t) * 0.5) * hatEnv * 0.14
                        highPeak = maxOf(highPeak, abs(hat) * 3.2)

                        val mix = (kick + bass + pad + hat) * 0.72 * fadeIn
                        peak = maxOf(peak, abs(mix))

                        val pcm = (mix * Short.MAX_VALUE).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                            .toShort()
                        pcmBuffer[frame * 2] = pcm
                        pcmBuffer[frame * 2 + 1] = pcm
                    }

                    if (!isActive) break
                    track.write(pcmBuffer, 0, pcmBuffer.size)
                    totalSamples += bufferFrames
                    onPulse(peak.toFloat().coerceIn(0f, 1f))
                    onSpectrumFrame?.let { emit ->
                        val wave = extractMonoWave(pcmBuffer, 48)
                        val bars = FloatArray(24)
                        for (i in 0 until 24) {
                            val frac = i / 23f
                            val energy = when {
                                frac < 0.30f -> lowPeak
                                frac < 0.65f -> (lowPeak * 0.35 + midPeak * 0.65)
                                else -> (midPeak * 0.30 + highPeak * 0.70)
                            }.toFloat()
                            val shimmer = 0.78f + 0.22f * sin(totalSamples * 0.001 + i * 0.85).toFloat()
                            bars[i] = (energy * shimmer).coerceIn(0.05f, 1f)
                        }
                        emit(bars, wave)
                    }
                }
            } finally {
                releaseTrack(track)
                onPulse(0f)
                onStopped()
            }
        }
    }

    private fun extractMonoWave(pcmStereo: ShortArray, count: Int): FloatArray {
        val out = FloatArray(count)
        val totalFrames = pcmStereo.size / 2
        if (totalFrames <= 0) return out
        for (i in 0 until count) {
            val frameIdx = ((i * totalFrames) / count).coerceIn(0, totalFrames - 1)
            val l = pcmStereo[frameIdx * 2].toFloat() / Short.MAX_VALUE
            val r = pcmStereo[frameIdx * 2 + 1].toFloat() / Short.MAX_VALUE
            out[i] = ((l + r) * 0.5f).coerceIn(-1f, 1f)
        }
        return out
    }

    fun stop() {
        activeJob?.cancel()
        activeJob = null
        activeTrackRef.getAndSet(null)?.let { track ->
            runCatching {
                track.pause()
                track.flush()
                track.stop()
            }
            runCatching { track.release() }
        }
    }

    private fun releaseTrack(track: AudioTrack) {
        activeTrackRef.compareAndSet(track, null)
        runCatching {
            track.pause()
            track.flush()
            track.stop()
        }
        runCatching { track.release() }
    }

    private fun buildStereoTrack(sampleRate: Int, bufferSizeBytes: Int): AudioTrack {
        return AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(bufferSizeBytes)
            .build()
    }

    companion object {
        private const val SAMPLE_RATE = 44100
    }
}
