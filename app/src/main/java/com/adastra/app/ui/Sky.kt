package com.adastra.app.ui

import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The real sky over Ireland: where the sun and moon are and how much of the moon is lit.
 * Low-precision orbits (Paul Schlyter's method, with the main lunar perturbations and the
 * moon's parallax), good to a fraction of a degree, far finer than the background can show.
 */
object Sky {
    const val LAT = 53.35      // Dublin
    const val LON = -6.26

    /** A body in the local sky: [alt] and [az] in degrees (az from north through east), [hourAngle] in radians, 0 due south. */
    class Body(val alt: Double, val az: Double, val hourAngle: Double)

    /**
     * The moon: its place, the lit fraction of its face, and [limb], the direction of its lit side
     * on the sky in radians, 0 straight up and growing towards the west (to the right, facing south).
     */
    class Moon(val pos: Body, val lit: Double, val waxing: Boolean, val limb: Double)

    private fun rad(d: Double) = d * PI / 180
    private fun deg(r: Double) = r * 180 / PI
    private fun norm(d: Double) = ((d % 360) + 360) % 360

    private class Frame(val d: Double, val ut: Double) {
        val ecl = 23.4393 - 3.563e-7 * d
        val ws = 282.9404 + 4.70935e-5 * d
        val es = 0.016709 - 1.151e-9 * d
        val ms = norm(356.0470 + 0.9856002585 * d)
        val ls = norm(ms + ws)
        val lst = norm(ls + 180 + ut * 15 + LON)
    }

    private fun frame(t: Instant): Frame {
        val z = t.atOffset(ZoneOffset.UTC)
        val ut = z.hour + z.minute / 60.0 + z.second / 3600.0
        // Days since 2000 Jan 0.0 UT.
        val d = t.epochSecond / 86400.0 - 10956.0
        return Frame(d, ut)
    }

    /** Ecliptic longitude/latitude (degrees) to place in the local sky. */
    private fun place(f: Frame, lon: Double, lat: Double, parallax: Double = 0.0): Body {
        val xe = cos(rad(lon)) * cos(rad(lat))
        val ye = sin(rad(lon)) * cos(rad(lat))
        val ze = sin(rad(lat))
        val e = rad(f.ecl)
        val yq = ye * cos(e) - ze * sin(e)
        val zq = ye * sin(e) + ze * cos(e)
        val ra = deg(atan2(yq, xe))
        val dec = atan2(zq, sqrt(xe * xe + yq * yq))
        return horizon(f, ra, dec, parallax)
    }

    /** Right ascension (degrees) and declination (radians) to the local sky. */
    private fun horizon(f: Frame, ra: Double, dec: Double, parallax: Double = 0.0): Body {
        var ha = norm(f.lst - ra)
        if (ha > 180) ha -= 360
        val h = rad(ha)
        val x = cos(h) * cos(dec)
        val y = sin(h) * cos(dec)
        val z = sin(dec)
        val la = rad(LAT)
        val xh = x * sin(la) - z * cos(la)
        val zh = x * cos(la) + z * sin(la)
        var alt = deg(asin(zh))
        alt -= deg(parallax) * cos(rad(alt))
        val az = norm(deg(atan2(y, xh)) + 180)
        return Body(alt, az, h)
    }

    private fun sunLon(f: Frame): Double {
        val m = rad(f.ms)
        val e = f.es
        val ea = m + e * sin(m) * (1 + e * cos(m))
        val xv = cos(ea) - e
        val yv = sqrt(1 - e * e) * sin(ea)
        return norm(deg(atan2(yv, xv)) + f.ws)
    }

    /**
     * Where each bright star is right now: pairs of altitude and azimuth in degrees, in the order
     * of [STARS]. Positions are J2000; the drift since then is a third of a degree, too small to see.
     */
    fun stars(t: Instant = Instant.now()): FloatArray {
        val f = frame(t)
        val out = FloatArray(STARS.size / 3 * 2)
        for (i in 0 until STARS.size / 3) {
            val b = horizon(f, STARS[i * 3] * 15.0, rad(STARS[i * 3 + 1].toDouble()))
            out[i * 2] = b.alt.toFloat(); out[i * 2 + 1] = b.az.toFloat()
        }
        return out
    }

    /**
     * The Milky Way: points along the galactic plane every 4 degrees, as triples of altitude,
     * azimuth and brightness (brightest toward the centre in Sagittarius and through Cygnus,
     * faintest toward Auriga, opposite the centre).
     */
    fun milkyWay(t: Instant = Instant.now()): FloatArray {
        val f = frame(t)
        val raP = rad(192.85948); val decP = rad(27.12825); val lN = 122.93192
        val out = FloatArray(90 * 3)
        for (i in 0 until 90) {
            val l = i * 4.0
            val dl = rad(lN - l)
            val dec = asin(cos(decP) * cos(dl))
            val ra = deg(raP + atan2(sin(dl), -sin(decP) * cos(dl)))
            val b = horizon(f, norm(ra), dec)
            val c = cos(rad(l) / 2)
            val cyg = kotlin.math.exp(-((l - 75) / 30).let { it * it })
            out[i * 3] = b.alt.toFloat(); out[i * 3 + 1] = b.az.toFloat()
            out[i * 3 + 2] = (0.35 + 0.65 * c * c + 0.35 * cyg).coerceAtMost(1.0).toFloat()
        }
        return out
    }

    /** A meteor shower: its peak (month, day), how long it runs either side, its rate, and where its meteors come from. */
    class Shower(val name: String, val month: Int, val day: Int, val before: Int, val after: Int, val zhr: Int, val raH: Double, val dec: Double)

    // The main annual showers, peak dates as the International Meteor Organization gives them.
    val SHOWERS = listOf(
        Shower("Quadrantids", 1, 3, 1, 1, 110, 15.3, 49.0),
        Shower("Lyrids", 4, 22, 2, 1, 18, 18.1, 34.0),
        Shower("Eta Aquariids", 5, 6, 3, 2, 40, 22.5, -1.0),
        Shower("Delta Aquariids", 7, 30, 3, 3, 25, 22.7, -16.0),
        Shower("Perseids", 8, 12, 4, 2, 100, 3.2, 58.0),
        Shower("Draconids", 10, 8, 1, 1, 10, 17.5, 54.0),
        Shower("Orionids", 10, 21, 3, 2, 20, 6.3, 16.0),
        Shower("Leonids", 11, 17, 2, 1, 15, 10.1, 22.0),
        Shower("Geminids", 12, 14, 3, 1, 150, 7.5, 33.0),
        Shower("Ursids", 12, 22, 1, 1, 10, 14.5, 76.0),
    )

    /**
     * The shower active tonight, if any, with how strong it is now (1 at the peak) and where its
     * radiant is in the sky (altitude, azimuth). The night belongs to the evening's date.
     */
    fun shower(t: Instant = Instant.now()): Triple<Shower, Float, Body>? {
        val local = t.atZone(java.time.ZoneId.of("Europe/Dublin"))
        val night = (if (local.hour < 12) local.minusDays(1) else local).toLocalDate()
        for (s in SHOWERS) {
            for (y in listOf(night.year - 1, night.year, night.year + 1)) {
                val peak = java.time.LocalDate.of(y, s.month, s.day)
                val off = java.time.temporal.ChronoUnit.DAYS.between(peak, night).toInt()
                if (off < -s.before || off > s.after) continue
                val strength = if (off == 0 || off == -1) 1f else 1f / (1 + kotlin.math.abs(off) * 1.5f)
                val radiant = horizon(frame(t), s.raH * 15, rad(s.dec))
                return Triple(s, strength, radiant)
            }
        }
        return null
    }

    fun sun(t: Instant = Instant.now()): Body {
        val f = frame(t)
        return place(f, sunLon(f), 0.0)
    }

    fun moon(t: Instant = Instant.now()): Moon {
        val f = frame(t)
        val d = f.d
        val n = norm(125.1228 - 0.0529538083 * d)
        val i = 5.1454
        val w = norm(318.0634 + 0.1643573223 * d)
        val a = 60.2666
        val e = 0.054900
        val m = norm(115.3654 + 13.0649929509 * d)
        var ea = rad(m) + e * sin(rad(m)) * (1 + e * cos(rad(m)))
        repeat(5) { ea -= (ea - e * sin(ea) - rad(m)) / (1 - e * cos(ea)) }
        val xv = a * (cos(ea) - e)
        val yv = a * sqrt(1 - e * e) * sin(ea)
        val v = deg(atan2(yv, xv))
        var r = sqrt(xv * xv + yv * yv)
        val vw = rad(v + w)
        val nn = rad(n)
        val ii = rad(i)
        val xh = r * (cos(nn) * cos(vw) - sin(nn) * sin(vw) * cos(ii))
        val yh = r * (sin(nn) * cos(vw) + cos(nn) * sin(vw) * cos(ii))
        val zh = r * sin(vw) * sin(ii)
        var lon = deg(atan2(yh, xh))
        var lat = deg(atan2(zh, sqrt(xh * xh + yh * yh)))

        val lm = m + w + n
        val dd = rad(lm - f.ls)
        val ff = rad(lm - n)
        val mm = rad(m)
        val msr = rad(f.ms)
        lon += -1.274 * sin(mm - 2 * dd) + 0.658 * sin(2 * dd) - 0.186 * sin(msr) -
            0.059 * sin(2 * mm - 2 * dd) - 0.057 * sin(mm - 2 * dd + msr) + 0.053 * sin(mm + 2 * dd) +
            0.046 * sin(2 * dd - msr) + 0.041 * sin(mm - msr) - 0.035 * sin(dd) -
            0.031 * sin(mm + msr) - 0.015 * sin(2 * ff - 2 * dd) + 0.011 * sin(mm - 4 * dd)
        lat += -0.173 * sin(ff - 2 * dd) - 0.055 * sin(mm - ff - 2 * dd) - 0.046 * sin(mm + ff - 2 * dd) +
            0.033 * sin(ff + 2 * dd) + 0.017 * sin(2 * mm + ff)
        r += -0.58 * cos(mm - 2 * dd) - 0.46 * cos(2 * dd)
        lon = norm(lon)

        val pos = place(f, lon, lat, asin(1 / r))
        val slon = sunLon(f)
        val elong = Math.acos(cos(rad(slon - lon)) * cos(rad(lat)))
        val lit = (1 - cos(elong)) / 2
        val waxing = norm(lon - slon) < 180

        // Which way the lit side faces: along the great circle from the moon towards the sun.
        val s = place(f, slon, 0.0)
        val am = rad(pos.alt)
        val asn = rad(s.alt)
        val daz = rad(s.az - pos.az)
        val limb = atan2(cos(asn) * sin(daz), sin(asn) * cos(am) - cos(asn) * sin(am) * cos(daz))
        return Moon(pos, lit, waxing, limb)
    }

    /** About 110 of the brightest stars seen from Ireland: right ascension (hours), declination (degrees), magnitude. */
    val STARS = floatArrayOf(
        6.752f, -16.716f, -1.46f, 14.261f, 19.182f, -0.05f, 18.616f, 38.784f, 0.03f, 5.278f, 45.998f, 0.08f,
        5.242f, -8.202f, 0.13f, 7.655f, 5.225f, 0.34f, 5.919f, 7.407f, 0.50f, 19.846f, 8.868f, 0.76f,
        4.599f, 16.509f, 0.86f, 16.490f, -26.432f, 0.96f, 13.420f, -11.161f, 0.97f, 7.755f, 28.026f, 1.14f,
        22.961f, -29.622f, 1.16f, 20.690f, 45.280f, 1.25f, 10.140f, 11.967f, 1.35f, 6.977f, -28.972f, 1.50f,
        7.577f, 31.888f, 1.58f, 5.419f, 6.350f, 1.64f, 5.438f, 28.608f, 1.65f, 5.604f, -1.202f, 1.69f,
        5.679f, -1.943f, 1.74f, 5.533f, -0.299f, 2.23f, 5.796f, -9.670f, 2.06f, 12.900f, 55.960f, 1.76f,
        11.062f, 61.751f, 1.80f, 11.031f, 56.383f, 2.37f, 11.897f, 53.695f, 2.44f, 12.257f, 57.033f, 3.31f,
        13.399f, 54.925f, 2.23f, 13.792f, 49.313f, 1.85f, 3.405f, 49.861f, 1.79f, 3.136f, 40.956f, 2.10f,
        7.140f, -26.393f, 1.83f, 6.378f, -17.956f, 1.98f, 6.629f, 16.399f, 1.93f, 2.530f, 89.264f, 1.98f,
        2.120f, 23.462f, 2.00f, 0.140f, 29.091f, 2.06f, 1.162f, 35.621f, 2.06f, 2.065f, 42.330f, 2.10f,
        23.063f, 28.083f, 2.42f, 23.079f, 15.205f, 2.49f, 0.221f, 15.184f, 2.83f, 21.736f, 9.875f, 2.38f,
        0.675f, 56.537f, 2.24f, 0.153f, 59.150f, 2.28f, 0.945f, 60.717f, 2.15f, 1.430f, 60.235f, 2.68f,
        1.907f, 63.670f, 3.37f, 14.845f, 74.156f, 2.08f, 17.582f, 12.560f, 2.08f, 17.943f, 51.489f, 2.23f,
        20.370f, 40.257f, 2.23f, 20.770f, 33.970f, 2.48f, 19.512f, 27.960f, 3.08f, 19.750f, 45.131f, 2.87f,
        11.818f, 14.572f, 2.14f, 10.333f, 19.842f, 2.08f, 11.235f, 20.524f, 2.56f, 5.992f, 44.947f, 1.90f,
        15.578f, 26.715f, 2.23f, 14.750f, 27.074f, 2.37f, 12.934f, 38.318f, 2.90f, 3.038f, 4.090f, 2.54f,
        0.727f, -17.987f, 2.04f, 18.835f, 33.363f, 3.52f, 18.982f, 32.690f, 3.24f, 19.771f, 10.613f, 2.72f,
        19.922f, 6.407f, 3.71f, 18.921f, -26.297f, 2.05f, 18.403f, -34.385f, 1.85f, 17.560f, -37.104f, 1.62f,
        17.173f, -15.725f, 2.43f, 14.848f, -16.042f, 2.75f, 15.283f, -9.383f, 2.61f, 15.738f, 6.426f, 2.63f,
        9.460f, -8.659f, 1.98f, 3.791f, 24.105f, 2.87f, 3.819f, 24.053f, 3.62f, 3.747f, 24.113f, 3.70f,
        3.763f, 24.368f, 3.87f, 3.772f, 23.948f, 4.18f, 3.754f, 24.467f, 4.30f, 4.477f, 19.180f, 3.53f,
        4.478f, 15.871f, 3.40f, 4.330f, 15.628f, 3.65f, 4.382f, 17.543f, 3.76f, 6.732f, 25.131f, 3.00f,
        6.383f, 22.514f, 2.87f, 7.335f, 21.982f, 3.50f, 17.244f, 14.390f, 3.10f, 16.504f, 21.490f, 2.78f,
        13.911f, 18.398f, 2.68f, 13.036f, 10.959f, 2.85f, 12.694f, -1.449f, 2.74f, 12.263f, -17.542f, 2.59f,
        21.310f, 62.586f, 2.45f, 22.096f, -0.320f, 2.95f, 21.526f, -5.571f, 2.90f, 21.784f, -16.127f, 2.85f,
        14.073f, 64.376f, 3.65f, 17.507f, 52.301f, 2.79f, 13.420f, 54.988f, 4.00f, 3.715f, 47.788f, 3.00f,
        3.964f, 40.010f, 2.90f, 5.586f, 9.934f, 3.39f, 5.588f, -5.390f, 4.00f, 5.545f, -17.822f, 2.58f,
        5.471f, -20.759f, 2.84f, 7.453f, 8.289f, 2.89f, 1.911f, 20.808f, 2.64f, 16.836f, -34.293f, 2.29f,
        16.005f, -22.622f, 2.32f, 16.353f, -25.593f, 2.89f, 12.140f, 57.032f, 3.30f, 10.122f, 16.763f, 3.48f,
    )

    /** Rough colour of the brightest stars that look tinted: index into [STARS] / 3 to 0 orange, 1 blue. */
    val TINT = mapOf(1 to 0, 4 to 1, 6 to 0, 8 to 0, 9 to 0, 10 to 1, 11 to 0, 2 to 1, 14 to 1)
}
