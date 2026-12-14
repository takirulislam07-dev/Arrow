package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

class SoundSynthesizer {
  @Volatile
  var muted: Boolean = false

  private val sampleRate = 44100

  fun playEscape(progressRatio: Float) {
    if (muted) return
    val baseFreq = 340.0 + progressRatio.coerceIn(0f, 1f) * 260.0
    playSamples(generateSweep(baseFreq, baseFreq * 1.65, 0.14, 0.24, triangle = true))
  }

  fun playBlocked() {
    if (muted) return
    playSamples(generateSweep(165.0, 92.0, 0.13, 0.20, triangle = false))
  }

  fun playHint() {
    if (muted) return
    val s1 = generateTone(587.33, 0.16, 0.18, triangle = false)
    val s2 = generateTone(880.0, 0.20, 0.18, triangle = false)
    playSamples(concatWithDelay(listOf(s1 to 0.0, s2 to 0.07), 0.30))
  }

  fun playWin() {
    if (muted) return
    val freqs = listOf(523.25, 659.25, 783.99, 1046.50)
    val parts = freqs.mapIndexed { idx, f ->
      generateTone(f, 0.28, 0.20, triangle = true) to (idx * 0.075)
    }
    playSamples(concatWithDelay(parts, 0.56))
  }

  fun playTick(freq: Double = 520.0) {
    if (muted) return
    playSamples(generateTone(freq, 0.05, 0.12, triangle = false))
  }

  private fun generateSweep(
    startFreq: Double,
    endFreq: Double,
    durationSec: Double,
    amp: Double,
    triangle: Boolean,
  ): ShortArray {
    val count = (sampleRate * durationSec).toInt().coerceAtLeast(1)
    val out = ShortArray(count)
    var phase = 0.0
    for (i in 0 until count) {
      val t = i.toDouble() / count
      val freq = startFreq * (endFreq / startFreq).pow(t)
      phase += 2.0 * PI * freq / sampleRate
      val env = if (t < 0.08) t / 0.08 else exp(-4.5 * (t - 0.08))
      val wave = if (triangle) triangleWave(phase) else sin(phase)
      out[i] = (wave * amp * env * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
    return out
  }

  private fun generateTone(
    freq: Double,
    durationSec: Double,
    amp: Double,
    triangle: Boolean,
  ): ShortArray {
    val count = (sampleRate * durationSec).toInt().coerceAtLeast(1)
    val out = ShortArray(count)
    var phase = 0.0
    for (i in 0 until count) {
      val t = i.toDouble() / count
      phase += 2.0 * PI * freq / sampleRate
      val env = if (t < 0.06) t / 0.06 else exp(-4.2 * (t - 0.06))
      val wave = if (triangle) triangleWave(phase) else sin(phase)
      out[i] = (wave * amp * env * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
    return out
  }

  private fun triangleWave(phase: Double): Double {
    val norm = (phase / (2.0 * PI)) % 1.0
    return 1.0 - 4.0 * kotlin.math.abs(kotlin.math.round(norm - 0.25) - (norm - 0.25))
  }

  private fun concatWithDelay(items: List<Pair<ShortArray, Double>>, totalDurationSec: Double): ShortArray {
    val totalSamples = (sampleRate * totalDurationSec).toInt().coerceAtLeast(1)
    val mix = IntArray(totalSamples)
    for ((samples, offsetSec) in items) {
      val startIdx = (offsetSec * sampleRate).toInt()
      for (i in samples.indices) {
        val target = startIdx + i
        if (target in 0 until totalSamples) {
          mix[target] += samples[i].toInt()
        }
      }
    }
    return ShortArray(totalSamples) { idx ->
      mix[idx].coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
  }

  private fun playSamples(samples: ShortArray) {
    thread(start = true, isDaemon = true) {
      runCatching {
        val byteSize = samples.size * 2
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
              .setSampleRate(sampleRate)
              .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
              .build()
          )
          .setBufferSizeInBytes(byteSize)
          .setTransferMode(AudioTrack.MODE_STATIC)
          .build()

        track.write(samples, 0, samples.size)
        track.play()
        Thread.sleep((samples.size * 1000L / sampleRate) + 40L)
        track.stop()
        track.release()
      }
    }
  }
}
