import re

with open('app/src/main/java/com/example/ui/viewmodel/DiskManViewModel.kt', 'r') as f:
    content = f.read()

old_eq = """    fun setDeckEq(isDeckA: Boolean, low: Float, mid: Float, high: Float, gain: Float) {
        val state = if (isDeckA) deckAState else deckBState
        state.low = low
        state.mid = mid
        state.high = high
        state.gain = gain
        
        state.eq?.let { eq ->
            if (eq.numberOfBands >= 5) {
                val min = eq.bandLevelRange[0]
                val max = eq.bandLevelRange[1]
                
                // low: 0, 1
                val lowVal = (min + (max - min) * low).toInt().toShort()
                eq.setBandLevel(0.toShort(), lowVal)
                eq.setBandLevel(1.toShort(), lowVal)
                
                // mid: 2
                val midVal = (min + (max - min) * mid).toInt().toShort()
                eq.setBandLevel(2.toShort(), midVal)
                
                // high: 3, 4
                val highVal = (min + (max - min) * high).toInt().toShort()
                eq.setBandLevel(3.toShort(), highVal)
                eq.setBandLevel(4.toShort(), highVal)
            }
        }
        updateDecksVolume()
    }
    
    fun setDeckEffect(isDeckA: Boolean, effect: String) {
        val state = if (isDeckA) deckAState else deckBState
        state.activeFx = effect
        state.reverb?.enabled = (effect == "Reverb")
    }"""

new_eq = """    fun setDeckEq(isDeckA: Boolean, low: Float, mid: Float, high: Float, gain: Float) {
        val state = if (isDeckA) deckAState else deckBState
        state.low = low
        state.mid = mid
        state.high = high
        state.gain = gain
        
        state.eq?.let { eq ->
            if (eq.numberOfBands >= 5) {
                val min = eq.bandLevelRange[0]
                val max = eq.bandLevelRange[1]
                
                val calculateLevel = { value: Float -> 
                    if (value < 1f) {
                        (min * (1f - value)).toInt().toShort()
                    } else {
                        (max * (value - 1f)).toInt().toShort()
                    }
                }
                
                if (state.activeFx == "None" || state.activeFx == "Reverb" || state.activeFx == "Echo") {
                    val lowVal = calculateLevel(low)
                    eq.setBandLevel(0.toShort(), lowVal)
                    eq.setBandLevel(1.toShort(), lowVal)
                    
                    val midVal = calculateLevel(mid)
                    eq.setBandLevel(2.toShort(), midVal)
                    
                    val highVal = calculateLevel(high)
                    eq.setBandLevel(3.toShort(), highVal)
                    eq.setBandLevel(4.toShort(), highVal)
                }
            }
        }
        updateDecksVolume()
    }
    
    fun setDeckEffect(isDeckA: Boolean, effect: String) {
        val state = if (isDeckA) deckAState else deckBState
        state.activeFx = effect
        state.reverb?.enabled = (effect == "Reverb" || effect == "Echo")
        if (effect == "Reverb") {
            state.reverb?.preset = android.media.audiofx.PresetReverb.PRESET_LARGEHALL
        } else if (effect == "Echo") {
            state.reverb?.preset = android.media.audiofx.PresetReverb.PRESET_STONEROOM
        }
        
        state.eq?.let { eq ->
            if (eq.numberOfBands >= 5) {
                val min = eq.bandLevelRange[0]
                val max = eq.bandLevelRange[1]
                when (effect) {
                    "Filter", "Band Pass" -> {
                        eq.setBandLevel(0.toShort(), min)
                        eq.setBandLevel(1.toShort(), min)
                        eq.setBandLevel(2.toShort(), max)
                        eq.setBandLevel(3.toShort(), min)
                        eq.setBandLevel(4.toShort(), min)
                    }
                    "Flanger", "Phaser" -> {
                        eq.setBandLevel(0.toShort(), max)
                        eq.setBandLevel(1.toShort(), max)
                        eq.setBandLevel(2.toShort(), min)
                        eq.setBandLevel(3.toShort(), max)
                        eq.setBandLevel(4.toShort(), max)
                    }
                    "Gate" -> {
                        eq.setBandLevel(0.toShort(), min)
                        eq.setBandLevel(1.toShort(), min)
                        eq.setBandLevel(2.toShort(), min)
                        eq.setBandLevel(3.toShort(), max)
                        eq.setBandLevel(4.toShort(), max)
                    }
                    else -> {
                        val calculateLevel = { value: Float -> 
                            if (value < 1f) {
                                (min * (1f - value)).toInt().toShort()
                            } else {
                                (max * (value - 1f)).toInt().toShort()
                            }
                        }
                        eq.setBandLevel(0.toShort(), calculateLevel(state.low))
                        eq.setBandLevel(1.toShort(), calculateLevel(state.low))
                        eq.setBandLevel(2.toShort(), calculateLevel(state.mid))
                        eq.setBandLevel(3.toShort(), calculateLevel(state.high))
                        eq.setBandLevel(4.toShort(), calculateLevel(state.high))
                    }
                }
            }
        }
    }"""

content = content.replace(old_eq, new_eq)

with open('app/src/main/java/com/example/ui/viewmodel/DiskManViewModel.kt', 'w') as f:
    f.write(content)

