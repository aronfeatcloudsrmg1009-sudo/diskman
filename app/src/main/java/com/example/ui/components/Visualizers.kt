package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.foundation.background
import com.example.data.synth.DiskManSynthEngine
import java.io.File
import kotlin.math.*
import kotlin.random.Random
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

private fun lerpColor(c1: Color, c2: Color, fraction: Float): Color {
    val r = c1.red + (c2.red - c1.red) * fraction
    val g = c1.green + (c2.green - c1.green) * fraction
    val b = c1.blue + (c2.blue - c1.blue) * fraction
    val a = c1.alpha + (c2.alpha - c1.alpha) * fraction
    return Color(red = r.coerceIn(0f, 1f), green = g.coerceIn(0f, 1f), blue = b.coerceIn(0f, 1f), alpha = a.coerceIn(0f, 1f))
}

// Main Visualizer Selector Composable
@Composable
fun MainVisualizerSelector(
    mode: String,
    synthEngine: DiskManSynthEngine,
    progress: Float,
    isColorMode: Boolean, // for black hole
    songTitle: String = "Untitled",
    songArtist: String = "Unknown",
    coverArtUrl: String? = null,
    modifier: Modifier = Modifier,
    onScratch: (Float) -> Unit = {},
    onScratchFinished: () -> Unit = {},
    isFavorite: Boolean = false
) {
    Box(modifier = modifier.fillMaxSize()) {
        if (isFavorite) {
            EspectroVisualizer(synthEngine)
        } else {
            when (mode) {
                "Vinilo" -> VinylVisualizer(synthEngine, progress, songTitle, songArtist, coverArtUrl, onScratch, onScratchFinished)
                "Onda Dinámica" -> PS3WaveVisualizer(synthEngine)
                "Caleidoscopio" -> CosmicKaleidoscope(synthEngine)
                "Agujero Negro" -> BlackHoleVisualizer(synthEngine, isColorMode)
                "Onda" -> OndaVisualizer(synthEngine)
                "Viaje Infinito" -> InfiniteVoyageVisualizer(synthEngine)
                "Lluvia" -> MatrixRainVisualizer(synthEngine)
                "Esfera" -> EsferaVisualizer(synthEngine)
                "Ritmo" -> RitmoVisualizer(synthEngine)
                "Oscilo" -> OsciloVisualizer(synthEngine)
                else -> VinylVisualizer(synthEngine, progress, songTitle, songArtist, coverArtUrl, onScratch, onScratchFinished)
            }
        }
    }
}

// 1. VINILO (Vinyl record visualizer with tone-arm and scratch detection)
@Composable
fun VinylVisualizer(
    synthEngine: DiskManSynthEngine,
    progress: Float,
    songTitle: String,
    songArtist: String,
    coverArtUrl: String? = null,
    onScratch: (Float) -> Unit,
    onScratchFinished: () -> Unit
) {
    val coverPainter = coverArtUrl?.let { coil.compose.rememberAsyncImagePainter(it) }
    var rotationAngle by remember { mutableStateOf(0f) }
    
    // Static stars for the background
    val bgStars = remember {
        List(2500) {
            val isGold = kotlin.random.Random.nextFloat() > 0.7f
            Triple(
                kotlin.random.Random.nextFloat(), // x factor
                kotlin.random.Random.nextFloat(), // y factor
                isGold
            )
        }
    }
    
    // Smooth angle update based on playback pitchScale
    LaunchedEffect(synthEngine.isPlaying) {
        var lastTime = System.nanoTime()
        while (true) {
            withFrameMillis {
                val now = System.nanoTime()
                val delta = (now - lastTime) / 1_000_000_000f
                lastTime = now
                
                if (synthEngine.isPlaying) {
                    val rate = synthEngine.pitchScaleA * synthEngine.brakeProgressA
                    rotationAngle += (rate * 120f * delta) % 360f
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val isAnyPressed = event.changes.any { it.pressed }
                        synthEngine.isScratchingA = isAnyPressed
                        if (!isAnyPressed) {
                            onScratchFinished()
                        }
                    }
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = {
                        synthEngine.isScratchingA = true
                    },
                    onDragEnd = {
                        synthEngine.isScratchingA = false
                        onScratchFinished()
                    },
                    onDragCancel = {
                        synthEngine.isScratchingA = false
                        onScratchFinished()
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        // Gesture drag speed translates to scratching factor
                        val speedY = dragAmount.y
                        val speedX = dragAmount.x
                        val speed = if (abs(speedY) > abs(speedX)) speedY else speedX
                        onScratch(speed)
                        // Instantly adjust rotation offset
                        rotationAngle += speed * 0.5f
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Draw pure black background for stars
            drawRect(Color.Black)
            
            // Draw static glowing stars in background pulsing with music
            val audioPulse = synthEngine.audioLevelTrigger
            val starBaseAlpha = 0.2f + audioPulse * 0.8f
            
            val intenseGold = Color(0xFFFFD700)
            val softGold = Color(0xFFB8860B)
            val platinum = Color(0xFFE5E4E2)
            
            bgStars.forEach { star ->
                val px = star.first * size.width
                val py = star.second * size.height
                val color = if (star.third) intenseGold else Color.White
                // Randomize slightly the brightness based on position
                val pulse = (starBaseAlpha * ((star.first + star.second) % 1f + 0.2f)).coerceIn(0.1f, 1f)
                drawCircle(
                    color = color.copy(alpha = pulse),
                    radius = 2.5f,
                    center = Offset(px, py)
                )
            }

            // Adjust center slightly up since layout is 100% full screen
            val center = Offset(size.width / 2f, size.height * 0.40f)
            val baseRadius = kotlin.math.min(size.width, size.height) * 0.38f 
            
            // Bass response: light physical rattling scale
            val rattleAmt = synthEngine.bassTrigger * 15f
            val currentRadius = baseRadius + rattleAmt
 
            // Draw outer vinyl disc (Matte and absolute black groove system)
            drawCircle(
                color = Color(0xFF111111),
                radius = currentRadius,
                center = center
            )
            
            // Outer Platter Edge with Strobe Dots (Technics SL-1200 style)
            val strobeOuterRadius = currentRadius * 0.98f
            val strobeBands = 4
            val strobeDotCounts = listOf(80, 80, 100, 100)
            val strobeDotSizes = listOf(3f, 3.5f, 4f, 3f)
            
            drawCircle(
                color = Color(0xFF222222),
                radius = currentRadius,
                center = center,
                style = Stroke(width = currentRadius * 0.08f)
            )
            
            for (band in 0 until strobeBands) {
                val bandRadius = currentRadius - (currentRadius * 0.015f * (band + 1))
                val dotCount = strobeDotCounts[band]
                val dotSize = strobeDotSizes[band]
                val angleStep = 360f / dotCount
                
                for (d in 0 until dotCount) {
                    val angleOffset = if (band % 2 == 0) rotationAngle * 1.5f else rotationAngle * -1.2f
                    val angle = angleOffset + (d * angleStep)
                    
                    rotate(degrees = angle, pivot = center) {
                        val dotCenter = Offset(center.x, center.y - bandRadius)
                        drawCircle(
                            color = Color(0xFF0F0F0F),
                            radius = dotSize * 1.2f,
                            center = dotCenter
                        )
                        drawCircle(
                            color = Color(0xFFE5C07B), // Gold center
                            radius = dotSize * 0.5f,
                            center = dotCenter
                        )
                    }
                }
            }
            
            // Inner Vinyl Record (Black grooves)
            val vinylRadius = currentRadius * 0.92f
            drawCircle(
                color = Color(0xFF0A0A0A),
                radius = vinylRadius,
                center = center
            )

            // Many Concentric Circles for Realistic Grooves texture
            val groovesCount = 80
            for (i in 0 until groovesCount) {
                val grooveRadius = vinylRadius * (0.45f + (i * 0.0065f))
                if (grooveRadius < vinylRadius) {
                    drawCircle(
                        color = Color(0xFF000000),
                        radius = grooveRadius,
                        center = center,
                        style = Stroke(width = 1f)
                    )
                    drawCircle(
                        color = Color(0xFF2A2A2A),
                        radius = grooveRadius - 0.5f,
                        center = center,
                        style = Stroke(width = 0.5f)
                    )
                }
            }
            
            // Sweeping light reflections over the grooves
            val reflectionCount = 2
            for (i in 0 until reflectionCount) {
                val grooveRot = rotationAngle * (0.8f + i * 0.1f) + (i * 180f)
                rotate(degrees = grooveRot, pivot = center) {
                    val path = Path().apply {
                        moveTo(center.x, center.y - vinylRadius * 0.45f) // starts at label edge
                        lineTo(center.x + vinylRadius * 0.4f, center.y - vinylRadius * 0.95f)
                        lineTo(center.x - vinylRadius * 0.4f, center.y - vinylRadius * 0.95f)
                        close()
                    }
                    drawPath(
                        path = path,
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.08f + audioPulse * 0.05f), Color.Transparent),
                            center = Offset(center.x, center.y - vinylRadius * 0.7f),
                            radius = vinylRadius * 0.5f
                        )
                    )
                }
            }

            // Outer rim metallic shiny border for vinyl record itself
            drawCircle(
                color = Color(0xFF1E1E1E),
                radius = vinylRadius,
                center = center,
                style = Stroke(width = 1f)
            )
 
            // Get Painter using rememberAsyncImagePainter (should be outside draw loop, we will fix up to Compose rules!)
            // Actually, wait, doing that inside DrawScope is incorrect! We should do it outside the Canvas block.
            rotate(degrees = rotationAngle, pivot = center) {
                // Printed label circle
                val labelRadius = if (coverPainter != null) vinylRadius else vinylRadius * 0.55f
                
                if (coverPainter != null) {
                    translate(
                        left = center.x - labelRadius,
                        top = center.y - labelRadius
                    ) {
                        val path = androidx.compose.ui.graphics.Path().apply {
                            addOval(androidx.compose.ui.geometry.Rect(0f, 0f, labelRadius * 2, labelRadius * 2))
                        }
                        clipPath(path) {
                            val painterSize = androidx.compose.ui.geometry.Size(labelRadius * 2, labelRadius * 2)
                            with(coverPainter) {
                                draw(size = painterSize)
                            }
                        }
                    }
                    // Darken slightly so it looks like a record and we can see the center
                    drawCircle(color = Color.Black.copy(alpha = 0.2f), radius = labelRadius, center = center)
                } else {
                    drawCircle(
                        color = Color(0xFF0A0A0A),
                        radius = labelRadius,
                        center = center
                    )
                    
                    // Fine inner border
                    drawCircle(
                        color = softGold.copy(alpha = 0.7f),
                        radius = labelRadius,
                        center = center,
                        style = Stroke(width = 2.5f)
                    )

                    drawContext.canvas.nativeCanvas.apply {
                        val paintTitle = android.graphics.Paint().apply {
                            color = android.graphics.Color.WHITE
                            textSize = 8.dp.toPx()
                            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                            textAlign = android.graphics.Paint.Align.CENTER
                            isAntiAlias = true
                        }
                        val paintArtist = android.graphics.Paint().apply {
                            color = android.graphics.Color.argb(255, 255, 215, 0) // Solid Gold
                            textSize = 6.dp.toPx()
                            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.NORMAL)
                            textAlign = android.graphics.Paint.Align.CENTER
                            isAntiAlias = true
                        }
                        drawText(songTitle.take(18).uppercase(), center.x, center.y - 10.dp.toPx(), paintTitle)
                        drawText(songArtist.take(22).uppercase(), center.x, center.y + 12.dp.toPx(), paintArtist)
                    }
     
                    // SciFi crosshairs / spinning sectors
                    val dashLen = labelRadius * 0.85f
                    drawLine(
                        color = Color(0xFF444444).copy(alpha = 0.4f),
                        start = Offset(center.x - dashLen, center.y),
                        end = Offset(center.x + dashLen, center.y),
                        strokeWidth = 1f
                    )
                    drawLine(
                        color = Color(0xFF444444).copy(alpha = 0.4f),
                        start = Offset(center.x, center.y - dashLen),
                        end = Offset(center.x, center.y + dashLen),
                        strokeWidth = 1f
                    )
                }
 
                // Central spindle gold ring
                drawCircle(
                    color = Color.DarkGray,
                    radius = vinylRadius * 0.04f,
                    center = center
                )
                drawCircle(
                    color = Color(0xFF111111),
                    radius = vinylRadius * 0.015f,
                    center = center
                )
            }

            // --- ANIMATED TURNTABLE TONE-ARM ---
            val minArmAngle = 100f
            val maxArmAngle = 135f
            val armAngle = minArmAngle + (maxArmAngle - minArmAngle) * progress
            val armBase = Offset(center.x + baseRadius * 1.15f, center.y - baseRadius * 0.9f)
            
            // Tonearm Articulated Base
            drawCircle(
                color = Color(0xFF111111), // Outer base ring
                radius = 35.dp.toPx(),
                center = armBase
            )
            drawCircle(
                color = Color(0xFF222222), // Inner base ring
                radius = 25.dp.toPx(),
                center = armBase
            )
            drawCircle(
                color = Color(0xFF111111), // Inner base ring
                radius = 20.dp.toPx(),
                center = armBase
            )
            // Draw counter-weight block behind the base
            val baseAngleRad = (armAngle + 180f) * kotlin.math.PI / 180.0
            val counterWeightEnd = Offset(
                (armBase.x + baseRadius * 0.35f * kotlin.math.cos(baseAngleRad)).toFloat(),
                (armBase.y + baseRadius * 0.35f * kotlin.math.sin(baseAngleRad)).toFloat()
            )
            drawLine(
                color = softGold,
                start = armBase,
                end = counterWeightEnd,
                strokeWidth = 5.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFF222222), // Heavy counter weight
                start = Offset(
                    (armBase.x + baseRadius * 0.25f * kotlin.math.cos(baseAngleRad)).toFloat(),
                    (armBase.y + baseRadius * 0.25f * kotlin.math.sin(baseAngleRad)).toFloat()
                ),
                end = counterWeightEnd,
                strokeWidth = 14.dp.toPx(),
                cap = StrokeCap.Round
            )
            
            // Draw center pivot of tonearm base
            drawCircle(
                color = Color.LightGray,
                radius = 8.dp.toPx(),
                center = armBase,
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = Color.Black,
                radius = 4.dp.toPx(),
                center = armBase
            )

            // Calculate tonearm geometry
            val armLen = baseRadius * 1.55f
            val armAngleRad = armAngle * kotlin.math.PI / 180.0
            val kneePoint = Offset(
                (armBase.x + armLen * 0.85f * kotlin.math.cos(armAngleRad)).toFloat(),
                (armBase.y + armLen * 0.85f * kotlin.math.sin(armAngleRad)).toFloat()
            )
            val criticalNeedleLength = armLen * 0.2f
            val needleAngleRad = (armAngle + 20f) * kotlin.math.PI / 180.0
            val needleTip = Offset(
                (kneePoint.x + criticalNeedleLength * kotlin.math.cos(needleAngleRad)).toFloat(),
                (kneePoint.y + criticalNeedleLength * kotlin.math.sin(needleAngleRad)).toFloat()
            )

            // Tone arm stem (Golden Metallic)
            drawLine(
                color = Color(0xFFC5A059), // Gold tube
                start = armBase,
                end = kneePoint,
                strokeWidth = 6.dp.toPx(),
                cap = StrokeCap.Round
            )
            // Add a specular highlight to the arm tube to make it look metallic
            drawLine(
                color = Color.White.copy(alpha=0.4f),
                start = armBase,
                end = kneePoint,
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Arm angled head connection
            drawLine(
                color = Color(0xFFC5A059),
                start = kneePoint,
                end = needleTip,
                strokeWidth = 5.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Headshell connector
            drawCircle(
                color = Color(0xFF333333),
                radius = 5.dp.toPx(),
                center = kneePoint
            )

            // Headshell (Black Cartridge enclosure)
            drawLine(
                color = Color(0xFF222222),
                start = kneePoint,
                end = needleTip,
                strokeWidth = 10.dp.toPx(),
                cap = StrokeCap.Square
            )
            // Finger lift on headshell
            drawLine(
                color = Color.LightGray,
                start = Offset(needleTip.x, needleTip.y),
                end = Offset(needleTip.x + 8.dp.toPx(), needleTip.y - 8.dp.toPx()),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            // Cartridge details (dots on headshell)
            drawCircle(
                color = Color(0xFFBBBBBB),
                radius = 1.5.dp.toPx(),
                center = Offset(
                    (kneePoint.x + needleTip.x) / 2f + 2.dp.toPx(),
                    (kneePoint.y + needleTip.y) / 2f
                )
            )
            drawCircle(
                color = Color(0xFFBBBBBB),
                radius = 1.5.dp.toPx(),
                center = Offset(
                    (kneePoint.x + needleTip.x) / 2f - 2.dp.toPx(),
                    (kneePoint.y + needleTip.y) / 2f
                )
            )
        }
    }
}

private class PS3WaveParticle(
    var x: Float,
    var y: Float,
    val speedX: Float,
    val speedY: Float,
    val size: Float,
    val baseAlpha: Float,
    var phase: Float,
    val swingAmplitude: Float,
    val zDepth: Float // New for parallax/twinkling
)

// 2. ONDA DINÁMICA (PlayStation 3 horizontal fluid fluid ribbon)
@Composable
fun PS3WaveVisualizer(synthEngine: DiskManSynthEngine) {
    var timeSim by remember { mutableFloatStateOf(0f) }

    // Over 3000 luminous dispersed particles for 4k look
    val particleCount = 3000
    val particles = remember {
        List(particleCount) {
            PS3WaveParticle(
                x = Random.nextFloat(),
                y = Random.nextFloat(), // uniformly dispersed
                speedX = 0.02f + Random.nextFloat() * 0.08f,
                speedY = -0.01f + Random.nextFloat() * 0.02f,
                size = 0.2f + Random.nextFloat() * 2.0f,
                baseAlpha = 0.1f + Random.nextFloat() * 0.8f,
                phase = Random.nextFloat() * 2f * Math.PI.toFloat(),
                swingAmplitude = 5f + Random.nextFloat() * 30f,
                zDepth = 0.1f + Random.nextFloat() * 0.9f
            )
        }
    }

    LaunchedEffect(synthEngine.isPlaying) {
        var lastTime = System.nanoTime()
        while (true) {
            withFrameMillis { frameTime ->
                val now = System.nanoTime()
                val delta = (now - lastTime) / 1_000_000_000f
                lastTime = now

                val playFactor = if (synthEngine.isPlaying) 1.0f else 0.2f
                val flowMultiplier = 1.0f + synthEngine.audioLevelTrigger * 1.5f
                timeSim += delta * 1.2f * playFactor * flowMultiplier

                val globalFlowSpeed = 0.08f + synthEngine.bassTrigger * 0.2f
                val trebleJitter = synthEngine.trebleTrigger * 0.4f
                particles.forEach { p ->
                    // Make them flow dynamically and continuously
                    p.x += p.speedX * delta * globalFlowSpeed * (2f - p.zDepth)
                    if (p.x > 1.05f) {
                        p.x = -0.05f
                        p.y = Random.nextFloat()
                    }
                    p.phase += delta * (0.8f + trebleJitter * 5f)
                    p.y += p.speedY * delta + kotlin.math.sin(p.phase) * delta * 0.04f * (1f + trebleJitter * 1.5f)
                    p.y = p.y.coerceIn(0f, 1f)
                }
            }
        }
    }

    // 40 seconds to cycle colors
    val colorShiftTransition = rememberInfiniteTransition(label = "colorShift")
    val colorCycleProgressState = colorShiftTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(40000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "color"
    )
    val colorCycleProgress = colorCycleProgressState.value

    Canvas(modifier = Modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height
        val centerY = height / 2f
        val maxDim = kotlin.math.max(width, height)

        val baseHue = (colorCycleProgress * 360f) % 360f
        // Luminous Neon Aesthetics Color
        val neonColor = Color.hsl(hue = baseHue, saturation = 0.98f, lightness = 0.55f)
        val brightNeonColor = Color.hsl(hue = baseHue, saturation = 0.8f, lightness = 0.8f)
        val deepNeonColor = Color.hsl(hue = baseHue, saturation = 1.0f, lightness = 0.3f)

        // Absolute Deepest Black Background with subtle core glow
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    neonColor.copy(alpha = 0.15f * synthEngine.bassTrigger + 0.02f), 
                    Color(0xFF000000) 
                ),
                center = Offset(width / 2f, centerY),
                radius = maxDim * 0.95f
            ),
            size = size
        )

        // Draw overlapping crossing horizontal thick fluid ribbon waves
        val widePathsCount = 5
        for (r in 0 until widePathsCount) {
            val ribbonPath = Path()
            val phaseOffset = r * 1.2f + timeSim * (0.3f + r * 0.05f)
            // Waves overlap and cross each other by shifting vertical centers and reversing amplitudes
            val verticalShift = kotlin.math.sin(r * 2.5f + timeSim * 0.2f) * 40f * (1f + synthEngine.bassTrigger * 0.4f)
            
            val amplitudeSign = if (r % 2 == 0) 1f else -1f

            for (x in 0..width.toInt() step 12) {
                val xFloat = x.toFloat()

                // High fidelity organic waveforms 
                val wave1 = kotlin.math.sin(xFloat * 0.0022f + timeSim * 0.9f * amplitudeSign + phaseOffset)
                val wave2 = kotlin.math.cos(xFloat * 0.0041f - timeSim * 0.4f + phaseOffset * 1.8f)
                val wave3 = kotlin.math.sin(xFloat * 0.009f + timeSim * 1.5f) * 0.15f 

                // Pulses with bass
                val amp = (30f + synthEngine.bassTrigger * 200f + synthEngine.voiceTrigger * 75f) * amplitudeSign
                val finalY = centerY + verticalShift + (wave1 * 0.5f + wave2 * 0.4f + wave3) * amp

                if (x == 0) {
                    ribbonPath.moveTo(xFloat, finalY)
                } else {
                    ribbonPath.lineTo(xFloat, finalY)
                }
            }

            val ribbonOpacity = (0.25f / (r + 1)).coerceIn(0.05f, 0.4f)
            val baseScale = 1f + synthEngine.audioLevelTrigger * 0.6f

            // Halo layer
            drawPath(
                path = ribbonPath,
                brush = Brush.horizontalGradient(
                    colors = listOf(deepNeonColor.copy(alpha = 0f), neonColor.copy(alpha = ribbonOpacity * 0.6f), deepNeonColor.copy(alpha = 0f))
                ),
                style = Stroke(width = 80.dp.toPx() * baseScale / (r * 0.5f + 1f), cap = StrokeCap.Round)
            )

            // Dynamic Core Glow Layer
            drawPath(
                path = ribbonPath,
                brush = Brush.horizontalGradient(
                    colors = listOf(neonColor.copy(alpha = 0f), brightNeonColor.copy(alpha = ribbonOpacity * 1.4f), neonColor.copy(alpha = 0f))
                ),
                style = Stroke(width = 30.dp.toPx() * baseScale / (r * 0.5f + 1f), cap = StrokeCap.Round)
            )

            // Sharp Highlight Line
            drawPath(
                path = ribbonPath,
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.White.copy(alpha = 0f), Color.White.copy(alpha = 0.7f + synthEngine.audioLevelTrigger * 0.3f), Color.White.copy(alpha = 0f))
                ),
                style = Stroke(width = (2.2f - r * 0.2f).dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Draw 3000 luminous scattered particles
        particles.forEach { p ->
            val px = p.x * width
            
            // Particles undulate with the flow generally
            val pSwing = kotlin.math.sin(p.phase) * p.swingAmplitude * (1.0f + synthEngine.trebleTrigger * 1.5f)
            val py = p.y * height + pSwing * 0.3f // Free floating across the whole screen

            // Brighten intensely with high frequencies (treble)
            val twinkle = (0.5f + 0.5f * kotlin.math.sin(p.phase + timeSim * 5f)).toFloat()
            val dynamicAlpha = (p.baseAlpha * (0.4f + synthEngine.trebleTrigger * 0.8f + twinkle * 0.4f)).coerceIn(0f, 1f)
            val dynamicRadius = p.size * (1f + synthEngine.trebleTrigger * 2.8f)

            // Render particles mimicking glowing dust, all same base neon color
            val particleAlphaColor = (if (twinkle > 0.8f) brightNeonColor else neonColor).copy(alpha = dynamicAlpha)

            drawCircle(
                color = particleAlphaColor,
                radius = dynamicRadius,
                center = Offset(px, py)
            )

            // Very bright particles flare up beautifully with high frequencies
            if (p.size > 1.8f && synthEngine.trebleTrigger > 0.4f) {
                val flareLen = 12.dp.toPx() * synthEngine.trebleTrigger * p.zDepth
                val intenseColor = brightNeonColor.copy(alpha = dynamicAlpha * 1.2f)
                drawLine(
                    color = intenseColor,
                    start = Offset(px - flareLen, py),
                    end = Offset(px + flareLen, py),
                    strokeWidth = 1.0f
                )
                drawLine(
                    color = intenseColor,
                    start = Offset(px, py - flareLen),
                    end = Offset(px, py + flareLen),
                    strokeWidth = 1.0f
                )
            }
        }
    }
}

// 3. CALEIDOSCOPIO CÓSMICO (Infinite warping space fractal tunnel)
@Composable
fun CosmicKaleidoscope(synthEngine: DiskManSynthEngine) {
    val ondaColors = remember {
        listOf(
            Color(0xFFFF0000), // 1. Rojo
            Color(0xFFD60036), // 2. Carmín
            Color(0xFFE34234), // 3. Bermellón
            Color(0xFFFFA500), // 4. Naranja
            Color(0xFFFF7F50), // 5. Coral
            Color(0xFFFA8072), // 6. Salmón
            Color(0xFFFFBF00), // 7. Ámbar
            Color(0xFFFFD700), // 8. Oro
            Color(0xFFFFFF00), // 9. Amarillo
            Color(0xFFFFFDD0), // 10. Crema
            Color(0xFFFFDB58), // 11. Mostaza
            Color(0xFF00FF00), // 12. Lima
            Color(0xFF008000), // 13. Verde
            Color(0xFF808000), // 14. Oliva
            Color(0xFF50C878), // 15. Esmeralda
            Color(0xFF98FF98), // 16. Menta
            Color(0xFF40E0D0), // 17. Turquesa
            Color(0xFF00FFFF), // 18. Cian
            Color(0xFF87CEEB), // 19. Celeste
            Color(0xFF000080), // 20. Azul Marino
            Color(0xFF4B0082), // 21. Índigo
            Color(0xFFEE82EE), // 22. Violeta
            Color(0xFF800080), // 23. Morado
            Color(0xFF6A0DAD), // 24. Púrpura
            Color(0xFFFF00FF), // 25. Magenta
            Color(0xFFFF1493), // 26. Fucsia
            Color(0xFFFFC0CB)  // 27. Rosa
        )
    }

    val tunnelParticles = remember {
        List(3000) {
            CyberParticle(
                x = -2000f + kotlin.random.Random.nextFloat() * 4000f,
                y = -2000f + kotlin.random.Random.nextFloat() * 4000f,
                z = 0.05f + kotlin.random.Random.nextFloat() * 4.0f,
                size = 0.5f + kotlin.random.Random.nextFloat() * 2f,
                colorType = 0
            )
        }
    }

    // Timer variables
    var timeSimSecs by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(synthEngine.isPlaying) {
        var lastTime = System.nanoTime()
        while (true) {
            withFrameMillis {
                val now = System.nanoTime()
                val delta = (now - lastTime) / 1_000_000_000f
                lastTime = now

                val playFactor = if (synthEngine.isPlaying) 1.5f else 0.5f
                // Aumentamos considerablemente la velocidad del túnel
                timeSimSecs += delta * playFactor * (3.5f + synthEngine.audioLevelTrigger * 3.0f)
                
                val particleSpeed = delta * playFactor * (2.5f + synthEngine.bassTrigger * 6.0f)
                tunnelParticles.forEach { p ->
                    p.z -= particleSpeed
                    if (p.z <= 0.02f) {
                        p.z = 4.0f
                        p.x = -2000f + kotlin.random.Random.nextFloat() * 4000f
                        p.y = -2000f + kotlin.random.Random.nextFloat() * 4000f
                    }
                }
            }
        }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height
        val center = Offset(width / 2f, height / 2f)
        val maxDim = kotlin.math.max(width, height)

        // Interpolador de color Monocromático para toda la escena
        val phaseBase = (timeSimSecs / 30.0f)
        val cIdx1 = phaseBase.toInt() % ondaColors.size
        val cIdx2 = (cIdx1 + 1) % ondaColors.size
        val cFrac = phaseBase - phaseBase.toInt()
        
        val lC1 = ondaColors[cIdx1]
        val lC2 = ondaColors[cIdx2]
        
        // El Color Dominante para este instante
        val dominantColor = Color(
            red = lC1.red + (lC2.red - lC1.red) * cFrac,
            green = lC1.green + (lC2.green - lC1.green) * cFrac,
            blue = lC1.blue + (lC2.blue - lC1.blue) * cFrac
        )

        // Fondo oscuro del vacío
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    dominantColor.copy(alpha = 0.08f),
                    Color.Black
                ),
                center = center,
                radius = maxDim * 0.8f
            )
        )

        // Dibujar las partículas del túnel de viento/tiempo (Negras)
        tunnelParticles.forEach { p ->
            val scale = 1.0f / p.z
            val sx = center.x + p.x * scale
            val sy = center.y + p.y * scale

            if (sx in -100f..(width + 100f) && sy in -100f..(height + 100f) && p.z in 0.02f..4.0f) {
                // Dim particles far away, dark solid black when close
                val alphaBase = ((4.0f - p.z) / 3.98f).coerceIn(0f, 1f)
                val alpha = (alphaBase * (0.8f + synthEngine.trebleTrigger * 0.2f)).coerceIn(0f, 1f)
                val radius = (p.size * scale * 0.8f).coerceAtMost(40f).coerceAtLeast(0.5f)
                
                // Motion blur effect by drawing a line towards the center
                val blurX = center.x + p.x * (scale * 0.85f)
                val blurY = center.y + p.y * (scale * 0.85f)

                drawLine(
                    color = Color.Black.copy(alpha = alpha * 0.5f),
                    start = Offset(sx, sy),
                    end = Offset(blurX, blurY),
                    strokeWidth = radius * 2f,
                    cap = StrokeCap.Round
                )
                
                drawCircle(
                    color = Color.Black.copy(alpha = alpha),
                    radius = radius,
                    center = Offset(sx, sy)
                )
            }
        }

        val zoomProgress = timeSimSecs * 0.3f
        val layerCount = 12

        // Dibujar Rayos Crepusculares (God rays) desde el núcleo reaccionando con los graves
        val rayCount = 16
        val rayRotation = timeSimSecs * 15f
        val bassPulse = synthEngine.bassTrigger
        val rayIntensity = (0.2f + bassPulse * 0.8f).coerceIn(0f, 1f)

        if (rayIntensity > 0.1f) {
            rotate(degrees = rayRotation, pivot = center) {
                for (r in 0 until rayCount) {
                    val angle = (r * 360f / rayCount)
                    rotate(degrees = angle, pivot = center) {
                        val path = Path()
                        path.moveTo(center.x, center.y)
                        val farX = center.x + maxDim
                        val widthOffset = maxDim * 0.08f
                        path.lineTo(farX, center.y - widthOffset)
                        path.lineTo(farX, center.y + widthOffset)
                        path.close()
                        
                        drawPath(
                            path = path,
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    dominantColor.copy(alpha = rayIntensity * 0.5f),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = maxDim * 0.8f
                            )
                        )
                    }
                }
            }
        }

        // Trazado del túnel (capas de afuera hacia adentro)
        for (i in layerCount downTo 1) {
            // Efecto Zoom Infinito
            val layerZ = (i - (zoomProgress % 1.0f))
            if (layerZ <= 0.1f) continue

            // Escala geométrica inversa para emular perspectiva focal profunda (1/z)
            // Cuando Z -> 0, escala -> infinito. Cuando Z es grande, escala -> pequeña
            val scaleZ = (10f / layerZ.coerceAtLeast(0.01f))
            
            // Si la capa está muy lejos, aplicamos niebla o opacidad
            val distanceFade = (1.5f - layerZ / layerCount).coerceIn(0f, 1f)

            // Opacidad fluctuando con voces/medios ("ondulación de medios")
            val midRipple = if (i % 2 == 0) synthEngine.voiceTrigger else -synthEngine.voiceTrigger
            val dynamicAlpha = (distanceFade * (0.6f + midRipple * 0.4f)).coerceIn(0f, 1f)

            rotate(degrees = layerZ * 15f * (if (i % 2 == 0) 1 else -1) + timeSimSecs * 5f, pivot = center) {
                
                // Múltiples simetrías (Mandala / Faceted geometry)
                val sides = 8
                val radiusOuter = maxDim * 0.15f * scaleZ
                val radiusInner = radiusOuter * 0.4f
                
                // Efecto cristal facetado: alternar polígonos rellenos y trazos brillantes
                val layerPath = Path()
                var first = true

                for (s in 0..sides) {
                    val angle = (s * 2 * Math.PI / sides).toFloat()
                    val pX = center.x + kotlin.math.cos(angle) * radiusOuter
                    val pY = center.y + kotlin.math.sin(angle) * radiusOuter
                    
                    if (first) {
                        layerPath.moveTo(pX, pY)
                        first = false
                    } else {
                        layerPath.lineTo(pX, pY)
                    }
                    
                    // Star shape inward spikes
                    val angleMid = angle + (Math.PI / sides).toFloat()
                    val mX = center.x + kotlin.math.cos(angleMid) * radiusInner
                    val mY = center.y + kotlin.math.sin(angleMid) * radiusInner
                    layerPath.lineTo(mX, mY)
                }
                layerPath.close()

                // Relleno de las facetas para ocultar capas inferiores y dar volumen cristalino
                drawPath(
                    path = layerPath,
                    color = dominantColor.copy(alpha = dynamicAlpha * 0.15f),
                    style = Fill
                )

                // Flash nítido de agudos (Treble spike) en los bordes para aspecto 4k afilado
                val trebleFlashAlpha = (synthEngine.trebleTrigger * 1.5f * distanceFade).coerceIn(0f, 1f)
                val edgeStrokeWidth = (2.dp.toPx() * scaleZ * 0.1f).coerceIn(1f, 10f)

                // Trazo principal suave
                drawPath(
                    path = layerPath,
                    color = dominantColor.copy(alpha = dynamicAlpha * 0.8f),
                    style = Stroke(width = edgeStrokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                // Brillo agudo súper blanco para destellos instantáneos (facetas reflejando luz)
                if (trebleFlashAlpha > 0.1f) {
                    drawPath(
                        path = layerPath,
                        color = Color.White.copy(alpha = trebleFlashAlpha * 0.9f),
                        style = Stroke(width = edgeStrokeWidth * 0.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }
        }

        // Núcleo eliminado para un viaje al infinito libre de luz punzante
    }
}

// 4. AGUJERO NEGRO (Quantum singularity with particles reacting to bass spikes)
@Composable
fun BlackHoleVisualizer(synthEngine: DiskManSynthEngine, isColorMode: Boolean) {
    val particleCount = 1500
    val particles = remember {
        List(particleCount) {
            val angle = Random.nextFloat() * 2f * Math.PI.toFloat()
            val distance = 20f + Random.nextFloat() * 1400f
            val orbitSpeed = 0.005f + Random.nextFloat() * 0.02f
            val scale = 0.4f + Random.nextFloat() * 2f
            val phase = Random.nextFloat()
            MutableParticle(angle, distance, orbitSpeed, scale, phase)
        }
    }

    var timeSim by remember { mutableFloatStateOf(0f) }
    var zoomFactor by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(Unit) {
        while (true) {
            withFrameMillis { frameTime ->
                val dt = 0.016f // Roughly 60fps
                timeSim += dt
                
                // Slow cinematic zoom in and out smoothly for breathing effect
                zoomFactor = 1.0f + 0.1f * kotlin.math.sin(timeSim * 0.1f).toFloat()

                particles.forEach { p ->
                    // Hypnotic suction
                    val gravityPull = (p.distance * 0.0015f + 0.5f) * (1f + synthEngine.bassTrigger * 3f)
                    p.distance -= gravityPull
                    
                    val currentSpeed = p.orbitSpeed * (1.0f + synthEngine.audioLevelTrigger * 3f + (300f / p.distance.coerceAtLeast(10f)))
                    p.angle += currentSpeed
                    
                    if (p.distance < 12f) {
                        // Respawn in outer galaxy
                        p.distance = 800f + Random.nextFloat() * 600f
                        p.angle = Random.nextFloat() * 2f * Math.PI.toFloat()
                    }
                }
            }
        }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height
        val center = Offset(width / 2f, height / 2f)
        
        // Scale canvas for "cámara se acerca lentamente"
        scale(scale = zoomFactor, pivot = center) {
            
            val singularityBaseRadius = 40.dp.toPx()
            val bassExpansion = synthEngine.bassTrigger * 20f
            val currentSingularRadius = (singularityBaseRadius + bassExpansion).coerceAtLeast(10f)

            // Deep background 
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF030006), Color(0xFF000000)),
                    center = center,
                    radius = width * 1f
                )
            )

            // Phase colors based on real time (1 minute = 60,000ms)
            // 6 phases total.
            val phaseIndex = ((System.currentTimeMillis() / 60000.0) % 6.0).toInt()
            
            particles.forEach { p ->
                val px = center.x + p.distance * kotlin.math.cos(p.angle)
                val py = center.y + p.distance * kotlin.math.sin(p.angle)

                // Trail calculations
                val prevDistance = p.distance + (p.distance * 0.0015f + 0.5f) * 8f // Fake previous distance for trail length
                val prevAngle = p.angle - p.orbitSpeed * 8f
                val prevPx = center.x + prevDistance * kotlin.math.cos(prevAngle)
                val prevPy = center.y + prevDistance * kotlin.math.sin(prevAngle)

                val pAlpha = ((p.distance - 15f) / 100f).coerceIn(0.1f, 1f) * (1f - (p.distance / 1200f).coerceIn(0f, 1f))
                
                val particleColor = if (isColorMode) {
                    when (phaseIndex) {
                        0 -> Color.hsl(p.phase * 60f, 0.95f, 0.6f) // Red to Yellow
                        1 -> Color.hsl(240f + p.phase * 90f, 0.95f, 0.6f) // Blue, Purple, Pink
                        2 -> Color.hsl(120f + p.phase * 120f, 0.95f, 0.6f) // Green to Blue
                        3 -> Color.hsl(0f, 0.95f, 0.6f) // Only Red
                        4 -> Color.hsl(240f, 0.95f, 0.6f) // Only Blue
                        else -> Color(0xFFFFFFFF) // Only White
                    }
                } else {
                    Color(0xFFFFFFFF)
                }
                
                // Color override for "blancas" from prompt ("miles de brillantes partículas de color y blancas")
                val finalColor = if (p.phase < 0.2f) Color(0xFFFFFFFF) else particleColor
                val alphaColor = finalColor.copy(alpha = pAlpha)

                // Draw trail line
                drawLine(
                    color = alphaColor.copy(alpha = pAlpha * 0.4f),
                    start = Offset(prevPx, prevPy),
                    end = Offset(px, py),
                    strokeWidth = p.scale.dp.toPx() * (1f + synthEngine.audioLevelTrigger * 0.5f)
                )

                // Head particle
                drawCircle(
                    color = alphaColor,
                    radius = p.scale.dp.toPx() * (1f + synthEngine.audioLevelTrigger * 0.5f) * 0.8f,
                    center = Offset(px, py)
                )
            }
            
            // The Absolute Black Hole itself
            drawCircle(
                color = Color.Black,
                radius = currentSingularRadius,
                center = center
            )
            
            // Draw a subtle bright rim bounding event horizon
            drawCircle(
                color = Color.White.copy(alpha = 0.4f + synthEngine.bassTrigger * 0.6f),
                radius = currentSingularRadius,
                center = center,
                style = Stroke(width = 1.2.dp.toPx() + synthEngine.bassTrigger * 4f)
            )
        }
    }
}

// Particle helper data structure
private class MutableParticle(
    var angle: Float,
    var distance: Float,
    val orbitSpeed: Float,
    val scale: Float,
    val phase: Float
)

// 5. ONDA (Diagonal Parallel Sinuous Light Lines flowing with 27-color gradient cycle)
@Composable
fun OndaVisualizer(synthEngine: DiskManSynthEngine) {
    val ondaColors = remember {
        listOf(
            Color(0xFFFF0000), // 1. Rojo
            Color(0xFFD60036), // 2. Carmín
            Color(0xFFE34234), // 3. Bermellón
            Color(0xFFFFA500), // 4. Naranja
            Color(0xFFFF7F50), // 5. Coral
            Color(0xFFFA8072), // 6. Salmón
            Color(0xFFFFBF00), // 7. Ámbar
            Color(0xFFFFD700), // 8. Oro
            Color(0xFFFFFF00), // 9. Amarillo
            Color(0xFFFFFDD0), // 10. Crema
            Color(0xFFFFDB58), // 11. Mostaza
            Color(0xFF00FF00), // 12. Lima
            Color(0xFF008000), // 13. Verde
            Color(0xFF808000), // 14. Oliva
            Color(0xFF50C878), // 15. Esmeralda
            Color(0xFF98FF98), // 16. Menta
            Color(0xFF40E0D0), // 17. Turquesa
            Color(0xFF00FFFF), // 18. Cian
            Color(0xFF87CEEB), // 19. Celeste
            Color(0xFF000080), // 20. Azul Marino
            Color(0xFF4B0082), // 21. Índigo
            Color(0xFFEE82EE), // 22. Violeta
            Color(0xFF800080), // 23. Morado
            Color(0xFF6A0DAD), // 24. Púrpura
            Color(0xFFFF00FF), // 25. Magenta
            Color(0xFFFF1493), // 26. Fucsia
            Color(0xFFFFC0CB)  // 27. Rosa
        )
    }

    var timeSimSecs by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(synthEngine.isPlaying) {
        var lastTime = System.nanoTime()
        while (true) {
            kotlinx.coroutines.delay(16L) // Capping logic at ~60fps to reduce lag
            val now = System.nanoTime()
            val delta = (now - lastTime) / 1_000_000_000f
            lastTime = now

            val playFactor = if (synthEngine.isPlaying) 1.0f else 0.4f
            val speedCoeff = (1.0f + synthEngine.bassTrigger * 0.8f) * playFactor
            timeSimSecs += delta * speedCoeff
        }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height
        val center = Offset(width / 2f, height / 2f)

        // Fondo oscuro infinito
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF050011), Color(0xFF000000)),
                center = center,
                radius = kotlin.math.max(width, height) * 0.8f
            )
        )

        // Interpolador de color 
        // Cambia de base cada minuto real (timeSimSecs / 60)
        val phaseBase = (timeSimSecs / 60.0f)

        // Partículas sutiles de polvo brillando
        val particleCount = 80
        val pTime = timeSimSecs * 0.5f
        for (i in 0 until particleCount) {
            // Pseudo-random deterministic placement
            val hash1 = (i * 179 + 31) % 1000 / 1000f
            val hash2 = (i * 313 + 71) % 1000 / 1000f
            
            val pz = ((hash1 + pTime * 0.1f) % 1.0f)
            val pxOrig = hash2 * 2f - 1f // -1 to 1 local
            val pyOrig = kotlin.math.sin(pTime + i) * 0.3f
            
            // Perspective Particle
            val perspective = 1.0f / (pz * 3f + 0.1f)
            val px = center.x + pxOrig * width * perspective
            val py = center.y + pyOrig * height * perspective - (pz * height * 0.5f)
            
            val globalCIndex1 = (phaseBase + pz).toInt() % ondaColors.size
            val globalCIndex2 = (globalCIndex1 + 1) % ondaColors.size
            val pColorFrac = (phaseBase + pz) - (phaseBase + pz).toInt()
            
            // Lerp is an androidx compose internal utility, but we can do it manually for stability:
            val c1 = ondaColors[globalCIndex1]
            val c2 = ondaColors[globalCIndex2]
            
            val colorLerp = Color(
                red = c1.red + (c2.red - c1.red) * pColorFrac,
                green = c1.green + (c2.green - c1.green) * pColorFrac,
                blue = c1.blue + (c2.blue - c1.blue) * pColorFrac,
                alpha = (1f - pz) * 0.4f * (0.3f + synthEngine.audioLevelTrigger * 0.5f)
            )

            if (px in -100f..width+100f && py in -100f..height+100f) {
                drawCircle(
                    color = colorLerp,
                    radius = 3.dp.toPx() * perspective * 0.2f * (1f + synthEngine.trebleTrigger * 1.5f),
                    center = Offset(px, py)
                )
            }
        }

        // 3D parameters
        val linesCount = 28
        val pointsPerLine = 80

        // Ángulos de cámara
        val angleY = -Math.PI.toFloat() * 0.25f // cámara gira 45 grados para perspectiva diagonal
        val angleX = Math.PI.toFloat() * 0.12f // cámara inclinada ligeramente desde arriba

        fun project3D(x: Float, y: Float, z: Float): Offset {
            val x1 = x * kotlin.math.cos(angleY) - z * kotlin.math.sin(angleY)
            val z1 = x * kotlin.math.sin(angleY) + z * kotlin.math.cos(angleY)
            
            val y2 = y * kotlin.math.cos(angleX) - z1 * kotlin.math.sin(angleX)
            val z2 = y * kotlin.math.sin(angleX) + z1 * kotlin.math.cos(angleX)
            
            val camZ = z2 + 800f 
            // Avoid division by zero
            val perspective = 1000f / camZ.coerceAtLeast(10f)
            
            return Offset(center.x + x1 * perspective, center.y + y2 * perspective + 150f)
        }

        // Dibujar de atrás hacia adelante
        for (j in linesCount downTo 0) {
            val normalizedZ = j.toFloat() / linesCount 
            if (normalizedZ > 1.0f) continue

            val meshPath = Path()
            
            // Determinar color de la línea
            val linePhase = phaseBase + (1.0f - normalizedZ) * 2.0f // Gradiente abarca 2 colores vecinos espacialmente
            
            val cIdx1 = linePhase.toInt() % ondaColors.size
            val cIdx2 = (cIdx1 + 1) % ondaColors.size
            val cFrac = linePhase - linePhase.toInt()
            
            val lC1 = ondaColors[cIdx1]
            val lC2 = ondaColors[cIdx2]
            val meshColorStr = Color(
                red = lC1.red + (lC2.red - lC1.red) * cFrac,
                green = lC1.green + (lC2.green - lC1.green) * cFrac,
                blue = lC1.blue + (lC2.blue - lC1.blue) * cFrac
            )

            // Profundidad de Campo Fake (Bokeh effect param)
            val strokeWidthNormal = when {
                normalizedZ < 0.2f -> 2.5f // sharp front
                normalizedZ < 0.6f -> 4.5f // slightly blurry core
                else -> 8f // blurry back
            }
            
            val baseAlphaVary = when {
                normalizedZ < 0.15f -> 0.95f
                normalizedZ < 0.6f -> 0.8f
                else -> 0.45f
            }

            var drawnFirst = false

            for (i in 0..pointsPerLine) {
                // xMesh goes from -1500 to +1500 to cover the diagonal rotation
                val xMesh = -1500f + (i.toFloat() / pointsPerLine) * 3000f
                val zMesh = -300f + j * 30f // Depth range 

                // Fluctuaciones de onda complejas
                val baseWave = kotlin.math.sin(xMesh * 0.003f + timeSimSecs * 2.5f + j * 0.15f).toFloat()
                val secWave = kotlin.math.cos(xMesh * 0.005f - timeSimSecs * 1.5f + j * 0.08f).toFloat()
                val trebleFluctuation = kotlin.math.sin(xMesh * 0.08f + timeSimSecs * 10f).toFloat() * synthEngine.trebleTrigger * 40f

                val modAmp = 100f + synthEngine.bassTrigger * 350f
                val yMesh = (baseWave * modAmp) + (secWave * modAmp * 0.4f) + trebleFluctuation

                val projected = project3D(xMesh, yMesh, zMesh)

                if (!drawnFirst) {
                    meshPath.moveTo(projected.x, projected.y)
                    drawnFirst = true
                } else {
                    meshPath.lineTo(projected.x, projected.y)
                }
            }
            
            // Respiración de la profundidad con frecuencias altas
            val breath = 1f + synthEngine.trebleTrigger * 0.3f
            
            // Background lines become blurry via thick transparent stroke
            drawPath(
                path = meshPath,
                color = meshColorStr.copy(alpha = baseAlphaVary * 0.3f),
                style = Stroke(width = strokeWidthNormal.dp.toPx() * breath * 1.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            
            // Central core sharp stroke
            val coreStrokeW = if (normalizedZ < 0.3f) 1.5.dp.toPx() else (strokeWidthNormal.dp.toPx() * 0.8f)
            val coreAlpha = if (normalizedZ < 0.3f) 1.0f else baseAlphaVary * 0.6f
            
            drawPath(
                path = meshPath,
                color = meshColorStr.copy(alpha = coreAlpha),
                style = Stroke(width = coreStrokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            
            // Render white hot core for extreme bright waves close up
            if (normalizedZ < 0.15f && synthEngine.bassTrigger > 0.4f) {
                drawPath(
                    path = meshPath,
                    color = Color.White.copy(alpha = 0.5f * synthEngine.bassTrigger),
                    style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

// 6. VIAJE INFINITO (Scrolling vector Tron grid mountains)
@Composable
fun InfiniteVoyageVisualizer(synthEngine: DiskManSynthEngine) {
    val infiniteTransition = rememberInfiniteTransition(label = "InfiniteVoyage")
    val scrollOffsetFactor by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scroll"
    )

    // Generate highway space debris particles (Ultra High Definition - 15000 particles)
    val debrisCount = 15000
    val particles = remember {
        List(debrisCount) {
            val size = 0.3f + Random.nextFloat() * 1.8f
            // random X/Y screen offsets and Z depth from 0.05 to 4.0
            CyberParticle(
                x = -2500f + Random.nextFloat() * 5000f,
                y = -1500f + Random.nextFloat() * 3000f,
                z = 0.05f + Random.nextFloat() * 4.0f,
                size = size,
                colorType = Random.nextInt(4)
            )
        }
    }

    LaunchedEffect(synthEngine.isPlaying) {
        var lastTime = System.nanoTime()
        while (true) {
            withFrameMillis {
                val now = System.nanoTime()
                val delta = (now - lastTime) / 1_000_000_000f
                lastTime = now

                val playFactor = if (synthEngine.isPlaying) 4.5f else 0.5f // increased significantly
                val speedCoeff = (0.35f + synthEngine.bassTrigger * 1.5f) * playFactor

                particles.forEach { p ->
                    // Fly closer in Z
                    p.z -= speedCoeff * delta
                    if (p.z <= 0.05f) {
                        p.z = 4.0f // reset to background deep space
                        p.x = -2500f + Random.nextFloat() * 5000f
                        p.y = -1500f + Random.nextFloat() * 3000f
                    }
                }
            }
        }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height
        val center = Offset(width / 2f, height / 2f)
        val horizonY = height * 0.55f // slightly lower horizon for a majestic sky focus
        val scanlineCount = 20

        // Draw starry sky backdrop with deep rich gradient
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF030014), Color(0xFF10002b), Color(0xFF000000)),
                endY = horizonY
            )
        )
        // Draw floor backdrop
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF000000), Color(0xFF010b14)),
                startY = horizonY
            ),
            topLeft = Offset(0f, horizonY),
            size = Size(width, height - horizonY)
        )

        // Draw thousands of 3D cyber space particles flying towards camera
        particles.forEach { p ->
            val scale = 1.0f / p.z
            val sx = center.x + p.x * scale
            // Let them be rendered above and below slightly
            val sy = center.y + (p.y - 300f) * scale * 0.5f

            if (sx in -100f..(width + 100f) && sy in -100f..(height + 100f) && p.z in 0.05f..4.0f) {
                // Dim particles far away, bright when close
                val alphaBase = ((4.0f - p.z) / 3.95f).coerceIn(0f, 1f)
                val treblePulse = synthEngine.trebleTrigger * 0.5f
                val alpha = (alphaBase * (0.5f + treblePulse)).coerceIn(0f, 1f)
                val radius = (p.size * scale * 0.6f).coerceAtMost(25f).coerceAtLeast(0.5f)
                val color = when (p.colorType) {
                    0 -> Color(0xFF00FFCC) // Cyber Teal
                    1 -> Color(0xFFFF007F) // Cyber Pink
                    2 -> Color(0xFF7B2CBF) // Deep Cyber Purple
                    else -> Color.White
                }
                drawCircle(
                    color = color.copy(alpha = alpha),
                    radius = radius,
                    center = Offset(sx, sy)
                )
            }
        }

        // 2. Converging retro horizon lines on the ground with high density
        val gridLines = 40 // More lines for 4k look
        val centerHorizonX = width / 2f
        for (col in -gridLines..gridLines*2) { // Spread widely to cover extreme aspect ratios
            val startRatio = col.toFloat() / gridLines
            val xBottom = (width * startRatio)
            
            // To ensure smooth perspective convergence
            val horizonXOffset = (xBottom - centerHorizonX) * 0.05f
            
            val path = Path()
            path.moveTo(centerHorizonX + horizonXOffset, horizonY)
            path.lineTo(xBottom, height)

            drawPath(
                path = path,
                color = Color(0xFF00FFCC).copy(alpha = 0.12f),
                style = Stroke(width = 1.5f)
            )
            // Added treble reactive super-lines for the ground
            if (synthEngine.trebleTrigger > 0.4f && col % 3 == 0) {
                drawPath(
                    path = path,
                    color = Color.White.copy(alpha = synthEngine.trebleTrigger * 0.3f),
                    style = Stroke(width = 3f)
                )
            }
        }

        // Horizontal perspective lines scrolling in Z direction (exponential space)
        for (row in 0 until scanlineCount) {
            val rowYProgress = ((row.toFloat() + scrollOffsetFactor) / scanlineCount).coerceIn(0f, 1f)
            val currentY = horizonY + (height - horizonY) * (rowYProgress * rowYProgress * rowYProgress)

            val lineAlpha = (rowYProgress * 0.4f).coerceIn(0f, 1f)
            val strokeW = (1f + rowYProgress * 4.5f).dp.toPx()
            drawLine(
                color = Color(0xFF00FFCC).copy(alpha = lineAlpha),
                start = Offset(0f, currentY),
                end = Offset(width, currentY),
                strokeWidth = strokeW
            )
        }

        // --- REACTIVE WIREFRAME MOUNTAINS 4K (Multiple layers, huge dynamic crests) ---
        val mountainLayersCount = 3
        
        for (layerIdx in mountainLayersCount - 1 downTo 0) {
            val layerZ = 1f + layerIdx.toFloat() * 1.5f
            val segments = 120 // Ultra high definition geometry
            val stepX = width / segments
            
            val mountainPathLeft = Path()
            val mountainPathRight = Path()
            
            val layerYBase = horizonY - layerIdx * 15f
            mountainPathLeft.moveTo(0f, layerYBase)
            mountainPathRight.moveTo(width, layerYBase)

            for (seg in 0..segments) {
                val currX = seg * stepX
                val segNorm = seg.toFloat() * 0.08f
                
                // Complex perlin-like superposition for intricate crests & valleys
                val waveLeft = sin(segNorm * layerZ) * cos(segNorm * 0.5f + layerZ) + sin(segNorm * 2.1f) * 0.3f
                val waveRight = cos(segNorm * layerZ + 1.8f) * sin(segNorm * 0.6f + layerZ) + sin(segNorm * 1.9f) * 0.3f
                
                // Extreme pulsing height linked to Bass trigger (Vastly increased amplitude)
                val rawHeight = 80f + synthEngine.bassTrigger * 650f
                val effectiveHeight = rawHeight / layerZ
                
                // Keep the center highway clear by fading out the mountains towards the middle
                val rawLeftFadeFactor = (segments - seg).toFloat() / segments
                val leftFadeSmooth = (rawLeftFadeFactor * 1.5f).coerceIn(0f, 1f)
                val leftY = layerYBase - max(0f, waveLeft.toFloat()) * effectiveHeight * leftFadeSmooth * leftFadeSmooth * leftFadeSmooth * 3f
                
                val rawRightFadeFactor = seg.toFloat() / segments
                val rightFadeSmooth = (rawRightFadeFactor * 1.5f).coerceIn(0f, 1f)
                val rightY = layerYBase - max(0f, waveRight.toFloat()) * effectiveHeight * rightFadeSmooth * rightFadeSmooth * rightFadeSmooth * 3f

                mountainPathLeft.lineTo(currX, leftY)
                mountainPathRight.lineTo(currX, rightY)
            }
            
            // Draw complex geometry
            val baseAlpha = (1.0f - layerIdx.toFloat() / mountainLayersCount) * 0.8f
            val baseColorLeft = Color(0xFFFF007F)
            val baseColorRight = Color(0xFF00FFCC)
            val strokeThick = (1.5f + (mountainLayersCount - layerIdx) * 1.2f).dp.toPx()

            drawPath(
                path = mountainPathLeft,
                color = baseColorLeft.copy(alpha = baseAlpha * (0.6f + synthEngine.audioLevelTrigger * 0.4f)),
                style = Stroke(width = strokeThick, join = StrokeJoin.Round)
            )
            // Add volumetric inner glow/highlight to mountains for 4K glass aesthetic
            drawPath(
                path = mountainPathLeft,
                color = Color.White.copy(alpha = baseAlpha * 0.4f),
                style = Stroke(width = strokeThick * 0.3f, join = StrokeJoin.Round)
            )

            drawPath(
                path = mountainPathRight,
                color = baseColorRight.copy(alpha = baseAlpha * (0.6f + synthEngine.audioLevelTrigger * 0.4f)),
                style = Stroke(width = strokeThick, join = StrokeJoin.Round)
            )
            drawPath(
                path = mountainPathRight,
                color = Color.White.copy(alpha = baseAlpha * 0.4f),
                style = Stroke(width = strokeThick * 0.3f, join = StrokeJoin.Round)
            )
        }

        // Draw bright horizon glow divider to separate heaven and earth
        drawLine(
            color = Color.White.copy(alpha = 0.8f + synthEngine.bassTrigger * 0.2f),
            start = Offset(0f, horizonY),
            end = Offset(width, horizonY),
            strokeWidth = (2f + synthEngine.bassTrigger * 4f).dp.toPx()
        )
        // Add neon bleed glow effect
        drawLine(
            color = Color(0xFF00FFCC).copy(alpha = 0.5f),
            start = Offset(0f, horizonY),
            end = Offset(width, horizonY),
            strokeWidth = 8.dp.toPx()
        )
    }
}

private class CyberParticle(
    var x: Float,
    var y: Float,
    var z: Float,
    val size: Float,
    val colorType: Int
)

// 7. LLUVIA (Matrix Digital Rain)
@Composable
fun MatrixRainVisualizer(synthEngine: DiskManSynthEngine) {
    val rainColors = remember {
        listOf(
            Color(0xFFFF0000), // Rojo puro
            Color(0xFFD60036), // Carmín
            Color(0xFFE34234), // Bermellón
            Color(0xFFFFA500), // Naranja brillante
            Color(0xFFFF7F50), // Coral
            Color(0xFFFA8072), // Salmón
            Color(0xFFFFBF00), // Ámbar
            Color(0xFFFFD700), // Oro
            Color(0xFFFFFF00), // Amarillo brillante
            Color(0xFFFFFDD0), // Crema
            Color(0xFFFFDB58), // Mostaza
            Color(0xFF00FF00), // Verde
            Color(0xFFBFFF00), // Lima
            Color(0xFF008000), // Verde puro
            Color(0xFF808000), // Oliva
            Color(0xFF50C878), // Esmeralda
            Color(0xFF98FF98), // Menta
            Color(0xFF40E0D0), // Turquesa
            Color(0xFF00FFFF), // Cian
            Color(0xFF87CEEB), // Celeste
            Color(0xFF000080), // Azul Marino
            Color(0xFF4B0082), // Índigo
            // Culmina en una mezcla vibrante de:
            Color(0xFFEE82EE), // Violeta vívido
            Color(0xFF800080), // Morado rico
            Color(0xFF6A0DAD), // Púrpura real
            Color(0xFFFF00FF), // Magenta intenso
            Color(0xFFFF1493), // Fucsia brillante
            Color(0xFFFFC0CB)  // Rosa puro
        )
    }

    var timeSimSecs by remember { mutableFloatStateOf(0f) }

    val dropCount = 1146 // 40% menos partículas en total
    val drops = remember {
        List(dropCount) {
            MatrixDrop(
                // Expandir en X para cubrir posibles anchos extremos
                x = -0.2f + Random.nextFloat() * 1.4f,
                y = Random.nextFloat() * 1.5f - 0.5f,
                speed = 0.3f + Random.nextFloat() * 0.8f,
                length = 0.15f + Random.nextFloat() * 0.5f,
                thickness = 0.5f + Random.nextFloat() * 1.8f // Más finas y detalladas
            )
        }
    }

    LaunchedEffect(synthEngine.isPlaying) {
        var lastTime = System.nanoTime()
        while (true) {
            withFrameMillis {
                val now = System.nanoTime()
                val delta = (now - lastTime) / 1_000_000_000f
                lastTime = now

                // 20% más lento globalmente (0.8x en vez de 1.0x)
                val playFactor = if (synthEngine.isPlaying) 0.8f else 0.16f
                val globalSpeed = (1.0f + synthEngine.bassTrigger * 1.5f) * playFactor
                timeSimSecs += delta * globalSpeed

                val trebleJitter = synthEngine.trebleTrigger * 0.2f

                drops.forEach { d ->
                    d.y += d.speed * delta * globalSpeed
                    if (d.y - d.length > 1.2f) {
                        d.y = -0.1f - Random.nextFloat() * 0.5f
                        d.x = -0.2f + Random.nextFloat() * 1.4f
                        d.length = 0.15f + Random.nextFloat() * 0.5f + trebleJitter
                        d.speed = 0.3f + Random.nextFloat() * 0.8f
                    }
                }
            }
        }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height

        drawRect(
            color = Color(0xFF020005) // Deep Black Background
        )

        val topColorsList = rainColors.take(22)
        val bottomColorsList = rainColors.drop(22)

        val topPhase = (timeSimSecs / 40.0f) % topColorsList.size
        val tIdx1 = topPhase.toInt() % topColorsList.size
        val tIdx2 = (tIdx1 + 1) % topColorsList.size
        val tFrac = topPhase - topPhase.toInt()
        val tc1 = topColorsList[tIdx1]
        val tc2 = topColorsList[tIdx2]

        val currentTopColor = Color(
            red = tc1.red + (tc2.red - tc1.red) * tFrac,
            green = tc1.green + (tc2.green - tc1.green) * tFrac,
            blue = tc1.blue + (tc2.blue - tc1.blue) * tFrac
        )

        val botPhase = (timeSimSecs / 40.0f) % bottomColorsList.size
        val bIdx1 = botPhase.toInt() % bottomColorsList.size
        val bIdx2 = (bIdx1 + 1) % bottomColorsList.size
        val bFrac = botPhase - botPhase.toInt()
        val bc1 = bottomColorsList[bIdx1]
        val bc2 = bottomColorsList[bIdx2]

        val currentBotColor = Color(
            red = bc1.red + (bc2.red - bc1.red) * bFrac,
            green = bc1.green + (bc2.green - bc1.green) * bFrac,
            blue = bc1.blue + (bc2.blue - bc1.blue) * bFrac
        )

        drops.forEach { d ->
            val px = d.x * width
            val headY = d.y * height
            val tailY = headY - d.length * height

            if (tailY > height || headY < 0) return@forEach

            // Mayor detalle para caracteres de la lluvia digital
            val segmentHeight = 8.dp.toPx() 
            val spacing = 2.dp.toPx()

            val numSegments = ((headY - tailY) / (segmentHeight + spacing)).toInt().coerceAtLeast(1)

            for (i in 0..numSegments) {
                val segY = headY - i * (segmentHeight + spacing)

                if (segY < 0 || segY > height + segmentHeight) continue

                val screenYFrac = (segY / height).coerceIn(0f, 1f)
                val cSegR = currentTopColor.red + (currentBotColor.red - currentTopColor.red) * screenYFrac
                val cSegG = currentTopColor.green + (currentBotColor.green - currentTopColor.green) * screenYFrac
                val cSegB = currentTopColor.blue + (currentBotColor.blue - currentTopColor.blue) * screenYFrac
                
                // Efecto trail
                val progress = 1.0f - (i.toFloat() / numSegments)
                val dropAlpha = progress * kotlin.math.sqrt(progress) // progress^1.5 
                val audioAlphaPulse = synthEngine.audioLevelTrigger * 0.3f
                val finalAlpha = (dropAlpha * (0.5f + audioAlphaPulse)).coerceIn(0f, 1f)

                val isHead = (i == 0 || (i == 1 && synthEngine.trebleTrigger > 0.4f))

                val segColor = if (isHead) {
                    Color(cSegR, cSegG, cSegB, (finalAlpha + 0.4f).coerceIn(0f, 1f))
                } else {
                    Color(cSegR, cSegG, cSegB, finalAlpha)
                }

                drawLine(
                    color = segColor,
                    start = Offset(px, segY - segmentHeight),
                    end = Offset(px, segY),
                    strokeWidth = d.thickness.dp.toPx() * (if (isHead) 1.5f else 1f)
                )
            }
        }
    }
}

private class MatrixDrop(
    var x: Float,
    var y: Float,
    var speed: Float,
    var length: Float,
    val thickness: Float
)


// 8. ESFERA (Spherical Wireframe Mesh)
@Composable
fun EsferaVisualizer(synthEngine: DiskManSynthEngine) {
    val infiniteTransition = rememberInfiniteTransition(label = "esfera_time")
    
    // 27 colors over 40 seconds each = 1080 seconds for a full loop
    val colorPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 27f,
        animationSpec = infiniteRepeatable(
            animation = tween(1080000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "esfera_color"
    )

    val rotYPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = Math.PI.toFloat() * 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(22000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotY"
    )

    val rotZPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = Math.PI.toFloat() * 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(37000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotZ"
    )
    
    val timeSim by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "timeSim"
    )

    val colors = remember {
        listOf(
            Color(0xFFFF0000), // 1. pure red
            Color(0xFF960018), // 2. deep carmine
            Color(0xFFE34234), // 3. vibrant vermilion
            Color(0xFFFFA500), // 4. bright orange
            Color(0xFFFF7F50), // 5. coral
            Color(0xFFFA8072), // 6. salmon
            Color(0xFFFFBF00), // 7. warm amber
            Color(0xFFFFD700), // 8. bright gold
            Color(0xFFFFFF00), // 9. brilliant yellow
            Color(0xFFFFFDD0), // 10. pale cream
            Color(0xFFFFDB58), // 11. earthy mustard
            Color(0xFFBFFF00), // 12. vivid lime
            Color(0xFF00FF00), // 13. pure green
            Color(0xFF556B2F), // 14. deep olive
            Color(0xFF50C878), // 15. rich emerald
            Color(0xFF98FF98), // 16. soft mint
            Color(0xFF40E0D0), // 17. light turquoise
            Color(0xFF00FFFF), // 18. pure cyan
            Color(0xFF87CEEB), // 19. pale celestial blue
            Color(0xFF000080), // 20. deep navy blue
            Color(0xFF4B0082), // 21. deep indigo
            Color(0xFF8A2BE2), // 22. vivid violet
            Color(0xFF4E0041), // 23. rich morado
            Color(0xFF7851A9), // 24. royal purple
            Color(0xFFFF00FF), // 25. intense magenta
            Color(0xFFFD3F92), // 26. brilliant fuchsia
            Color(0xFFFFC0CB)  // 27. pure pink
        )
    }

    val latCount = 20
    val lonCount = 30
    
    // Mesh connectivity: List of pairs of indices
    val connections = remember {
        val edges = mutableListOf<Pair<Int, Int>>()
        for (lat in 0 until latCount) {
            for (lon in 0 until lonCount) {
                val idx = lat * lonCount + lon
                // connect to next lon
                val nextLon = lat * lonCount + ((lon + 1) % lonCount)
                edges.add(idx to nextLon)
                // connect to next lat
                if (lat < latCount - 1) {
                    val nextLat = (lat + 1) * lonCount + lon
                    edges.add(idx to nextLat)
                    
                    // Add some diagonal connections for "spiderweb/polyhedral" look
                    if ((lat + lon) % 4 == 0) {
                       val nextLatLon = (lat + 1) * lonCount + ((lon + 1) % lonCount)
                       edges.add(idx to nextLatLon)
                    }
                }
            }
        }
        edges
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val c1Index = (colorPhase.toInt()) % 27
        val c2Index = (colorPhase.toInt() + 1) % 27
        val fraction = colorPhase - colorPhase.toInt()
        val glowColor = lerpColor(colors[c1Index], colors[c2Index], fraction)

        // Void background
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF150A2D).copy(alpha = 0.5f + synthEngine.bassTrigger * 0.2f), 
                    Color(0xFF050110), 
                    Color.Black
                ),
                center = center,
                radius = size.maxDimension * 0.8f
            ),
            size = size
        )

        // Base transform variables
        val radiusBase = size.minDimension * 0.35f
        val pulse = 1f + synthEngine.bassTrigger * 0.3f
        val currentRadius = radiusBase * pulse

        val cx = center.x
        val cy = center.y

        fun project(x: Float, y: Float, z: Float): Offset? {
            // Apply rotY and rotZ
            val cosY = Math.cos(rotYPhase.toDouble()).toFloat()
            val sinY = Math.sin(rotYPhase.toDouble()).toFloat()
            val x1 = x * cosY - z * sinY
            val z1 = x * sinY + z * cosY

            val cosZ = Math.cos(rotZPhase.toDouble()).toFloat()
            val sinZ = Math.sin(rotZPhase.toDouble()).toFloat()
            val x2 = x1 * cosZ - y * sinZ
            val y2 = x1 * sinZ + y * cosZ

            val camZ = z1 + 3f // Camera distance
            if (camZ < 0.1f) return null

            val perspective = 2.5f / camZ
            return Offset(
                cx + x2 * currentRadius * perspective,
                cy + y2 * currentRadius * perspective
            )
        }

        val projectedPoints = Array<Offset?>(latCount * lonCount) { null }
        val zIndices = FloatArray(latCount * lonCount)
        
        // Calculate point positions with dynamic noise
        for (lat in 0 until latCount) {
            val theta = Math.PI.toFloat() * lat / (latCount - 1)
            for (lon in 0 until lonCount) {
                val phi = Math.PI.toFloat() * 2 * lon / lonCount
                
                // Add organic irregularity that morphs with synth time
                val noiseX = Math.sin((theta * 5f + timeSim * 0.6f).toDouble()).toFloat() * 0.15f
                val noiseY = Math.cos((phi * 4f - timeSim * 0.4f).toDouble()).toFloat() * 0.15f
                val noiseZ = Math.sin((theta * 3f + phi * 3f + timeSim * 0.8f).toDouble()).toFloat() * 0.15f
                
                val nx = Math.sin(theta.toDouble()).toFloat() * Math.cos(phi.toDouble()).toFloat() + noiseX
                val ny = Math.cos(theta.toDouble()).toFloat() + noiseY
                val nz = Math.sin(theta.toDouble()).toFloat() * Math.sin(phi.toDouble()).toFloat() + noiseZ

                val length = Math.sqrt((nx*nx + ny*ny + nz*nz).toDouble()).toFloat()
                val px = nx / length
                val py = ny / length
                val pz = nz / length

                val idx = lat * lonCount + lon
                projectedPoints[idx] = project(px, py, pz)
                
                // Keep Z for depth
                val cosY = Math.cos(rotYPhase.toDouble()).toFloat()
                val sinY = Math.sin(rotYPhase.toDouble()).toFloat()
                val rz = px * sinY + pz * cosY
                zIndices[idx] = rz
            }
        }

        // Draw background terrain grids (floor & ceiling)
        val gridLines = 20
        val terrainPulse = 1f + synthEngine.audioLevelTrigger * 0.15f
        for (i in -gridLines..gridLines) {
            val tx1 = i.toFloat() / gridLines * 5f
            val tz1 = -5f
            val p1Bot = project(tx1, 2.5f * terrainPulse, tz1)
            val p2Bot = project(tx1, 2.5f * terrainPulse, 5f)
            val p1Top = project(tx1, -2.5f * terrainPulse, tz1)
            val p2Top = project(tx1, -2.5f * terrainPulse, 5f)

            if (p1Bot != null && p2Bot != null) drawLine(color = glowColor.copy(alpha = 0.45f), start = p1Bot, end = p2Bot, strokeWidth = 2.5f)
            if (p1Top != null && p2Top != null) drawLine(color = glowColor.copy(alpha = 0.35f), start = p1Top, end = p2Top, strokeWidth = 2f)

            val tz2 = i.toFloat() / gridLines * 5f
            val p3Bot = project(-5f, 2.5f * terrainPulse, tz2)
            val p4Bot = project(5f, 2.5f * terrainPulse, tz2)
            val p3Top = project(-5f, -2.5f * terrainPulse, tz2)
            val p4Top = project(5f, -2.5f * terrainPulse, tz2)
            
            if (p3Bot != null && p4Bot != null) drawLine(color = glowColor.copy(alpha = 0.45f), start = p3Bot, end = p4Bot, strokeWidth = 2.5f)
            if (p3Top != null && p4Top != null) drawLine(color = glowColor.copy(alpha = 0.35f), start = p3Top, end = p4Top, strokeWidth = 2f)
        }

        // Inner volumetric glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glowColor.copy(alpha = 0.6f * pulse), Color.Transparent),
                center = center,
                radius = currentRadius * 0.9f
            )
        )

        val flashIdx = (timeSim * 20f).toInt() % Math.max(1, connections.size)

        // Draw mesh connections
        for (i in connections.indices) {
            val (i1, i2) = connections[i]
            val pt1 = projectedPoints[i1]
            val pt2 = projectedPoints[i2]
            
            if (pt1 != null && pt2 != null) {
                val zAvg = (zIndices[i1] + zIndices[i2]) / 2f
                val distAlpha = ((zAvg + 1f) / 2f).coerceIn(0.15f, 1f)
                
                // Treble flashing on specific edges
                val isFlashing = (i % 9 == flashIdx % 9) && (synthEngine.trebleTrigger > 0.4f)
                val isBassActive = synthEngine.bassTrigger > 0.4f
                val lineAlpha = if (isFlashing) {
                    (distAlpha + 0.5f).coerceIn(0f, 1f)
                } else {
                    distAlpha * (0.6f + synthEngine.audioLevelTrigger * 0.4f)
                }
                
                val lineWidth = if (isFlashing) {
                    3f.dp.toPx()
                } else if (isBassActive && zAvg > 0f) {
                    2f.dp.toPx()
                } else {
                    1f.dp.toPx() + (distAlpha * 1.5f.dp.toPx())
                }

                drawLine(
                    color = glowColor.copy(alpha = lineAlpha),
                    start = pt1,
                    end = pt2,
                    strokeWidth = lineWidth
                )
            }
        }
        
        // Draw pinpoint vertices
        for (i in projectedPoints.indices) {
            val pt = projectedPoints[i]
            if (pt != null) {
                val z1 = zIndices[i]
                if (z1 > 0.3f) { // front facing
                    val flareAlpha = ((z1 + 1f) / 2f).coerceIn(0f, 1f) * synthEngine.trebleTrigger
                    if (flareAlpha > 0.2f) {
                        drawCircle(
                            color = glowColor.copy(alpha = flareAlpha),
                            center = pt,
                            radius = 2.5f.dp.toPx() * flareAlpha
                        )
                    }
                }
            }
        }
    }
}

// 9. RITMO (Dual Progressive Volumetric Waveform Knot)
@Composable
fun RitmoVisualizer(synthEngine: DiskManSynthEngine) {
    val infiniteTransition = rememberInfiniteTransition(label = "ritmo_time")
    
    // 14 pairs over 45 seconds each = 630 seconds for a full loop
    val colorPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 14f,
        animationSpec = infiniteRepeatable(
            animation = tween(630000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ritmo_color"
    )

    val timeSim by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "timeSim"
    )

    val rotYPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = Math.PI.toFloat() * 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(35000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotY"
    )

    val rotZPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = Math.PI.toFloat() * 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(55000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotZ"
    )

    val colorPairs = remember {
        listOf(
            Pair(Color(0xFFFF0000), Color(0xFFFFFF00)), // 1. Pure Red / Bright Yellow
            Pair(Color(0xFF960018), Color(0xFFFFD700)), // 2. Deep Carmine / Bright Gold
            Pair(Color(0xFFE34234), Color(0xFFFFDB58)), // 3. Vibrant Vermilion / Earthy Mustard
            Pair(Color(0xFFFFA500), Color(0xFFBFFF00)), // 4. Bright Orange / Vivid Lime
            Pair(Color(0xFFFF7F50), Color(0xFF40E0D0)), // 5. Coral / Light Turquoise
            Pair(Color(0xFFFA8072), Color(0xFF4E0041)), // 6. Salmon / Rich Morado
            Pair(Color(0xFFFFBF00), Color(0xFFFD3F92)), // 7. Warm Amber / Brilliant Fuchsia
            Pair(Color(0xFFFFFDD0), Color(0xFFFF00FF)), // 8. Pale Cream / Intense Magenta
            Pair(Color(0xFF00FF00), Color(0xFF98FF98)), // 9. Pure Green / Soft Mint
            Pair(Color(0xFF556B2F), Color(0xFF000080)), // 10. Deep Olive / Deep Navy Blue
            Pair(Color(0xFF50C878), Color(0xFF7851A9)), // 11. Rich Emerald / Royal Purple
            Pair(Color(0xFF00FFFF), Color(0xFF8A2BE2)), // 12. Pure Cyan / Vivid Violet
            Pair(Color(0xFF87CEEB), Color(0xFFFFC0CB)), // 13. Pale Celestial Blue / Pure Pink
            Pair(Color(0xFF4B0082), Color(0xFFEE82EE))  // 14. Deep Indigo / Violet
        )
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = center.x
        val cy = center.y

        // Absolute pure black void
        drawRect(Color.Black)

        val normalizedPhase = colorPhase % 14f
        val step = normalizedPhase.toInt() // 0 to 13
        val subFraction = normalizedPhase - step
        
        // 45s total step: 40s hold ( ~88.8% ), 5s transition ( ~11.2% )
        val transitionFraction = if (subFraction < 0.888f) 0f else ((subFraction - 0.888f) / 0.112f).coerceIn(0f, 1f)
        
        val c1Index = step
        val c2Index = (step + 1) % 14
        
        val activeColor1 = lerpColor(colorPairs[c1Index].first, colorPairs[c2Index].first, transitionFraction)
        val activeColor2 = lerpColor(colorPairs[c1Index].second, colorPairs[c2Index].second, transitionFraction)

        val pulse = 1f + synthEngine.bassTrigger * 0.35f
        val radiusBase = size.minDimension * 0.45f * pulse
        val trebleActive = synthEngine.trebleTrigger > 0.3f
        
        val filaments = 100
        val pointsPerFilament = 50
        
        // Base rotations
        val cosY1 = Math.cos(rotYPhase.toDouble()).toFloat()
        val sinY1 = Math.sin(rotYPhase.toDouble()).toFloat()
        val cosZ1 = Math.cos(rotZPhase.toDouble()).toFloat()
        val sinZ1 = Math.sin(rotZPhase.toDouble()).toFloat()
        
        // Intense audio waveform twist reaction
        val audioTwist = synthEngine.audioLevelTrigger * 1.2f
        val cosTwist = Math.cos(audioTwist.toDouble()).toFloat()
        val sinTwist = Math.sin(audioTwist.toDouble()).toFloat()

        fun project(x: Float, y: Float, z: Float): Pair<Offset, Float>? {
            // Apply base rotation
            val x1 = x * cosY1 - z * sinY1
            val z1 = x * sinY1 + z * cosY1

            val x2 = x1 * cosZ1 - y * sinZ1
            val y2 = x1 * sinZ1 + y * cosZ1
            
            // Apply audio-reactive twist
            val x3 = x2 * cosTwist - z1 * sinTwist
            val z3 = x2 * sinTwist + z1 * cosTwist

            val camZ = z3 + 3.5f
            if (camZ < 0.1f) return null

            val perspective = 2.8f / camZ
            return Pair(
                Offset(
                    cx + x3 * radiusBase * perspective,
                    cy + y2 * radiusBase * perspective
                ),
                camZ
            )
        }

        // Draw overlapping waveforms
        for (i in 0 until filaments) {
            val fNormalized = i.toFloat() / filaments
            val fOffset = fNormalized * Math.PI.toFloat() * 2f
            
            val isStrand2 = i % 2 == 0
            val strandColor = if (isStrand2) activeColor2 else activeColor1
            
            val audioDeform = synthEngine.audioLevelTrigger * 1.5f + (if (trebleActive && i % 4 == 0) 1.2f else 0f)

            var lastPt: Pair<Offset, Float>? = null

            for (p in 0..pointsPerFilament) {
                val pNormalized = p.toFloat() / pointsPerFilament
                val t = pNormalized * Math.PI.toFloat() * 2f
                
                // Torus knot / Lissajous coordinates
                // P, Q knot parameters morph slightly with time
                val pqTime = timeSim * 0.1f
                val pKnot = 3f + Math.sin(pqTime.toDouble()).toFloat() * 0.5f // ~3 
                val qKnot = 7f + Math.cos(pqTime.toDouble()).toFloat() * 0.5f // ~7
                
                val knotPhase = fOffset + timeSim * 1.5f
                
                val r = 0.6f + 0.4f * Math.cos((qKnot * t + knotPhase).toDouble()).toFloat()
                
                // Base 3D Knot position
                var px = r * Math.cos((pKnot * t + knotPhase).toDouble()).toFloat()
                var py = r * Math.sin((pKnot * t + knotPhase).toDouble()).toFloat()
                var pz = Math.sin((qKnot * t + knotPhase).toDouble()).toFloat() * 0.4f
                
                // Add extreme high frequency audio vibration to the filament
                if (synthEngine.audioLevelTrigger > 0.1f) {
                    val freq = 20f + i % 10
                    val vib = Math.sin((t * freq + timeSim * 10f).toDouble()).toFloat() * audioDeform * 0.05f
                    px += vib
                    py += vib
                    pz += vib
                }

                val proj = project(px, py, pz)
                if (proj != null) {
                    val (offset, depth) = proj

                    if (lastPt != null) {
                        val zDepthFiltered = ((depth + lastPt.first.y * 0f) - 1.5f).coerceIn(0.1f, 10f)
                        val strokeW = (2.5f / zDepthFiltered).coerceIn(0.5f, 5f) + if (trebleActive && p % 5 == 0) 1.5f else 0f
                        
                        // Distance alpha + pulse alpha + volumetric fade
                        val alphaRaw = (1f / (zDepthFiltered * 0.5f))
                        val filamentAlpha = alphaRaw.coerceIn(0.1f, 0.9f) * (0.6f + synthEngine.voiceTrigger * 0.4f)
                        
                        drawLine(
                            color = strandColor.copy(alpha = filamentAlpha),
                            start = lastPt.first,
                            end = offset,
                            strokeWidth = strokeW.dp.toPx(),
                            blendMode = androidx.compose.ui.graphics.BlendMode.Plus
                        )
                    }
                    lastPt = proj
                }
            }
        }
        
        // Core Volumetric Bloom (Center energy)
        val centerPulse = 1f + synthEngine.bassTrigger * 0.8f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    activeColor1.copy(alpha = 0.3f * centerPulse),
                    activeColor2.copy(alpha = 0.15f * centerPulse),
                    Color.Transparent
                ),
                center = center,
                radius = radiusBase * 0.8f
            ),
            blendMode = androidx.compose.ui.graphics.BlendMode.Screen
        )
    }
}

// 10. OSCILO (Horizontal Progressive Fiber Optic Intersecting Waves)
@Composable
fun OsciloVisualizer(synthEngine: DiskManSynthEngine) {
    val infiniteTransition = rememberInfiniteTransition(label = "oscilo_time")
    
    // 14 pairs over 40 seconds each + 5 sec transition = 45s * 14 = 630s
    val colorPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 14f,
        animationSpec = infiniteRepeatable(
            animation = tween(630000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "oscilo_color"
    )

    val timeSim by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "timeSim"
    )

    val colorPairs = remember {
        listOf(
            Pair(Color(0xFFFF0000), Color(0xFFFFFF00)), // 1. Pure Red / Bright Yellow
            Pair(Color(0xFF960018), Color(0xFFFFD700)), // 2. Deep Carmine / Bright Gold
            Pair(Color(0xFFE34234), Color(0xFFFFDB58)), // 3. Vibrant Vermilion / Earthy Mustard
            Pair(Color(0xFFFFA500), Color(0xFFBFFF00)), // 4. Bright Orange / Vivid Lime
            Pair(Color(0xFFFF7F50), Color(0xFF40E0D0)), // 5. Coral / Light Turquoise
            Pair(Color(0xFFFA8072), Color(0xFF4E0041)), // 6. Salmon / Rich Morado
            Pair(Color(0xFFFFBF00), Color(0xFFFD3F92)), // 7. Warm Amber / Brilliant Fuchsia
            Pair(Color(0xFFFFFDD0), Color(0xFFFF00FF)), // 8. Pale Cream / Intense Magenta
            Pair(Color(0xFF00FF00), Color(0xFF98FF98)), // 9. Pure Green / Soft Mint
            Pair(Color(0xFF556B2F), Color(0xFF000080)), // 10. Deep Olive / Deep Navy Blue
            Pair(Color(0xFF50C878), Color(0xFF7851A9)), // 11. Rich Emerald / Royal Purple
            Pair(Color(0xFF00FFFF), Color(0xFF8A2BE2)), // 12. Pure Cyan / Vivid Violet
            Pair(Color(0xFF87CEEB), Color(0xFFFFC0CB)), // 13. Pale Celestial Blue / Pure Pink
            Pair(Color(0xFF4B0082), Color(0xFFEE82EE))  // 14. Deep Indigo / Violet
        )
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cy = h / 2f
        drawRect(Color.Black)

        val normalizedPhase = colorPhase % 14f
        val step = normalizedPhase.toInt() // 0 to 13
        val subFraction = normalizedPhase - step
        
        // 45s total step: 40s hold ( ~88.8% ), 5s transition ( ~11.2% )
        val transitionFraction = if (subFraction < 0.888f) 0f else ((subFraction - 0.888f) / 0.112f).coerceIn(0f, 1f)
        
        val c1Index = step
        val c2Index = (step + 1) % 14
        
        val activeColor1 = lerpColor(colorPairs[c1Index].first, colorPairs[c2Index].first, transitionFraction)
        val activeColor2 = lerpColor(colorPairs[c1Index].second, colorPairs[c2Index].second, transitionFraction)
        
        val filaments = 140
        val points = 80
        
        val bassPulse = synthEngine.bassTrigger * 120f
        val audioEnv = synthEngine.audioLevelTrigger
        val voiceEnv = synthEngine.voiceTrigger
        val trebleEnv = synthEngine.trebleTrigger
        
        // Render layers 
        for (f in 0 until filaments) {
            val fNorm = f.toFloat() / filaments
            val isColor2 = f % 2 != 0
            val baseColor = if (isColor2) activeColor2 else activeColor1
            
            // Generate path
            val path = androidx.compose.ui.graphics.Path()
            val phaseOffset = fNorm * Math.PI.toFloat() * 4f + timeSim * (if (f % 2 == 0) 2f else -1.5f)
            
            val amplitudeMult = (0.2f + 0.8f * Math.abs(Math.sin((fNorm * 13f + timeSim * 0.5f).toDouble()).toFloat()))
            
            val baseAmp = h * 0.15f + bassPulse * amplitudeMult
            
            for (p in 0..points) {
                val pNorm = p.toFloat() / points
                // Center pinch (intersecting in the middle)
                val centerDist = Math.abs(pNorm - 0.5f) * 2f // 0 at center, 1 at edges
                val envelope = 1f - Math.pow(1f - centerDist.toDouble(), 3.0).toFloat() * 0.5f // Pinch in middle
                
                val wave1 = Math.sin((pNorm * Math.PI * 4.0 + phaseOffset).toDouble()).toFloat()
                val wave2 = Math.cos((pNorm * Math.PI * 7.0 - timeSim * 3f + fNorm * 20f).toDouble()).toFloat() * (0.2f + audioEnv * 0.5f)
                val highFreq = Math.sin((pNorm * Math.PI * 40.0 + timeSim * 15f + fNorm * 10f).toDouble()).toFloat() * trebleEnv * 15f
                
                val yOffset = (wave1 + wave2) * baseAmp * envelope + highFreq
                
                val px = pNorm * w
                val py = cy + yOffset
                
                if (p == 0) {
                    path.moveTo(px, py)
                } else {
                    path.lineTo(px, py)
                }
            }
            
            val zDepthAlpha = (0.15f + 0.85f * Math.abs(Math.sin((fNorm * Math.PI + timeSim * 0.2f).toDouble()).toFloat()))
            val layerAlpha = (zDepthAlpha * (0.35f + voiceEnv * 0.4f)).coerceIn(0.05f, 1f)
            val strokeW = (0.5f + (1f - zDepthAlpha) * 3f).coerceIn(0.5f, 4f)
            
            drawPath(
                path = path,
                color = baseColor.copy(alpha = layerAlpha),
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = strokeW,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    join = androidx.compose.ui.graphics.StrokeJoin.Round
                ),
                blendMode = androidx.compose.ui.graphics.BlendMode.Screen
            )
        }
        
        // Subtle volumetric center glow
        val centerPulse = 1f + audioEnv * 1.5f
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    activeColor1.copy(alpha = 0.2f * centerPulse),
                    activeColor2.copy(alpha = 0.2f * centerPulse),
                    Color.Transparent
                ),
                startX = w * 0.2f,
                endX = w * 0.8f
            ),
            blendMode = androidx.compose.ui.graphics.BlendMode.Plus
        )
    }
}

@Composable
fun EspectroVisualizer(synthEngine: DiskManSynthEngine) {
    val bass by remember { derivedStateOf { synthEngine.bassTrigger } }
    val voice by remember { derivedStateOf { synthEngine.voiceTrigger } }
    val treble by remember { derivedStateOf { synthEngine.trebleTrigger } }
    
    val infiniteTransition = rememberInfiniteTransition()
    val time by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = 100f,
        animationSpec = infiniteRepeatable(tween(50000, easing = LinearEasing)),
        label = "time_espectro"
    )

    Canvas(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        val w = size.width
        val h = size.height
        val centerY = h * 0.68f
        
        val hazeBrush = Brush.radialGradient(
            colors = listOf(Color.Red.copy(alpha = 0.15f + bass * 0.15f), Color.Transparent),
            center = Offset(w/2, centerY),
            radius = w * 0.85f
        )
        drawRect(hazeBrush, blendMode = androidx.compose.ui.graphics.BlendMode.Screen)
        
        val random = kotlin.random.Random(88)
        val particleCount = 4500
        val fastTime = time * 75f + bass * 25f
        for(i in 0 until particleCount) {
            val rx = random.nextFloat() * 2f - 1f
            val ry = random.nextFloat() * 2f - 1f
            val initialZ = random.nextFloat()
            
            var z = (initialZ - (fastTime * 0.005f + bass * 0.015f)) % 1f
            if (z <= 0f) z += 1f
            if (z == 0f) z = 0.001f
            
            var prevZ = z + 0.04f + bass * 0.08f
            if (prevZ > 1f) prevZ = 1f
            
            val px = w / 2f + (rx * w * 1.5f / z)
            val py = h / 2f + (ry * h * 1.5f / z)
            
            val pxPrev = w / 2f + (rx * w * 1.5f / prevZ)
            val pyPrev = h / 2f + (ry * h * 1.5f / prevZ)
            
            if (px in -100f..(w+100f) && py in -100f..(h+100f)) {
                val sizeParticle = ((1f - z) * 4f).dp.toPx()
                val particleAlpha = (1f - z) * (0.3f + 0.7f * treble)
                
                drawLine(
                    color = Color(0xFFFF5555).copy(alpha = particleAlpha.coerceIn(0f, 1f)),
                    start = Offset(pxPrev, pyPrev),
                    end = Offset(px, py),
                    strokeWidth = sizeParticle * 1.5f,
                    cap = StrokeCap.Round
                )
            }
        }

        val numBars = 45
        val barWidth = (w * 0.8f) / numBars
        val spacing = (w * 0.2f) / (numBars + 1)
        val startX = spacing
        
        val crimson = Color(0xFF8B0000)
        val brightRed = Color(0xFFFF0000)
        val incandescent = Color(0xFFFF4500)

        for(i in 0 until numBars) {
            val freqPos = i.toFloat() / numBars
            val component = when {
                freqPos < 0.25f -> bass
                freqPos < 0.75f -> voice
                else -> treble
            }
            
            val noise = (kotlin.math.sin((i * 0.5f + time * 5f).toDouble()).toFloat() * 0.3f + 
                         kotlin.math.cos((i * 1.3f - time * 3f).toDouble()).toFloat() * 0.2f)
            
            val baseHeight = (component * h * 0.45f) + (noise * h * 0.15f)
            val barHeight = baseHeight.coerceIn(h * 0.05f, h * 0.35f)
            
            val numSegments = (barHeight / (barWidth * 0.7f)).toInt().coerceAtLeast(3)
            val segmentHeight = barHeight / numSegments
            
            val x = startX + i * (barWidth + spacing)

            // Draw Real Bar
            for(j in 0 until numSegments) {
                val segY = centerY - (j + 1) * segmentHeight
                val segDrawH = segmentHeight * 0.8f
                
                val fillRatio = j.toFloat() / numSegments
                val segColor = when {
                    fillRatio < 0.35f -> crimson
                    fillRatio < 0.75f -> brightRed
                    else -> incandescent
                }
                
                drawRoundRect(
                    color = segColor,
                    topLeft = Offset(x, segY),
                    size = androidx.compose.ui.geometry.Size(barWidth, segDrawH),
                    cornerRadius = CornerRadius(barWidth*0.2f, barWidth*0.2f)
                )
                
                if (j == numSegments - 1) {
                    drawCircle(
                        Brush.radialGradient(
                            listOf(segColor.copy(alpha=0.6f + 0.4f*component), Color.Transparent),
                            center = Offset(x + barWidth/2, segY + segDrawH/2),
                            radius = barWidth * 2.5f
                        ),
                        radius = barWidth * 2.5f,
                        center = Offset(x + barWidth/2, segY + segDrawH/2),
                        blendMode = androidx.compose.ui.graphics.BlendMode.Screen
                    )
                }
            }
            
            // Reflection
            for(j in 0 until numSegments) {
                val segY = centerY + j * segmentHeight + segmentHeight * 0.2f
                val segDrawH = segmentHeight * 0.8f
                
                val fillRatio = j.toFloat() / numSegments
                val segColor = when {
                    fillRatio < 0.35f -> crimson.copy(alpha=0.4f)
                    fillRatio < 0.75f -> brightRed.copy(alpha=0.25f)
                    else -> incandescent.copy(alpha=0.15f)
                }
                
                drawRoundRect(
                    color = segColor,
                    topLeft = Offset(x, segY),
                    size = androidx.compose.ui.geometry.Size(barWidth, segDrawH),
                    cornerRadius = CornerRadius(barWidth*0.2f, barWidth*0.2f)
                )
            }
        }
    }
}
