package com.adastra.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.withTransform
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


fun sunNow(now: ZonedDateTime = ZonedDateTime.now()): Sun {
    val b = Sky.sun(now.toInstant())
    return Sun(b.alt.toFloat(), b.hourAngle.toFloat())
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
// Kept so the towns below are laid out as before (they share the random sequence).
@Suppress("unused") private val oldStars = List(80) { floatArrayOf(rnd.nextFloat(), rnd.nextFloat() * 0.5f, 0.3f + rnd.nextFloat(), rnd.nextFloat() * TAU) }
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
        val sky = androidx.compose.runtime.remember { skyAt(java.time.Instant.now()) }
        Canvas(modifier.fillMaxSize()) { drawOrbit(Astra.theme, 0f, sky, 0f) }
        return
    }
    val time = clock()
    // The sky moves slowly: work it out about once a minute, not every frame.
    val minute = androidx.compose.runtime.produceState(System.currentTimeMillis() / 60_000) {
        while (true) { kotlinx.coroutines.delay(15_000); value = System.currentTimeMillis() / 60_000 }
    }
    val sky = androidx.compose.runtime.remember(minute.value) { skyAt(java.time.Instant.now()) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(minute.value / 60) { SpaceWeather.refresh(ctx) }
    val kpList by SpaceWeather.kp.collectAsState()
    val kp = remember(kpList, minute.value) { SpaceWeather.kpAt(kpList) }
    Canvas(modifier.fillMaxSize()) { drawOrbit(Astra.theme, time.value, sky, kp) }
}

/** Everything in the real sky at one moment. */
class SkyNow(val sun: Sun, val moon: Sky.Moon, val stars: FloatArray, val shower: Triple<Sky.Shower, Float, Sky.Body>?) {
    /**
     * The stars ready to draw, worked out once a minute: for each visible one, x as a fraction of
     * the width, height as a fraction of the sky, alpha, radius in dp, and colour (0 orange, 1 blue, 2 white).
     */
    val points: FloatArray = run {
        val moonUp = if (moon.pos.alt > 0) moon.lit.toFloat() else 0f
        val limit = 4.4f - moonUp * 1.4f
        val out = ArrayList<Float>()
        for (i in 0 until Sky.STARS.size / 3) {
            val mag = Sky.STARS[i * 3 + 2]
            val alt = stars[i * 2]
            if (mag > limit || alt < 0.5f) continue
            val xf = 0.5f + (stars[i * 2 + 1] - 180f) / 150f
            if (xf < -0.01f || xf > 1.01f) continue
            out += xf; out += alt / 90f * 0.97f
            out += ((limit + 0.4f - mag) / 4.2f).coerceIn(0.3f, 1f) * smooth(0f, 10f, alt)
            out += (2.4f - mag * 0.42f).coerceAtLeast(0.75f) * 0.68f
            out += (Sky.TINT[i] ?: 2).toFloat()
        }
        out.toFloatArray()
    }
}

fun skyAt(t: java.time.Instant) = SkyNow(
    sunNow(t.atZone(java.time.ZoneId.of("Europe/Dublin"))), Sky.moon(t), Sky.stars(t), Sky.shower(t),
)

private val starColors = arrayOf(Color(0xFFFFD2A8), Color(0xFFCFE0FF), Color(0xFFF0F2FF))

private fun DrawScope.drawOrbit(th: AppTheme, sec: Float, sky: SkyNow, kp: Float) {
    val sun = sky.sun
    val moon = sky.moon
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
    // The real stars, where they are over Dublin now, as seen facing south. They come out as the
    // sky darkens, the faint ones only when the moon isn't bright, and dim towards the horizon.
    val dark = 1f - smooth(-13f, -3f, e)
    if (dark > 0.01f) {
        val pts = sky.points
        var j = 0
        while (j < pts.size) {
            val c = Offset(pts[j] * w, hz - pts[j + 1] * hz)
            val a = (pts[j + 2] * dark * (0.82f + 0.18f * sin(t * 5 + j * 0.37f))).coerceAtMost(1f)
            drawCircle(starColors[pts[j + 4].toInt()].copy(alpha = a), pts[j + 3] * d, c)
            j += 5
        }
        drawAurora(kp, dark, t, w, h)
        sky.shower?.let { drawMeteors(it, sec, dark, w, h, hz) }
    }

    // The sun moves left to right with the hour and rises above the horizon by its height.
    val sx = w * (0.5f + (sun.hourAngle / (PI.toFloat() / 2)).coerceIn(-1.3f, 1.3f) * 0.42f)
    val sy = hz - skyHeight(e) * clearBand(hz, h)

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

    drawMoon(moon, hz, day)

    // The planet, over the sun and moon so they can set behind it.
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

/**
 * The moon where it really is over Ireland, placed like the sun (left to right by the hour, up by its
 * height), showing its real phase with the lit side turned towards the sun, and a faint earthshine.
 */
private fun DrawScope.drawMoon(m: Sky.Moon, hz: Float, day: Float) {
    val alt = m.pos.alt.toFloat()
    if (alt < -3f) return
    val w = size.width
    val h = size.height
    val x = w * (0.5f + (m.pos.hourAngle.toFloat() / (PI.toFloat() / 2)).coerceIn(-1.3f, 1.3f) * 0.42f)
    val y = hz - skyHeight(alt) * clearBand(hz, h)
    val c = Offset(x, y)
    val r = 13f * density
    val k = m.lit.toFloat()
    // Paler by day, as the real moon is against a blue sky.
    val a = (1f - day * 0.45f)

    // Moonlight on the sky around it, stronger near full.
    drawCircle(
        Brush.radialGradient(
            0f to Color(0xFFDDE4FF).copy(alpha = 0.22f * k * a * (1 - day * 0.6f)), 1f to Color.Transparent,
            center = c, radius = r * 9,
        ),
        r * 9, c, blendMode = BlendMode.Screen,
    )
    // The dark part, just visible.
    drawCircle(Color(0xFF9AA3C8).copy(alpha = 0.16f * a * (1 - day)), r, c)

    // Lit part, drawn with the lit side along +x, then turned to face the sun.
    val lit = Path().apply {
        moveTo(0f, -r)
        arcTo(Rect(Offset.Zero, r), -90f, 180f, false)
        val tx = (1f - 2f * k) * r
        val steps = 28
        for (i in 0..steps) {
            val u = PI.toFloat() * i / steps
            lineTo(tx * sin(u), r * cos(u))
        }
        close()
    }
    // m.limb: 0 is up, growing to the right. On screen, angle 0 is +x and grows clockwise (y down).
    val turn = Math.toDegrees(m.limb).toFloat() - 90f
    withTransform({ translate(x, y); rotate(turn, Offset.Zero) }) {
        drawPath(lit, Brush.radialGradient(
            0f to Color(0xFFFFFCF2), 1f to Color(0xFFE6E2D2), center = Offset(r * 0.3f, -r * 0.2f), radius = r * 1.4f,
        ), alpha = a)
        // A few soft seas, so it reads as the moon and not a dot.
        clipPath(lit) {
            for ((sx, sy, sr) in maria) drawCircle(Color(0xFF8C8A80).copy(alpha = 0.22f * a), sr * r, Offset(sx * r, sy * r))
        }
    }
}

private val maria = listOf(
    Triple(-0.25f, -0.35f, 0.30f), Triple(0.15f, -0.30f, 0.22f), Triple(0.30f, 0.10f, 0.26f),
    Triple(-0.35f, 0.15f, 0.20f), Triple(-0.05f, 0.45f, 0.14f),
)

/**
 * Height on screen for an altitude in degrees: true to scale low down, where rising and setting
 * happen, and eased off higher up so the sun or moon never climbs behind the top bar.
 */
private fun skyHeight(alt: Float): Float {
    val a = alt.coerceAtLeast(-8f)
    return if (a <= 0f) a / 40f else (44f * kotlin.math.tanh(a / 44f)) / 40f
}

/**
 * How far above the horizon the sun and moon may climb: up to just under the big numbers and the
 * writing at the top of Today, so text never sits on them.
 */
private fun clearBand(hz: Float, h: Float) = (hz - h * 0.355f) / 1.01f

/** A star's place on screen, facing south: azimuth across (150 degrees of sky wide), altitude up to the top. */
private fun starXY(alt: Float, az: Float, w: Float, hz: Float): Pair<Float, Float> =
    w * (0.5f + (az - 180f) / 150f) to hz - alt / 90f * hz * 0.97f

/**
 * The northern lights, when NOAA's forecast says they could reach Ireland: from about Kp 5 a faint
 * green glow along the top of the sky, growing and climbing with stronger storms.
 */
private fun DrawScope.drawAurora(kp: Float, dark: Float, t: Float, w: Float, h: Float) {
    val k = smooth(4.6f, 7.5f, kp) * dark
    if (k < 0.02f) return
    // A soft green band across the top of the sky, red-violet at its upper edge.
    val band = h * (0.14f + 0.12f * k)
    drawRect(
        Brush.verticalGradient(
            0f to Color(0xFFB45AC8).copy(alpha = 0.10f * k), 0.3f to Color(0xFF4CE8A0).copy(alpha = 0.20f * k),
            1f to Color.Transparent, endY = band * 1.3f,
        ),
        size = androidx.compose.ui.geometry.Size(w, band * 1.3f), blendMode = BlendMode.Screen,
    )
    // Thin rays in it that drift and shimmer, like the folds of the curtain.
    for (i in 0 until 22) {
        val phase = i * 2.39f
        val cx = w * ((i + 0.5f) / 22f) + sin(t * 0.35f + phase) * w * 0.03f
        val hh = band * (0.6f + 0.4f * sin(t * 0.8f + phase * 1.3f).let { it * it })
        val a = (0.10f + 0.10f * sin(t * 1.1f + phase)) * k
        drawRect(
            Brush.verticalGradient(
                0f to Color(0xFFC46AD8).copy(alpha = a * 0.6f), 0.35f to Color(0xFF6CFFC0).copy(alpha = a),
                1f to Color.Transparent, endY = hh,
            ),
            topLeft = Offset(cx - w * 0.008f, 0f), size = androidx.compose.ui.geometry.Size(w * 0.016f, hh),
            blendMode = BlendMode.Screen,
        )
    }
}

/**
 * Meteors on the nights of a real shower: now and then a streak flies out from the direction of
 * the shower's radiant, more often near the peak.
 */
private fun DrawScope.drawMeteors(sh: Triple<Sky.Shower, Float, Sky.Body>, sec: Float, dark: Float, w: Float, h: Float, hz: Float) {
    val (shower, strength, radiant) = sh
    if (radiant.alt < -15 || dark < 0.3f) return
    val rate = shower.zhr * strength * (if (radiant.alt > 0) 1f else 0.4f)
    val period = (600f / rate).coerceIn(8f, 90f)
    val slot = kotlin.math.floor(sec / period).toInt()
    val rng = Random(slot * 7919 + shower.month * 31 + shower.day)
    val start = slot * period + rng.nextFloat() * period * 0.6f
    val dur = 0.6f + rng.nextFloat() * 0.4f
    val p = (sec - start) / dur
    if (p < 0f || p > 1f) return
    val (rx, ry) = starXY(radiant.alt.toFloat(), radiant.az.toFloat(), w, hz)
    val sx = w * (0.1f + rng.nextFloat() * 0.8f)
    val sy = h * (0.06f + rng.nextFloat() * 0.3f)
    var dx = sx - rx; var dy = sy - ry
    val len = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
    dx /= len; dy /= len
    val travel = w * (0.12f + rng.nextFloat() * 0.12f)
    val head = Offset(sx + dx * travel * p, sy + dy * travel * p)
    val tailLen = travel * 0.55f * min(1f, p * 3f)
    val tail = Offset(head.x - dx * tailLen, head.y - dy * tailLen)
    val a = sin(PI.toFloat() * p) * dark
    drawLine(
        Brush.linearGradient(listOf(Color.Transparent, Color(0xFFF4F6FF).copy(alpha = a)), start = tail, end = head),
        tail, head, strokeWidth = 1.6f * density,
    )
    drawCircle(Color.White.copy(alpha = a), 1.4f * density, head)
}
