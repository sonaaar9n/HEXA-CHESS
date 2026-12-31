package com.example.chess

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Generates crisp offline wooden click/capture/check sounds via AudioTrack PCM.
 * Requires zero bundled audio files and fails silently on restricted audio environments.
 */
object SoundEffects {
    private const val SAMPLE_RATE = 22050
    private val scope = CoroutineScope(Dispatchers.Default)

    enum class Cue { MOVE, CAPTURE, CHECK, CASTLE, GAME_OVER }

    fun play(cue: Cue) {
        scope.launch {
            try {
                val samples = when (cue) {
                    Cue.MOVE -> synthWoodTap(freqStart = 320.0, freqEnd = 135.0, durationMs = 55, gain = 0.35)
                    Cue.CAPTURE -> synthWoodTap(freqStart = 460.0, freqEnd = 120.0, durationMs = 75, gain = 0.45)
                    Cue.CASTLE -> synthDoubleTap()
                    Cue.CHECK -> synthCheckChime()
                    Cue.GAME_OVER -> synthGameOver()
                }
                playPcm(samples)
            } catch (_: Throwable) {
                // Silent fallback if audio device unavailable
            }
        }
    }

    private fun synthWoodTap(freqStart: Double, freqEnd: Double, durationMs: Int, gain: Double): ShortArray {
        val count = SAMPLE_RATE * durationMs / 1000
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val freq = freqStart + (freqEnd - freqStart) * t
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val env = exp(-t * 10.5)
            val s = sin(phase) * env * gain
            out[i] = (s * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthDoubleTap(): ShortArray {
        val a = synthWoodTap(300.0, 140.0, 48, 0.32)
        val b = synthWoodTap(370.0, 155.0, 52, 0.36)
        val gap = SAMPLE_RATE * 55 / 1000
        val out = ShortArray(a.size + gap + b.size)
        a.copyInto(out, 0)
        b.copyInto(out, a.size + gap)
        return out
    }

    private fun synthCheckChime(): ShortArray {
        val count = SAMPLE_RATE * 140 / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val env = exp(-t * 6.5)
            val wave = 0.6 * sin(2.0 * PI * 587.33 * i / SAMPLE_RATE) +
                0.4 * sin(2.0 * PI * 880.0 * i / SAMPLE_RATE)
            val s = wave * env * 0.28
            out[i] = (s * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthGameOver(): ShortArray {
        val n1 = synthTone(523.25, 110, 0.24)
        val n2 = synthTone(659.25, 110, 0.24)
        val n3 = synthTone(783.99, 180, 0.26)
        val out = ShortArray(n1.size + n2.size + n3.size)
        n1.copyInto(out, 0)
        n2.copyInto(out, n1.size)
        n3.copyInto(out, n1.size + n2.size)
        return out
    }

    private fun synthTone(freq: Double, durationMs: Int, gain: Double): ShortArray {
        val count = SAMPLE_RATE * durationMs / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val env = (1.0 - t) * exp(-t * 2.5)
            out[i] = (sin(2.0 * PI * freq * i / SAMPLE_RATE) * env * gain * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun playPcm(samples: ShortArray) {
        val byteLen = samples.size * 2
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(byteLen)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(samples, 0, samples.size)
        track.play()
        val waitMs = (samples.size * 1000L / SAMPLE_RATE) + 80L
        Thread.sleep(waitMs)
        track.stop()
        track.release()
    }
}
