package com.travelmate.arnav.routing

import com.travelmate.arnav.domain.model.ForwardRouteVertex
import com.travelmate.arnav.domain.model.GeoPoint
import com.travelmate.arnav.domain.model.NavManeuver
import com.travelmate.arnav.domain.model.OffRouteStatus
import com.travelmate.arnav.domain.model.RibbonGuidanceMode
import com.travelmate.arnav.domain.model.RouteProgressSnapshot
import com.travelmate.arnav.domain.model.RouteStep
import com.travelmate.arnav.domain.model.WalkRoute
import com.travelmate.arnav.geo.GeoMath
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Chuẩn hóa thông báo điều hướng sang tiếng Việt tự nhiên từ mã `NavManeuver` + tên đường.
 */
object VietnameseManeuverFormatter {

    fun formatStepInstruction(step: RouteStep?): String {
        if (step == null) return "Đi theo dải dẫn đường AR"
        val street = step.streetName?.takeIf { it.isNotBlank() && it.trim() != "-" }?.trim()
        val raw = step.instruction.trim()
        val rawLower = raw.lowercase(Locale.ROOT)
        val streetSuffix = street?.let { " trên $it" }.orEmpty()
        val intoStreet = street?.let { " vào $it" }.orEmpty()

        return when (step.maneuver) {
            NavManeuver.DEPART -> {
                val cardinal = extractCardinalVi(rawLower)
                val dirPart = cardinal?.let { " về hướng $it" }.orEmpty()
                "Đi thẳng$dirPart$streetSuffix"
            }
            NavManeuver.STRAIGHT -> "Đi thẳng$streetSuffix"
            NavManeuver.TURN_LEFT -> "Rẽ trái$intoStreet"
            NavManeuver.TURN_RIGHT -> "Rẽ phải$intoStreet"
            NavManeuver.SHARP_LEFT -> "Rẽ ngoặt sang trái$intoStreet"
            NavManeuver.SHARP_RIGHT -> "Rẽ ngoặt sang phải$intoStreet"
            NavManeuver.SLIGHT_LEFT -> "Chếch nhẹ sang trái$intoStreet"
            NavManeuver.SLIGHT_RIGHT -> "Chếch nhẹ sang phải$intoStreet"
            NavManeuver.KEEP_LEFT -> "Đi sát bên trái$intoStreet"
            NavManeuver.KEEP_RIGHT -> "Đi sát bên phải$intoStreet"
            NavManeuver.U_TURN -> "Quay đầu$streetSuffix"
            NavManeuver.ROUNDABOUT -> "Đi theo vòng xoay$intoStreet"
            NavManeuver.ARRIVE -> {
                val side = when {
                    rawLower.contains("on the left") || rawLower.contains("bên trái") -> "bên trái"
                    rawLower.contains("on the right") || rawLower.contains("bên phải") -> "bên phải"
                    else -> null
                }
                val arriveStreet = street ?: extractArriveStreet(raw, rawLower)
                val base = if (!arriveStreet.isNullOrBlank()) {
                    "Điểm đến trên $arriveStreet"
                } else {
                    "Điểm tiếp cận trên mặt đường"
                }
                if (side != null) "$base, ở $side" else "Đã tới ${base.lowercase(Locale.ROOT)}"
            }
            NavManeuver.UNKNOWN -> if (raw.isNotBlank() && !looksEnglish(rawLower)) raw else "Đi tiếp$streetSuffix"
        }
    }

    fun formatUpcomingCue(nextStep: RouteStep?, distanceToManeuverMeters: Double?): String? {
        if (nextStep == null) return null
        val distMeters = distanceToManeuverMeters?.roundToInt()?.coerceAtLeast(0)
        val street = nextStep.streetName?.takeIf { it.isNotBlank() && it.trim() != "-" }?.trim()
        val intoStreet = street?.let { " vào $it" }.orEmpty()
        val actionLabel = when (nextStep.maneuver) {
            NavManeuver.TURN_LEFT -> "điểm rẽ trái$intoStreet"
            NavManeuver.TURN_RIGHT -> "điểm rẽ phải$intoStreet"
            NavManeuver.SHARP_LEFT -> "điểm rẽ ngoặt trái$intoStreet"
            NavManeuver.SHARP_RIGHT -> "điểm rẽ ngoặt phải$intoStreet"
            NavManeuver.SLIGHT_LEFT -> "điểm chếch trái$intoStreet"
            NavManeuver.SLIGHT_RIGHT -> "điểm chếch phải$intoStreet"
            NavManeuver.KEEP_LEFT -> "nhánh bên trái$intoStreet"
            NavManeuver.KEEP_RIGHT -> "nhánh bên phải$intoStreet"
            NavManeuver.U_TURN -> "điểm quay đầu"
            NavManeuver.ROUNDABOUT -> "vòng xoay$intoStreet"
            NavManeuver.ARRIVE -> formatStepInstruction(nextStep)
            else -> formatStepInstruction(nextStep)
        }
        return if (distMeters != null) {
            if (nextStep.maneuver == NavManeuver.ARRIVE) {
                "Tiếp theo: Còn ${distMeters}m • $actionLabel"
            } else {
                "Tiếp theo: Còn ${distMeters}m đến $actionLabel"
            }
        } else {
            "Tiếp theo: $actionLabel"
        }
    }

    private fun extractCardinalVi(lower: String): String? = when {
        lower.contains("northeast") || lower.contains("đông bắc") -> "Đông Bắc"
        lower.contains("northwest") || lower.contains("tây bắc") -> "Tây Bắc"
        lower.contains("southeast") || lower.contains("đông nam") -> "Đông Nam"
        lower.contains("southwest") || lower.contains("tây nam") -> "Tây Nam"
        lower.contains("north") || lower.contains("hướng bắc") -> "Bắc"
        lower.contains("south") || lower.contains("hướng nam") -> "Nam"
        lower.contains("east") || lower.contains("hướng đông") -> "Đông"
        lower.contains("west") || lower.contains("hướng tây") -> "Tây"
        else -> null
    }

    private fun extractArriveStreet(raw: String, lower: String): String? {
        val idx = lower.indexOf("arrive at ")
        if (idx < 0) return null
        val tail = raw.substring(idx + "arrive at ".length).trim()
        val comma = tail.indexOf(',')
        val extracted = (if (comma > 0) tail.substring(0, comma) else tail).trim()
        return extracted.takeIf { it.isNotBlank() && !it.equals("your destination", ignoreCase = true) }
    }

    private fun looksEnglish(lower: String): Boolean =
        lower.startsWith("head ") || lower.startsWith("turn ") ||
            lower.startsWith("arrive ") || lower.startsWith("continue ")
}

/**
 * Theo dõi tiến độ đi bộ theo tuyến đường bản đồ chuẩn hóa:
 *  - Bảo toàn mọi đỉnh góc rẽ gốc từ OpenRouteService (không nối tắt qua ngã rẽ)
 *  - Khớp đoạn (map-matching) liên tục theo tiến độ tích lũy, hướng di chuyển thực tế và chặn nhảy nhầm phố song song
 *  - Tách biệt rõ: đứng yên / xoay camera tại chỗ vs đi đúng tuyến vs đi ngược hướng vs lệch tuyến thật
 *  - Tính khoảng cách còn lại tới đầu bước rẽ tiếp theo & kiểm tra đến nơi đồng thời theo tiến độ tuyến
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
    val rawRouteLengthMeters: Double
    val resampledRouteLengthMeters: Double
    val droppedRawWaypointCount: Int
    private val cumulativeDistancesMeters: DoubleArray
    private val rawToResampledIndices: IntArray
    private val cornerResampledIndices: Set<Int>
    private val segmentBearingsDeg: DoubleArray

    private var lastMatchedSegmentIndex: Int = 0
    private var hasMatchedAtLeastOnce: Boolean = false
    private var offRouteStartedAtMs: Long? = null
    private var lastRerouteRequestedAtMs: Long? = null
    private var wrongWayStartedAtMs: Long? = null
    private var wrongWayConfirmed: Boolean = false
    private var lastGpsFixPos: GeoPoint? = null
    private var lastGpsFixAtMs: Long = 0L
    private var smoothedMovementMetersPerSec: Double = 0.0
    private var lastMovementBearingDeg: Double? = null

    init {
        val spacing = waypointSpacingMeters.coerceIn(1.0, 5.0)
        rawRouteLengthMeters = GeoMath.polylineLengthMeters(route.rawWaypoints)
        val built = resampleWithMapping(route.rawWaypoints, spacing)
        resampledWaypoints = built.waypoints
        rawToResampledIndices = built.rawToResampled
        cornerResampledIndices = built.cornerIndices
        droppedRawWaypointCount = built.droppedCount
        cumulativeDistancesMeters = DoubleArray(resampledWaypoints.size)
        for (i in 1 until resampledWaypoints.size) {
            cumulativeDistancesMeters[i] = cumulativeDistancesMeters[i - 1] +
                GeoMath.haversineDistanceMeters(resampledWaypoints[i - 1], resampledWaypoints[i])
        }
        resampledRouteLengthMeters = cumulativeDistancesMeters.lastOrNull() ?: 0.0
        segmentBearingsDeg = DoubleArray(max(0, resampledWaypoints.size - 1)) { idx ->
            GeoMath.bearingDegrees(resampledWaypoints[idx], resampledWaypoints[idx + 1])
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
        val isStandingStill = smoothedMovementMetersPerSec < STANDING_SPEED_THRESHOLD_MPS

        val distanceToDestination = GeoMath.haversineDistanceMeters(position, route.destinationPoint)
        val accessibleEndpoint = resampledWaypoints.last()
        val distanceToAccessibleEndpoint = GeoMath.haversineDistanceMeters(position, accessibleEndpoint)

        val origin = position
        val posEnu = GeoMath.toLocalEnu(origin, position)
        // Chỉ xét hướng di chuyển để phân biệt đường song song khi người dùng thực sự đang đi bộ
        val movementHeadingForMatching = if (smoothedMovementMetersPerSec >= WALKING_HEADING_MATCH_MIN_MPS && !wrongWayConfirmed) {
            lastMovementBearingDeg ?: userHeadingDegrees
        } else {
            null
        }

        val maxSeg = resampledWaypoints.lastIndex - 1
        val localStart = if (hasMatchedAtLeastOnce) max(0, lastMatchedSegmentIndex - BACKWARD_SEGMENT_MARGIN) else 0
        val localEnd = if (hasMatchedAtLeastOnce) min(maxSeg, lastMatchedSegmentIndex + FORWARD_SEGMENT_LOOKAHEAD) else min(maxSeg, INITIAL_SCAN_SEGMENT_LIMIT)

        var bestMatch = findBestSegment(
            origin = origin,
            posEnu = posEnu,
            startSeg = localStart,
            endSeg = localEnd,
            anchorSegment = lastMatchedSegmentIndex,
            movementHeadingDeg = movementHeadingForMatching
        )

        // Khi chưa match lần nào hoặc thực sự lệch khỏi cửa sổ tiến độ -> quét toàn tuyến có ngưỡng chống nhảy phố song song
        if (!hasMatchedAtLeastOnce || bestMatch.distanceMeters > offRouteThresholdMeters) {
            val globalMatch = findBestSegment(
                origin = origin,
                posEnu = posEnu,
                startSeg = 0,
                endSeg = maxSeg,
                anchorSegment = lastMatchedSegmentIndex,
                movementHeadingDeg = movementHeadingForMatching
            )
            if (!hasMatchedAtLeastOnce || globalMatch.distanceMeters + GLOBAL_REACQUIRE_MARGIN_METERS < bestMatch.distanceMeters) {
                bestMatch = globalMatch
            }
        }

        // Chống rung chỉ số đoạn khi đứng yên trên tuyến
        if (hasMatchedAtLeastOnce && isStandingStill && bestMatch.distanceMeters <= offRouteThresholdMeters * 0.85) {
            val jumpedSegments = abs(bestMatch.segmentIndex - lastMatchedSegmentIndex)
            if (jumpedSegments <= 1) {
                val stickToLast = projectOntoSpecificSegment(origin, posEnu, lastMatchedSegmentIndex)
                if (stickToLast.distanceMeters <= bestMatch.distanceMeters + 0.8) {
                    bestMatch = stickToLast
                }
            }
        }

        hasMatchedAtLeastOnce = true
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
        val endpointGap = route.accessibleEndpointGapMeters
            ?: GeoMath.haversineDistanceMeters(accessibleEndpoint, route.destinationPoint)
        val effectiveRemainingMeters = if (route.entranceVerified && endpointGap <= 4.0) {
            max(remainingAlongRoute, if (remainingAlongRoute < 1.0) distanceToDestination else remainingAlongRoute)
        } else {
            remainingAlongRoute
        }

        val avgSpeedMps = if (route.totalDistanceMeters > 0 && route.totalDurationSeconds > 0) {
            (route.totalDistanceMeters.toDouble() / route.totalDurationSeconds.toDouble()).coerceIn(0.7, 2.2)
        } else {
            DEFAULT_WALKING_SPEED_MPS
        }
        val etaSeconds = (effectiveRemainingMeters / avgSpeedMps).roundToInt().coerceAtLeast(0)

        // Kiểm tra đồng thời tiến độ dọc tuyến VÀ khoảng cách tới điểm cuối tiếp cận được (tránh báo đến nơi ở bên kia tòa nhà)
        val hasArrived = remainingAlongRoute <= arrivalRadiusMeters &&
            distanceToAccessibleEndpoint <= arrivalRadiusMeters
        val inArrivalZone = remainingAlongRoute <= ARRIVAL_ZONE_RADIUS_METERS &&
            distanceToAccessibleEndpoint <= ARRIVAL_ZONE_RADIUS_METERS

        val poorGpsAccuracy = gpsAccuracyMeters != null && gpsAccuracyMeters > MAX_RELIABLE_GPS_ACCURACY_METERS
        val offRouteEvaluation = evaluateOffRoute(
            distanceToRouteMeters = bestMatch.distanceMeters,
            hasArrived = hasArrived,
            poorGpsAccuracy = poorGpsAccuracy,
            timestampMs = timestampMs
        )

        val aheadVertices = extractForwardVertices(
            startSegmentIndex = bestMatch.segmentIndex,
            projectedPoint = projectedGeo,
            traversedMeters = traversedMeters,
            lookAheadMeters = forwardLookAheadMeters
        )
        val aheadWindow = aheadVertices.map { it.point }
        val aheadTarget = aheadWindow.firstOrNull {
            GeoMath.haversineDistanceMeters(projectedGeo, it) >= 2.5
        } ?: aheadWindow.getOrElse(min(2, aheadWindow.lastIndex)) { accessibleEndpoint }
        val bearingAhead = GeoMath.bearingDegrees(projectedGeo, aheadTarget)

        val (activeStep, nextStep) = resolveStepsForSegment(bestMatch.segmentIndex, projectedGeo)
        val distanceToNextManeuver = computeDistanceToNextManeuverMeters(nextStep, traversedMeters, totalRouteLen)

        val isWrongWay = evaluateWrongWay(
            userHeadingDegrees = userHeadingDegrees,
            routeAheadBearing = bearingAhead,
            hasArrived = hasArrived || inArrivalZone,
            poorGpsAccuracy = poorGpsAccuracy,
            timestampMs = timestampMs
        )
        val routeHasExplicitUturn = activeStep?.maneuver == NavManeuver.U_TURN
        val shouldReroute = offRouteEvaluation.second ||
            (isWrongWay && bestMatch.distanceMeters > WRONG_WAY_REROUTE_MIN_DIST_METERS && canRequestReroute(timestampMs))

        val guidanceMode = when {
            hasArrived || inArrivalZone -> RibbonGuidanceMode.ARRIVAL_ZONE
            isWrongWay || (offRouteEvaluation.first == OffRouteStatus.OFF_ROUTE_CONFIRMED && !routeHasExplicitUturn) ->
                RibbonGuidanceMode.WRONG_WAY_UTURN
            else -> RibbonGuidanceMode.NORMAL
        }

        val maneuverTitle = VietnameseManeuverFormatter.formatStepInstruction(activeStep)
        val nextCue = VietnameseManeuverFormatter.formatUpcomingCue(nextStep, distanceToNextManeuver)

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
            guidanceMode = guidanceMode,
            traversedDistanceMeters = traversedMeters,
            forwardVertices = aheadVertices,
            distanceToNextManeuverMeters = distanceToNextManeuver,
            maneuverDisplayTitle = maneuverTitle,
            nextManeuverDisplayTitle = nextCue,
            accessibleEndpointPoint = accessibleEndpoint,
            distanceToAccessibleEndpointMeters = distanceToAccessibleEndpoint,
            isStandingStill = isStandingStill,
            rawWaypointCount = route.rawWaypoints.size,
            resampledWaypointCount = resampledWaypoints.size,
            droppedWaypointCount = droppedRawWaypointCount,
            rawRouteLengthMeters = rawRouteLengthMeters,
            resampledRouteLengthMeters = resampledRouteLengthMeters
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
                smoothedMovementMetersPerSec = 0.35 * instSpeed + 0.65 * smoothedMovementMetersPerSec
                if (moved >= 2.0) {
                    lastMovementBearingDeg = GeoMath.bearingDegrees(prevPos, position)
                }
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
        poorGpsAccuracy: Boolean,
        timestampMs: Long
    ): Boolean {
        if (hasArrived ||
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

        // Bỏ qua nếu GPS nhiễu nặng để tránh reroute giả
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

    private fun extractForwardVertices(
        startSegmentIndex: Int,
        projectedPoint: GeoPoint,
        traversedMeters: Double,
        lookAheadMeters: Double
    ): List<ForwardRouteVertex> {
        val result = ArrayList<ForwardRouteVertex>()
        result.add(
            ForwardRouteVertex(
                point = projectedPoint,
                routeDistanceMeters = traversedMeters,
                stableIndex = -(startSegmentIndex + 1), // Điểm chiếu động đặt chỉ số âm riêng để không trùng đỉnh cố định
                isCorner = false
            )
        )

        var accumulated = 0.0
        var prev = projectedPoint
        for (i in (startSegmentIndex + 1) until resampledWaypoints.size) {
            val next = resampledWaypoints[i]
            val seg = GeoMath.haversineDistanceMeters(prev, next)
            if (accumulated + seg > lookAheadMeters && result.size >= 2) {
                val remain = (lookAheadMeters - accumulated).coerceAtLeast(0.0)
                if (seg > 1e-6 && remain > 0.2) {
                    val clipFrac = remain / seg
                    result.add(
                        ForwardRouteVertex(
                            point = interpolateGeoPoint(prev, next, clipFrac),
                            routeDistanceMeters = traversedMeters + lookAheadMeters,
                            stableIndex = TAIL_CAP_STABLE_INDEX_BASE + i,
                            isCorner = false
                        )
                    )
                }
                break
            }
            result.add(
                ForwardRouteVertex(
                    point = next,
                    routeDistanceMeters = cumulativeDistancesMeters[i],
                    stableIndex = i,
                    isCorner = i in cornerResampledIndices
                )
            )
            accumulated += seg
            prev = next
            if (accumulated >= lookAheadMeters) break
        }
        return result
    }

    private fun computeDistanceToNextManeuverMeters(
        nextStep: RouteStep?,
        traversedMeters: Double,
        totalRouteLenMeters: Double
    ): Double? {
        if (nextStep == null) return null
        val startRawIdx = nextStep.wayPointStartIndex
        val startDist = if (startRawIdx != null && rawToResampledIndices.isNotEmpty()) {
            val resIdx = rawToResampledIndices[startRawIdx.coerceIn(0, rawToResampledIndices.lastIndex)]
            cumulativeDistancesMeters.getOrNull(resIdx) ?: totalRouteLenMeters
        } else {
            totalRouteLenMeters
        }
        return (startDist - traversedMeters).coerceAtLeast(0.0)
    }

    private fun resolveStepsForSegment(
        resampledSegIdx: Int,
        projectedPoint: GeoPoint
    ): Pair<RouteStep?, RouteStep?> {
        if (route.steps.isEmpty()) return null to null

        val mappedByWaypoints = route.steps.indexOfFirst { step ->
            val rawStart = step.wayPointStartIndex ?: return@indexOfFirst false
            val rawEnd = step.wayPointEndIndex ?: rawStart
            if (rawEnd <= rawStart) return@indexOfFirst false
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

    private fun projectOntoSpecificSegment(
        origin: GeoPoint,
        posEnu: com.travelmate.arnav.domain.model.EnuVector,
        segIdx: Int
    ): SegmentMatch {
        val a = GeoMath.toLocalEnu(origin, resampledWaypoints[segIdx])
        val b = GeoMath.toLocalEnu(origin, resampledWaypoints[segIdx + 1])
        val proj = GeoMath.projectPointOntoSegmentEnu(posEnu, a, b)
        return SegmentMatch(segIdx, proj.fractionT, proj.horizontalDistanceMeters)
    }

    private fun findBestSegment(
        origin: GeoPoint,
        posEnu: com.travelmate.arnav.domain.model.EnuVector,
        startSeg: Int,
        endSeg: Int,
        anchorSegment: Int,
        movementHeadingDeg: Double?
    ): SegmentMatch {
        var bestSeg = startSeg
        var bestFrac = 0.0
        var bestDist = Double.MAX_VALUE
        var bestScore = Double.MAX_VALUE

        for (i in startSeg..endSeg) {
            val a = GeoMath.toLocalEnu(origin, resampledWaypoints[i])
            val b = GeoMath.toLocalEnu(origin, resampledWaypoints[i + 1])
            val proj = GeoMath.projectPointOntoSegmentEnu(posEnu, a, b)
            val continuityPenalty = if (hasMatchedAtLeastOnce) {
                min(4.0, abs(i - anchorSegment) * 0.22)
            } else {
                0.0
            }
            val headingPenalty = if (movementHeadingDeg != null && i in segmentBearingsDeg.indices) {
                val angleDiff = abs(GeoMath.shortestAngleDeltaDegrees(movementHeadingDeg, segmentBearingsDeg[i]))
                if (angleDiff > 105.0) (angleDiff - 90.0) * 0.08 else 0.0
            } else {
                0.0
            }
            val score = proj.horizontalDistanceMeters + continuityPenalty + headingPenalty
            if (score < bestScore) {
                bestScore = score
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

    private data class ResampleResult(
        val waypoints: List<GeoPoint>,
        val rawToResampled: IntArray,
        val cornerIndices: Set<Int>,
        val droppedCount: Int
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
        private const val STANDING_SPEED_THRESHOLD_MPS = 0.32
        private const val WALKING_HEADING_MATCH_MIN_MPS = 0.45
        private const val BACKWARD_SEGMENT_MARGIN = 3
        private const val FORWARD_SEGMENT_LOOKAHEAD = 18
        private const val INITIAL_SCAN_SEGMENT_LIMIT = 40
        private const val GLOBAL_REACQUIRE_MARGIN_METERS = 5.0
        private const val CORNER_ANGLE_THRESHOLD_DEG = 18.0
        private const val TAIL_CAP_STABLE_INDEX_BASE = 1_000_000

        fun resampleRouteWaypoints(
            rawWaypoints: List<GeoPoint>,
            spacingMeters: Double = DEFAULT_WAYPOINT_SPACING_METERS
        ): List<GeoPoint> = resampleWithMapping(rawWaypoints, spacingMeters.coerceIn(1.0, 5.0)).waypoints

        private fun resampleWithMapping(
            rawWaypoints: List<GeoPoint>,
            spacingMeters: Double
        ): ResampleResult {
            val validRawCount = rawWaypoints.count { it.isValid() }
            if (validRawCount == 0) {
                return ResampleResult(emptyList(), IntArray(0), emptySet(), rawWaypoints.size)
            }
            if (validRawCount == 1) {
                val firstValid = rawWaypoints.first { it.isValid() }
                return ResampleResult(listOf(firstValid), IntArray(rawWaypoints.size), setOf(0), rawWaypoints.size - 1)
            }

            val output = ArrayList<GeoPoint>()
            val mapping = IntArray(rawWaypoints.size)
            val cornerIndices = HashSet<Int>()
            var dropped = 0
            var validSeen = 0

            rawWaypoints.forEachIndexed { rawIdx, rawPt ->
                if (!rawPt.isValid()) {
                    dropped++
                    mapping[rawIdx] = max(0, output.lastIndex)
                    return@forEachIndexed
                }

                if (validSeen == 0) {
                    output.add(rawPt)
                    mapping[rawIdx] = 0
                    cornerIndices.add(0)
                } else {
                    val prev = output.last()
                    val dist = GeoMath.haversineDistanceMeters(prev, rawPt)
                    if (dist < 0.05) {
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

            // Đánh dấu mọi đỉnh rẽ góc thật (>= 18°) để giữ toàn vẹn hình học ngã rẽ ở mọi bước sau
            for (k in 1 until rawWaypoints.lastIndex) {
                val pPrev = rawWaypoints[k - 1]
                val pCurr = rawWaypoints[k]
                val pNext = rawWaypoints[k + 1]
                if (!pPrev.isValid() || !pCurr.isValid() || !pNext.isValid()) continue
                val bIn = GeoMath.bearingDegrees(pPrev, pCurr)
                val bOut = GeoMath.bearingDegrees(pCurr, pNext)
                if (abs(GeoMath.shortestAngleDeltaDegrees(bIn, bOut)) >= CORNER_ANGLE_THRESHOLD_DEG) {
                    cornerIndices.add(mapping[k])
                }
            }
            if (output.isNotEmpty()) {
                cornerIndices.add(output.lastIndex)
            }
            return ResampleResult(output, mapping, cornerIndices, dropped)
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
