package com.adastra.app.ui

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val TAU = (2 * PI).toFloat()
private const val LOW_RES = 4

/** Seconds since the background appeared, ticking about 30 times a second while it is on screen. */
@Composable
private fun clock(): State<Float> = produceState(0f) {
    val start = withFrameMillis { it }
    var last = 0L
    while (true) {
        withFrameMillis { ms ->
            if (ms - last >= 33) { last = ms; value = (ms - start) / 1000f }
        }
    }
}

private class Mote(val x: Float, val y: Float, val r: Float, val phase: Float, val speed: Float, val bright: Float)

/**
 * The moving night behind every tab, in the colours of the chosen [AppTheme]. The light itself is
 * drawn soft and blurred so cards stay easy to read; small sharp motes (stars, dust, embers) sit
 * on top of it.
 */
@Composable
fun AtmosphereBackground(modifier: Modifier = Modifier) {
    val theme = Astra.theme
    val time = clock()
    val motes = remember(theme.id) {
        val rnd = Random(theme.id.hashCode())
        List(70) { Mote(rnd.nextFloat(), rnd.nextFloat(), 0.6f + rnd.nextFloat() * 1.1f, rnd.nextFloat() * TAU, 0.4f + rnd.nextFloat() * 0.6f, rnd.nextFloat()) }
    }
    // The light is blurred anyway, so it is drawn at a quarter of the screen's size and scaled up:
    // it looks the same and costs about a sixteenth as much.
    val soft = if (Build.VERSION.SDK_INT >= 31) Modifier.blur(3.5.dp, BlurredEdgeTreatment.Rectangle) else Modifier
    BoxWithConstraints(modifier.fillMaxSize()) {
        Canvas(
            Modifier
                .requiredSize(maxWidth / LOW_RES, maxHeight / LOW_RES)
                .align(Alignment.TopStart)
                .graphicsLayer { scaleX = LOW_RES.toFloat(); scaleY = LOW_RES.toFloat(); transformOrigin = TransformOrigin(0f, 0f) }
                .then(soft)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
        ) {
            drawLight(theme, time.value)
        }
        if (theme.motes != Motes.None) Canvas(Modifier.fillMaxSize()) {
            drawMotes(theme, motes, time.value)
        }
    }
}

private fun DrawScope.drawLight(th: AppTheme, sec: Float) {
    val w = size.width
    val h = size.height
    drawRect(Brush.linearGradient(0f to th.bg0, 0.55f to th.bg0, 1f to th.bg1, start = Offset.Zero, end = Offset(w * 0.4f, h)))
    when (th.flow) {
        Flow.Curtains -> curtains(th, sec)
        Flow.AuroraNebula -> { aurora(th, sec); nebula(th, sec) }
        Flow.Ribbons -> { haze(th); ribbons(th, sec) }
        Flow.Borealis -> { borealis(th, sec); haze(th) }
        Flow.Vortex -> { haze(th); vortex(th, sec) }
        Flow.Lattice -> { nebula(th, sec); lattice(th, sec) }
    }
}

/** A soft glow of the second night colour, lower right. */
private fun DrawScope.haze(th: AppTheme) {
    drawRect(
        Brush.radialGradient(listOf(th.light[0].copy(alpha = 0.45f), Color.Transparent), Offset(size.width * 0.85f, size.height * 0.95f), size.width * 1.05f),
        blendMode = BlendMode.Screen,
    )
}

// ---- Curtains: tall folds of light drifting, gathering low right (the original look).

private class Fold(val x: Float, val width: Float, val speed: Float, val phase: Float, val glow: Float, val tone: Int)

private val folds = listOf(
    Fold(0.08f, 0.20f, 1f, 0.0f, 0.18f, 0), Fold(0.24f, 0.26f, 2f, 1.7f, 0.22f, 0),
    Fold(0.40f, 0.18f, 1f, 3.1f, 0.20f, 1), Fold(0.55f, 0.28f, 2f, 4.4f, 0.32f, 0),
    Fold(0.70f, 0.22f, 1f, 2.2f, 0.40f, 2), Fold(0.82f, 0.30f, 2f, 5.3f, 0.48f, 0),
    Fold(0.95f, 0.24f, 1f, 0.9f, 0.44f, 1),
)

private fun DrawScope.curtains(th: AppTheme, sec: Float) {
    val w = size.width
    val h = size.height
    val t = sec * TAU / 120f
    for (f in folds) {
        val sway = sin(t * f.speed + f.phase)
        val cx = w * f.x + sway * w * 0.06f
        val bw = w * f.width
        val breathe = 0.85f + 0.15f * sin(t * f.speed * 1.5f + f.phase * 2f)
        val col = th.light[f.tone]
        rotate(sway * 5f, Offset(cx, h)) {
            drawRect(
                Brush.horizontalGradient(0f to Color.Transparent, 0.5f to col.copy(alpha = f.glow * breathe), 1f to Color.Transparent, startX = cx - bw / 2, endX = cx + bw / 2),
                topLeft = Offset(cx - bw / 2, -h * 0.1f), size = Size(bw, h * 1.2f), blendMode = BlendMode.Screen,
            )
        }
    }
    drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.35f to Color.Black.copy(alpha = 0.25f), 1f to Color.Black), blendMode = BlendMode.DstIn)
    drawRect(Brush.verticalGradient(listOf(th.bg0, th.bg1)), blendMode = BlendMode.DstOver)
    val bloom = 0.9f + 0.1f * sin(t)
    drawRect(
        Brush.radialGradient(listOf(th.light[0].copy(alpha = 0.38f * bloom), th.light[1].copy(alpha = 0.10f), Color.Transparent), Offset(w * 0.92f, h * 1.02f), w * 0.95f),
        blendMode = BlendMode.Screen,
    )
}

// ---- Aurora: wavy ribbons rolling across the top third.

private fun DrawScope.aurora(th: AppTheme, sec: Float) {
    val w = size.width
    val h = size.height
    val t = sec * TAU / 60f
    val bands = listOf(Triple(0.10f, th.light[2], 0.55f), Triple(0.16f, th.light[1], 0.75f), Triple(0.22f, th.light[0], 1.0f), Triple(0.07f, th.light[0], 0.6f))
    val step = w / 40f
    bands.forEachIndexed { b, (y0, col, a) ->
        val sp = 0.8f + b * 0.17f
        val ph = b * 1.3f
        for (k in 0 until 10) {
            val p = Path()
            var x = -step
            while (x <= w + step) {
                val y = h * y0 + k * 6f * (w / 1080f) + sin(x / w * 4.5f + t * sp + ph) * h * 0.035f + sin(x / w * 2.1f - t * sp * 0.6f + ph) * h * 0.025f
                if (x < 0) p.moveTo(x, y) else p.lineTo(x, y)
                x += step
            }
            val fall = 1f - k / 10f
            drawPath(p, col.copy(alpha = a * fall * fall * 0.35f), style = Stroke(width = 7f * w / 1080f), blendMode = BlendMode.Screen)
        }
    }
}

// ---- Nebula: soft clouds rising from the bottom, brightest low right.

private fun DrawScope.nebula(th: AppTheme, sec: Float) {
    val w = size.width
    val h = size.height
    val t = sec * TAU / 60f
    val clouds = listOf(
        floatArrayOf(0.82f, 0.98f, 0.75f, 0f, 0.85f, 0.5f), floatArrayOf(0.25f, 0.95f, 0.60f, 0f, 0.45f, 0.7f),
        floatArrayOf(0.60f, 0.80f, 0.45f, 1f, 0.30f, 0.9f), floatArrayOf(0.45f, 0.70f, 0.40f, 2f, 0.10f, 0.6f),
        floatArrayOf(0.95f, 0.75f, 0.35f, 2f, 0.12f, 0.8f),
    )
    clouds.forEachIndexed { i, c ->
        val col = th.light[c[3].toInt()]
        val cx = w * c[0] + sin(t * c[5] + i * 1.7f) * w * 0.07f
        val cy = h * c[1] + cos(t * c[5] * 0.8f + i) * h * 0.03f
        val br = 0.88f + 0.12f * sin(t * c[5] * 1.3f + i)
        drawRect(
            Brush.radialGradient(0f to col.copy(alpha = c[4] * br), 0.55f to col.copy(alpha = c[4] * br * 0.35f), 1f to Color.Transparent, center = Offset(cx, cy), radius = w * c[2]),
            blendMode = BlendMode.Screen,
        )
    }
}

// ---- Ribbons: silk sheets sweeping from bottom left to upper right.

/** Centre line of ribbon [k] at [x]. Shared with the trail motes so they ride the ribbons. */
private fun ribbonY(x: Float, w: Float, h: Float, t: Float, k: Int): Float =
    h * (0.86f - 0.42f * (x / w)) + sin(x / w * 3.2f + t * (0.7f + k * 0.15f) + k * 1.9f) * h * 0.09f +
        sin(x / w * 6.5f - t * 0.5f + k) * h * 0.025f + (k - 1.5f) * h * 0.07f

private fun DrawScope.ribbons(th: AppTheme, sec: Float) {
    val w = size.width
    val h = size.height
    val t = sec * TAU / 45f
    val step = w / 28f
    val n = 8
    for (k in 0 until 4) {
        val col = th.light[if (k == 3) 1 else k]
        for (s in 0 until n) {
            val off = (s - n / 2f) * 6.5f * (w / 1080f) * (1f + 0.6f * sin(t * 0.8f + k + s * 0.05f))
            val p = Path()
            var x = -step
            while (x <= w + step) {
                val twist = sin(x / w * 4f + t + k) * 0.9f
                val y = ribbonY(x, w, h, t, k) + off * twist
                if (x < 0) p.moveTo(x, y) else p.lineTo(x, y)
                x += step
            }
            val edge = 1f - abs(s - n / 2f) / (n / 2f)
            val a = (0.06f + 0.22f * edge * edge) * (if (k == 3) 0.6f else 1f)
            drawPath(p, col.copy(alpha = a), style = Stroke(width = 7f * w / 1080f), blendMode = BlendMode.Screen)
        }
    }
}

// ---- Borealis: green curtains hanging from wavy lines near the top.

private fun DrawScope.borealis(th: AppTheme, sec: Float) {
    val w = size.width
    val h = size.height
    val t = sec * TAU / 60f
    val step = w / 40f
    val bands = listOf(Triple(0.16f, th.light[1], 0.36f), Triple(0.26f, th.light[2], 0.24f), Triple(0.34f, th.light[0], 0.30f))
    bands.forEachIndexed { b, (y0, col, depth) ->
        val p = Path()
        var x = -step
        val top = FloatArray(42)
        var i = 0
        while (x <= w + step && i < top.size) {
            val y = h * y0 + sin(x / w * 3.4f + t * (0.7f + b * 0.2f) + b * 2f) * h * 0.06f + sin(x / w * 7f - t * 0.4f) * h * 0.015f
            top[i++] = y
            if (x < 0) p.moveTo(x, y) else p.lineTo(x, y)
            x += step
        }
        val count = i
        for (j in count - 1 downTo 0) p.lineTo(-step + j * step, top[j] + h * depth)
        p.close()
        val yMin = h * (y0 - 0.08f)
        drawPath(
            p,
            Brush.verticalGradient(0f to col.copy(alpha = 0.55f), 0.25f to col.copy(alpha = 0.30f), 1f to Color.Transparent, startY = yMin, endY = yMin + h * (depth + 0.12f)),
            blendMode = BlendMode.Screen,
        )
    }
}

// ---- Vortex: a slow spiral with a glowing core.

private fun DrawScope.vortex(th: AppTheme, sec: Float) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.62f
    val spin = sec * TAU / 90f
    for (arm in 0 until 3) {
        val col = th.light[arm]
        for (s in 0 until 6) {
            val p = Path()
            var a = 0f
            var first = true
            while (a < TAU * 2.2f) {
                val r = (8f * w / 1080f + a * w * 0.075f) * (1f + s * 0.035f)
                val ang = a + spin + arm * TAU / 3f + s * 0.05f
                val x = cx + cos(ang) * r
                val y = cy + sin(ang) * r * 0.62f
                if (first) { p.moveTo(x, y); first = false } else p.lineTo(x, y)
                a += 0.12f
            }
            drawPath(p, col.copy(alpha = 0.16f - s * 0.015f), style = Stroke(width = 6f * w / 1080f), blendMode = BlendMode.Screen)
        }
    }
    drawRect(Brush.radialGradient(listOf(th.light[2].copy(alpha = 0.55f), Color.Transparent), Offset(cx, cy), w * 0.28f), blendMode = BlendMode.Screen)
}

// ---- Lattice: interwoven threads of light over dense clouds.

private fun DrawScope.lattice(th: AppTheme, sec: Float) {
    val w = size.width
    val h = size.height
    val t = sec * TAU / 60f
    for (i in 0 until 16) {
        val col = th.light[i % 3]
        val ang = -0.9f + (i * 0.37f) % 1.8f
        val ox = w * ((i * 0.29f) % 1f)
        val oy = h * (0.35f + (i * 0.17f) % 0.6f)
        val dx = cos(ang)
        val dy = sin(ang)
        val p = Path()
        var d = -h
        while (d <= h) {
            val wob = sin(d / h * 6f + t * (0.6f + i * 0.05f) + i) * w * 0.05f
            val x = ox + dx * d - dy * wob
            val y = oy + dy * d + dx * wob
            if (d == -h) p.moveTo(x, y) else p.lineTo(x, y)
            d += h / 20f
        }
        drawPath(p, col.copy(alpha = 0.22f + 0.08f * sin(t * 1.4f + i)), style = Stroke(width = 3.5f * w / 1080f), blendMode = BlendMode.Screen)
    }
}

// ---- Motes: the small sharp points over the blurred light.

private fun DrawScope.drawMotes(th: AppTheme, motes: List<Mote>, sec: Float) {
    val w = size.width
    val h = size.height
    val t = sec * TAU / 30f
    val d = density
    for (m in motes) {
        var x = m.x * w
        var y = m.y * h
        var a = 0.25f + 0.35f * m.bright
        var r = m.r * d
        when (th.motes) {
            Motes.Stars -> { a *= 0.6f + 0.4f * sin(t * 1.5f + m.phase); r *= 0.8f }
            Motes.Dust -> { x += sin(t * 0.5f + m.phase) * 8f * d; y += cos(t * 0.4f + m.phase) * 5f * d; a *= 0.8f }
            Motes.Embers -> { y = ((m.y * h - sec * 10f * d * m.speed) % h + h) % h; x += sin(t + m.phase) * 6f * d; a *= y / h + 0.1f }
            Motes.Cascade -> { y = ((m.y * h + sec * 8f * d * m.speed) % h + h) % h; x += sin(t * 0.5f + m.phase) * 4f * d }
            Motes.Trails -> {
                val lt = sec * TAU / 45f
                x = ((m.x * w + sec * 14f * d * m.speed) % (w + 40f)) - 20f
                y = ribbonY(x, w, h, lt, (m.bright * 3).toInt()) + (m.phase - 3f) * 4f * d
                a = 0.45f + 0.3f * sin(t * 2f + m.phase)
            }
            Motes.None -> return
        }
        if (a <= 0f) continue
        drawCircle(th.mote.copy(alpha = a.coerceAtMost(1f)), r, Offset(x, y))
        if (m.bright > 0.9f) drawCircle(th.mote.copy(alpha = a * 0.18f), r * 3.5f, Offset(x, y))
    }
}
