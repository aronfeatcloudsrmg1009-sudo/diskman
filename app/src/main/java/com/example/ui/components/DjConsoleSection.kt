package com.example.ui.components
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.viewmodel.DiskManViewModel
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import coil.compose.AsyncImage

@Composable
fun DjConsoleSection(viewModel: DiskManViewModel) {
    val songs by viewModel.songs.collectAsState()
    val studioSongsIds by viewModel.studioSongs.collectAsState()
    val studioSongs = remember(songs, studioSongsIds) {
        songs.filter { it.id in studioSongsIds }
    }
    
    val deckA_Song by viewModel.deckA_Song.collectAsState()
    val deckB_Song by viewModel.deckB_Song.collectAsState()
    val bpmA by viewModel.bpmA.collectAsState()
    val bpmB by viewModel.bpmB.collectAsState()
    val crossfader by viewModel.crossfader.collectAsState()
    val isAutoMixing by viewModel.isAutoMixing.collectAsState()
    val isDeckAPlaying by viewModel.isDeckAPlaying.collectAsState()
    val isDeckBPlaying by viewModel.isDeckBPlaying.collectAsState()

    val deckA_Progress by viewModel.deckA_Progress.collectAsState()
    val deckB_Progress by viewModel.deckB_Progress.collectAsState()

    var showDeckA_Drop by remember { mutableStateOf(false) }
    var showDeckB_Drop by remember { mutableStateOf(false) }

    val channelAVol by viewModel.channelAVol.collectAsState()
    val channelBVol by viewModel.channelBVol.collectAsState()
    var activeMenuA by remember { mutableStateOf<String?>(null) }
    var activeMenuB by remember { mutableStateOf<String?>(null) }
    val pitchA by viewModel.deckA_Pitch.collectAsState()
    val pitchB by viewModel.deckB_Pitch.collectAsState()

    val systemGain by viewModel.systemGain.collectAsState()

    // Colors matching the original theme with new accents
    val bgDark = Color(0xFF141414)
    val accentA = Color(0xFFFF9800) // Orange for A
    val accentB = Color(0xFFFFFFFF) // White/Blue for B
    val sidebarBg = Color(0xFF1B1B1B)

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0A))
            .padding(12.dp)
    ) {
        // --- 1. TOP PANEL: Waveforms and Info ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Deck A BPM
            Column(
                modifier = Modifier
                    .width(60.dp)
                    .fillMaxHeight()
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            viewModel.updateDeckBpm(true, (bpmA - dragAmount.y).toInt())
                        }
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(text = "$bpmA", color = accentA, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                Text("BPM", color = Color.Gray, fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                Spacer(modifier = Modifier.height(2.dp))
                Box(modifier = Modifier.border(1.dp, Color.DarkGray, RoundedCornerShape(2.dp)).padding(horizontal = 4.dp, vertical = 2.dp)) {
                   Text("PITCH", color = Color.Gray, fontSize = 6.sp, fontFamily = FontFamily.Monospace) 
                }
            }
            
            Spacer(modifier = Modifier.width(8.dp))
            
            // Deck A Title & Time
            Column(modifier = Modifier.weight(0.2f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val keyA = deckA_Song?.musicalKey ?: "C"
                    Box(modifier = Modifier.defaultMinSize(minWidth = 16.dp).background(accentA, RoundedCornerShape(4.dp)).padding(horizontal=2.dp), contentAlignment = Alignment.Center) {
                        Text(keyA, color = Color.Black, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = deckA_Song?.title ?: "No Track", color = accentA, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val durationA = deckA_Song?.durationSec ?: 0
                val progressA = deckA_Progress * durationA
                val remainingA = durationA - progressA
                val minA = (remainingA / 60).toInt()
                val secA = (remainingA % 60).toInt()
                Text(text = "-%02d:%02d".format(minA, secA), color = accentA.copy(alpha=0.7f), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
            }

            // Global Waveform Center
            Box(
                modifier = Modifier
                    .weight(0.4f)
                    .fillMaxHeight()
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                // Play placeholder waveform
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    
                    // Simple simulated multi-color wave based on songs
                    val steps = 100
                    val stepW = w / steps
                    
                    // Draw base wave
                    for(i in 0..steps) {
                        val amplitude = (Math.random() * h * 0.8).toFloat()
                        // Highlight area between Deck A and Deck B heads
                        val isBetween = i >= (deckA_Progress * steps).toInt() && i <= ((1f-deckB_Progress) * steps).toInt()
                        val color = if (isBetween) Color(0xFFFF5500) else Color(0xFF00BFFF)
                        drawLine(
                            color = color.copy(alpha = 0.5f),
                            start = Offset(i * stepW, h/2 - amplitude/2),
                            end = Offset(i * stepW, h/2 + amplitude/2),
                            strokeWidth = stepW * 0.8f
                        )
                    }
                    
                    // Left Playhead (Deck A)
                    val playheadAX = deckA_Progress * w
                    drawLine(color = accentA, start = Offset(playheadAX, 0f), end = Offset(playheadAX, h), strokeWidth = 2f)
                    drawCircle(color = accentA, radius = 4f, center = Offset(playheadAX, 0f))
                    
                    // Right Playhead (Deck B going backwards or forward depending on visual style)
                    // Let's make deck B visually move from right to left or just left to right too
                    val playheadBX = deckB_Progress * w
                    drawLine(color = accentB, start = Offset(playheadBX, 0f), end = Offset(playheadBX, h), strokeWidth = 2f)
                    drawCircle(color = accentB, radius = 4f, center = Offset(playheadBX, h))
                }
                
                // SALIR Button overlapping top center
                Button(
                    onClick = { viewModel.setSection("Player") },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E3A8A)),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                    modifier = Modifier.height(28.dp).align(Alignment.TopCenter).offset(y = (-4).dp)
                ) {
                    Text("SALIR", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Deck B Title & Time
            Column(modifier = Modifier.weight(0.2f), horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = deckB_Song?.title ?: "No Track", color = accentB, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(modifier = Modifier.width(6.dp))
                    val keyB = deckB_Song?.musicalKey ?: "Am"
                    Box(modifier = Modifier.defaultMinSize(minWidth = 16.dp).background(accentB, RoundedCornerShape(4.dp)).padding(horizontal=2.dp), contentAlignment = Alignment.Center) {
                        Text(keyB, color = Color.Black, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
                val durationB = deckB_Song?.durationSec ?: 0
                val progressB = deckB_Progress * durationB
                val remainingB = durationB - progressB
                val minB = (remainingB / 60).toInt()
                val secB = (remainingB % 60).toInt()
                Text(text = "-%02d:%02d".format(minB, secB), color = accentB.copy(alpha=0.7f), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
            }
            
            Spacer(modifier = Modifier.width(8.dp))

            // Deck B BPM
            Column(
                modifier = Modifier
                    .width(60.dp)
                    .fillMaxHeight()
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            viewModel.updateDeckBpm(false, (bpmB - dragAmount.y).toInt())
                        }
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(text = "$bpmB", color = accentB, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                Text("BPM", color = Color.Gray, fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                Spacer(modifier = Modifier.height(2.dp))
                Box(modifier = Modifier.border(1.dp, Color.DarkGray, RoundedCornerShape(2.dp)).padding(horizontal = 4.dp, vertical = 2.dp)) {
                   Text("PITCH", color = Color.Gray, fontSize = 6.sp, fontFamily = FontFamily.Monospace) 
                }
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))

        // --- 2. MAIN AREA (Decks and Mixer) ---
        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Deck A
            DeckContainer(
                modifier = Modifier.weight(1f),
                activeMenu = activeMenuA,
                onCloseMenu = { activeMenuA = null },
                viewModel = viewModel,
                song = deckA_Song,
                isPlaying = isDeckAPlaying,
                progress = deckA_Progress,
                accentColor = accentA,
                onPlayPause = { viewModel.toggleDeckAPlay() },
                onSeek = { viewModel.seekDeck(true, it) },
                pitch = pitchA,
                onMenuSelected = { activeMenuA = it },
                onPitchChange = { viewModel.setDeckPitch(true, it) },
                isLeft = true
            )
            
            // Central Mixer
            MixerCentralArea(
                modifier = Modifier.width(160.dp).fillMaxHeight(),
                volA = channelAVol,
                volB = channelBVol,
                onVolAChange = { viewModel.setChannelVolume(true, it) },
                onVolBChange = { viewModel.setChannelVolume(false, it) },
                onLoadA = { showDeckA_Drop = true },
                onLoadB = { showDeckB_Drop = true },
                accentA = accentA,
                accentB = accentB,
                onSync = { viewModel.triggerAutoMix() }
            )
            
            // Deck B
            DeckContainer(
                modifier = Modifier.weight(1f),
                activeMenu = activeMenuB,
                onCloseMenu = { activeMenuB = null },
                viewModel = viewModel,
                song = deckB_Song,
                isPlaying = isDeckBPlaying,
                progress = deckB_Progress,
                accentColor = accentB,
                onPlayPause = { viewModel.toggleDeckBPlay() },
                onSeek = { viewModel.seekDeck(false, it) },
                pitch = pitchB,
                onMenuSelected = { activeMenuB = it },
                onPitchChange = { viewModel.setDeckPitch(false, it) },
                isLeft = false
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // --- 3. BOTTOM PANEL (Transport & Crossfader) ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Transport A
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(48.dp).background(accentA.copy(alpha=0.15f), RoundedCornerShape(8.dp)).clickable { viewModel.toggleDeckAPlay() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(imageVector = if(isDeckAPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = "Play A", tint = accentA, modifier = Modifier.size(32.dp))
                }
                Spacer(modifier = Modifier.width(16.dp))
                TransportButton(text = "SET", color = accentA)
                Spacer(modifier = Modifier.width(8.dp))
                TransportButton(text = "RESET", color = Color.Gray)
                Spacer(modifier = Modifier.width(8.dp))
                TransportButton(text = "SAMPLER", color = Color.Gray, onClick = { activeMenuA = "SAMPLER" })
            }
            
            // Crossfader
            Column(
                modifier = Modifier.weight(1f).padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("FADE", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                Spacer(modifier = Modifier.height(4.dp))
                Slider(
                    value = crossfader,
                    onValueChange = { viewModel.setCrossfader(it) },
                    colors = SliderDefaults.colors(
                        activeTrackColor = Color.DarkGray,
                        inactiveTrackColor = Color.DarkGray,
                        thumbColor = Color.LightGray
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            
            // Transport B
            Row(verticalAlignment = Alignment.CenterVertically) {
                TransportButton(text = "SAMPLER", color = Color.Gray, onClick = { activeMenuB = "SAMPLER" })
                Spacer(modifier = Modifier.width(8.dp))
                TransportButton(text = "RESET", color = Color.Gray)
                Spacer(modifier = Modifier.width(8.dp))
                TransportButton(text = "SET", color = accentB)
                Spacer(modifier = Modifier.width(16.dp))
                Box(
                    modifier = Modifier.size(48.dp).background(accentB.copy(alpha=0.15f), RoundedCornerShape(8.dp)).clickable { viewModel.toggleDeckBPlay() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(imageVector = if(isDeckBPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = "Play B", tint = accentB, modifier = Modifier.size(32.dp))
                }
            }
        }
        
        // Popups for Loading Tracks
        if (showDeckA_Drop || showDeckB_Drop) {
            val isA = showDeckA_Drop
            DropdownMenu(
                expanded = true,
                onDismissRequest = { 
                    if(isA) showDeckA_Drop = false else showDeckB_Drop = false 
                },
                modifier = Modifier.background(Color(0xFF0D0D0D))
            ) {
                if (studioSongs.isEmpty()) {
                    DropdownMenuItem(text = { Text("VACÍO (Añade a lista 'Studio')", color = Color.Gray, fontSize = 11.sp) }, onClick = { showDeckA_Drop = false; showDeckB_Drop = false })
                }
                studioSongs.forEach { song ->
                    DropdownMenuItem(
                        text = { Text(song.title, color = Color.White, fontSize = 11.sp) },
                        onClick = {
                            viewModel.selectDeckSong(isDeckA = isA, song)
                            showDeckA_Drop = false
                            showDeckB_Drop = false
                        }
                    )
                }
            }
        }
    }
}
}

@Composable
fun TransportButton(text: String, color: Color, onClick: () -> Unit = {}) {
    Box(
        modifier = Modifier
            .height(36.dp)
            .width(60.dp)
            .border(1.dp, Color(0xFF333333), RoundedCornerShape(4.dp))
            .background(Color(0xFF1E1E1E), RoundedCornerShape(4.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = color, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
    }
}

@Composable
fun DeckContainer(
    modifier: Modifier,
    activeMenu: String?,
    viewModel: DiskManViewModel,
    onCloseMenu: () -> Unit,
    song: com.example.data.database.SongEntity?,
    isPlaying: Boolean,
    progress: Float,
    pitch: Float,
    accentColor: Color,
    onPlayPause: () -> Unit,
    onSeek: (Float) -> Unit,
    onMenuSelected: (String) -> Unit,
    onPitchChange: (Float) -> Unit,
    isLeft: Boolean
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (isLeft) {
            SidebarControls(onMenuSelected)
            Spacer(modifier = Modifier.width(8.dp))
        } else {
            // Pitch fader on the left for Deck B or right? DJ standard is outer edges usually.
            // Let's put pitch fader on the outer edge for both.
            // Deck B outer edge is the right side.
        }
        
        if (isLeft) {
            // Deck A: Outer edge is Left, so pitch fader here?
            PitchFader(pitch, onPitchChange)
            Spacer(modifier = Modifier.width(8.dp))
        }

        Box(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier.aspectRatio(1f).padding(36.dp),
                contentAlignment = Alignment.Center
            ) {
                InteractiveVinylDisc(
                    song = song,
                    isPlaying = isPlaying,
                    progress = progress,
                    accentColor = accentColor,
                    onSeek = onSeek
                )
                
                // Stylized Tonearm
                Tonearm(
                    isPlaying = isPlaying, 
                    progress = progress, 
                    isLeft = isLeft,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (activeMenu != null) {
                DjMenuOverlay(
                    activeMenu = activeMenu,
                    isDeckA = isLeft,
                    viewModel = viewModel,
                    onClose = onCloseMenu
                )
            }
        }
        
        if (!isLeft) {
            Spacer(modifier = Modifier.width(8.dp))
            PitchFader(pitch, onPitchChange)
        }

        if (!isLeft) {
            Spacer(modifier = Modifier.width(8.dp))
            SidebarControls(onMenuSelected)
        }
    }
}

@Composable
fun PitchFader(value: Float, onValueChange: (Float) -> Unit) {
    // A vertical slider 
    // Compose doesn't have a vertical slider by default, but we can rotate it
    Box(
        modifier = Modifier.width(30.dp).fillMaxHeight(0.6f),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
            Text("TEMPO", color = Color.Gray, fontSize = 6.sp, fontWeight = FontWeight.Bold)
            BoxWithConstraints(modifier = Modifier.weight(1f).padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                val h = maxHeight
                Slider(
                    value = value,
                    onValueChange = onValueChange,
                    valueRange = 0.5f..1.5f,
                    modifier = Modifier
                        .requiredWidth(h)
                        .graphicsLayer {
                            rotationZ = -90f
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin.Center
                        }
                )
            }
            Text(String.format("%.1f%%", (value - 1f) * 100f), color = Color.Gray, fontSize = 6.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun SidebarControls(onMenuSelected: (String) -> Unit) {
    Column(
        modifier = Modifier
            .width(44.dp)
            .fillMaxHeight(),
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        val items = listOf("FX", "LOOP", "EQ", "HOT\nCUES")
        items.forEach { item ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 4.dp)
                    .border(1.dp, Color(0xFF333333), RoundedCornerShape(4.dp))
                    .background(Color(0xFF1A1A1A), RoundedCornerShape(4.dp))
                    .clickable { onMenuSelected(item) },
                contentAlignment = Alignment.Center
            ) {
                Text(item, color = Color.Gray, fontSize = 8.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
fun InteractiveVinylDisc(
    song: com.example.data.database.SongEntity?,
    isPlaying: Boolean,
    progress: Float,
    accentColor: Color,
    onSeek: (Float) -> Unit
) {
    val plateRotation = if (isPlaying) {
        val infiniteTransition = rememberInfiniteTransition(label = "deck")
        val rot by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(2200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "rot"
        )
        rot
    } else {
        0f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(CircleShape)
            .background(Color.Black)
            .border(2.dp, Color(0xFF333333), CircleShape)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val center = size.width / 2f
                    val dx = change.position.x - center
                    val dy = change.position.y - center
                    val angleRad = atan2(dy, dx)
                    val angleDeg = (angleRad * 180f / PI).toFloat()
                    var normalAngle = angleDeg + 90f
                    if (normalAngle < 0f) normalAngle += 360f
                    val finalProgress = normalAngle / 360f
                    onSeek(finalProgress)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Record grooves and base
        Canvas(modifier = Modifier.fillMaxSize().rotate(plateRotation)) {
            val radius = size.width / 2f
            
            // Grooves
            for (i in 1..20) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.05f),
                    radius = radius * (1f - (i * 0.04f)),
                    style = Stroke(width = 1f)
                )
            }
        }
        
        // Full Disc Album Art Overlay (like edjing)
        if (song?.coverArtUrl != null) {
            AsyncImage(
                model = song.coverArtUrl,
                contentDescription = "Cover Art",
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .rotate(plateRotation)
            )
            
            // Darken it slightly to still see it's a vinyl
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.15f), CircleShape))
        }

        // Reflection highlight
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.width / 2f
            val grad = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.15f), Color.Transparent),
                center = Offset(size.width/2.5f, size.height/4f),
                radius = radius
            )
            drawCircle(brush = grad, radius = radius)
        }

        // Center vinyl label / hole
        Box(
            modifier = Modifier
                .fillMaxSize(0.35f)
                .background(Color(0xFF222222), CircleShape)
                .border(2.dp, accentColor, CircleShape)
                .rotate(plateRotation),
            contentAlignment = Alignment.Center
        ) {
            Text("DISKMAN", color = Color.White.copy(alpha=0.5f), fontSize = 8.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.rotate(-90f))
            Box(modifier = Modifier.size(8.dp).background(Color.DarkGray, CircleShape))
        }
        
        // Position indicator dot (Red/Green light acting as stylus tracking)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width/2, size.height/2)
            val r = (size.width/2) * 0.85f
            val angle = (progress * 360f - 90f) * (PI / 180f)
            val cx = center.x + r * cos(angle).toFloat()
            val cy = center.y + r * sin(angle).toFloat()
            
            drawCircle(color = accentColor, radius = 6.dp.toPx(), center = Offset(cx, cy))
        }
    }
}

@Composable
fun Tonearm(isPlaying: Boolean, progress: Float, isLeft: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        
        // Base coordinate (anchored to top outer corner)
        val baseX = if (isLeft) w * 0.95f else w * 0.05f
        val baseY = h * 0.15f
        
        // Tonearm rotation based on progress
        val startAngle = if (isLeft) 20f else -20f
        val endAngle = if (isLeft) 45f else -45f
        val currentAngle = startAngle + (endAngle - startAngle) * progress
        
        rotate(degrees = currentAngle, pivot = Offset(baseX, baseY)) {
            // Draw Arm
            val armLength = w * 0.5f
            val endX = baseX + (if(isLeft) -1f else 1f) * armLength * 0.3f
            val endY = baseY + armLength * 0.9f
            
            drawLine(
                color = Color(0xFF666666),
                start = Offset(baseX, baseY),
                end = Offset(endX, endY),
                strokeWidth = 12f,
                cap = StrokeCap.Round
            )
            
            // Draw Cartridge/Stylus
            drawRect(
                color = Color(0xFF333333),
                topLeft = Offset(endX - 10f, endY - 5f),
                size = Size(20f, 40f)
            )
            
            // Stylus tip
            val tipX = endX
            val tipY = endY + 35f
            drawCircle(
                color = if(isPlaying) Color.Red else Color.DarkGray,
                radius = 4f,
                center = Offset(tipX, tipY)
            )
        }
        
        // Pivot base drawing over it
        drawCircle(color = Color(0xFF1A1A1A), radius = 24f, center = Offset(baseX, baseY))
        drawCircle(color = Color(0xFF0D0D0D), radius = 16f, center = Offset(baseX, baseY))
        drawCircle(color = Color.LightGray.copy(alpha=0.3f), radius = 8f, center = Offset(baseX, baseY))
    }
}

@Composable
fun MixerCentralArea(
    modifier: Modifier,
    volA: Float,
    volB: Float,
    onVolAChange: (Float) -> Unit,
    onVolBChange: (Float) -> Unit,
    onLoadA: () -> Unit,
    onLoadB: () -> Unit,
    accentA: Color,
    accentB: Color,
    onSync: () -> Unit
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Load Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            LoadButton(color = accentA, onClick = onLoadA)
            LoadButton(color = accentB, onClick = onLoadB)
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Vol Faders
        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            VolFader(valA = volA, onVolChange = onVolAChange, color = accentA)
            VolFader(valA = volB, onVolChange = onVolBChange, color = accentB)
        }
        
        Spacer(modifier = Modifier.height(12.dp))
        
        // SYNC Button
        Button(
            onClick = onSync,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E1E1E)),
            shape = RoundedCornerShape(4.dp),
            modifier = Modifier.fillMaxWidth().height(24.dp),
            contentPadding = PaddingValues(0.dp)
        ) {
            Text("SYNC", color = Color.Gray, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
fun LoadButton(color: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .border(2.dp, color, CircleShape)
            .background(Color(0xFF141414), CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = Icons.Default.MusicNote, contentDescription = "Load", tint = color, modifier = Modifier.size(24.dp))
        Icon(imageVector = Icons.Default.Add, contentDescription = "+", tint = Color.White, modifier = Modifier.size(12.dp).offset(x = 8.dp, y = (-8).dp))
    }
}

@Composable
fun VolFader(valA: Float, onVolChange: (Float) -> Unit, color: Color) {
    Column(
        modifier = Modifier.fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .width(40.dp)
                .weight(1f)
                .background(Color(0xFF1A1A1A), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            val h = maxHeight
            // Track markings
            Column(modifier = Modifier.fillMaxHeight().padding(vertical = 16.dp), verticalArrangement = Arrangement.SpaceBetween) {
                repeat(7) {
                    Box(modifier = Modifier.width(16.dp).height(2.dp).background(Color(0xFF333333)))
                }
            }
            // Vertical slider
            Slider(
                value = valA,
                onValueChange = onVolChange,
                modifier = Modifier
                    .requiredWidth(h)
                    .graphicsLayer {
                        rotationZ = 270f
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin.Center
                    },
                colors = SliderDefaults.colors(
                    activeTrackColor = color,
                    inactiveTrackColor = Color.DarkGray,
                    thumbColor = Color.LightGray
                )
            )
        }
    }
}

@Composable
fun CueButton(color: Color) {
    var active by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .height(36.dp)
            .width(60.dp)
            .border(1.dp, if(active) color else Color(0xFF333333), RoundedCornerShape(4.dp))
            .background(Color(0xFF1A1A1A), RoundedCornerShape(4.dp))
            .clickable { active = !active },
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = Icons.Default.Headphones, contentDescription = "Cue", tint = if(active) color else Color.Gray, modifier = Modifier.size(20.dp))
    }
}
