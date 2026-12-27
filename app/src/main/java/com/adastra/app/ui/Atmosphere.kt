package com.adastra.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.sin

private class Fold(val x: Float, val width: Float, val speed: Float, val phase: Float, val glow: Float, val color: Color)

// Tall overlapping light curtains. Brighter and denser toward the right, where the bloom sits.
private val folds = listOf(
    Fold(0.08f, 0.20f, 1f, 0.0f, 0.18f, Astra.Accent),
    Fold(0.24f, 0.26f, 2f, 1.7f, 0.22f, Astra.Accent),
    Fold(0.40f, 0.18f, 1f, 3.1f, 0.20f, Astra.Violet),
    Fold(0.55f, 0.28f, 2f, 4.4f, 0.32f, Astra.Accent),
    Fold(0.70f, 0.22f, 1f, 2.2f, 0.40f, Color(0xFF7DD3FC)),
    Fold(0.82f, 0.30f, 2f, 5.3f, 0.48f, Astra.Accent),
    Fold(0.95f, 0.24f, 1f, 0.9f, 0.44f, Astra.Violet),
)

/**
 * The night behind every tab: near-black navy with slow vertical folds of blue light drifting
 * like lit curtains, gathering into a bloom at the lower right. One full drift takes two minutes.
 */
@Composable
fun AtmosphereBackground(modifier: Modifier = Modifier) {
    val t by rememberInfiniteTransition(label = "atmosphere").animateFloat(
        0f, (2 * PI).toFloat(),
        infiniteRepeatable(tween(120_000, easing = LinearEasing), RepeatMode.Restart),
        label = "drift",
    )
    Canvas(modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(Astra.Bg, Astra.Bg1, Astra.Bg)))

        for (f in folds) {
            val sway = sin(t * f.speed + f.phase)
            val cx = w * f.x + sway * w * 0.06f
            val bw = w * f.width
            val breathe = 0.85f + 0.15f * sin(t * f.speed * 1.5f + f.phase * 2f)
            rotate(degrees = sway * 5f, pivot = Offset(cx, h)) {
                drawRect(
                    Brush.horizontalGradient(
                        0f to Color.Transparent,
                        0.5f to f.color.copy(alpha = f.glow * breathe),
                        1f to Color.Transparent,
                        startX = cx - bw / 2, endX = cx + bw / 2,
                    ),
                    topLeft = Offset(cx - bw / 2, -h * 0.1f),
                    size = Size(bw, h * 1.2f),
                    blendMode = BlendMode.Screen,
                )
            }
        }
        // Fade the curtains out toward the top, so the light rises from the bottom.
        drawRect(
            Brush.verticalGradient(
                0f to Color.Transparent, 0.35f to Color.Black.copy(alpha = 0.25f), 1f to Color.Black,
            ),
            blendMode = BlendMode.DstIn,
        )
        // The base stays under the fade so the top is dark navy, not transparent.
        drawRect(Brush.verticalGradient(listOf(Astra.Bg, Astra.Bg1)), blendMode = BlendMode.DstOver)

        // Bloom at the lower right, and a weaker one along the bottom edge.
        val bloom = 0.9f + 0.1f * sin(t)
        drawRect(
            Brush.radialGradient(
                listOf(Astra.Accent.copy(alpha = 0.38f * bloom), Astra.Violet.copy(alpha = 0.10f), Color.Transparent),
                center = Offset(w * 0.92f, h * 1.02f), radius = w * 0.95f,
            ),
            blendMode = BlendMode.Screen,
        )
        drawRect(
            Brush.radialGradient(
                listOf(Color(0xFF7DD3FC).copy(alpha = 0.12f), Color.Transparent),
                center = Offset(w * 0.3f, h * 1.05f), radius = w * 0.7f,
            ),
            blendMode = BlendMode.Screen,
        )
    }
}
