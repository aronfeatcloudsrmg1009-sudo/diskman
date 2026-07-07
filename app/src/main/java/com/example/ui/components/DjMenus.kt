package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.example.ui.viewmodel.DiskManViewModel

@Composable
fun DjMenuOverlay(
    activeMenu: String,
    isDeckA: Boolean,
    viewModel: DiskManViewModel,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { } } // Intercept clicks
            .background(Color.Black.copy(alpha = 0.7f)), // Dim background
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .wrapContentHeight()
                .background(Color(0xFF111111), RoundedCornerShape(12.dp))
                .border(1.dp, Color(0xFF333333), RoundedCornerShape(12.dp))
                .padding(16.dp)
        ) {
            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(activeMenu, color = Color.White, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    IconButton(onClick = onClose, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.Gray)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                
                when (activeMenu) {
                    "FX" -> FxMenu(isDeckA, viewModel)
                    "LOOP" -> LoopMenu(isDeckA, viewModel)
                    "EQ" -> EqMenu(isDeckA, viewModel)
                    "HOT\nCUES", "HOT CUES" -> HotCueMenu(isDeckA, viewModel)
                    "SAMPLER" -> SamplerMenu(viewModel)
                }
            }
        }
    }
}

@Composable
fun FxMenu(isDeckA: Boolean, viewModel: DiskManViewModel) {
    val effects = listOf("None", "Reverb", "Filter", "Echo", "Flanger", "Phaser", "Gate", "Band Pass")
    val state = if (isDeckA) viewModel.deckAState else viewModel.deckBState
    
    // In Compose we would observe state, but for simplicity we'll just read and update immediately if we don't have StateFlows for these
    // Actually, to make UI reactive, we would need StateFlows for deck states. Since we didn't add them, we just use mutableState inside composable that syncs.
    var currentFx by remember { mutableStateOf(state.activeFx ?: "None") }
    
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        effects.chunked(2).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { fx ->
                    val isActive = currentFx == fx
                    Button(
                        onClick = { 
                            currentFx = fx
                            viewModel.setDeckEffect(isDeckA, if (fx == "None") "" else fx)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = if (isActive) Color(0xFF00AAFF) else Color(0xFF222222)),
                        modifier = Modifier.weight(1f).height(56.dp),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(fx, color = Color.White, fontSize = 14.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun LoopMenu(isDeckA: Boolean, viewModel: DiskManViewModel) {
    val beats = listOf(8f, 4f, 2f, 1f, 0.5f, 0.25f, 0.125f)
    val labels = listOf("8", "4", "2", "1", "1/2", "1/4", "1/8")
    
    val state = if (isDeckA) viewModel.deckAState else viewModel.deckBState
    var activeLoop by remember { mutableStateOf(state.activeLoopBeats) }
    
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (i in 0..3) {
                val isActive = activeLoop == beats[i]
                Button(
                    onClick = { 
                        activeLoop = if (isActive) null else beats[i]
                        viewModel.toggleDeckLoop(isDeckA, beats[i])
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = if (isActive) Color(0xFF00CC66) else Color(0xFF222222)),
                    modifier = Modifier.weight(1f).height(56.dp),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(labels[i], color = Color.White, fontSize = 14.sp)
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (i in 4..6) {
                val isActive = activeLoop == beats[i]
                Button(
                    onClick = { 
                        activeLoop = if (isActive) null else beats[i]
                        viewModel.toggleDeckLoop(isDeckA, beats[i])
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = if (isActive) Color(0xFF00CC66) else Color(0xFF222222)),
                    modifier = Modifier.weight(1f).height(56.dp),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(labels[i], color = Color.White, fontSize = 14.sp)
                }
            }
            // IN/OUT placeholder
            Button(
                onClick = { },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF222222)),
                modifier = Modifier.weight(1f).height(56.dp),
                shape = RoundedCornerShape(4.dp)
            ) {
                Text("IN/OUT", color = Color.White, fontSize = 14.sp)
            }
        }
    }
}

@Composable
fun EqMenu(isDeckA: Boolean, viewModel: DiskManViewModel) {
    val state = if (isDeckA) viewModel.deckAState else viewModel.deckBState
    var low by remember { mutableFloatStateOf(state.low) }
    var mid by remember { mutableFloatStateOf(state.mid) }
    var high by remember { mutableFloatStateOf(state.high) }
    var gain by remember { mutableFloatStateOf(state.gain) }
    
    val updateEq = {
        viewModel.setDeckEq(isDeckA, low, mid, high, gain)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EqSlider("HIGH", high) { high = it; updateEq() }
        EqSlider("MID", mid) { mid = it; updateEq() }
        EqSlider("LOW", low) { low = it; updateEq() }
        EqSlider("GAIN", gain) { gain = it; updateEq() }
    }
}

@Composable
fun EqSlider(label: String, value: Float, onValueChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.Gray, fontSize = 14.sp, modifier = Modifier.width(40.dp))
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0f..2f,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun HotCueMenu(isDeckA: Boolean, viewModel: DiskManViewModel) {
    val state = if (isDeckA) viewModel.deckAState else viewModel.deckBState
    
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (row in 0..1) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (col in 0..3) {
                    val index = row * 4 + col
                    val isSet = state.hotCues.containsKey(index)
                    Button(
                        onClick = { viewModel.setDeckHotCue(isDeckA, index) },
                        colors = ButtonDefaults.buttonColors(containerColor = if (isSet) Color(0xFFFFCC00) else Color(0xFF222222)),
                        modifier = Modifier.weight(1f).height(56.dp),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text("${index + 1}", color = if (isSet) Color.Black else Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun SamplerMenu(viewModel: DiskManViewModel) {
    val labels = listOf("Kick", "Snare", "Hihat", "Tom", "Crash", "Clap", "Perc", "Vocal", "FX1", "FX2", "Bass", "Synth")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (row in 0..2) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (col in 0..3) {
                    val index = row * 4 + col
                    Button(
                        onClick = { viewModel.playSample(index) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF9900FF)),
                        modifier = Modifier.weight(1f).height(56.dp),
                        shape = RoundedCornerShape(4.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text(labels[index], color = Color.White, fontSize = 14.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}
