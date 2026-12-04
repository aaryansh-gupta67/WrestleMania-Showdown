package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class SoundCue {
    BELL,
    PUNCH,
    KICK,
    SLAM,
    FINISHER,
    PIN_COUNT,
    KICKOUT,
    VICTORY,
}

class SoundFxEngine {
    private val executor = Executors.newSingleThreadExecutor()

    @Volatile
    var isMuted: Boolean = false

    fun play(cue: SoundCue) {
        if (isMuted) return
        executor.execute {
            runCatching {
                when (cue) {
                    SoundCue.BELL -> playToneBurst(freqStart = 1180.0, freqEnd = 1165.0, durationMs = 260, volume = 0.28f, noiseMix = 0.04f)
                    SoundCue.PUNCH -> playToneBurst(freqStart = 210.0, freqEnd = 65.0, durationMs = 95, volume = 0.35f, noiseMix = 0.32f)
                    SoundCue.KICK -> playToneBurst(freqStart = 280.0, freqEnd = 55.0, durationMs = 135, volume = 0.42f, noiseMix = 0.38f)
                    SoundCue.SLAM -> playToneBurst(freqStart = 135.0, freqEnd = 36.0, durationMs = 220, volume = 0.55f, noiseMix = 0.45f)
                    SoundCue.FINISHER -> playToneBurst(freqStart = 440.0, freqEnd = 52.0, durationMs = 340, volume = 0.58f, noiseMix = 0.35f)
                    SoundCue.PIN_COUNT -> playToneBurst(freqStart = 620.0, freqEnd = 540.0, durationMs = 110, volume = 0.25f, noiseMix = 0.05f)
                    SoundCue.KICKOUT -> playToneBurst(freqStart = 320.0, freqEnd = 780.0, durationMs = 210, volume = 0.38f, noiseMix = 0.15f)
                    SoundCue.VICTORY -> {
                        playToneBurst(freqStart = 1180.0, freqEnd = 1170.0, durationMs = 220, volume = 0.26f, noiseMix = 0.04f)
                        Thread.sleep(160)
                        playToneBurst(freqStart = 1180.0, freqEnd = 1170.0, durationMs = 360, volume = 0.30f, noiseMix = 0.04f)
                    }
                }
            }
        }
    }

    private fun playToneBurst(
        freqStart: Double,
        freqEnd: Double,
        durationMs: Int,
        volume: Float,
        noiseMix: Float,
    ) {
        val sampleRate = 22050
        val sampleCount = (sampleRate * durationMs) / 1000
        if (sampleCount <= 0) return

        val pcm = ShortArray(sampleCount)
        var phase = 0.0
        for (i in 0 until sampleCount) {
            val t = i.toDouble() / sampleCount
            val freq = freqStart + (freqEnd - freqStart) * t
            phase += 2.0 * PI * freq / sampleRate
            val envelope = exp(-4.5 * t)
            val tone = sin(phase)
            val noise = (Random.nextDouble() * 2.0 - 1.0)
            val mixed = ((1.0 - noiseMix) * tone + noiseMix * noise) * envelope * volume
            pcm[i] = (mixed.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }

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
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        track.write(pcm, 0, pcm.size)
        track.play()
        Thread.sleep(durationMs.toLong() + 30L)
        track.stop()
        track.release()
    }

    fun release() {
        executor.shutdownNow()
    }
}
