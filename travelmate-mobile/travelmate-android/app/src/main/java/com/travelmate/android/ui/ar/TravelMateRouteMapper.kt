package com.travelmate.android.ui.ar

import com.travelmate.android.data.model.WalkingRouteResponse
import com.travelmate.arnav.domain.model.GeoPoint
import com.travelmate.arnav.domain.model.NavManeuver
import com.travelmate.arnav.domain.model.RouteStep
import com.travelmate.arnav.domain.model.WalkRoute

/**
 * Chuyển đổi phản hồi tuyến đi bộ chuẩn hóa từ Backend sang mô hình miền thuần Kotlin WalkRoute.
 */
object TravelMateRouteMapper {

    fun toWalkRoute(response: WalkingRouteResponse): WalkRoute? {
        if (response.coordinates.size < 2) return null
        val waypoints = response.coordinates
            .map { GeoPoint(latitude = it.latitude, longitude = it.longitude, elevationMeters = it.elevationMeters) }
        // Bảo toàn liên tục hình học ORS: nếu có điểm lỗi ở giữa thì không lọc bỏ để nối tắt qua công trình
        if (waypoints.any { !it.isValid() }) return null

        val destPoint = GeoPoint(
            latitude = response.destinationLatitude,
            longitude = response.destinationLongitude,
            elevationMeters = waypoints.last().elevationMeters
        )
        if (!destPoint.isValid()) return null

        val steps = response.steps.mapIndexed { index, dto ->
            val startPt = if (dto.startLatitude != null && dto.startLongitude != null) {
                GeoPoint(dto.startLatitude, dto.startLongitude)
            } else {
                null
            }
            val endPt = if (dto.endLatitude != null && dto.endLongitude != null) {
                GeoPoint(dto.endLatitude, dto.endLongitude)
            } else {
                null
            }
            RouteStep(
                index = index,
                instruction = dto.instruction ?: "Tiếp tục đi bộ",
                maneuver = NavManeuver.fromCode(dto.maneuver),
                streetName = dto.streetName,
                distanceMeters = dto.distanceMeters ?: 0,
                durationSeconds = dto.durationSeconds ?: 0,
                startLocation = startPt,
                endLocation = endPt,
                wayPointStartIndex = dto.wayPointStartIndex,
                wayPointEndIndex = dto.wayPointEndIndex
            )
        }

        return WalkRoute(
            destinationKey = "${response.destinationType.uppercase()}:${response.destinationId}",
            destinationName = response.destinationName,
            destinationPoint = destPoint,
            totalDistanceMeters = response.distanceMeters ?: 0,
            totalDurationSeconds = response.durationSeconds ?: 0,
            ascentMeters = response.ascentMeters,
            descentMeters = response.descentMeters,
            rawWaypoints = waypoints,
            steps = steps,
            warnings = response.warnings,
            provider = response.provider,
            attribution = response.attribution,
            cached = response.cached,
            entranceVerified = response.entranceVerified,
            accessibleEndpointGapMeters = response.accessibleEndpointGapMeters
        )
    }
}
