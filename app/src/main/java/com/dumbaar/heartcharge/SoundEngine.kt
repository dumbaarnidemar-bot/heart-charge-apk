package com.dumbaar.heartcharge

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

object SoundEngine {

    fun playPlugInSound() {
        Thread {
            try {
                val sampleRate = 44100
                val durationSec = 0.85
                val numSamples = (sampleRate * durationSec).toInt()
                val buffer = ShortArray(numSamples)

                var phaseLow = 0.0
                var phaseHigh = 0.0

                for (i in 0 until numSamples) {
                    val t = i.toDouble() / sampleRate
                    val progress = i.toDouble() / numSamples

                    val freqLow = 58.0 + (progress * progress * 240.0)
                    val freqHigh = 420.0 + (progress * 1180.0)

                    phaseLow += 2.0 * PI * freqLow / sampleRate
                    phaseHigh += 2.0 * PI * freqHigh / sampleRate

                    val envAttack = if (t < 0.025) t / 0.025 else 1.0
                    val envDecay = exp(-t * 3.1)

                    val chimeEnv = if (t > 0.42) exp(-(t - 0.42) * 8.0) else 0.0
                    val chime = sin(2.0 * PI * 1320.0 * t) * chimeEnv * 0.45

                    val wave = (sin(phaseLow) * 0.65 + sin(phaseHigh) * 0.25) * envAttack * envDecay + chime
                    val sample = (wave.coerceIn(-1.0, 1.0) * Short.MAX_VALUE * 0.85).toInt().toShort()
                    buffer[i] = sample
                }

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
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
                    .setBufferSizeInBytes(buffer.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(buffer, 0, buffer.size)
                track.play()
                Thread.sleep(950)
                track.release()
            } catch (_: Exception) {
            }
        }.start()
    }
}

