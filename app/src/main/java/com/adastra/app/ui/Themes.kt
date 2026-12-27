package com.adastra.app.ui

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/** How the light behind the pages moves. */
enum class Flow { Curtains, AuroraNebula, Ribbons, Borealis, Vortex, Lattice }

/** Small sharp points drawn over the blurred light. */
enum class Motes { None, Stars, Dust, Embers, Trails, Cascade }

/**
 * One look for the whole app: two night colours for the page, a light [ink] for ticks, text
 * accents and study, a second colour [signal] for shifts and the streak, and the colours of the
 * moving light behind everything.
 */
class AppTheme(
    val id: String,
    val name: String,
    val bg0: Color,
    val bg1: Color,
    val ink: Color,
    val signal: Color,
    val light: List<Color>,
    val mote: Color,
    val flow: Flow,
    val motes: Motes,
) {
    val surface = lerp(bg0, bg1, 0.45f)
    val glass = bg0.copy(alpha = 0.55f)
    val line = ink.copy(alpha = 0.16f)
    val muted = lerp(Color(0xFF94A3B8), ink, 0.18f)
    val edge = Brush.linearGradient(
        0f to ink.copy(alpha = 0.34f), 0.45f to light[0].copy(alpha = 0.55f),
        0.7f to signal.copy(alpha = 0.36f), 1f to ink.copy(alpha = 0.14f),
    )
}

private fun c(hex: Long) = Color(0xFF000000 or hex)

object Themes {
    val all = listOf(
        AppTheme("midnight", "Midnight glass", c(0x030712), c(0x0B1220), c(0xBFDBFE), c(0xF43F5E),
            listOf(c(0x60A5FA), c(0xA855F7), c(0x7DD3FC)), c(0xBFDBFE), Flow.Curtains, Motes.None),
        AppTheme("obsidian", "Obsidian frost", c(0x050505), c(0x3A0CA3), c(0xA0BDDB), c(0x8B6CF0),
            listOf(c(0x3A0CA3), c(0x6E46E6), c(0xA0BDDB)), c(0xA0BDDB), Flow.AuroraNebula, Motes.Stars),
        AppTheme("cosmic", "Cosmic aurora", c(0x0C0422), c(0x320A5C), c(0x00D2FF), c(0x1DE986),
            listOf(c(0x6A189A), c(0x00D2FF), c(0x1DE986)), c(0x9FEFFF), Flow.Ribbons, Motes.Dust),
        AppTheme("amethyst", "Amethyst solar", c(0x0D031A), c(0x4A0E4E), c(0xFFC107), c(0xFF5722),
            listOf(c(0x9C27B0), c(0xFF5722), c(0xFFC107)), c(0xFFB74D), Flow.Ribbons, Motes.Embers),
        AppTheme("biolum", "Bioluminescent", c(0x030A1E), c(0x0E2554), c(0x00E5FF), c(0x2979FF),
            listOf(c(0x009688), c(0x00E5FF), c(0x2979FF)), c(0x7FF6FF), Flow.Ribbons, Motes.Trails),
        AppTheme("iridescent", "Celestial iridescence", c(0x080218), c(0x2E0854), c(0xFFD54F), c(0xD81B60),
            listOf(c(0xD81B60), c(0x9C47FF), c(0xFFD54F)), c(0xFFE9A8), Flow.Ribbons, Motes.Cascade),
        AppTheme("supernova", "Supernova solaris", c(0x12030A), c(0x420612), c(0xFFD54F), c(0xFF6F00),
            listOf(c(0x9E1A1A), c(0xFF6F00), c(0xFFD54F)), c(0xFFC46B), Flow.Ribbons, Motes.Embers),
        AppTheme("emerald", "Emerald borealis", c(0x020A16), c(0x0A2824), c(0xB9F6CA), c(0x00E676),
            listOf(c(0x00796B), c(0x00E676), c(0xB9F6CA)), c(0xB9F6CA), Flow.Borealis, Motes.Stars),
        AppTheme("synth", "Synth magenta", c(0x0E021B), c(0x2C0338), c(0x00E5FF), c(0xE040FB),
            listOf(c(0xC2185B), c(0xE040FB), c(0x00E5FF)), c(0xF5A8FF), Flow.Ribbons, Motes.Dust),
        AppTheme("golden", "Golden galactic", c(0x080516), c(0x1A1235), c(0xFFF3E0), c(0xD4AF37),
            listOf(c(0xD4AF37), c(0xFFD700), c(0xFFF3E0)), c(0xFFE7A3), Flow.Ribbons, Motes.Dust),
        AppTheme("vortex", "Cosmic vortex", c(0x090318), c(0x280D3D), c(0xFFE082), c(0xFF9E00),
            listOf(c(0xB85100), c(0xFF9E00), c(0xFFE082)), c(0xFFE082), Flow.Vortex, Motes.Dust),
        AppTheme("prismatic", "Prismatic spectrum", c(0x0D0524), c(0x4A148C), c(0x00E5FF), c(0xE040FB),
            listOf(c(0xE040FB), c(0x00E5FF), c(0xFFD54F)), c(0xE6F7FF), Flow.Ribbons, Motes.Stars),
        AppTheme("abyss", "Neon abyss", c(0x01061C), c(0x002244), c(0x00E5FF), c(0x76FF03),
            listOf(c(0x0066FF), c(0x00E5FF), c(0x76FF03)), c(0x8CF5FF), Flow.Ribbons, Motes.Dust),
        AppTheme("quantum", "Quantum filaments", c(0x0B021C), c(0x310842), c(0x00E5FF), c(0xFF5252),
            listOf(c(0xE91E63), c(0xFF5252), c(0x00E5FF)), c(0xFFC2D1), Flow.Lattice, Motes.Dust),
    )

    fun byId(id: String?): AppTheme = all.firstOrNull { it.id == id } ?: all[0]
}
