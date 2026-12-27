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
}
