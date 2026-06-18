package com.example.data.synth

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

class DiskManSynthEngine {
    private var audioTrack: AudioTrack? = null
    private val isRunning = AtomicBoolean(false)

    // Synth Parameters
    @Volatile private var _isPlayingField = false
    var isPlaying: Boolean
        get() = _isPlayingField
        set(value) {
            _isPlayingField = value
        }
    @Volatile var masterVolume = 0.8f
    @Volatile var isSynthSoundEnabled = true

    // Deck A (Main Player / Left Deck)
    @Volatile var isDeckAPlaying = false
    @Volatile var bpmA = 120
    @Volatile var pitchScaleA = 1.0f // modified by speed or scratching
    @Volatile var isBrakingA = false
    @Volatile var brakeProgressA = 1.0f // 1.0 = normal, 0.0 = fully stopped
    @Volatile var isScratchingA = false
    @Volatile var scratchSlewA = 1.0f // target speed based on gesture drag

    // Deck B (Right Deck for DJ System)
    @Volatile var isDeckBPlaying = false
    @Volatile var bpmB = 120
    @Volatile var pitchScaleB = 1.0f
    @Volatile var isBrakingB = false
    @Volatile var brakeProgressB = 1.0f
    @Volatile var isScratchingB = false
    @Volatile var scratchSlewB = 1.0f

    // DJ controls
    @Volatile var crossfader = 0.5f // 0.0 = only Deck A, 1.0 = only Deck B
    @Volatile var activeDeck = 0 // 0 = standard, 1 = both (DJ), or individual controls

    // Audio FX & Space
    @Volatile var is8DEnabled = false
    private var angle8D = 0.0f
    @Volatile var eqPreset = "Normal" // Normal, Bass Boost, Vocal, Cine, Electrónica
    @Volatile var audioLevelTrigger = 0.0f // exposed to UI for visualizer responsiveness
    @Volatile var bassTrigger = 0.0f
    @Volatile var voiceTrigger = 0.0f
    @Volatile var trebleTrigger = 0.0f

    // Phase counters for synthesizers
    private var phaseA1 = 0.0
    private var phaseA2 = 0.0
    private var beatPhaseA = 0.0
    
    private var phaseB1 = 0.0
    private var phaseB2 = 0.0
    private var beatPhaseB = 0.0
    private var startupSampleCount = 0

    // Triggered sounds
    @Volatile private var padTriggerIndex = -1
    @Volatile private var padTriggerPhase = 0.0

    fun triggerPad(index: Int) {
        padTriggerIndex = index
        padTriggerPhase = 0.0
    }

    private val sampleRate = 22050 // Lower sample rate for lightweight, ultra-efficient UI-thread synthesis

    init {
        start()
    }

    private fun start() {
        if (isRunning.getAndSet(true)) return

        val bufferSize = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ) * 2

        audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .build()
            )
            .setBufferSizeInBytes(bufferSize)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        audioTrack?.play()

        thread(name = "DiskManSynthThread", isDaemon = true) {
            val shortBuffer = ShortArray(1024) // Stereo buffer (512 samples L, 512 samples R)
            
            while (isRunning.get()) {
                if (!isPlaying) {
                    audioLevelTrigger = 0.0f
                    bassTrigger = 0.0f
                    voiceTrigger = 0.0f
                    trebleTrigger = 0.0f

                    shortBuffer.fill(0)
                    try {
                        if (audioTrack?.playState != AudioTrack.PLAYSTATE_PLAYING) {
                            audioTrack?.play()
                        }
                        audioTrack?.write(shortBuffer, 0, shortBuffer.size)
                        Thread.sleep(30)
                    } catch (e: Exception) {
                        // ignore
                    }
                    continue
                } else {
                    try {
                        if (audioTrack?.playState != AudioTrack.PLAYSTATE_PLAYING) {
                            audioTrack?.play()
                        }
                    } catch (e: Exception) {
                        // ignore
                    }
                }

                // Smooth brake physics for both decks
                val brakeDecel = 0.08f
                if (isBrakingA) {
                    brakeProgressA = max(0.0f, brakeProgressA - brakeDecel)
                } else {
                    brakeProgressA = min(1.0f, brakeProgressA + brakeDecel)
                }

                if (isBrakingB) {
                    brakeProgressB = max(0.0f, brakeProgressB - brakeDecel)
                } else {
                    brakeProgressB = min(1.0f, brakeProgressB + brakeDecel)
                }

                // Smooth scratch slew
                val scratchSlewSpeed = 0.15f
                if (isScratchingA) {
                    pitchScaleA += (scratchSlewA - pitchScaleA) * scratchSlewSpeed
                } else {
                    pitchScaleA += (1.0f - pitchScaleA) * scratchSlewSpeed
                }

                if (isScratchingB) {
                    pitchScaleB += (scratchSlewB - pitchScaleB) * scratchSlewSpeed
                } else {
                    pitchScaleB += (1.0f - pitchScaleB) * scratchSlewSpeed
                }

                val currentSpeedA = if (isDeckAPlaying) pitchScaleA * brakeProgressA else 0.0f
                val currentSpeedB = if (isDeckBPlaying) pitchScaleB * brakeProgressB else 0.0f

                // 8D rotation angle computation
                if (is8DEnabled) {
                    angle8D += 0.05f * (currentSpeedA + currentSpeedB) * 0.5f
                    if (angle8D > 2 * PI) angle8D -= (2 * PI).toFloat()
                } else {
                    angle8D = 0.0f
                }

                var maxValSample = 0f
                var localBass = 0f
                var localVoice = 0f
                var localTreble = 0f

                // Synthesize stereo stream
                for (i in 0 until shortBuffer.size step 2) {
                    // Compute sample index in frame
                    val sampleIndex = i / 2

                    // --- DECK A SYNTHESIS ---
                    val beatFreqA = bpmA.toDouble() / 60.0
                    val beatDurationA = sampleRate / beatFreqA
                    beatPhaseA += currentSpeedA
                    if (beatPhaseA >= beatDurationA) {
                        beatPhaseA -= beatDurationA
                    }

                    // A Kick Drum Synth (Bass)
                    val kickProgressA = beatPhaseA / beatDurationA
                    var kickA = 0.0
                    if (kickProgressA < 0.2) {
                        val freqSweep = 150.0 * exp(-kickProgressA * 30.0) + 40.0
                        kickA = sin(2.0 * PI * (freqSweep / sampleRate) * beatPhaseA) * (1.0 - kickProgressA * 5.0)
                    }

                    // A Synth Arpeggio Tone (Voice / Melody)
                    // Every beat has 4 steps, generate sweet synth sequences based on steps [0, 2, 3, 1]
                    val stepIndexA = ((kickProgressA * 4.0).toInt()) % 4
                    val stepFrequenciesA = doubleArrayOf(130.81, 155.56, 196.00, 261.63) // C minor chord notes: C3, Eb3, G3, C4
                    val targetFreqA = stepFrequenciesA[stepIndexA] * currentSpeedA
                    phaseA1 += (2.0 * PI * targetFreqA) / sampleRate
                    if (phaseA1 > 2 * PI) phaseA1 -= 2 * PI
                    val leadA = sin(phaseA1) * 0.35

                    // A Pad Chord (Atmosphere Base)
                    phaseA2 += (2.0 * PI * 65.4) / sampleRate // C2 lower base drone
                    if (phaseA2 > 2 * PI) phaseA2 -= 2 * PI
                    val padA = sin(phaseA2) * 0.15

                    // A Vinyl Hissy crackles (Treble / Noise)
                    val crackleA = if (Math.random() > 0.992) (Math.random() - 0.5) * 0.4 else 0.0

                    val mixA = (kickA * 0.7) + (leadA * 0.3) + (padA * 0.2) + crackleA

                    // --- DECK B SYNTHESIS ---
                    val beatFreqB = bpmB.toDouble() / 60.0
                    val beatDurationB = sampleRate / beatFreqB
                    beatPhaseB += currentSpeedB
                    if (beatPhaseB >= beatDurationB) {
                        beatPhaseB -= beatDurationB
                    }

                    // B Kick Drum (Bass) - slightly offset note for DJ syncopation
                    val kickProgressB = beatPhaseB / beatDurationB
                    var kickB = 0.0
                    if (kickProgressB < 0.2) {
                        val freqSweep = 170.0 * exp(-kickProgressB * 25.0) + 45.0
                        kickB = sin(2.0 * PI * (freqSweep / sampleRate) * beatPhaseB) * (1.0 - kickProgressB * 5.0)
                    }

                    // B Synth Melody (A Minor / C Major)
                    val stepIndexB = ((kickProgressB * 4.0).toInt()) % 4
                    val stepFrequenciesB = doubleArrayOf(146.83, 174.61, 220.00, 293.66) // D4 chord notes: D3, F3, A3, D4
                    val targetFreqB = stepFrequenciesB[stepIndexB] * currentSpeedB
                    phaseB1 += (2.0 * PI * targetFreqB) / sampleRate
                    if (phaseB1 > 2 * PI) phaseB1 -= 2 * PI
                    val leadB = sin(phaseB1) * 0.35

                    // B Pad Chord
                    phaseB2 += (2.0 * PI * 73.4) / sampleRate
                    if (phaseB2 > 2 * PI) phaseB2 -= 2 * PI
                    val padB = sin(phaseB2) * 0.15

                    val crackleB = if (Math.random() > 0.994) (Math.random() - 0.5) * 0.3 else 0.0

                    val mixB = (kickB * 0.7) + (leadB * 0.3) + (padB * 0.2) + crackleB

                    // --- COMBINE DECKS WITH CROSSFADER ---
                    // crossfader goes from 0.0 (Deck A) to 1.0 (Deck B)
                    // If not in DJ mode (deck == 0), keep standard Deck A only
                    val deckA_Gain = if (activeDeck == 0) 1.0f else (if (isDeckAPlaying) (1.0f - crossfader) else 0.0f)
                    val deckB_Gain = if (activeDeck == 0) 0.0f else (if (isDeckBPlaying) crossfader else 0.0f)

                    var mergedMono = (mixA * deckA_Gain) + (mixB * deckB_Gain)

                    // Apply DJ Equalisers (Normal, Bass Boost, Vocal, Cine, Electrónica)
                    var bassComp = 1.0
                    var voiceComp = 1.0
                    var trebleComp = 1.0

                    when (eqPreset) {
                        "Bass Boost" -> {
                            bassComp = 1.8
                            trebleComp = 0.8
                        }
                        "Vocal" -> {
                            bassComp = 0.7
                            voiceComp = 1.7
                        }
                        "Cine" -> {
                            bassComp = 1.4
                            trebleComp = 1.3
                        }
                        "Electrónica" -> {
                            bassComp = 1.5
                            trebleComp = 1.5
                            voiceComp = 0.8
                        }
                        else -> { // Normal
                            bassComp = 1.0
                            voiceComp = 1.0
                            trebleComp = 1.0
                        }
                    }

                    // Extract spectrum weights for visualizer display
                    val bassPart = ((kickA * deckA_Gain) + (kickB * deckB_Gain)) * bassComp
                    val voicePart = ((leadA * deckA_Gain) + (leadB * deckB_Gain)) * voiceComp
                    val treblePart = (((crackleA + padA) * deckA_Gain) + ((crackleB + padB) * deckB_Gain)) * trebleComp

                    localBass = max(localBass, Math.abs(bassPart).toFloat())
                    localVoice = max(localVoice, Math.abs(voicePart).toFloat())
                    localTreble = max(localTreble, Math.abs(treblePart).toFloat())

                    val filteredOutput = bassPart + voicePart + treblePart

                    // --- PREMIUM STARTUP CHIME SYNTHESIS ---
                    var startupAudio = 0.0
                    if (startupSampleCount < 4 * sampleRate) {
                        val t = startupSampleCount.toDouble() / sampleRate
                        startupSampleCount++
                        
                        // Deep sub harmonic pulse (55Hz C-note) decaying with classic analog warmth
                        val subBass = sin(2.0 * PI * 55.0 * t) * exp(-t * 0.8) * 0.55
                        
                        // Metallic industrial clash frequency modulation sweep
                        val sweepFreq = 80.0 + 1100.0 * exp(-t * 2.5)
                        val pmSpeed = sin(2.0 * PI * 12.0 * t) * exp(-t * 1.5)
                        val industrialSweep = sin(2.0 * PI * sweepFreq * t + pmSpeed * 4.0) * exp(-t * 1.8) * 0.35
                        
                        // Elegant electronic chimes at interval boundaries (t = 0.1, 0.4, 0.8, 1.3)
                        var chime = 0.0
                        
                        // Chime 1 (t = 0.1): High bell-like harmonic F#6 (1480 Hz)
                        if (t > 0.1) {
                            val decay1 = exp(-(t - 0.1) * 3.5)
                            chime += sin(2.0 * PI * 1479.98 * (t - 0.1)) * decay1 * 0.22
                        }
                        // Chime 2 (t = 0.4): High bell B6 (1975 Hz)
                        if (t > 0.4) {
                            val decay2 = exp(-(t - 0.4) * 2.8)
                            chime += sin(2.0 * PI * 1975.53 * (t - 0.4)) * decay2 * 0.22
                        }
                        // Chime 3 (t = 0.8): Elegant High-end C#7 (2217 Hz)
                        if (t > 0.8) {
                            val decay3 = exp(-(t - 0.8) * 2.2)
                            chime += sin(2.0 * PI * 2217.46 * (t - 0.8)) * decay3 * 0.22
                        }
                        // Chime 4 (t = 1.3): Major tonic resonant chime E7 (2637 Hz)
                        if (t > 1.3) {
                            val decay4 = exp(-(t - 1.3) * 1.5)
                            chime += sin(2.0 * PI * 2637.02 * (t - 1.3)) * decay4 * 0.35
                        }
                        
                        startupAudio = subBass + industrialSweep + chime
                    }

                    // --- LAUNCHPAD TRIGGER ---
                    var padMix = 0.0
                    val currentPadIndex = padTriggerIndex
                    if (currentPadIndex >= 0) {
                        val t = padTriggerPhase / sampleRate
                        padTriggerPhase += 1.0
                        if (t < 0.5) { // 500ms sound
                            when (currentPadIndex % 4) {
                                0 -> { // Kick
                                    val freq = 120.0 * exp(-t * 30.0) + 40.0
                                    padMix = sin(2.0 * PI * (freq / sampleRate) * padTriggerPhase) * (1.0 - t * 2.0) * 1.5
                                }
                                1 -> { // Bass Pluck
                                    val freq = 65.4 * (1.0 + (currentPadIndex/4) * 0.2)
                                    padMix = sin(2.0 * PI * freq * t) * exp(-t * 8.0) * 1.5
                                }
                                2 -> { // Vox/Synth blip
                                    val freq = 440.0 * (1.0 + (currentPadIndex/4) * 0.2)
                                    val fm = sin(2.0 * PI * 10.0 * t) * 50.0
                                    padMix = sin(2.0 * PI * (freq + fm) * t) * exp(-t * 5.0) * 0.8
                                }
                                3 -> { // Hat / Noise
                                    val noise = (Math.random() - 0.5) * 2.0
                                    padMix = noise * exp(-t * 20.0) * 0.8
                                }
                            }
                        } else {
                            padTriggerIndex = -1
                        }
                    }

                    // Map to 8D Space Surround Panning if enabled
                    var panLeft = 1.0
                    var panRight = 1.0
                    if (is8DEnabled) {
                        panLeft = (cos(angle8D) + 1.0) / 2.0
                        panRight = (sin(angle8D) + 1.0) / 2.0
                    }

                    // Prevent distortion by scaling the general synthesizer output to 38% and adding chime
                    val startupFadeIn = if (startupSampleCount < 3 * sampleRate) (startupSampleCount.toDouble() / (3 * sampleRate)) else 1.0
                    val mixedSynthOutput = (filteredOutput * 0.36 * startupFadeIn) + (startupAudio * 0.85) + padMix

                    val sampleL = if (isSynthSoundEnabled && isPlaying) mixedSynthOutput * masterVolume * panLeft else 0.0
                    val sampleR = if (isSynthSoundEnabled && isPlaying) mixedSynthOutput * masterVolume * panRight else 0.0

                    val finalL = (sampleL * 32767.0).coerceIn(-32768.0, 32767.0).toInt().toShort()
                    val finalR = (sampleR * 32767.0).coerceIn(-32768.0, 32767.0).toInt().toShort()

                    shortBuffer[i] = finalL
                    shortBuffer[i+1] = finalR

                    // Compute physical visualizer pulses independently of audible synth status
                    maxValSample = max(maxValSample, Math.abs(mixedSynthOutput).toFloat() * 0.8f)
                }

                // Slew filters to give smooth UI responsiveness
                audioLevelTrigger = audioLevelTrigger + (maxValSample - audioLevelTrigger) * 0.15f
                bassTrigger = bassTrigger + (localBass - bassTrigger) * 0.15f
                voiceTrigger = voiceTrigger + (localVoice - voiceTrigger) * 0.15f
                trebleTrigger = trebleTrigger + (localTreble - trebleTrigger) * 0.15f

                try {
                    audioTrack?.write(shortBuffer, 0, shortBuffer.size)
                } catch (e: Exception) {
                    // write error handles elegantly
                }
            }
        }
    }

    fun release() {
        isRunning.set(false)
        try {
            audioTrack?.stop()
            audioTrack?.release()
        } catch (e: Exception) {
            // ignore
        }
    }
}
