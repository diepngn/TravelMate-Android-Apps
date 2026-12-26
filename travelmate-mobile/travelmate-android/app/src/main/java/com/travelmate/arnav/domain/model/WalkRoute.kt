package com.travelmate.arnav.domain.model

/**
 * Tọa độ địa lý chuẩn WGS84 dùng xuyên suốt lõi dẫn đường AR (độ, mét).
 */
data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
    val elevationMeters: Double? = null
) {
    fun isValid(): Boolean {
        if (!latitude.isFinite() || !longitude.isFinite()) return false
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return false
        return !(kotlin.math.abs(latitude) < 1e-7 && kotlin.math.abs(longitude) < 1e-7)
    }
}

/**
 * Vector tọa độ cục bộ phẳng ENU (East-North-Up, đơn vị mét) so với gốc tham chiếu GPS.
 * Chuyển đổi sang hệ trục ARCore East-Up-South (+X Đông, +Y Lên, +Z Nam = -Bắc): x = eastMeters, y = upMeters, z = -northMeters.
 */
data class EnuVector(
    val eastMeters: Double,
    val northMeters: Double,
    val upMeters: Double = 0.0
) {
    fun horizontalDistanceMeters(): Double = kotlin.math.hypot(eastMeters, northMeters)

    fun toArCoreEus(): Triple<Float, Float, Float> =
        Triple(eastMeters.toFloat(), upMeters.toFloat(), (-northMeters).toFloat())
}

/**
 * Chuẩn hóa thao tác rẽ độc lập với nhà cung cấp định tuyến (OpenRouteService / Valhalla / ...).
 */
enum class NavManeuver {
    DEPART,
    ARRIVE,
    STRAIGHT,
    TURN_LEFT,
    TURN_RIGHT,
    SLIGHT_LEFT,
    SLIGHT_RIGHT,
    SHARP_LEFT,
    SHARP_RIGHT,
    KEEP_LEFT,
    KEEP_RIGHT,
    U_TURN,
    ROUNDABOUT,
    UNKNOWN;

    companion object {
        fun fromCode(rawCode: String?): NavManeuver {
            val normalized = rawCode?.trim()?.uppercase() ?: return UNKNOWN
            return entries.firstOrNull { it.name == normalized } ?: when (normalized) {
                "KEEP_STRAIGHT", "CONTINUE" -> STRAIGHT
                "TURN_SLIGHT_LEFT" -> SLIGHT_LEFT
                "TURN_SLIGHT_RIGHT" -> SLIGHT_RIGHT
                "TURN_SHARP_LEFT" -> SHARP_LEFT
                "TURN_SHARP_RIGHT" -> SHARP_RIGHT
                "ENTER_ROUNDABOUT", "EXIT_ROUNDABOUT", "ROUNDABOUT_ENTER", "ROUNDABOUT_EXIT" -> ROUNDABOUT
                else -> UNKNOWN
            }
        }
    }
}

data class RouteStep(
    val index: Int,
    val instruction: String,
    val maneuver: NavManeuver,
    val streetName: String? = null,
    val distanceMeters: Int = 0,
    val durationSeconds: Int = 0,
    val startLocation: GeoPoint? = null,
    val endLocation: GeoPoint? = null,
    val wayPointStartIndex: Int? = null,
    val wayPointEndIndex: Int? = null
)

/**
 * Mô hình tuyến đi bộ nội bộ chuẩn hóa, hoàn toàn tách biệt JSON của OpenRouteService / Valhalla.
 */
data class WalkRoute(
    val destinationKey: String,
    val destinationName: String,
    val destinationPoint: GeoPoint,
    val totalDistanceMeters: Int,
    val totalDurationSeconds: Int,
    val ascentMeters: Double? = null,
    val descentMeters: Double? = null,
    val rawWaypoints: List<GeoPoint>,
    val steps: List<RouteStep> = emptyList(),
    val warnings: List<String> = emptyList(),
    val provider: String? = null,
    val attribution: String? = null,
    val cached: Boolean = false,
    val entranceVerified: Boolean = false,
    val accessibleEndpointGapMeters: Double? = null
)

enum class OffRouteStatus {
    ON_ROUTE,
    DRIFTING,
    OFF_ROUTE_CONFIRMED
}

enum class RibbonGuidanceMode {
    NORMAL,
    WRONG_WAY_UTURN,
    ARRIVAL_ZONE
}

/**
 * Đỉnh tuyến đường đã đồng bộ chỉ số ổn định và cự ly tích lũy dọc Polyline,
 * giúp chống sai lệch khi cửa sổ hiển thị tịnh tiến theo bước đi.
 */
data class ForwardRouteVertex(
    val point: GeoPoint,
    val routeDistanceMeters: Double,
    val stableIndex: Int,
    val isCorner: Boolean = false
)

data class RouteProgressSnapshot(
    val currentPosition: GeoPoint,
    val projectedPoint: GeoPoint,
    val distanceToRouteMeters: Double,
    val distanceRemainingMeters: Double,
    val distanceToDestinationMeters: Double,
    val estimatedSecondsRemaining: Int,
    val activeSegmentIndex: Int,
    val activeStep: RouteStep?,
    val nextStep: RouteStep?,
    val bearingToAheadDegrees: Double,
    val hasArrived: Boolean,
    val offRouteStatus: OffRouteStatus,
    val shouldRequestReroute: Boolean,
    val forwardPathWindow: List<GeoPoint>,
    val isWrongWay: Boolean = false,
    val guidanceMode: RibbonGuidanceMode = RibbonGuidanceMode.NORMAL,
    val traversedDistanceMeters: Double = 0.0,
    val forwardVertices: List<ForwardRouteVertex> = emptyList(),
    val distanceToNextManeuverMeters: Double? = null,
    val maneuverDisplayTitle: String? = null,
    val nextManeuverDisplayTitle: String? = null,
    val accessibleEndpointPoint: GeoPoint? = null,
    val distanceToAccessibleEndpointMeters: Double = distanceToDestinationMeters,
    val isStandingStill: Boolean = false,
    val rawWaypointCount: Int = 0,
    val resampledWaypointCount: Int = 0,
    val droppedWaypointCount: Int = 0,
    val rawRouteLengthMeters: Double = 0.0,
    val resampledRouteLengthMeters: Double = 0.0
)
