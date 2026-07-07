package com.example.ui.viewmodel

import android.media.audiofx.Equalizer
import android.media.audiofx.PresetReverb
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshots.SnapshotStateMap

data class DjDeckState(
    var low: Float = 1f,
    var mid: Float = 1f,
    var high: Float = 1f,
    var gain: Float = 1f,
    var pitch: Float = 1f, // speed
    var activeFx: String? = null,
    var activeLoopBeats: Float? = null,
    var loopStartMs: Int = -1,
    var hotCues: SnapshotStateMap<Int, Int> = mutableStateMapOf(),
    var eq: Equalizer? = null,
    var reverb: PresetReverb? = null
)
