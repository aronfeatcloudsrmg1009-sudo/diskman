package com.example.ui.viewmodel

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sin

object DrumSynthesizer {
    private var soundPool: SoundPool? = null
    private val soundIds = IntArray(16)
    private var isInitialized = false

    fun init(context: Context) {
        if (isInitialized) return
        
        soundPool = SoundPool.Builder()
            .setMaxStreams(8)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()

        GlobalScope.launch(Dispatchers.IO) {
            val cacheDir = context.cacheDir
            for (i in 0 until 16) {
                val file = File(cacheDir, "drum_$i.wav")
                if (!file.exists()) {
                    val pcm = generateSound(i)
                    writeWav(file, pcm)
                }
                val id = soundPool?.load(file.absolutePath, 1) ?: 0
                soundIds[i] = id
            }
            isInitialized = true
        }
    }

    fun playSample(index: Int) {
        if (index in 0..15) {
            soundPool?.play(soundIds[index], 1f, 1f, 1, 0, 1f)
        }
    }

    private fun generateSound(index: Int): ShortArray {
        val sampleRate = 44100
        val durationMs = 250 + (index * 10) // slight variety in duration
        val numSamples = (durationMs * sampleRate) / 1000
        val sample = ShortArray(numSamples)
        
        when (index) {
            0 -> { // Kick 1
                for (i in 0 until numSamples) {
                    val env = (1.0 - i.toDouble() / numSamples)
                    val freq = 150.0 * env
                    sample[i] = (sin(2.0 * Math.PI * i / (sampleRate / freq)) * 32767 * env).toInt().toShort()
                }
            }
            1 -> { // Snare 1
                for (i in 0 until numSamples) {
                    val env = (1.0 - i.toDouble() / numSamples)
                    val noise = (Math.random() * 2 - 1) * 32767 * env
                    val tone = sin(2.0 * Math.PI * i / (sampleRate / 200.0)) * 10000 * env
                    sample[i] = (noise + tone).toInt().toShort()
                }
            }
            2 -> { // Hi-hat 1
                val shortSamples = numSamples / 3
                for (i in 0 until shortSamples) {
                    val env = (1.0 - i.toDouble() / shortSamples)
                    val noise = (Math.random() * 2 - 1) * 32767 * env
                    sample[i] = noise.toInt().toShort()
                }
            }
            3 -> { // Tom 1
                for (i in 0 until numSamples) {
                    val env = (1.0 - i.toDouble() / numSamples)
                    val freq = 250.0 * (1.0 - (i.toDouble() / numSamples) * 0.3)
                    sample[i] = (sin(2.0 * Math.PI * i / (sampleRate / freq)) * 32767 * env).toInt().toShort()
                }
            }
            4 -> { // Crash
                for (i in 0 until numSamples) {
                    val env = (1.0 - i.toDouble() / numSamples)
                    val noise = (Math.random() * 2 - 1) * 32767 * env * 0.8
                    sample[i] = noise.toInt().toShort()
                }
            }
            5 -> { // Clap
                val shortSamples = numSamples / 2
                for (i in 0 until shortSamples) {
                    val env = (1.0 - i.toDouble() / shortSamples)
                    val noise = (Math.random() * 2 - 1) * 32767 * env
                    val delay = if (i > 500) (Math.random() * 2 - 1) * 32767 * env else 0.0
                    sample[i] = ((noise + delay)/2).toInt().toShort()
                }
            }
            6 -> { // Perc
                for (i in 0 until numSamples) {
                    val env = (1.0 - i.toDouble() / numSamples)
                    val freq = 400.0
                    sample[i] = (sin(2.0 * Math.PI * i / (sampleRate / freq)) * 32767 * env).toInt().toShort()
                }
            }
            7 -> { // Vocal (Ahhh synth)
                for (i in 0 until numSamples) {
                    val env = (1.0 - i.toDouble() / numSamples)
                    val freq = 440.0
                    val wave1 = sin(2.0 * Math.PI * i / (sampleRate / freq))
                    val wave2 = sin(2.0 * Math.PI * i / (sampleRate / (freq * 2.0)))
                    sample[i] = ((wave1 + wave2) * 16000 * env).toInt().toShort()
                }
            }
            8 -> { // FX1 (Zap)
                for (i in 0 until numSamples) {
                    val env = (1.0 - i.toDouble() / numSamples)
                    val freq = 1000.0 * env
                    sample[i] = (sin(2.0 * Math.PI * i / (sampleRate / freq)) * 32767 * env).toInt().toShort()
                }
            }
            9 -> { // FX2 (Wobble)
                for (i in 0 until numSamples) {
                    val env = (1.0 - i.toDouble() / numSamples)
                    val lfo = sin(2.0 * Math.PI * i / (sampleRate / 10.0))
                    val freq = 300.0 + (lfo * 100.0)
                    sample[i] = (sin(2.0 * Math.PI * i / (sampleRate / freq)) * 32767 * env).toInt().toShort()
                }
            }
            10 -> { // Bass
                for (i in 0 until numSamples) {
                    val env = (1.0 - i.toDouble() / numSamples)
                    val freq = 55.0
                    val wave = if (sin(2.0 * Math.PI * i / (sampleRate / freq)) > 0) 1.0 else -1.0
                    sample[i] = (wave * 20000 * env).toInt().toShort()
                }
            }
                        11 -> { // Synth (Pluck)
                for (i in 0 until numSamples) {
                    val env = (1.0 - i.toDouble() / numSamples)
                    val freq = 880.0
                    var wave = 0.0
                    for (h in 1..5) {
                        wave += sin(2.0 * Math.PI * i * h / (sampleRate / freq)) / h
                    }
                    sample[i] = (wave * 16000 * env).toInt().toShort()
                }
            }
            12 -> { // Laser
                for (i in 0 until numSamples) {
                    val env = (1.0 - i.toDouble() / numSamples)
                    val freq = 2000.0 * env * env
                    sample[i] = (sin(2.0 * Math.PI * i / (sampleRate / freq)) * 32767 * env).toInt().toShort()
                }
            }
            13 -> { // Bell
                for (i in 0 until numSamples) {
                    val env = (1.0 - i.toDouble() / numSamples)
                    val freq = 1200.0
                    val fm = sin(2.0 * Math.PI * i / (sampleRate / 400.0)) * 200.0
                    sample[i] = (sin(2.0 * Math.PI * i / (sampleRate / (freq + fm))) * 16000 * env).toInt().toShort()
                }
            }
            14 -> { // Deep Kick
                for (i in 0 until numSamples) {
                    val env = (1.0 - i.toDouble() / numSamples)
                    val freq = 80.0 * env + 20.0
                    sample[i] = (sin(2.0 * Math.PI * i / (sampleRate / freq)) * 32767 * env).toInt().toShort()
                }
            }
            15 -> { // Chime
                for (i in 0 until numSamples) {
                    val env = (1.0 - i.toDouble() / numSamples)
                    val freq1 = 2637.02 // E7
                    val freq2 = 2217.46 // Db7
                    val w1 = sin(2.0 * Math.PI * i / (sampleRate / freq1))
                    val w2 = sin(2.0 * Math.PI * i / (sampleRate / freq2))
                    sample[i] = ((w1 + w2) * 12000 * env).toInt().toShort()
                }
            }
        }
        return sample
    }

    private fun writeWav(file: File, pcm: ShortArray) {
        val sampleRate = 44100
        val channels = 1
        val byteRate = sampleRate * channels * 2
        
        val header = ByteArray(44)
        val pcmBytes = ByteBuffer.allocate(pcm.size * 2).order(ByteOrder.LITTLE_ENDIAN).apply {
            pcm.forEach { putShort(it) }
        }.array()

        val totalDataLen = pcmBytes.size + 36
        val totalAudioLen = pcmBytes.size

        header[0] = 'R'.code.toByte(); header[1] = 'I'.code.toByte(); header[2] = 'F'.code.toByte(); header[3] = 'F'.code.toByte()
        header[4] = (totalDataLen and 0xff).toByte()
        header[5] = ((totalDataLen shr 8) and 0xff).toByte()
        header[6] = ((totalDataLen shr 16) and 0xff).toByte()
        header[7] = ((totalDataLen shr 24) and 0xff).toByte()
        header[8] = 'W'.code.toByte(); header[9] = 'A'.code.toByte(); header[10] = 'V'.code.toByte(); header[11] = 'E'.code.toByte()
        header[12] = 'f'.code.toByte(); header[13] = 'm'.code.toByte(); header[14] = 't'.code.toByte(); header[15] = ' '.code.toByte()
        header[16] = 16; header[17] = 0; header[18] = 0; header[19] = 0
        header[20] = 1; header[21] = 0
        header[22] = channels.toByte(); header[23] = 0
        header[24] = (sampleRate and 0xff).toByte()
        header[25] = ((sampleRate shr 8) and 0xff).toByte()
        header[26] = ((sampleRate shr 16) and 0xff).toByte()
        header[27] = ((sampleRate shr 24) and 0xff).toByte()
        header[28] = (byteRate and 0xff).toByte()
        header[29] = ((byteRate shr 8) and 0xff).toByte()
        header[30] = ((byteRate shr 16) and 0xff).toByte()
        header[31] = ((byteRate shr 24) and 0xff).toByte()
        header[32] = (channels * 2).toByte(); header[33] = 0
        header[34] = 16; header[35] = 0
        header[36] = 'd'.code.toByte(); header[37] = 'a'.code.toByte(); header[38] = 't'.code.toByte(); header[39] = 'a'.code.toByte()
        header[40] = (totalAudioLen and 0xff).toByte()
        header[41] = ((totalAudioLen shr 8) and 0xff).toByte()
        header[42] = ((totalAudioLen shr 16) and 0xff).toByte()
        header[43] = ((totalAudioLen shr 24) and 0xff).toByte()

        FileOutputStream(file).use { out ->
            out.write(header, 0, 44)
            out.write(pcmBytes)
        }
    }
}
