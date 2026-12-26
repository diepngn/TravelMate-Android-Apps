package com.travelmate.arnav.routing

import com.travelmate.arnav.domain.model.NavManeuver
import com.travelmate.arnav.domain.model.RouteStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ArNavigationHudFormatterTest {

    @Test
    fun `distance shows meters below 1000m and kilometers from 1km upward`() {
        assertEquals("0 m", ArNavigationHudFormatter.formatRemainingDistance(0.0))
        assertEquals("119 m", ArNavigationHudFormatter.formatRemainingDistance(118.6))
        assertEquals("999 m", ArNavigationHudFormatter.formatRemainingDistance(999.4))
        assertEquals("1 km", ArNavigationHudFormatter.formatRemainingDistance(1000.0))
        assertEquals("1.2 km", ArNavigationHudFormatter.formatRemainingDistance(1240.0))
        assertEquals("19 km", ArNavigationHudFormatter.formatRemainingDistance(19000.0))
    }

    @Test
    fun `duration formats concise minutes and hours in Vietnamese`() {
        assertEquals("1 phút", ArNavigationHudFormatter.formatRemainingDuration(25, hasArrived = false))
        assertEquals("2 phút", ArNavigationHudFormatter.formatRemainingDuration(86, hasArrived = false))
        assertEquals("1 giờ", ArNavigationHudFormatter.formatRemainingDuration(3600, hasArrived = false))
        assertEquals("4 giờ 20 phút", ArNavigationHudFormatter.formatRemainingDuration(15600, hasArrived = false))
        assertEquals("Đã đến", ArNavigationHudFormatter.formatRemainingDuration(0, hasArrived = true))
    }

    @Test
    fun `primary turn banner highlights current road or turn concisely`() {
        val departWithStreet = RouteStep(
            index = 0,
            instruction = "Head east on Đường số 13",
            maneuver = NavManeuver.DEPART,
            streetName = "Đường số 13"
        )
        assertEquals(
            "Về hướng Đường số 13",
            ArNavigationHudFormatter.formatPrimaryTurnBanner(departWithStreet, isWrongWay = false, hasArrived = false, destinationName = "MyHome DiAn Hotel")
        )

        val turnLeftFallbackStreet = RouteStep(
            index = 1,
            instruction = "Turn left onto Nguyễn Trãi",
            maneuver = NavManeuver.TURN_LEFT,
            streetName = null
        )
        assertEquals(
            "Rẽ trái vào Nguyễn Trãi",
            ArNavigationHudFormatter.formatPrimaryTurnBanner(turnLeftFallbackStreet, isWrongWay = false, hasArrived = false, destinationName = "MyHome DiAn Hotel")
        )

        val turnRight = RouteStep(
            index = 2,
            instruction = "Turn right onto Lê Lợi",
            maneuver = NavManeuver.TURN_RIGHT,
            streetName = "Lê Lợi"
        )
        assertEquals(
            "Rẽ phải vào Lê Lợi",
            ArNavigationHudFormatter.formatPrimaryTurnBanner(turnRight, isWrongWay = false, hasArrived = false, destinationName = "MyHome DiAn Hotel")
        )

        assertEquals(
            "Quay đầu lại",
            ArNavigationHudFormatter.formatPrimaryTurnBanner(departWithStreet, isWrongWay = true, hasArrived = false, destinationName = "MyHome DiAn Hotel")
        )
        assertEquals(
            "Đã đến MyHome DiAn Hotel",
            ArNavigationHudFormatter.formatPrimaryTurnBanner(departWithStreet, isWrongWay = false, hasArrived = true, destinationName = "MyHome DiAn Hotel")
        )
    }

    @Test
    fun `next turn badge omits ARRIVE clutter and shows upcoming turn concisely`() {
        val arriveStep = RouteStep(
            index = 1,
            instruction = "Arrive at Đường số 13, on the left",
            maneuver = NavManeuver.ARRIVE
        )
        assertNull(
            ArNavigationHudFormatter.buildNextTurnBadge(
                nextStep = arriveStep,
                distanceToManeuverMeters = 119.0,
                hasArrived = false,
                isWrongWay = false
            )
        )

        val turnStep = RouteStep(
            index = 1,
            instruction = "Turn right onto Nguyễn Trãi",
            maneuver = NavManeuver.TURN_RIGHT,
            streetName = "Nguyễn Trãi"
        )
        val badge = ArNavigationHudFormatter.buildNextTurnBadge(
            nextStep = turnStep,
            distanceToManeuverMeters = 45.2,
            hasArrived = false,
            isWrongWay = false
        )
        assertNotNull(badge)
        assertEquals(NavManeuver.TURN_RIGHT, badge?.maneuver)
        assertEquals("45 m", badge?.distanceText)
        assertEquals("Nguyễn Trãi", badge?.streetName)
    }

    @Test
    fun `NavManeuver maps all OpenRouteService slight sharp and roundabout codes`() {
        assertEquals(NavManeuver.SLIGHT_LEFT, NavManeuver.fromCode("TURN_SLIGHT_LEFT"))
        assertEquals(NavManeuver.SLIGHT_RIGHT, NavManeuver.fromCode("TURN_SLIGHT_RIGHT"))
        assertEquals(NavManeuver.SHARP_LEFT, NavManeuver.fromCode("TURN_SHARP_LEFT"))
        assertEquals(NavManeuver.SHARP_RIGHT, NavManeuver.fromCode("TURN_SHARP_RIGHT"))
        assertEquals(NavManeuver.ROUNDABOUT, NavManeuver.fromCode("ROUNDABOUT_ENTER"))
        assertEquals(NavManeuver.ROUNDABOUT, NavManeuver.fromCode("ROUNDABOUT_EXIT"))
    }
}
