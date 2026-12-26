package com.travelmate.android.ui.ar

import com.travelmate.android.data.model.RouteCoordinateDto
import com.travelmate.android.data.model.WalkingRouteResponse
import com.travelmate.android.data.model.WalkingRouteStepDto
import com.travelmate.arnav.domain.model.GeoPoint
import com.travelmate.arnav.domain.model.NavManeuver
import com.travelmate.arnav.routing.WalkPathTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TravelMateRouteMapperTest {

    @Test
    fun `maps openrouteservice normalized response to WalkRoute and tracks Dĩ An path`() {
        val response = WalkingRouteResponse(
            destinationType = "ACCOMMODATION",
            destinationId = 66L,
            destinationName = "MyHome DiAn Hotel",
            destinationLatitude = 10.903438,
            destinationLongitude = 106.755435,
            distanceMeters = 419,
            durationSeconds = 302,
            ascentMeters = 7.0,
            descentMeters = 6.5,
            coordinates = listOf(
                RouteCoordinateDto(10.901828, 106.753268, 31.0),
                RouteCoordinateDto(10.902650, 106.753300, 31.2),
                RouteCoordinateDto(10.903392, 106.755420, 31.5)
            ),
            steps = listOf(
                WalkingRouteStepDto(
                    distanceMeters = 105,
                    durationSeconds = 75,
                    instruction = "Head north",
                    maneuver = "DEPART",
                    wayPointStartIndex = 0,
                    wayPointEndIndex = 1
                ),
                WalkingRouteStepDto(
                    distanceMeters = 314,
                    durationSeconds = 227,
                    instruction = "Turn right onto Đường số 19",
                    maneuver = "TURN_RIGHT",
                    streetName = "Đường số 19",
                    wayPointStartIndex = 1,
                    wayPointEndIndex = 2
                )
            ),
            provider = "OPENROUTESERVICE",
            attribution = "openrouteservice.org | OpenStreetMap contributors",
            cached = false
        )

        val walkRoute = TravelMateRouteMapper.toWalkRoute(response)
        assertNotNull(walkRoute)
        assertEquals("ACCOMMODATION:66", walkRoute!!.destinationKey)
        assertEquals(NavManeuver.TURN_RIGHT, walkRoute.steps[1].maneuver)

        val tracker = WalkPathTracker(walkRoute)
        assertTrue(tracker.resampledWaypoints.size > 150)

        val snapshot = tracker.updatePosition(GeoPoint(10.901828, 106.753268), timestampMs = 1_000L)
        assertEquals(NavManeuver.DEPART, snapshot.activeStep?.maneuver)
        assertTrue(snapshot.distanceRemainingMeters > 250.0)
        assertTrue(snapshot.forwardPathWindow.size >= 10)
    }

    @Test
    fun `returns null when route contains fewer than 2 valid coordinates`() {
        val invalid = WalkingRouteResponse(
            destinationType = "ACCOMMODATION",
            destinationId = 1L,
            destinationName = "Empty",
            destinationLatitude = 10.9,
            destinationLongitude = 106.7,
            coordinates = listOf(RouteCoordinateDto(10.9, 106.7, null))
        )

        assertNull(TravelMateRouteMapper.toWalkRoute(invalid))
    }
}
