package com.adastra.app.ui

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * The app's look, "Low orbit": a navy night over the curve of the Earth, soft white [ink] for
 * ticks, text accents and study, amber [signal] for shifts, the streak and progress.
 */
class AppTheme(
    val bg0: Color,
    val bg1: Color,
    val ink: Color,
    val signal: Color,
    /** Light along the edge of the atmosphere. */
    val limb: Color,
    /** City lights on the night side. */
    val city: Color,
) {
    val surface = lerp(bg0, bg1, 0.45f)
    /** Slate glass, a shade lighter than the night so panels read as frosted over it. */
    val glass = lerp(bg0, Color(0xFF3A4366), 0.55f).copy(alpha = 0.55f)
    val line = ink.copy(alpha = 0.18f)
    val muted = lerp(Color(0xFF9AA0C0), ink, 0.15f)
    /** Lit along the top like the lip of a glass, fading down the sides. */
    val edge = Brush.verticalGradient(
        0f to ink.copy(alpha = 0.34f), 0.35f to ink.copy(alpha = 0.16f), 1f to ink.copy(alpha = 0.08f),
    )
}

object Themes {
    val orbit = AppTheme(
        bg0 = Color(0xFF070A1C),
        bg1 = Color(0xFF1B1F4D),
        ink = Color(0xFFE4E6FF),
        signal = Color(0xFFF5A04B),
        limb = Color(0xFF786EFF),
        city = Color(0xFFFFC478),
    )
}
