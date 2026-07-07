with open('app/src/main/java/com/example/ui/viewmodel/DrumSynthesizer.kt', 'r') as f:
    content = f.read()

content = content.replace('soundIds = IntArray(12)', 'soundIds = IntArray(16)')
content = content.replace('for (i in 0 until 12)', 'for (i in 0 until 16)')
content = content.replace('index in 0..11', 'index in 0..15')

add_sounds = """            11 -> { // Synth (Pluck)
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
            }"""

import re
content = re.sub(r'11 -> \{.*?\n            \}', add_sounds, content, flags=re.DOTALL)

with open('app/src/main/java/com/example/ui/viewmodel/DrumSynthesizer.kt', 'w') as f:
    f.write(content)
