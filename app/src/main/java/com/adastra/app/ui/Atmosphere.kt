package com.adastra.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import java.time.ZonedDateTime
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private const val TAU = (2 * PI).toFloat()

/** Where the sun is right now: [elevation] in degrees above the horizon, [hourAngle] 0 at solar noon. */
class Sun(val elevation: Float, val hourAngle: Float)

// Set for Ireland. Solar noon there is about 12:25 in winter (GMT), 13:25 in summer (IST).
private const val LATITUDE = 53.3
private const val NOON_OFFSET_H = 25.0 / 60

fun sunNow(now: ZonedDateTime = ZonedDateTime.now()): Sun {
    val lat = Math.toRadians(LATITUDE)
    val decl = Math.toRadians(-23.44 * cos(2 * PI / 365 * (now.dayOfYear + 10)))
    val dst = if (now.zone.rules.isDaylightSavings(now.toInstant())) 1.0 else 0.0
    val hours = now.hour + now.minute / 60.0 + now.second / 3600.0
    val h = Math.toRadians((hours - 12.0 - NOON_OFFSET_H - dst) * 15)
    val e = asin(sin(lat) * sin(decl) + cos(lat) * cos(decl) * cos(h))
    return Sun(Math.toDegrees(e).toFloat(), h.toFloat())
}

private fun smooth(a: Float, b: Float, x: Float): Float {
    val t = ((x - a) / (b - a)).coerceIn(0f, 1f)
    return t * t * (3 - 2 * t)
}

/** Seconds since the background appeared, ticking about 20 times a second while it is on screen. */
@Composable
private fun clock(): State<Float> = produceState(0f) {
    val start = withFrameMillis { it }
    var last = 0L
    while (true) {
        withFrameMillis { ms -> if (ms - last >= 50) { last = ms; value = (ms - start) / 1000f } }
    }
}

private val rnd = Random(4)
/** x, y (0..0.5 of height), size, twinkle phase. */
private val stars = List(80) { floatArrayOf(rnd.nextFloat(), rnd.nextFloat() * 0.5f, 0.3f + rnd.nextFloat(), rnd.nextFloat() * TAU) }
/** longitude, depth (0 = horizon), brightness, twinkle phase; clustered like towns. */
private val cities: List<FloatArray> = buildList {
    repeat(26) {
        val lo = rnd.nextFloat() * TAU
        val la = 0.15f + rnd.nextFloat() * 0.9f
        repeat(6 + rnd.nextInt(22)) {
            add(floatArrayOf(lo + (rnd.nextFloat() - 0.5f) * 0.18f, la + (rnd.nextFloat() - 0.5f) * 0.12f, rnd.nextFloat(), rnd.nextFloat() * TAU))
        }
    }
    repeat(260) { add(floatArrayOf(rnd.nextFloat() * TAU, 0.1f + rnd.nextFloat() * 1.1f, rnd.nextFloat() * 0.5f, rnd.nextFloat() * TAU)) }
}

/**
 * Behind every tab: the curve of the Earth seen from orbit. The sun follows the real time of day:
 * a warm glow and sunrise on the left in the morning, a blue sky by day, sunset on the right in the
 * evening, and at night stars above and city lights turning slowly on the dark side below.
 */
@Composable
fun AtmosphereBackground(modifier: Modifier = Modifier, still: Boolean = false) {
    if (still) {
        // Drawn once: for frosted backdrops, where motion would cost frames and not show.
        val sun = androidx.compose.runtime.remember { sunNow() }
        Canvas(modifier.fillMaxSize()) { drawOrbit(Astra.theme, 0f, sun) }
        return
    }
    val time = clock()
    Canvas(modifier.fillMaxSize()) { drawOrbit(Astra.theme, time.value, sunNow()) }
}

private fun DrawScope.drawOrbit(th: AppTheme, sec: Float, sun: Sun) {
    val w = size.width
    val h = size.height
    val d = density
    val t = sec * TAU / 90f
    val e = sun.elevation
    val day = smooth(-2f, 10f, e)
    val tw = smooth(-14f, -2f, e) * (1f - smooth(4f, 16f, e))
    val night = 1f - smooth(-14f, -4f, e)
    val hz = h * 0.47f
    val cx = w * 0.5f
    val r = h * 1.05f
    val cy = hz + r
    val br = 0.92f + 0.08f * sin(t * 1.3f)

    // Sky, over the whole frame so there is no seam where the planet curves away.
    val top = lerp(th.bg0, Color(0xFF0E2257), day)
    val bot = lerp(lerp(th.bg1, Color(0xFF3A66C4), day), Color(0xFF5A3C78), tw * 0.5f)
    drawRect(Brush.verticalGradient(0f to top, (hz / (h * 0.75f)) to bot, 1f to bot, endY = h * 0.75f))
    for (s in stars) {
        val a = (0.25f + 0.4f * s[2]) * (0.6f + 0.4f * sin(t * 3 + s[3])) * (1 - s[1] * 1.6f) * (1 - day * 0.92f)
        if (a > 0f) drawCircle(Color(0xFFE1E6FF).copy(alpha = a.coerceAtMost(1f)), s[2] * d * 0.6f, Offset(s[0] * w, s[1] * h))
    }

    // The sun moves left to right with the hour and rises above the horizon by its height.
    val sx = w * (0.5f + (sun.hourAngle / (PI.toFloat() / 2)).coerceIn(-1.3f, 1.3f) * 0.42f)
    val sy = hz - e.coerceIn(-8f, 40f) / 40f * h * 0.34f

    // Blue rim of air along the limb.
    drawRect(
        Brush.radialGradient(
            (0.985f / 1.12f) to th.limb.copy(alpha = (0.45f + 0.25f * day) * br),
            ((0.985f + 0.35f * 0.135f) / 1.12f) to Color(0xFF505AD2).copy(alpha = (0.2f + 0.15f * day) * br),
            1f to Color.Transparent, center = Offset(cx, cy), radius = r * 1.12f,
        ),
        blendMode = BlendMode.Screen,
    )
    // Dawn and dusk glow under the sun: warm at twilight, whiter by day, gone at night.
    val glow = max(tw * 0.95f, day * 0.55f) * br
    if (glow > 0.01f) {
        val warm = lerp(Color(0xFFFFA564), Color(0xFFFFF5E6), day)
        drawRect(
            Brush.radialGradient(
                0f to warm.copy(alpha = glow.coerceAtMost(1f)),
                0.18f to Color(0xFFFF966E).copy(alpha = glow * 0.55f * (1 - day * 0.6f)),
                0.45f to Color(0xFFD26EAA).copy(alpha = glow * 0.22f * (1 - day)),
                1f to Color.Transparent, center = Offset(sx, hz), radius = w * (0.55f + 0.35f * day),
            ),
            blendMode = BlendMode.Screen,
        )
    }
    if (e > -1.5f) {
        val a = smooth(-1.5f, 1f, e)
        drawRect(
            Brush.radialGradient(
                0f to Color(0xFFFFFAEB).copy(alpha = 0.9f * a), 0.06f to Color(0xFFFFEBC8).copy(alpha = 0.7f * a),
                0.25f to Color(0xFFFFC896).copy(alpha = 0.18f * a), 1f to Color.Transparent,
                center = Offset(sx, sy), radius = w * 0.35f,
            ),
            blendMode = BlendMode.Screen,
        )
    }

    // The planet, over the sun so it can set behind it.
    val disc = Path().apply { addOval(Rect(Offset(cx, cy), r)) }
    clipPath(disc) {
        val land = lerp(Color(0xFF060816), Color(0xFF10204A), day * 0.7f)
        drawRect(Brush.verticalGradient(0f to lerp(land, Color(0xFF28286E), 0.4f), 0.06f to land, 1f to Color(0xFF02030A), startY = hz, endY = h))
        val lights = max(night, tw * 0.6f) * (1 - day)
        if (lights > 0.02f) {
            val rot = sec * TAU / 600f
            for (c in cities) {
                val lon = c[0] + rot
                val zs = cos(lon)
                if (zs < 0) continue
                val x = cx + sin(lon) * cos(c[1] * 0.9f) * w * 0.95f
                val y = hz + c[1].pow(1.6f) * h * 0.4f
                if (y > h || x < -5 || x > w + 5) continue
                val a = (0.35f + 0.6f * c[2]) * (0.75f + 0.25f * sin(t * 4 + c[3])) * min(1f, c[1] * 2.5f) * zs * lights
                val rr = (0.5f + c[1] * 1.1f * c[2]) * d * 0.55f
                drawCircle(th.city.copy(alpha = a.coerceIn(0f, 1f)), rr, Offset(x, y), blendMode = BlendMode.Screen)
                if (c[2] > 0.85f) drawCircle(th.city.copy(alpha = (a * 0.18f).coerceIn(0f, 1f)), rr * 4, Offset(x, y), blendMode = BlendMode.Screen)
            }
        }
        // Haze where the land meets the air, following the curve.
        drawRect(
            Brush.radialGradient(
                0.86f to Color.Transparent,
                1f to lerp(Color(0xFF4641A0), Color(0xFF82A0EB), day).copy(alpha = 0.32f + 0.2f * day),
                center = Offset(cx, cy), radius = r,
            ),
        )
    }
    // Thin bright rim, brightest near the sun.
    drawArc(
        Color(0xFFFFDCC8).copy(alpha = ((0.25f + 0.55f * max(tw, day)) * br).coerceAtMost(1f)),
        startAngle = 240f, sweepAngle = 60f, useCenter = false,
        topLeft = Offset(cx - r, cy - r), size = androidx.compose.ui.geometry.Size(r * 2, r * 2), style = Stroke(1.2f * d),
    )
}
