package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class PopSoundSynthesizer {

    companion object {
        const val SAMPLE_RATE = 44100
        private const val DURATION_MS = 85
    }

    val pcmSamples: ShortArray = generatePopSamples()

    private fun generatePopSamples(): ShortArray {
        val sampleCount = (SAMPLE_RATE * DURATION_MS) / 1000
        val out = ShortArray(sampleCount)
        var phase1 = 0.0
        var phase2 = 0.0

        for (i in 0 until sampleCount) {
            val t = i.toDouble() / SAMPLE_RATE
            val normT = i.toDouble() / sampleCount

            // Fast upward pitch sweep for crisp Instagram DM "bloop/pop" feel
            val freq1 = 440.0 + 480.0 * (1.0 - exp(-t * 55.0))
            val freq2 = freq1 * 1.5

            phase1 += 2.0 * PI * freq1 / SAMPLE_RATE
            phase2 += 2.0 * PI * freq2 / SAMPLE_RATE

            // Smooth 4ms attack, crisp exponential decay
            val attack = (t / 0.004).coerceIn(0.0, 1.0)
            val decay = exp(-t * 48.0)
            val tailFade = if (normT > 0.85) ((1.0 - normT) / 0.15) else 1.0
            val env = attack * decay * tailFade

            val wave = (0.78 * sin(phase1) + 0.22 * sin(phase2)) * env
            val clamped = (wave * 0.65 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i] = clamped.toShort()
        }
        return out
    }

    fun playPop() {
        // Fire-and-forget static AudioTrack for ultra-low-latency crisp pop playback
        Thread {
            var track: AudioTrack? = null
            try {
                val byteCount = pcmSamples.size * 2
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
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
                    .setBufferSizeInBytes(byteCount)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcmSamples, 0, pcmSamples.size)
                track.play()
                Thread.sleep((DURATION_MS + 35).toLong())
            } catch (_: Throwable) {
                // Ignore audio playback issues on headless/muted environments
            } finally {
                try {
                    track?.stop()
                } catch (_: Throwable) {
                }
                try {
                    track?.release()
                } catch (_: Throwable) {
                }
            }
        }.start()
    }
}
