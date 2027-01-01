package com.xx.wishyouwere.game

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class LatLon(val lat: Double, val lon: Double)

/**
 * Projection bounds MUST match assets/world_map.webp (Natural Earth equirectangular).
 */
object GeoMath {
    const val LON_MIN = -180.0
    const val LON_MAX = 180.0
    const val LAT_MIN = -60.0
    const val LAT_MAX = 85.0
    const val MAP_ASPECT_RATIO = 2160f / 870f // 2.4827586f
    private const val EARTH_RADIUS_KM = 6371.0088

    fun latLonToNormalized(lat: Double, lon: Double): Pair<Float, Float> {
        val clampedLon = lon.coerceIn(LON_MIN, LON_MAX)
        val clampedLat = lat.coerceIn(LAT_MIN, LAT_MAX)
        val nx = ((clampedLon - LON_MIN) / (LON_MAX - LON_MIN)).toFloat()
        val ny = ((LAT_MAX - clampedLat) / (LAT_MAX - LAT_MIN)).toFloat()
        return nx to ny
    }

    fun normalizedToLatLon(nx: Float, ny: Float): LatLon {
        val x = nx.coerceIn(0f, 1f).toDouble()
        val y = ny.coerceIn(0f, 1f).toDouble()
        val lon = LON_MIN + x * (LON_MAX - LON_MIN)
        val lat = LAT_MAX - y * (LAT_MAX - LAT_MIN)
        return LatLon(lat = lat, lon = lon)
    }

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val a = sin(dLat / 2.0).pow(2.0) +
            cos(rLat1) * cos(rLat2) * sin(dLon / 2.0).pow(2.0)
        val c = 2.0 * asin(sqrt(a.coerceIn(0.0, 1.0)))
        return EARTH_RADIUS_KM * c
    }

    fun initialBearingDeg(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dLam = Math.toRadians(lon2 - lon1)
        val y = sin(dLam) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLam)
        val brg = Math.toDegrees(atan2(y, x))
        return (brg + 360.0) % 360.0
    }

    fun compassDirection(bearingDeg: Double): String {
        val directions = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val idx = (((bearingDeg + 22.5) % 360.0) / 45.0).toInt()
        return directions[idx.coerceIn(0, 7)]
    }

    fun subsolarPoint(timeMs: Long = System.currentTimeMillis()): LatLon {
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        cal.timeInMillis = timeMs
        val dayOfYear = cal.get(java.util.Calendar.DAY_OF_YEAR)
        val hour = cal.get(java.util.Calendar.HOUR_OF_DAY) + cal.get(java.util.Calendar.MINUTE) / 60.0
        val declination = -23.44 * cos(Math.toRadians((360.0 / 365.24) * (dayOfYear + 10)))
        val rawLon = 180.0 - (hour / 24.0) * 360.0
        val lon = if (rawLon > 180.0) rawLon - 360.0 else if (rawLon < -180.0) rawLon + 360.0 else rawLon
        return LatLon(lat = declination, lon = lon)
    }

    /**
     * Generates great-circle segments split cleanly at the antimeridian so arcs never slash across the map.
     */
    fun greatCircleSegments(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
        steps: Int = 64,
    ): List<List<Pair<Float, Float>>> {
        val phi1 = Math.toRadians(lat1)
        val lam1 = Math.toRadians(lon1)
        val phi2 = Math.toRadians(lat2)
        val lam2 = Math.toRadians(lon2)

        val d = 2.0 * asin(
            sqrt(
                sin((phi2 - phi1) / 2.0).pow(2.0) +
                    cos(phi1) * cos(phi2) * sin((lam2 - lam1) / 2.0).pow(2.0),
            ).coerceIn(0.0, 1.0),
        )

        if (d < 1e-6) {
            return listOf(listOf(latLonToNormalized(lat1, lon1), latLonToNormalized(lat2, lon2)))
        }

        val sinD = sin(d)
        val segments = mutableListOf<MutableList<Pair<Float, Float>>>()
        var current = mutableListOf<Pair<Float, Float>>()
        var prevLatDeg: Double? = null
        var prevLonDeg: Double? = null

        for (i in 0..steps) {
            val f = i.toDouble() / steps.toDouble()
            val a = sin((1.0 - f) * d) / sinD
            val b = sin(f * d) / sinD
            val x = a * cos(phi1) * cos(lam1) + b * cos(phi2) * cos(lam2)
            val y = a * cos(phi1) * sin(lam1) + b * cos(phi2) * sin(lam2)
            val z = a * sin(phi1) + b * sin(phi2)
            val lat = Math.toDegrees(atan2(z, sqrt(x * x + y * y)))
            var lon = Math.toDegrees(atan2(y, x))
            if (lon > 180.0) lon -= 360.0
            if (lon < -180.0) lon += 360.0

            val pLon = prevLonDeg
            val pLat = prevLatDeg
            if (pLon != null && pLat != null && kotlin.math.abs(lon - pLon) > 180.0) {
                // Crossing the ±180° antimeridian: interpolate exact crossing latitude at the map edge
                val exitEdgeLon = if (pLon > 0.0) 180.0 else -180.0
                val enterEdgeLon = -exitEdgeLon
                val adjustedLon = if (pLon > 0.0) lon + 360.0 else lon - 360.0
                val denom = adjustedLon - pLon
                val t = if (kotlin.math.abs(denom) > 1e-6) {
                    ((exitEdgeLon - pLon) / denom).coerceIn(0.0, 1.0)
                } else {
                    0.5
                }
                val crossLat = pLat + t * (lat - pLat)
                current.add(latLonToNormalized(crossLat, exitEdgeLon))
                if (current.size >= 2) segments.add(current)
                current = mutableListOf(latLonToNormalized(crossLat, enterEdgeLon))
            }
            current.add(latLonToNormalized(lat, lon))
            prevLatDeg = lat
            prevLonDeg = lon
        }

        if (current.size >= 2) segments.add(current)
        return segments
    }

    fun formatLatLon(lat: Double, lon: Double): String {
        val latDir = if (lat >= 0) "N" else "S"
        val lonDir = if (lon >= 0) "E" else "W"
        return String.format(java.util.Locale.US, "%.2f°%s, %.2f°%s", kotlin.math.abs(lat), latDir, kotlin.math.abs(lon), lonDir)
    }

    @Suppress("unused")
    private const val _PI_REF = PI
}
