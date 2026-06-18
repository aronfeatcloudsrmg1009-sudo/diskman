package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.viewmodel.DiskManViewModel
import kotlin.math.max
import kotlin.math.min

@Composable
fun StudioSection(viewModel: DiskManViewModel) {
    var selectedTab by remember { mutableStateOf("STEM") } // "STEM", "LAUNCHPAD", "EFFECTS"

    val studioSong by viewModel.studioSong.collectAsState()
    val isStudioPlaying by viewModel.isStudioPlaying.collectAsState()
    val songs by viewModel.songs.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val studioSongsIds by viewModel.studioSongs.collectAsState()
    val studioSongs = remember(songs, studioSongsIds) {
        songs.filter { it.id in studioSongsIds }
    }
    var showTrackDrop by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF030303))
    ) {
        StarParticlesBackground()

        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left text
                Text(
                    text = "STUDIO",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    modifier = Modifier.width(90.dp)
                )
                
                // Track Info (Centered)
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val sTitle = studioSong?.title ?: "Sin Pista"
                        val sArtist = studioSong?.artist ?: "Desconocido"
                        val displayTitle = if (sTitle.length > 20) sTitle.substring(0, 17) + "..." else sTitle
                        Text(
                            text = displayTitle.uppercase(),
                            color = Color(0xFFCCCCCC),
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium
                        )
                        val displayArtist = if (sArtist.length > 20) sArtist.substring(0, 17) + "..." else sArtist
                        Text(
                            text = displayArtist.uppercase(),
                            color = Color(0xFF555555),
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Box {
                        IconButton(onClick = { showTrackDrop = true }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Load Track", tint = Color.Gray, modifier = Modifier.size(16.dp))
                        }
                        DropdownMenu(
                            expanded = showTrackDrop,
                            onDismissRequest = { showTrackDrop = false },
                            modifier = Modifier.background(Color(0xFF0D0D0D))
                        ) {
                            if (studioSongs.isEmpty()) {
                                DropdownMenuItem(
                                    text = { Text("VACÍO (Añade a la lista 'Studio')", color = Color.Gray, fontSize = 11.sp) },
                                    onClick = { showTrackDrop = false }
                                )
                            }
                            studioSongs.forEach { song ->
                                DropdownMenuItem(
                                    text = { Text(song.title, color = Color.White, fontSize = 11.sp) },
                                    onClick = {
                                        viewModel.setStudioSong(song)
                                        showTrackDrop = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Close button
                Box(modifier = Modifier.width(90.dp), contentAlignment = Alignment.CenterEnd) {
                    IconButton(
                        onClick = { viewModel.setSection("Player") },
                        modifier = Modifier
                            .size(36.dp)
                            .background(Color.White.copy(alpha = 0.1f), CircleShape)
                    ) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                StemPlayerTab(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun StarParticlesBackground() {
    val random = remember { java.util.Random(42) }
    val stars = remember {
        List(1500) {
            Offset(random.nextFloat(), random.nextFloat())
        }
    }

    val infiniteTransition = rememberInfiniteTransition()
    val time by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(tween(20000, easing = LinearEasing), repeatMode = RepeatMode.Reverse)
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        stars.forEachIndexed { index, pos ->
            val actualX = pos.x * w
            val actualY = pos.y * h

            // Faster hue and more color variance
            val hue = (time * 0.5f + index * 20f) % 360f
            val saturation = 0.5f + (kotlin.math.sin(index.toFloat()) * 0.5f + 0.5f).toFloat() * 0.5f
            val color = androidx.compose.ui.graphics.Color.hsv(hue, saturation, 1f)

            // Blink frequency variance
            val speed = 0.05f + (index % 10) * 0.02f
            val alphaRaw = (kotlin.math.sin(time * speed + index * 13.5f) * 0.5f + 0.5f).toFloat()
            val alpha = (alphaRaw * alphaRaw * 0.8f).coerceIn(0f, 1f)

            // Very small points
            val radius = if (index % 20 == 0) 2.dp.toPx() else 1.dp.toPx()

            drawCircle(
                color = color.copy(alpha = alpha),
                radius = radius,
                center = Offset(actualX, actualY)
            )
            
            if (index % 20 == 0) {
                // Subtle glow for the slightly larger stars
                drawCircle(
                    color = color.copy(alpha = alpha * 0.3f),
                    radius = radius * 3f,
                    center = Offset(actualX, actualY)
                )
            }
        }
    }
}

@Composable
fun StudioTabItem(title: String, isSelected: Boolean, onClick: () -> Unit) {
    Text(
        text = title,
        color = if (isSelected) Color.White else Color.Gray,
        fontSize = 11.sp,
        fontFamily = FontFamily.Monospace,
        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
        letterSpacing = 1.sp,
        modifier = Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick
        )
    )
}

@Composable
fun StemPlayerTab(viewModel: DiskManViewModel) {
    val isStudioPlaying by viewModel.isStudioPlaying.collectAsState()

    val vocalLevel by viewModel.stemVocal.collectAsState()
    val drumLevel by viewModel.stemDrum.collectAsState()
    val bassLevel by viewModel.stemBass.collectAsState()
    val instLevel by viewModel.stemInst.collectAsState()

    // Real AI processing state from Hybrid Demucs v4 (simulated when model missing)
    val isProcessing by viewModel.isSeparatingStems.collectAsState()
    val processingProgress by viewModel.separationProgress.collectAsState()

    // Make it ultra matte and minimalist
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
    ) {
        // Enclose the disk in a weight(1f) to naturally center it in the remaining space
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            // Circular Stem Pad (Ultra Matte Neumorphic)
            val infiniteTransition = rememberInfiniteTransition()
            val rotation by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(tween(10000, easing = LinearEasing))
            )

            Box(
                modifier = Modifier
                    .size(380.dp)
                    .background(Color(0xFF0A0A0A), CircleShape)
                    .shadow(elevation = 40.dp, shape = CircleShape, spotColor = Color(0xFFFF5500), ambientColor = Color(0xFF000000))
                    .border(2.dp, Color(0xFF333333), CircleShape)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF1E1E1E), Color(0xFF000000)),
                            radius = 600f
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                // Inner glowing rings
                if (isStudioPlaying) {
                    Box(modifier = Modifier.fillMaxSize().rotate(rotation)) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCircle(
                                brush = Brush.sweepGradient(
                                    colors = listOf(Color.Transparent, Color(0x33FF5500), Color.Transparent, Color(0x3300AAFF), Color.Transparent)
                                ),
                                radius = size.width / 2f
                            )
                        }
                    }
                }

                // Vinyl-like grooves
                for (i in 1..8) {
                    Box(
                        modifier = Modifier
                            .size(380.dp - (i * 30).dp)
                            .border(
                                0.5.dp,
                                Color(0xFF333333).copy(alpha = 0.2f),
                                CircleShape
                            )
                    )
                }
            if (isProcessing) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        progress = { processingProgress },
                        color = Color(0xFF555555),
                        trackColor = Color(0xFF222222),
                        modifier = Modifier.size(48.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "Separating Stems",
                        color = Color(0xFF888888),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp
                    )
                    Text(
                        "${(processingProgress * 100).toInt()}% • SPLEETER TFLITE",
                        color = Color(0xFF555555),
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            } else {
                // Diagonal Effects Layer
                Box(modifier = Modifier.fillMaxSize().rotate(45f)) {
                    // Top Left (Reverb)
                    EffectBar(
                        name = "reverb", color = Color(0xFF999999), 
                        modifier = Modifier.align(Alignment.CenterStart).padding(start = 24.dp).width(120.dp).height(30.dp),
                        isVertical = false, inverted = false
                    )
                    // Top Right (Delay)
                    EffectBar(
                        name = "delay", color = Color(0xFF999999), 
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = 24.dp).width(30.dp).height(120.dp),
                        isVertical = true, inverted = false
                    )
                    // Bottom Left (Distortion)
                    EffectBar(
                        name = "distort", color = Color(0xFF999999), 
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp).width(30.dp).height(120.dp),
                        isVertical = true, inverted = true
                    )
                    // Bottom Right (Flanger)
                    EffectBar(
                        name = "flanger", color = Color(0xFF999999), 
                        modifier = Modifier.align(Alignment.CenterEnd).padding(end = 24.dp).width(120.dp).height(30.dp),
                        isVertical = false, inverted = true
                    )
                }

                // Straight Stems Layer
                Box(modifier = Modifier.fillMaxSize()) {
                    // Top: Vocals (Warm Gold)
                    StemLightBar(
                        viewModel = viewModel,
                        color = Color(0xFFFFC67A),
                        level = vocalLevel,
                        onLevelChange = { viewModel.updateStem("vocal", it) },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 24.dp)
                            .width(40.dp)
                            .height(125.dp),
                        isVertical = true
                    )
                    Text("VOC", color = Color(0xFF555555), fontSize = 10.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.align(Alignment.TopCenter).padding(top = 155.dp))

                    // Bottom: Bass (Pink)
                    StemLightBar(
                        viewModel = viewModel,
                        color = Color(0xFFFFA8D6),
                        level = bassLevel,
                        onLevelChange = { viewModel.updateStem("bass", it) },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 24.dp)
                            .width(40.dp)
                            .height(125.dp),
                        isVertical = true,
                        inverted = true
                    )
                    Text("BASS", color = Color(0xFF555555), fontSize = 10.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 155.dp))

                    // Left: Drums (Blue)
                    StemLightBar(
                        viewModel = viewModel,
                        color = Color(0xFF7BC5FF),
                        level = drumLevel,
                        onLevelChange = { viewModel.updateStem("drum", it) },
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 24.dp)
                            .width(125.dp)
                            .height(40.dp),
                        isVertical = false
                    )
                    Text("DRUM", color = Color(0xFF555555), fontSize = 10.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.align(Alignment.CenterStart).padding(start = 155.dp).rotate(-90f))

                    // Right: Sample/Inst (Green)
                    StemLightBar(
                        viewModel = viewModel,
                        color = Color(0xFFB8F28B),
                        level = instLevel,
                        onLevelChange = { viewModel.updateStem("inst", it) },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 24.dp)
                            .width(125.dp)
                            .height(40.dp),
                        isVertical = false,
                        inverted = true
                    )
                    Text("INST", color = Color(0xFF555555), fontSize = 10.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 155.dp).rotate(90f))

                    // Center Depressed Button (Now functional play/pause)
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .align(Alignment.Center)
                            .shadow(elevation = 2.dp, shape = CircleShape, clip = false)
                            .background(Color(0xFF0A0A0A), CircleShape)
                            .border(1.5.dp, Color(0xFFFF5500).copy(alpha = 0.5f), CircleShape)
                            .background(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFF1A1A1A), Color(0xFF050505)),
                                    radius = 50f
                                ),
                                shape = CircleShape
                            )
                            .clickable { viewModel.toggleStudioPlayPause() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isStudioPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play/Pause Studio Component",
                            tint = Color(0xFFFF5500),
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }
        }
    }
        
    Spacer(modifier = Modifier.height(32.dp))
        
        // Launchpad Grid (moved from LaunchpadTab)
        val hapticActive by viewModel.isHapticActive.collectAsState()
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(0.65f)
                .padding(bottom = 16.dp)
                .aspectRatio(1f, matchHeightConstraintsFirst = false),
            contentAlignment = Alignment.Center
        ) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                contentPadding = PaddingValues(0.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(16) { index ->
                    LaunchpadKey(index = index, hapticActive = hapticActive, viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
fun EffectBar(
    name: String,
    color: Color,
    modifier: Modifier = Modifier,
    isVertical: Boolean = true,
    inverted: Boolean = false
) {
    var level by remember { mutableFloatStateOf(0f) }
    
    Box(
        modifier = modifier
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val drag = if (isVertical) {
                        if (inverted) dragAmount.y else -dragAmount.y
                    } else {
                        if (inverted) dragAmount.x else -dragAmount.x
                    }
                    val newLevel = max(0f, min(1f, level + (drag / 150f)))
                    level = newLevel
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val dotCount = 4
        val displayAlphas = List(dotCount) { index ->
            val nodeLevel = index / (dotCount - 1).toFloat()
            if (level >= nodeLevel - 0.1f) {
                if (level >= nodeLevel && level < (nodeLevel + 0.33f)) 1f else 0.4f
            } else 0.0f
        }
        val alphas = if (inverted) displayAlphas else displayAlphas.reversed()

        if (isVertical) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly, horizontalAlignment = Alignment.CenterHorizontally) {
                alphas.forEach { a ->
                    val size = if (a == 1f) 6.dp else if (a > 0f) 4.dp else 3.dp
                    Box(
                        modifier = Modifier
                            .size(size)
                            .shadow(elevation = if (a > 0f) 8.dp else 0.dp, spotColor = color, shape = CircleShape)
                            .background(if (a > 0f) color.copy(alpha = a) else Color(0xFF151515), CircleShape)
                    )
                }
            }
            Text(name, color = Color(0xFF2A2A2A), fontSize = 8.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.rotate(if (inverted) -90f else 90f))
        } else {
            Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                alphas.forEach { a ->
                    val size = if (a == 1f) 6.dp else if (a > 0f) 4.dp else 3.dp
                    Box(
                        modifier = Modifier
                            .size(size)
                            .shadow(elevation = if (a > 0f) 8.dp else 0.dp, spotColor = color, shape = CircleShape)
                            .background(if (a > 0f) color.copy(alpha = a) else Color(0xFF151515), CircleShape)
                    )
                }
            }
            Text(name, color = Color(0xFF2A2A2A), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
        }
    }
}

// Removed StemLabel entirely as requested

@Composable
fun StemLightBar(
    color: Color,
    level: Float,
    onLevelChange: (Float) -> Unit,
    viewModel: DiskManViewModel,
    modifier: Modifier = Modifier,
    isVertical: Boolean = true,
    inverted: Boolean = false
) {
    Box(
        modifier = modifier
            .pointerInput(Unit) {
                var lastVibeTime = 0L
                detectDragGestures { change, _ ->
                    change.consume()
                    val pos = if (isVertical) change.position.y else change.position.x
                    val size = if (isVertical) this.size.height else this.size.width
                    
                    val rawLevel = if (inverted) {
                        pos / size.toFloat()
                    } else {
                        1f - (pos / size.toFloat())
                    }
                    val newLevel = max(0f, min(1f, rawLevel))
                    onLevelChange(newLevel)
                    
                    val currentTime = System.currentTimeMillis()
                    val interval = (300 - (270 * newLevel)).toLong()
                    if (currentTime - lastVibeTime > interval) {
                        lastVibeTime = currentTime
                        val amplitude = (10 + 245 * newLevel).toInt()
                        viewModel.triggerHapticPulse(15, amplitude)
                    }
                }
            }
    ) {
        val dotCount = 5
        val displayAlphas = List(dotCount) { index ->
            val nodeLevel = index / (dotCount - 1).toFloat()
            if (level >= nodeLevel - 0.1f) {
                if (level >= nodeLevel && level < (nodeLevel + 0.2f)) 1f else 0.4f
            } else 0.0f // OFF dots disappear almost entirely
        }

        val alphas = if (inverted) displayAlphas else displayAlphas.reversed()

        if (isVertical) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly, horizontalAlignment = Alignment.CenterHorizontally) {
                alphas.forEach { a ->
                    val size = if (a == 1f) 8.dp else if (a > 0f) 5.dp else 4.dp
                    Box(
                        modifier = Modifier
                            .size(size)
                            .shadow(elevation = if (a > 0f) 16.dp else 0.dp, spotColor = color, shape = CircleShape)
                            .background(if (a > 0f) color.copy(alpha = a) else Color(0xFF1E1E1E), CircleShape)
                    )
                }
            }
        } else {
            Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                alphas.forEach { a ->
                    val size = if (a == 1f) 8.dp else if (a > 0f) 5.dp else 4.dp
                    Box(
                        modifier = Modifier
                            .size(size)
                            .shadow(elevation = if (a > 0f) 16.dp else 0.dp, spotColor = color, shape = CircleShape)
                            .background(if (a > 0f) color.copy(alpha = a) else Color(0xFF1E1E1E), CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
fun LaunchpadTab(viewModel: DiskManViewModel) {
    val hapticActive by viewModel.isHapticActive.collectAsState()
    
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        // Grid should occupy a square area that fits on screen
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(0.9f)
                .aspectRatio(1f, matchHeightConstraintsFirst = false),
            contentAlignment = Alignment.Center
        ) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                contentPadding = PaddingValues(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(16) { index ->
                    LaunchpadKey(index = index, hapticActive = hapticActive, viewModel = viewModel)
                }
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Launchpad Visualization
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
                .height(60.dp)
                .background(Color(0xFF0F0F0F), RoundedCornerShape(12.dp))
                .border(0.5.dp, Color(0xFF1E1E1E), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("BPM DETECTED:", color = Color(0xFF555555), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                Text("124.0", color = Color(0xFFCCCCCC), fontSize = 12.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                
                Spacer(modifier = Modifier.width(16.dp))
                
                Box(modifier = Modifier.weight(1f).height(24.dp)) {
                    val infiniteTransition = rememberInfiniteTransition()
                    val pulse by infiniteTransition.animateFloat(
                        initialValue = 0.2f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(tween(483), repeatMode = RepeatMode.Reverse)
                    )
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val barWidth = 3.dp.toPx()
                        val spacing = 6.dp.toPx()
                        val count = (size.width / spacing).toInt()
                        for (i in 0 until count) {
                            val h = (size.height * (0.3f + 0.7f * Math.random().toFloat() * pulse))
                            drawLine(
                                color = Color(0xFF555555).copy(alpha = 0.6f * pulse),
                                start = Offset(i * spacing, size.height / 2 - h / 2),
                                end = Offset(i * spacing, size.height / 2 + h / 2),
                                strokeWidth = barWidth,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LaunchpadKey(index: Int, hapticActive: Boolean, viewModel: DiskManViewModel) {
    var isPressed by remember { mutableStateOf(false) }
    
    val color = when (index % 4) {
        0 -> Color(0xFF7BC5FF) // Drums (Blue)
        1 -> Color(0xFFFFA8D6) // Bass (Pink)
        2 -> Color(0xFFFFC67A) // Vox (Warm Gold)
        else -> Color(0xFFB8F28B) // Synth (Green)
    }
    
    val animatedAlpha by animateFloatAsState(if (isPressed) 1f else 0.0f)
    val animatedScale by animateFloatAsState(if (isPressed) 0.90f else 1f)

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .scale(animatedScale)
            .shadow(
                 elevation = if (isPressed) 12.dp else 4.dp,
                 shape = RoundedCornerShape(10.dp),
                 spotColor = color,
                 ambientColor = color.copy(alpha = 0.5f)
            )
            .background(
                 color = if (isPressed) color else Color(0xFF141414),
                 shape = RoundedCornerShape(10.dp)
            )
            .border(
                 width = 1.5.dp,
                 color = color.copy(alpha = if (isPressed) 1f else 0.8f),
                 shape = RoundedCornerShape(10.dp)
            )
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val down = event.changes.any { it.pressed }
                        if (down && !isPressed) {
                            if (hapticActive) viewModel.triggerHapticPulse(60, 255)
                            viewModel.playLaunchpadSound(index)
                        }
                        isPressed = down
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (isPressed) {
            Box(modifier = Modifier
                 .fillMaxSize()
                 .background(
                     color = Color.White.copy(alpha = 0.4f),
                     shape = RoundedCornerShape(10.dp)
                 )
            )
        }
    }
}

@Composable
fun EffectsTab(viewModel: DiskManViewModel) {
    val effects = listOf("DELAY", "REVERB", "LOW PASS", "HIGH PASS", "FLANGER", "DISTORTION")
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            EffectKnob(effects[0], viewModel)
            EffectKnob(effects[1], viewModel)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            EffectKnob(effects[2], viewModel)
            EffectKnob(effects[3], viewModel)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            EffectKnob(effects[4], viewModel)
            EffectKnob(effects[5], viewModel)
        }
    }
}

@Composable
fun EffectKnob(name: String, viewModel: DiskManViewModel) {
    var level by remember { mutableFloatStateOf(0f) }
    
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(70.dp)
                .background(Color(0xFF151515), CircleShape)
                .border(2.dp, Color(0xFF00AAFF).copy(alpha = 0.2f + (level * 0.8f)), CircleShape)
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        level = max(0f, min(1f, level - (dragAmount.y / 100f)))
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Text("${(level * 100).toInt()}%", color = Color.White, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(name, color = Color.Gray, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium)
    }
}
