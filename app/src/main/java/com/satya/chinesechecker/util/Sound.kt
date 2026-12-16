package com.satya.chinesechecker.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/** Tiny synthesised sound effects, so the app needs no audio assets. */
class Sound(context: Context) {
    private val prefs = Prefs(context)
    private val rate = 22050
    private val tracks = HashMap<String, AudioTrack>()

    private fun build(samples: ShortArray): AudioTrack? = try {
        val t = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            )
            .setAudioFormat(
                AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * 2)
            .build()
        t.write(samples, 0, samples.size)
        t
    } catch (e: Exception) { null }

    /** Wooden "tock" of a marble landing in a hole. */
    private fun tock(freq: Double, ms: Int, noise: Double): ShortArray {
        val n = rate * ms / 1000
        val r = Random(7)
        return ShortArray(n) { i ->
            val t = i.toDouble() / rate
            val env = exp(-t * 55.0)
            val v = (sin(2 * PI * freq * t) * 0.8 + sin(2 * PI * freq * 2.7 * t) * 0.25 +
                    (r.nextDouble() * 2 - 1) * noise * exp(-t * 300.0)) * env
            (v * 0.55 * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun chime(): ShortArray {
        val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.5)
        val noteLen = rate * 120 / 1000
        val total = noteLen * notes.size + rate / 2
        val out = DoubleArray(total)
        notes.forEachIndexed { k, f ->
            val start = k * noteLen
            for (i in start until total) {
                val t = (i - start).toDouble() / rate
                out[i] += sin(2 * PI * f * t) * exp(-t * 4.0) * 0.22
            }
        }
        return ShortArray(total) { (out[it] * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort() }
    }

    private fun play(key: String, gen: () -> ShortArray) {
        if (!prefs.sound) return
        val t = tracks.getOrPut(key) { build(gen()) ?: return }
        try {
            if (t.playState == AudioTrack.PLAYSTATE_PLAYING) t.stop()
            t.reloadStaticData()
            t.play()
        } catch (_: Exception) { }
    }

    fun select() = play("select") { tock(1250.0, 45, 0.1) }
    fun step() = play("step") { tock(720.0, 90, 0.35) }
    fun hop() = play("hop") { tock(940.0, 70, 0.25) }
    fun win() = play("win") { chime() }
    fun error() = play("error") { tock(220.0, 120, 0.1) }

    fun release() {
        tracks.values.forEach { try { it.release() } catch (_: Exception) { } }
        tracks.clear()
    }
}
