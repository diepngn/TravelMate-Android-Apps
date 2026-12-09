package com.travelmate.arnav.routing

import com.travelmate.arnav.domain.model.GeoPoint
import com.travelmate.arnav.domain.model.NavManeuver
import com.travelmate.arnav.domain.model.OffRouteStatus
import com.travelmate.arnav.domain.model.RibbonGuidanceMode
import com.travelmate.arnav.domain.model.RouteProgressSnapshot
import com.travelmate.arnav.domain.model.RouteStep
import com.travelmate.arnav.domain.model.WalkRoute
import com.travelmate.arnav.geo.GeoMath
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Theo dõi tiến độ đi bộ theo tuyến đường đã chuẩn hóa:
 *  - Nội suy tái lấy mẫu điểm mỗi 1.5m–2.0m (mặc định 1.75m), giữ nguyên mọi góc ngoặt thực
 *  - Chiếu GPS hiện tại lên tuyến ở hệ ENU cục bộ
 *  - Cơ chế trễ (hysteresis) chống giật Off-Route: lệch > 15m liên tục >= 3s mới kích hoạt reroute + cooldown 10s
 *  - Trích xuất cửa sổ waypoint phía trước (tối đa 45m) phục vụ ARCore Terrain Anchor & dải mũi tên 3D
 */
class WalkPathTracker(
    val route: WalkRoute,
    val waypointSpacingMeters: Double = DEFAULT_WAYPOINT_SPACING_METERS,
    val offRouteThresholdMeters: Double = DEFAULT_OFF_ROUTE_THRESHOLD_METERS,
    val offRouteConfirmDurationMs: Long = DEFAULT_OFF_ROUTE_CONFIRM_MS,
    val rerouteCooldownMs: Long = DEFAULT_REROUTE_COOLDOWN_MS,
    val arrivalRadiusMeters: Double = DEFAULT_ARRIVAL_RADIUS_METERS
) {

    val resampledWaypoints: List<GeoPoint>
    private val cumulativeDistancesMeters: DoubleArray
    private val rawToResampledIndices: IntArray

    private var lastMatchedSegmentIndex: Int = 0
    private var offRouteStartedAtMs: Long? = null
    private var lastRerouteRequestedAtMs: Long? = null
    private var wrongWayStartedAtMs: Long? = null
    private var wrongWayConfirmed: Boolean = false
    private var lastGpsFixPos: GeoPoint? = null
    private var lastGpsFixAtMs: Long = 0L
    private var smoothedMovementMetersPerSec: Double = 0.0

    init {
        val spacing = waypointSpacingMeters.coerceIn(1.0, 5.0)
        val built = resampleWithMapping(route.rawWaypoints, spacing)
        resampledWaypoints = built.first
        rawToResampledIndices = built.second
        cumulativeDistancesMeters = DoubleArray(resampledWaypoints.size)
        for (i in 1 until resampledWaypoints.size) {
            cumulativeDistancesMeters[i] = cumulativeDistancesMeters[i - 1] +
                GeoMath.haversineDistanceMeters(resampledWaypoints[i - 1], resampledWaypoints[i])
        }
    }

    fun updatePosition(
        position: GeoPoint,
        timestampMs: Long = System.currentTimeMillis(),
        forwardLookAheadMeters: Double = DEFAULT_FORWARD_LOOKAHEAD_METERS,
        userHeadingDegrees: Double? = null,
        gpsAccuracyMeters: Float? = null
    ): RouteProgressSnapshot {
        require(resampledWaypoints.size >= 2) {
            "Tuyến đi bộ cần tối thiểu 2 điểm tọa độ hợp lệ để theo dõi."
        }

        updateMovementEstimate(position, timestampMs)

        val distanceToDestination = GeoMath.haversineDistanceMeters(position, route.destinationPoint)
        val origin = position
        val posEnu = GeoMath.toLocalEnu(origin, position)

        val localStart = max(0, lastMatchedSegmentIndex - BACKWARD_SEGMENT_MARGIN)
        val localEnd = min(resampledWaypoints.lastIndex - 1, lastMatchedSegmentIndex + FORWARD_SEGMENT_LOOKAHEAD)
        var bestMatch = findBestSegment(origin, posEnu, localStart, localEnd)

        // Nếu lệch khỏi cửa sổ cục bộ, quét toàn tuyến để phục hồi chính xác khi quay lại tuyến
        if (bestMatch.distanceMeters > offRouteThresholdMeters) {
            val globalMatch = findBestSegment(origin, posEnu, 0, resampledWaypoints.lastIndex - 1)
            if (globalMatch.distanceMeters < bestMatch.distanceMeters) {
                bestMatch = globalMatch
            }
        }

        lastMatchedSegmentIndex = bestMatch.segmentIndex
        val segStart = resampledWaypoints[bestMatch.segmentIndex]
        val segEnd = resampledWaypoints[bestMatch.segmentIndex + 1]
        val projectedGeo = interpolateGeoPoint(segStart, segEnd, bestMatch.fractionT)

        val segLength = cumulativeDistancesMeters[bestMatch.segmentIndex + 1] -
            cumulativeDistancesMeters[bestMatch.segmentIndex]
        val traversedMeters = cumulativeDistancesMeters[bestMatch.segmentIndex] +
            bestMatch.fractionT * segLength
        val totalRouteLen = cumulativeDistancesMeters.last()
        val remainingAlongRoute = (totalRouteLen - traversedMeters).coerceAtLeast(0.0)
        val effectiveRemainingMeters = max(remainingAlongRoute, distanceToDestination.takeIf { remainingAlongRoute < 1.0 } ?: remainingAlongRoute)

        val avgSpeedMps = if (route.totalDistanceMeters > 0 && route.totalDurationSeconds > 0) {
            (route.totalDistanceMeters.toDouble() / route.totalDurationSeconds.toDouble()).coerceIn(0.7, 2.2)
        } else {
            DEFAULT_WALKING_SPEED_MPS
        }
        val etaSeconds = (effectiveRemainingMeters / avgSpeedMps).roundToInt().coerceAtLeast(0)

        val hasArrived = distanceToDestination <= arrivalRadiusMeters

        val poorGpsAccuracy = gpsAccuracyMeters != null && gpsAccuracyMeters > MAX_RELIABLE_GPS_ACCURACY_METERS
        val offRouteEvaluation = evaluateOffRoute(
            distanceToRouteMeters = bestMatch.distanceMeters,
            hasArrived = hasArrived,
            poorGpsAccuracy = poorGpsAccuracy,
            timestampMs = timestampMs
        )

        val aheadWindow = extractForwardWindow(
            startSegmentIndex = bestMatch.segmentIndex,
            projectedPoint = projectedGeo,
            lookAheadMeters = forwardLookAheadMeters
        )
        val aheadTarget = aheadWindow.getOrElse(min(2, aheadWindow.lastIndex)) { route.destinationPoint }
        val bearingAhead = GeoMath.bearingDegrees(projectedGeo, aheadTarget)

        val (activeStep, nextStep) = resolveStepsForSegment(bestMatch.segmentIndex, projectedGeo)

        val isWrongWay = evaluateWrongWay(
            userHeadingDegrees = userHeadingDegrees,
            routeAheadBearing = bearingAhead,
            hasArrived = hasArrived,
            distanceToDestinationMeters = distanceToDestination,
            poorGpsAccuracy = poorGpsAccuracy,
            timestampMs = timestampMs
        )
        val routeHasExplicitUturn = activeStep?.maneuver == NavManeuver.U_TURN
        val shouldReroute = offRouteEvaluation.second ||
            (isWrongWay && bestMatch.distanceMeters > WRONG_WAY_REROUTE_MIN_DIST_METERS && canRequestReroute(timestampMs))

        val guidanceMode = when {
            hasArrived || distanceToDestination <= ARRIVAL_ZONE_RADIUS_METERS -> RibbonGuidanceMode.ARRIVAL_ZONE
            isWrongWay || (offRouteEvaluation.first == OffRouteStatus.OFF_ROUTE_CONFIRMED && !routeHasExplicitUturn) ->
                RibbonGuidanceMode.WRONG_WAY_UTURN
            else -> RibbonGuidanceMode.NORMAL
        }

        return RouteProgressSnapshot(
            currentPosition = position,
            projectedPoint = projectedGeo,
            distanceToRouteMeters = bestMatch.distanceMeters,
            distanceRemainingMeters = effectiveRemainingMeters,
            distanceToDestinationMeters = distanceToDestination,
            estimatedSecondsRemaining = etaSeconds,
            activeSegmentIndex = bestMatch.segmentIndex,
            activeStep = activeStep,
            nextStep = nextStep,
            bearingToAheadDegrees = bearingAhead,
            hasArrived = hasArrived,
            offRouteStatus = offRouteEvaluation.first,
            shouldRequestReroute = shouldReroute,
            forwardPathWindow = aheadWindow,
            isWrongWay = isWrongWay,
            guidanceMode = guidanceMode
        )
    }

    fun markRerouteTriggered(timestampMs: Long = System.currentTimeMillis()) {
        lastRerouteRequestedAtMs = timestampMs
    }

    private fun updateMovementEstimate(position: GeoPoint, timestampMs: Long) {
        val prevPos = lastGpsFixPos
        if (prevPos != null && timestampMs > lastGpsFixAtMs) {
            val dtSec = (timestampMs - lastGpsFixAtMs) / 1000.0
            if (dtSec in 0.2..15.0) {
                val moved = GeoMath.haversineDistanceMeters(prevPos, position)
                val instSpeed = moved / dtSec
                smoothedMovementMetersPerSec = 0.3 * instSpeed + 0.7 * smoothedMovementMetersPerSec
            }
        }
        lastGpsFixPos = position
        lastGpsFixAtMs = timestampMs
    }

    private fun canRequestReroute(timestampMs: Long): Boolean {
        val lastReq = lastRerouteRequestedAtMs
        return lastReq == null || (timestampMs - lastReq) >= rerouteCooldownMs
    }

    private fun evaluateWrongWay(
        userHeadingDegrees: Double?,
        routeAheadBearing: Double,
        hasArrived: Boolean,
        distanceToDestinationMeters: Double,
        poorGpsAccuracy: Boolean,
        timestampMs: Long
    ): Boolean {
        if (hasArrived || distanceToDestinationMeters <= ARRIVAL_ZONE_RADIUS_METERS ||
            userHeadingDegrees == null || !userHeadingDegrees.isFinite() || poorGpsAccuracy
        ) {
            wrongWayStartedAtMs = null
            wrongWayConfirmed = false
            return false
        }

        val angleDiff = abs(GeoMath.shortestAngleDeltaDegrees(userHeadingDegrees, routeAheadBearing))
        if (wrongWayConfirmed) {
            // Hysteresis thoát quay đầu khi người dùng xoay về đúng hướng (<= 95°)
            if (angleDiff <= WRONG_WAY_EXIT_ANGLE_DEG) {
                wrongWayStartedAtMs = null
                wrongWayConfirmed = false
                return false
            }
            return true
        }

        if (angleDiff < WRONG_WAY_ENTRY_ANGLE_DEG) {
            wrongWayStartedAtMs = null
            return false
        }

        val startedAt = wrongWayStartedAtMs
        if (startedAt == null) {
            wrongWayStartedAtMs = timestampMs
            return false
        }
        if (timestampMs - startedAt >= WRONG_WAY_CONFIRM_MS) {
            wrongWayConfirmed = true
            return true
        }
        return false
    }

    private fun evaluateOffRoute(
        distanceToRouteMeters: Double,
        hasArrived: Boolean,
        poorGpsAccuracy: Boolean,
        timestampMs: Long
    ): Pair<OffRouteStatus, Boolean> {
        if (hasArrived || distanceToRouteMeters <= offRouteThresholdMeters) {
            offRouteStartedAtMs = null
            return OffRouteStatus.ON_ROUTE to false
        }

        // Bỏ qua nếu GPS nhiễu nặng hoặc người dùng đang đứng yên để tránh reroute giả
        if (poorGpsAccuracy) {
            return OffRouteStatus.DRIFTING to false
        }

        val startedAt = offRouteStartedAtMs
        if (startedAt == null) {
            offRouteStartedAtMs = timestampMs
            return OffRouteStatus.DRIFTING to false
        }

        val elapsed = timestampMs - startedAt
        if (elapsed < offRouteConfirmDurationMs) {
            return OffRouteStatus.DRIFTING to false
        }

        return OffRouteStatus.OFF_ROUTE_CONFIRMED to canRequestReroute(timestampMs)
    }

    private fun extractForwardWindow(
        startSegmentIndex: Int,
        projectedPoint: GeoPoint,
        lookAheadMeters: Double
    ): List<GeoPoint> {
        val result = ArrayList<GeoPoint>()
        result.add(projectedPoint)

        var accumulated = 0.0
        var prev = projectedPoint
        for (i in (startSegmentIndex + 1) until resampledWaypoints.size) {
            val next = resampledWaypoints[i]
            val seg = GeoMath.haversineDistanceMeters(prev, next)
            if (accumulated + seg > lookAheadMeters && result.size >= 2) {
                val remain = (lookAheadMeters - accumulated).coerceAtLeast(0.0)
                if (seg > 1e-6 && remain > 0.2) {
                    result.add(interpolateGeoPoint(prev, next, remain / seg))
                }
                break
            }
            result.add(next)
            accumulated += seg
            prev = next
            if (accumulated >= lookAheadMeters) break
        }
        return result
    }

    private fun resolveStepsForSegment(
        resampledSegIdx: Int,
        projectedPoint: GeoPoint
    ): Pair<RouteStep?, RouteStep?> {
        if (route.steps.isEmpty()) return null to null

        val mappedByWaypoints = route.steps.indexOfFirst { step ->
            val rawStart = step.wayPointStartIndex ?: return@indexOfFirst false
            val rawEnd = step.wayPointEndIndex ?: rawStart
            val resStart = rawToResampledIndices.getOrNull(rawStart.coerceIn(0, rawToResampledIndices.lastIndex)) ?: 0
            val resEnd = rawToResampledIndices.getOrNull(rawEnd.coerceIn(0, rawToResampledIndices.lastIndex)) ?: resStart
            resampledSegIdx in resStart until max(resStart + 1, resEnd)
        }

        val activeIdx = if (mappedByWaypoints >= 0) {
            mappedByWaypoints
        } else {
            var bestIdx = 0
            var bestDist = Double.MAX_VALUE
            route.steps.forEachIndexed { idx, step ->
                val anchor = step.startLocation ?: return@forEachIndexed
                val dist = GeoMath.haversineDistanceMeters(projectedPoint, anchor)
                if (dist < bestDist) {
                    bestDist = dist
                    bestIdx = idx
                }
            }
            bestIdx
        }

        val active = route.steps.getOrNull(activeIdx)
        val next = route.steps.getOrNull(activeIdx + 1)
        return active to next
    }

    private fun findBestSegment(
        origin: GeoPoint,
        posEnu: com.travelmate.arnav.domain.model.EnuVector,
        startSeg: Int,
        endSeg: Int
    ): SegmentMatch {
        var bestSeg = startSeg
        var bestFrac = 0.0
        var bestDist = Double.MAX_VALUE

        for (i in startSeg..endSeg) {
            val a = GeoMath.toLocalEnu(origin, resampledWaypoints[i])
            val b = GeoMath.toLocalEnu(origin, resampledWaypoints[i + 1])
            val proj = GeoMath.projectPointOntoSegmentEnu(posEnu, a, b)
            if (proj.horizontalDistanceMeters < bestDist) {
                bestDist = proj.horizontalDistanceMeters
                bestSeg = i
                bestFrac = proj.fractionT
            }
        }
        return SegmentMatch(bestSeg, bestFrac, bestDist)
    }

    private data class SegmentMatch(
        val segmentIndex: Int,
        val fractionT: Double,
        val distanceMeters: Double
    )

    companion object {
        const val DEFAULT_WAYPOINT_SPACING_METERS = 1.75
        const val DEFAULT_OFF_ROUTE_THRESHOLD_METERS = 18.0
        const val DEFAULT_OFF_ROUTE_CONFIRM_MS = 4_000L
        const val DEFAULT_REROUTE_COOLDOWN_MS = 15_000L
        const val DEFAULT_ARRIVAL_RADIUS_METERS = 12.0
        const val ARRIVAL_ZONE_RADIUS_METERS = 15.0
        const val DEFAULT_FORWARD_LOOKAHEAD_METERS = 45.0
        const val WRONG_WAY_ENTRY_ANGLE_DEG = 125.0
        const val WRONG_WAY_EXIT_ANGLE_DEG = 95.0
        const val WRONG_WAY_CONFIRM_MS = 3_000L
        private const val WRONG_WAY_REROUTE_MIN_DIST_METERS = 10.0
        private const val MAX_RELIABLE_GPS_ACCURACY_METERS = 25.0f
        private const val DEFAULT_WALKING_SPEED_MPS = 1.35
        private const val BACKWARD_SEGMENT_MARGIN = 2
        private const val FORWARD_SEGMENT_LOOKAHEAD = 30

        fun resampleRouteWaypoints(
            rawWaypoints: List<GeoPoint>,
            spacingMeters: Double = DEFAULT_WAYPOINT_SPACING_METERS
        ): List<GeoPoint> = resampleWithMapping(rawWaypoints, spacingMeters.coerceIn(1.0, 5.0)).first

        private fun resampleWithMapping(
            rawWaypoints: List<GeoPoint>,
            spacingMeters: Double
        ): Pair<List<GeoPoint>, IntArray> {
            val validRaw = rawWaypoints.filter { it.isValid() }
            if (validRaw.isEmpty()) return emptyList<GeoPoint>() to IntArray(0)
            if (validRaw.size == 1) return listOf(validRaw.first()) to intArrayOf(0)

            val output = ArrayList<GeoPoint>()
            val mapping = IntArray(rawWaypoints.size)
            var validSeen = 0

            rawWaypoints.forEachIndexed { rawIdx, rawPt ->
                if (!rawPt.isValid()) {
                    mapping[rawIdx] = max(0, output.lastIndex)
                    return@forEachIndexed
                }

                if (validSeen == 0) {
                    output.add(rawPt)
                    mapping[rawIdx] = 0
                } else {
                    val prev = output.last()
                    val dist = GeoMath.haversineDistanceMeters(prev, rawPt)
                    if (dist < 0.1) {
                        mapping[rawIdx] = output.lastIndex
                    } else {
                        val segments = max(1, ceil(dist / spacingMeters).toInt())
                        for (s in 1 until segments) {
                            output.add(interpolateGeoPoint(prev, rawPt, s.toDouble() / segments))
                        }
                        output.add(rawPt)
                        mapping[rawIdx] = output.lastIndex
                    }
                }
                validSeen++
            }
            return output to mapping
        }

        private fun interpolateGeoPoint(a: GeoPoint, b: GeoPoint, t: Double): GeoPoint {
            val clamped = t.coerceIn(0.0, 1.0)
            val elev = if (a.elevationMeters != null && b.elevationMeters != null) {
                a.elevationMeters + clamped * (b.elevationMeters - a.elevationMeters)
            } else {
                null
            }
            return GeoPoint(
                latitude = a.latitude + clamped * (b.latitude - a.latitude),
                longitude = a.longitude + clamped * (b.longitude - a.longitude),
                elevationMeters = elev
            )
        }
    }
}
