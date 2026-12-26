package com.travelmate.arnav.geo

import com.travelmate.arnav.domain.model.GeoPoint
import com.travelmate.arnav.domain.model.GeospatialLocalizationStatus
import com.travelmate.arnav.domain.model.GeospatialSnapshot
import com.travelmate.arnav.domain.model.RouteProgressSnapshot
import com.travelmate.arnav.domain.model.WalkRoute
import java.util.Locale
import kotlin.math.hypot

enum class ConfidenceTier {
    HIGH,
    MEDIUM,
    LOW,
    HIDDEN
}

data class RibbonDisplayPolicy(
    val visible: Boolean,
    val maxLengthMeters: Float,
    val widthMeters: Float,
    val tier: ConfidenceTier,
    val reason: String
)

/**
 * Quyết định tầm hiển thị thích ứng của dải dẫn đường AR theo độ tin cậy thực tế của định vị:
 *  - Tốt: ~45m
 *  - Trung bình: 29–33m
 *  - Chưa ổn định: ~23.5–24m
 *  - Mất tracking / không đủ tin cậy: tạm ẩn dải
 */
object ConfidenceRibbonPolicy {

    fun evaluate(
        geo: GeospatialSnapshot,
        gpsAccuracyMeters: Float?,
        isCameraTracking: Boolean
    ): RibbonDisplayPolicy {
        if (!isCameraTracking) {
            return RibbonDisplayPolicy(
                visible = false,
                maxLengthMeters = 0f,
                widthMeters = 1.50f,
                tier = ConfidenceTier.HIDDEN,
                reason = "CAMERA_NOT_TRACKING"
            )
        }

        val hAcc = geo.horizontalAccuracyMeters
        val yawAcc = geo.yawAccuracyDegrees

        if (geo.isGeospatialLocalized() && hAcc != null && yawAcc != null) {
            return when {
                hAcc <= 6.5 && yawAcc <= 15.0 -> RibbonDisplayPolicy(
                    visible = true,
                    maxLengthMeters = 45.0f,
                    widthMeters = 1.50f,
                    tier = ConfidenceTier.HIGH,
                    reason = "GEOSPATIAL_HIGH"
                )
                hAcc <= 14.0 && yawAcc <= 22.0 -> RibbonDisplayPolicy(
                    visible = true,
                    maxLengthMeters = 33.0f,
                    widthMeters = 1.35f,
                    tier = ConfidenceTier.MEDIUM,
                    reason = "GEOSPATIAL_MEDIUM"
                )
                else -> RibbonDisplayPolicy(
                    visible = true,
                    maxLengthMeters = 24.0f,
                    widthMeters = 1.15f,
                    tier = ConfidenceTier.LOW,
                    reason = "GEOSPATIAL_LOW_ACCURACY"
                )
            }
        }

        if (geo.status == GeospatialLocalizationStatus.LOCALIZING &&
            hAcc != null && yawAcc != null && hAcc <= 16.0 && yawAcc <= 25.0
        ) {
            return RibbonDisplayPolicy(
                visible = true,
                maxLengthMeters = 29.0f,
                widthMeters = 1.30f,
                tier = ConfidenceTier.MEDIUM,
                reason = "GEOSPATIAL_LOCALIZING_USABLE"
            )
        }

        val hasHeading = geo.compassHeadingDegrees != null && geo.compassHeadingDegrees.isFinite()
        if (!hasHeading && (gpsAccuracyMeters == null || gpsAccuracyMeters > 30.0f)) {
            return RibbonDisplayPolicy(
                visible = false,
                maxLengthMeters = 0f,
                widthMeters = 1.50f,
                tier = ConfidenceTier.HIDDEN,
                reason = "NO_RELIABLE_LOCATION_OR_HEADING"
            )
        }

        return when {
            gpsAccuracyMeters != null && gpsAccuracyMeters <= 12.0f && hasHeading -> RibbonDisplayPolicy(
                visible = true,
                maxLengthMeters = 31.0f,
                widthMeters = 1.35f,
                tier = ConfidenceTier.MEDIUM,
                reason = "FALLBACK_GPS_MEDIUM"
            )
            gpsAccuracyMeters == null || gpsAccuracyMeters <= 25.0f -> RibbonDisplayPolicy(
                visible = true,
                maxLengthMeters = 23.5f,
                widthMeters = 1.15f,
                tier = ConfidenceTier.LOW,
                reason = "FALLBACK_GPS_UNSTABLE"
            )
            else -> RibbonDisplayPolicy(
                visible = false,
                maxLengthMeters = 0f,
                widthMeters = 1.50f,
                tier = ConfidenceTier.HIDDEN,
                reason = "GPS_TOO_NOISY"
            )
        }
    }
}

data class RouteAlignmentDiagnostics(
    val provider: String = "OPENROUTESERVICE",
    val routeVersion: Int = 0,
    val transformMode: String = "NONE",
    val rawWaypointCount: Int = 0,
    val resampledWaypointCount: Int = 0,
    val droppedWaypointCount: Int = 0,
    val rawLengthMeters: Double = 0.0,
    val processedLengthMeters: Double = 0.0,
    val renderedLengthMeters: Float = 0f,
    val renderedPointCount: Int = 0,
    val activeSegmentIndex: Int = 0,
    val traversedMeters: Double = 0.0,
    val remainingMeters: Double = 0.0,
    val nextManeuver: String? = null,
    val distanceToNextManeuverMeters: Double? = null,
    val distanceToRouteMeters: Double = 0.0,
    val geospatialAlignmentErrorMeters: Double? = null,
    val reanchorReason: String = "INIT",
    val terrainAnchorState: String = "NONE",
    val geometrySignature: Long = 0L,
    val rerouteReason: String? = null,
    val visibleMaxRangeMeters: Float = 0f,
    val confidenceTier: ConfidenceTier = ConfidenceTier.HIDDEN
) {
    fun toLogLine(): String {
        val alignStr = geospatialAlignmentErrorMeters?.let { String.format(Locale.US, "%.2fm", it) } ?: "n/a"
        val nextDistStr = distanceToNextManeuverMeters?.let { String.format(Locale.US, "%.1fm", it) } ?: "n/a"
        return String.format(
            Locale.US,
            "provider=%s ver=%d mode=%s tier=%s maxRange=%.1fm rawPts=%d resPts=%d drop=%d " +
                "rawLen=%.1fm resLen=%.1fm renderLen=%.1fm(pts=%d) seg=%d prog=%.1fm rem=%.1fm " +
                "next=[%s@%s] offRoute=%.1fm geoErr=%s reanchor=%s anchorState=%s sig=%d reroute=%s",
            provider, routeVersion, transformMode, confidenceTier.name, visibleMaxRangeMeters,
            rawWaypointCount, resampledWaypointCount, droppedWaypointCount,
            rawLengthMeters, processedLengthMeters, renderedLengthMeters, renderedPointCount,
            activeSegmentIndex, traversedMeters, remainingMeters,
            nextManeuver ?: "-", nextDistStr, distanceToRouteMeters, alignStr,
            reanchorReason, terrainAnchorState, geometrySignature, rerouteReason ?: "-"
        )
    }
}

/**
 * Xuất báo cáo đối chiếu 3 lớp dữ liệu (1: ORS gốc, 2: WalkPathTracker sau xử lý, 3: Centerline AR World)
 * phục vụ chẩn đoán nội bộ (không chứa JWT, API Key hoặc dữ liệu cá nhân).
 */
object ArRouteDebugExporter {

    fun buildThreeLayerGeoJsonReport(
        route: WalkRoute,
        progress: RouteProgressSnapshot?,
        worldCenterlinePoints: List<FloatArray>,
        alignmentDiag: RouteAlignmentDiagnostics?
    ): String {
        val layer1 = route.rawWaypoints.joinToString(",") { "[${it.longitude},${it.latitude}]" }
        val layer2Pts = progress?.forwardPathWindow ?: route.rawWaypoints
        val layer2 = layer2Pts.joinToString(",") { "[${it.longitude},${it.latitude}]" }
        val worldLen = computeWorldLength(worldCenterlinePoints)

        return buildString {
            append("{")
            append("\"type\":\"FeatureCollection\",")
            append("\"provider\":\"").append(route.provider ?: "UNKNOWN").append("\",")
            append("\"diagnostics\":{")
            append("\"rawCount\":").append(route.rawWaypoints.size).append(",")
            append("\"processedForwardCount\":").append(layer2Pts.size).append(",")
            append("\"renderedWorldPointCount\":").append(worldCenterlinePoints.size).append(",")
            append("\"rawLengthMeters\":").append(String.format(Locale.US, "%.2f", GeoMath.polylineLengthMeters(route.rawWaypoints))).append(",")
            append("\"renderedWorldLengthMeters\":").append(String.format(Locale.US, "%.2f", worldLen)).append(",")
            append("\"entranceVerified\":").append(route.entranceVerified).append(",")
            append("\"transformMode\":\"").append(alignmentDiag?.transformMode ?: "UNKNOWN").append("\"")
            append("},")
            append("\"features\":[")
            append("{\"type\":\"Feature\",\"properties\":{\"layer\":\"1_ors_raw\"},\"geometry\":{\"type\":\"LineString\",\"coordinates\":[").append(layer1).append("]}},")
            append("{\"type\":\"Feature\",\"properties\":{\"layer\":\"2_tracker_processed\"},\"geometry\":{\"type\":\"LineString\",\"coordinates\":[").append(layer2).append("]}}")
            append("]}")
        }
    }

    private fun computeWorldLength(pts: List<FloatArray>): Double {
        if (pts.size < 2) return 0.0
        var sum = 0.0
        for (i in 0 until pts.lastIndex) {
            sum += hypot((pts[i + 1][0] - pts[i][0]).toDouble(), (pts[i + 1][2] - pts[i][2]).toDouble())
        }
        return sum
    }
}
