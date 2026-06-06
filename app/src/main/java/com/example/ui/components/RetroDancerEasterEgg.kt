package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.sin

@Composable
fun RetroDancerEasterEgg() {
    val infiniteTransition = rememberInfiniteTransition(label = "dancer")

    // Move dancer across the screen
    val xOffset by infiniteTransition.animateFloat(
        initialValue = -300f,
        targetValue = 1300f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "xOffset"
    )

    // Bobbing motion
    val yBobbing by infiniteTransition.animateFloat(
        initialValue = -20f,
        targetValue = 20f,
        animationSpec = infiniteRepeatable(
            animation = tween(400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "yBobbing"
    )

    // Dancer spin
    val dancerRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = LinearOutSlowInEasing, delayMillis = 1000),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    // Toe-stand lean
    val leanAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 30f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "lean"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset(x = xOffset.dp, y = yBobbing.dp)
    ) {
        // High-quality pixel art abstract Michael Jackson Smooth Criminal sprite representation via Canvas elements
        Canvas(modifier = Modifier.size(120.dp).offset(y = 350.dp)) {
            val center = Offset(size.width / 2, size.height / 2)
            
            // Apply lean and rotation to character body together
            rotate(degrees = leanAngle + dancerRotation, pivot = Offset(center.x, center.y + 40f)) {
                
                // --- Body / Suit (White with shading) ---
                drawRoundRect(
                    color = Color(0xFFEBEBEB),
                    topLeft = Offset(center.x - 20f, center.y - 10f),
                    size = Size(40f, 50f),
                    cornerRadius = CornerRadius(8f)
                )
                // Suit shading
                drawRoundRect(
                    color = Color(0xFFD4D4D4),
                    topLeft = Offset(center.x + 5f, center.y - 10f),
                    size = Size(15f, 50f),
                    cornerRadius = CornerRadius(8f)
                )
                
                // Blue Armband Accent
                drawRect(
                    color = Color(0xFF0055FF),
                    topLeft = Offset(center.x - 22f, center.y + 5f),
                    size = Size(10f, 12f)
                )

                // Arms (White)
                // Left arm bent
                drawRoundRect(
                    color = Color(0xFFE0E0E0),
                    topLeft = Offset(center.x - 30f, center.y - 5f),
                    size = Size(12f, 40f),
                    cornerRadius = CornerRadius(6f)
                )
                // Right arm holding hat
                drawRoundRect(
                    color = Color(0xFFE0E0E0),
                    topLeft = Offset(center.x + 18f, center.y - 5f),
                    size = Size(12f, 30f),
                    cornerRadius = CornerRadius(6f)
                )

                // Legs (White dress pants)
                // Left leg (straight)
                drawRoundRect(
                    color = Color(0xFFF5F5F5),
                    topLeft = Offset(center.x - 18f, center.y + 35f),
                    size = Size(14f, 55f),
                    cornerRadius = CornerRadius(5f)
                )
                // Right leg (bent/popped knee)
                rotate(degrees = -25f, pivot = Offset(center.x + 12f, center.y + 35f)) {
                    drawRoundRect(
                        color = Color(0xFFF5F5F5),
                        topLeft = Offset(center.x + 4f, center.y + 35f),
                        size = Size(14f, 55f),
                        cornerRadius = CornerRadius(5f)
                    )
                }

                // Shoes (White loafers)
                drawRoundRect(
                    color = Color(0xFFFFFFFF),
                    topLeft = Offset(center.x - 22f, center.y + 85f),
                    size = Size(18f, 10f),
                    cornerRadius = CornerRadius(3f)
                )
                drawRoundRect(
                    color = Color(0xFFFFFFFF),
                    topLeft = Offset(center.x + 10f, center.y + 82f),
                    size = Size(18f, 10f),
                    cornerRadius = CornerRadius(3f)
                )
                
                // --- Head / Face ---
                drawCircle(
                    color = Color(0xFFFFCCAA), // Skin tone
                    center = Offset(center.x, center.y - 25f),
                    radius = 14f
                )
                
                // --- Fedora Hat ---
                // Brim
                drawRect(
                    color = Color.White,
                    topLeft = Offset(center.x - 24f, center.y - 36f),
                    size = Size(48f, 6f)
                )
                // Black band
                drawRect(
                    color = Color.Black,
                    topLeft = Offset(center.x - 14f, center.y - 40f),
                    size = Size(28f, 4f)
                )
                // Crown
                drawRect(
                    color = Color.White,
                    topLeft = Offset(center.x - 14f, center.y - 52f),
                    size = Size(28f, 12f)
                )
            }
        }
    }
}
