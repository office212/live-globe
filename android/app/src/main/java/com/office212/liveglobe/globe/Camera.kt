package com.office212.liveglobe.globe

import kotlin.math.*

/**
 * The orbit camera. Position is latitude, longitude and distance from the earth's centre (earth radius = 1).
 * North always stays up and latitude is clamped short of the poles, so the view can never flip over a pole.
 * All motion (drag, fling inertia, pinch, fly-to, idle spin) is integrated here, once per frame, with real elapsed time.
 */
class Camera {
    var lat = 31.5; var lon = 35.0; var dist = DEFAULT_DIST
    // fling velocity, degrees per second
    var vLat = 0.0; var vLon = 0.0
    var touching = false
    /** idle spin: degrees of longitude per second, eased in and out */
    var spinTarget = 0.0; private var spin = 0.0
    private var fly: Fly? = null
    var lastInteraction = 0L

    class Fly(val fromLat: Double, val fromLon: Double, val fromDist: Double,
              val toLat: Double, val toLon: Double, val toDist: Double, val duration: Double, val turns: Int = 0) { var t = 0.0 }

    /** Country roulette: whole turns of the globe, then a landing. */
    fun spinTo(toLat: Double, toLon: Double, toDist: Double, turns: Int, seconds: Double) {
        vLat = 0.0; vLon = 0.0
        fly = Fly(lat, lon, dist, toLat.coerceIn(-MAX_LAT, MAX_LAT), lon + wrap(toLon - lon) - 360.0 * turns, toDist.coerceIn(MIN_DIST, MAX_DIST), seconds, turns)
    }

    val flying get() = fly != null
    val moving get() = fly != null || abs(vLat) > 0.01 || abs(vLon) > 0.01 || abs(spin) > 0.001 || abs(spinTarget) > 0.001

    fun stopMotion() { vLat = 0.0; vLon = 0.0; fly = null; spin = 0.0 }

    /** ends a flight at its target at once (animations off) */
    fun land() { fly?.let { lat = it.toLat; lon = wrap(it.toLon); dist = it.toDist }; fly = null }

    fun rotateBy(dLat: Double, dLon: Double) {
        lat = (lat + dLat).coerceIn(-MAX_LAT, MAX_LAT)
        lon = wrap(lon + dLon)
    }

    fun zoomBy(scale: Double) {
        // altitude above the surface scales, so zoom feels the same near and far
        dist = (1.0 + (dist - 1.0) / scale).coerceIn(MIN_DIST, MAX_DIST)
    }

    fun flyTo(toLat: Double, toLon: Double, toDist: Double, seconds: Double = 1.25) {
        vLat = 0.0; vLon = 0.0
        val dLon = wrap(toLon - lon)
        // further flights take a little longer, short hops stay quick
        val arc = Math.toDegrees(greatCircle(lat, lon, toLat, toLon))
        val dur = (seconds * (0.55 + 0.45 * min(1.0, arc / 90.0))).coerceAtLeast(0.45)
        fly = Fly(lat, lon, dist, toLat.coerceIn(-MAX_LAT, MAX_LAT), lon + dLon, toDist.coerceIn(MIN_DIST, MAX_DIST), dur)
    }

    /** Advances all motion by dt seconds. */
    fun step(dt: Double) {
        fly?.let { f ->
            f.t = min(1.0, f.t + dt / f.duration)
            val e = easeInOut(f.t)
            // slerp on the sphere for the path, so a flight never cuts through odd routes near the poles
            val a = vec(f.fromLat, f.fromLon); val b = vec(f.toLat, f.toLon)
            if (f.turns > 0) {
                lat = f.fromLat + (f.toLat - f.fromLat) * e
                lon = wrap(f.fromLon + (f.toLon - f.fromLon) * e)
            } else {
                val p = slerp(a, b, e)
                lat = Math.toDegrees(asin(p[1].coerceIn(-1.0, 1.0))).coerceIn(-MAX_LAT, MAX_LAT)
                lon = wrap(Math.toDegrees(atan2(p[0], p[2])))
            }
            // rise a little on long flights, then settle at the target distance
            val arc = Math.toDegrees(acos((a[0] * b[0] + a[1] * b[1] + a[2] * b[2]).coerceIn(-1.0, 1.0)))
            val lift = sin(PI * e) * min(1.2, arc / 60.0) * 0.9
            dist = (f.fromDist + (f.toDist - f.fromDist) * e + lift).coerceIn(MIN_DIST, MAX_DIST + 1.0)
            if (f.t >= 1.0) { fly = null; lat = f.toLat; lon = wrap(f.toLon); dist = f.toDist }
        }
        if (!touching && fly == null) {
            if (abs(vLat) > 0.01 || abs(vLon) > 0.01) {
                rotateBy(vLat * dt, vLon * dt)
                val k = exp(-FRICTION * dt)
                vLat *= k; vLon *= k
                if (abs(vLat) < 0.3 && abs(vLon) < 0.3) { vLat = 0.0; vLon = 0.0 }
            }
            // idle spin eases in and out instead of jumping
            spin += (spinTarget - spin) * min(1.0, dt * 1.5)
            if (abs(spin) > 0.0005) lon = wrap(lon + spin * dt)
        } else spin = 0.0
    }

    companion object {
        const val MAX_LAT = 82.0
        const val MIN_DIST = 1.2 // closer than this the 4K imagery turns visibly soft
        const val MAX_DIST = 6.2
        const val DEFAULT_DIST = 3.6
        const val COUNTRY_DIST = 1.75
        const val FRICTION = 2.6 // per second: a fast fling glides about a second and a half

        fun wrap(x: Double): Double { var v = (x + 180.0) % 360.0; if (v < 0) v += 360.0; return v - 180.0 }
        fun easeInOut(t: Double) = if (t < 0.5) 4 * t * t * t else 1 - (-2 * t + 2).pow(3) / 2
        fun vec(lat: Double, lon: Double): DoubleArray {
            val la = Math.toRadians(lat); val lo = Math.toRadians(lon)
            return doubleArrayOf(cos(la) * sin(lo), sin(la), cos(la) * cos(lo))
        }
        fun greatCircle(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val a = vec(lat1, lon1); val b = vec(lat2, lon2)
            return acos((a[0] * b[0] + a[1] * b[1] + a[2] * b[2]).coerceIn(-1.0, 1.0))
        }
        fun slerp(a: DoubleArray, b: DoubleArray, t: Double): DoubleArray {
            val d = (a[0] * b[0] + a[1] * b[1] + a[2] * b[2]).coerceIn(-1.0, 1.0)
            val th = acos(d)
            if (th < 1e-6) return a
            val s = sin(th); val wa = sin((1 - t) * th) / s; val wb = sin(t * th) / s
            return doubleArrayOf(a[0] * wa + b[0] * wb, a[1] * wa + b[1] * wb, a[2] * wa + b[2] * wb)
        }
    }
}

/** Subsolar point from the date: the same formula the website uses (NOAA approximation). */
object Sun {
    fun position(ms: Long): Pair<Double, Double> {
        val c = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply { timeInMillis = ms }
        val day = c.get(java.util.Calendar.DAY_OF_YEAR)
        val hours = c.get(java.util.Calendar.HOUR_OF_DAY)
        val g = 2 * PI / 365 * (day - 1 + (hours - 12) / 24.0)
        val decl = 0.006918 - 0.399912 * cos(g) + 0.070257 * sin(g) - 0.006758 * cos(2 * g) + 0.000907 * sin(2 * g) - 0.002697 * cos(3 * g) + 0.00148 * sin(3 * g)
        val eqt = 229.18 * (0.000075 + 0.001868 * cos(g) - 0.032077 * sin(g) - 0.014615 * cos(2 * g) - 0.040849 * sin(2 * g))
        val mins = hours * 60 + c.get(java.util.Calendar.MINUTE) + c.get(java.util.Calendar.SECOND) / 60.0
        val lon = ((180 - (mins + eqt) / 4 + 540) % 360) - 180
        return Pair(Math.toDegrees(decl), lon)
    }
}
