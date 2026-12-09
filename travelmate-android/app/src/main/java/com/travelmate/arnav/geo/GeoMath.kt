package com.travelmate.arnav.geo

import com.travelmate.arnav.domain.model.EnuVector
import com.travelmate.arnav.domain.model.GeoPoint
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

data class SegmentProjection(
    val closestPoint: EnuVector,
    val fractionT: Double,
    val horizontalDistanceMeters: Double
)

/**
 * Toán học trắc địa & hình học không gian thuần Kotlin cho TravelMate AR Navigation:
 *  - Khoảng cách Haversine
 *  - Phương vị la bàn thật (0° = Bắc, 90° = Đông)
 *  - Chuyển đổi WGS84 <-> hệ tọa độ cục bộ phẳng ENU (mét) chính xác ở cự ly đi bộ 0–5km
 *  - Chiếu điểm lên đoạn tuyến trên mặt phẳng tiếp tuyến
 */
object GeoMath {

    private const val WGS84_A = 6378137.0
    private const val WGS84_F = 1.0 / 298.257223563
    private const val WGS84_E2 = WGS84_F * (2.0 - WGS84_F)
    private const val MEAN_EARTH_RADIUS_METERS = 6371000.0

    fun haversineDistanceMeters(a: GeoPoint, b: GeoPoint): Double =
        haversineDistanceMeters(a.latitude, a.longitude, b.latitude, b.longitude)

    fun haversineDistanceMeters(
        lat1Deg: Double,
        lon1Deg: Double,
        lat2Deg: Double,
        lon2Deg: Double
    ): Double {
        val dLat = Math.toRadians(lat2Deg - lat1Deg)
        val dLon = Math.toRadians(lon2Deg - lon1Deg)
        val phi1 = Math.toRadians(lat1Deg)
        val phi2 = Math.toRadians(lat2Deg)

        val sinLat = sin(dLat * 0.5)
        val sinLon = sin(dLon * 0.5)
        val h = sinLat * sinLat + cos(phi1) * cos(phi2) * sinLon * sinLon
        val c = 2.0 * atan2(sqrt(h), sqrt((1.0 - h).coerceAtLeast(0.0)))
        return MEAN_EARTH_RADIUS_METERS * c
    }

    /**
     * Trả về góc phương vị [0.0, 360.0) theo chiều kim đồng hồ từ hướng Bắc thật (True North).
     */
    fun bearingDegrees(from: GeoPoint, to: GeoPoint): Double {
        val lat1 = Math.toRadians(from.latitude)
        val lat2 = Math.toRadians(to.latitude)
        val dLon = Math.toRadians(to.longitude - from.longitude)
        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        val deg = Math.toDegrees(atan2(y, x))
        return ((deg % 360.0) + 360.0) % 360.0
    }

    /**
     * Độ lệch góc có dấu ngắn nhất trong đoạn [-180.0, +180.0] từ fromDeg tới toDeg.
     */
    fun shortestAngleDeltaDegrees(fromDeg: Double, toDeg: Double): Double {
        val diff = ((toDeg - fromDeg + 540.0) % 360.0) - 180.0
        return if (diff == -180.0) 180.0 else diff
    }

    /**
     * Chuyển tọa độ mục tiêu sang vector cục bộ ENU (Đông - Bắc - Lên, đơn vị mét) theo gốc WGS84.
     * Sử dụng phép chiếu ECEF chuẩn WGS84 để tránh sai số ở vĩ độ khác nhau.
     */
    fun toLocalEnu(origin: GeoPoint, target: GeoPoint): EnuVector {
        val lat0 = Math.toRadians(origin.latitude)
        val lon0 = Math.toRadians(origin.longitude)
        val h0 = origin.elevationMeters ?: 0.0
        val h1 = target.elevationMeters ?: h0

        val (x0, y0, z0) = geodeticToEcef(origin.latitude, origin.longitude, h0)
        val (x1, y1, z1) = geodeticToEcef(target.latitude, target.longitude, h1)

        val dx = x1 - x0
        val dy = y1 - y0
        val dz = z1 - z0

        val sinLat0 = sin(lat0)
        val cosLat0 = cos(lat0)
        val sinLon0 = sin(lon0)
        val cosLon0 = cos(lon0)

        val east = -sinLon0 * dx + cosLon0 * dy
        val north = -sinLat0 * cosLon0 * dx - sinLat0 * sinLon0 * dy + cosLat0 * dz
        val up = if (origin.elevationMeters != null && target.elevationMeters != null) {
            cosLat0 * cosLon0 * dx + cosLat0 * sinLon0 * dy + sinLat0 * dz
        } else {
            0.0
        }
        return EnuVector(eastMeters = east, northMeters = north, upMeters = up)
    }

    /**
     * Đổi ngược offset cục bộ ENU (mét) quanh gốc WGS84 thành GeoPoint xấp xỉ tuyến tính chính xác cao ở cự ly ngắn.
     */
    fun enuToGeoPoint(origin: GeoPoint, enu: EnuVector): GeoPoint {
        val latRad = Math.toRadians(origin.latitude)
        val sinLat = sin(latRad)
        val denom = sqrt(1.0 - WGS84_E2 * sinLat * sinLat)
        val rn = WGS84_A / denom
        val rm = WGS84_A * (1.0 - WGS84_E2) / (denom * denom * denom)

        val dLatDeg = (enu.northMeters / rm) * (180.0 / PI)
        val dLonDeg = (enu.eastMeters / (rn * cos(latRad).coerceAtLeast(1e-6))) * (180.0 / PI)
        val elev = origin.elevationMeters?.let { it + enu.upMeters }
        return GeoPoint(
            latitude = origin.latitude + dLatDeg,
            longitude = origin.longitude + dLonDeg,
            elevationMeters = elev
        )
    }

    /**
     * Chiếu điểm p lên đoạn thẳng ab trong mặt phẳng ngang (east, north), kẹp tỉ lệ t trong [0, 1].
     */
    fun projectPointOntoSegmentEnu(
        point: EnuVector,
        segStart: EnuVector,
        segEnd: EnuVector
    ): SegmentProjection {
        val abE = segEnd.eastMeters - segStart.eastMeters
        val abN = segEnd.northMeters - segStart.northMeters
        val abLenSq = abE * abE + abN * abN
        if (abLenSq < 1e-9) {
            val dist = hypot(point.eastMeters - segStart.eastMeters, point.northMeters - segStart.northMeters)
            return SegmentProjection(closestPoint = segStart, fractionT = 0.0, horizontalDistanceMeters = dist)
        }

        val apE = point.eastMeters - segStart.eastMeters
        val apN = point.northMeters - segStart.northMeters
        val rawT = (apE * abE + apN * abN) / abLenSq
        val t = rawT.coerceIn(0.0, 1.0)

        val projE = segStart.eastMeters + t * abE
        val projN = segStart.northMeters + t * abN
        val projU = segStart.upMeters + t * (segEnd.upMeters - segStart.upMeters)
        val dist = hypot(point.eastMeters - projE, point.northMeters - projN)

        return SegmentProjection(
            closestPoint = EnuVector(projE, projN, projU),
            fractionT = t,
            horizontalDistanceMeters = dist
        )
    }

    fun polylineLengthMeters(points: List<GeoPoint>): Double {
        if (points.size < 2) return 0.0
        var total = 0.0
        for (i in 0 until points.lastIndex) {
            total += haversineDistanceMeters(points[i], points[i + 1])
        }
        return total
    }

    private fun geodeticToEcef(latDeg: Double, lonDeg: Double, altMeters: Double): Triple<Double, Double, Double> {
        val lat = Math.toRadians(latDeg)
        val lon = Math.toRadians(lonDeg)
        val sinLat = sin(lat)
        val cosLat = cos(lat)
        val sinLon = sin(lon)
        val cosLon = cos(lon)

        val n = WGS84_A / sqrt(1.0 - WGS84_E2 * sinLat * sinLat)
        val x = (n + altMeters) * cosLat * cosLon
        val y = (n + altMeters) * cosLat * sinLon
        val z = (n * (1.0 - WGS84_E2) + altMeters) * sinLat
        return Triple(x, y, z)
    }
}
