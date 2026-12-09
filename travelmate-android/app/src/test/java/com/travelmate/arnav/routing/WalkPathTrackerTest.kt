package com.travelmate.arnav.routing

import com.travelmate.arnav.domain.model.EnuVector
import com.travelmate.arnav.domain.model.GeoPoint
import com.travelmate.arnav.domain.model.NavManeuver
import com.travelmate.arnav.domain.model.OffRouteStatus
import com.travelmate.arnav.domain.model.RouteStep
import com.travelmate.arnav.domain.model.WalkRoute
import com.travelmate.arnav.geo.GeoMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WalkPathTrackerTest {

    private val start = GeoPoint(10.901828, 106.753268, 31.0)
    private val corner = GeoMath.enuToGeoPoint(start, EnuVector(0.0, 50.0, 1.0))
    private val end = GeoMath.enuToGeoPoint(start, EnuVector(50.0, 50.0, 2.0))

    private fun buildSampleRoute(): WalkRoute {
        return WalkRoute(
            destinationKey = "ACCOMMODATION:66",
            destinationName = "MyHome DiAn Hotel",
            destinationPoint = end,
            totalDistanceMeters = 100,
            totalDurationSeconds = 75,
            rawWaypoints = listOf(start, corner, end),
            steps = listOf(
                RouteStep(
                    index = 0,
                    instruction = "Head north",
                    maneuver = NavManeuver.DEPART,
                    distanceMeters = 50,
                    durationSeconds = 38,
                    wayPointStartIndex = 0,
                    wayPointEndIndex = 1
                ),
                RouteStep(
                    index = 1,
                    instruction = "Turn right toward MyHome DiAn Hotel",
                    maneuver = NavManeuver.TURN_RIGHT,
                    distanceMeters = 50,
                    durationSeconds = 37,
                    wayPointStartIndex = 1,
                    wayPointEndIndex = 2
                )
            )
        )
    }

    @Test
    fun `resamples route every 1_75m preserving corners and interpolating elevation`() {
        val resampled = WalkPathTracker.resampleRouteWaypoints(listOf(start, corner, end), spacingMeters = 1.75)

        assertTrue("Tuyến 100m chia 1.75m phải có > 50 điểm", resampled.size >= 55)
        assertTrue("Phải giữ nguyên đỉnh góc ngoặt", resampled.contains(corner))
        assertEquals(start, resampled.first())
        assertEquals(end, resampled.last())

        for (i in 0 until resampled.lastIndex) {
            val stepDist = GeoMath.haversineDistanceMeters(resampled[i], resampled[i + 1])
            assertTrue("Khoảng cách mẫu vượt ngưỡng: $stepDist", stepDist <= 1.85)
        }

        val midFirstLeg = resampled[resampled.indexOf(corner) / 2]
        assertTrue(midFirstLeg.elevationMeters != null && midFirstLeg.elevationMeters!! in 31.1..31.9)
    }

    @Test
    fun `tracks forward progress, active step, lookahead window and arrival`() {
        val tracker = WalkPathTracker(buildSampleRoute())

        // Đứng ở mét thứ 20 hướng Bắc (đang ở bước DEPART, kế tiếp là TURN_RIGHT)
        val p1 = GeoMath.enuToGeoPoint(start, EnuVector(2.0, 20.0))
        val snap1 = tracker.updatePosition(p1, timestampMs = 1_000L, forwardLookAheadMeters = 45.0)
        assertEquals(OffRouteStatus.ON_ROUTE, snap1.offRouteStatus)
        assertFalse(snap1.hasArrived)
        assertEquals(NavManeuver.DEPART, snap1.activeStep?.maneuver)
        assertEquals(NavManeuver.TURN_RIGHT, snap1.nextStep?.maneuver)
        assertEquals(80.0, snap1.distanceRemainingMeters, 2.0)
        assertTrue(GeoMath.polylineLengthMeters(snap1.forwardPathWindow) <= 46.0)

        // Rẽ phải đi về hướng Đông cách đích 8m -> ARRIVED (<= 12m)
        val nearEnd = GeoMath.enuToGeoPoint(start, EnuVector(42.0, 50.0))
        val snapArrive = tracker.updatePosition(nearEnd, timestampMs = 20_000L)
        assertTrue(snapArrive.hasArrived)
        assertEquals(OffRouteStatus.ON_ROUTE, snapArrive.offRouteStatus)
        assertFalse(snapArrive.shouldRequestReroute)
    }

    @Test
    fun `off route hysteresis triggers reroute only after 18m drift for at least 4s and enforces 15s cooldown`() {
        val tracker = WalkPathTracker(buildSampleRoute())

        // Lệch 20m lúc t=1000ms -> mới DRIFTING, chưa reroute
        val offPoint = GeoMath.enuToGeoPoint(start, EnuVector(-20.0, 20.0))
        val s1 = tracker.updatePosition(offPoint, timestampMs = 1_000L, gpsAccuracyMeters = 5.0f)
        assertEquals(OffRouteStatus.DRIFTING, s1.offRouteStatus)
        assertFalse(s1.shouldRequestReroute)

        // Quay lại sát tuyến lúc t=3500ms (< 4s ngoài tuyến) -> phục hồi ON_ROUTE
        val onPoint = GeoMath.enuToGeoPoint(start, EnuVector(3.0, 20.0))
        val sBack = tracker.updatePosition(onPoint, timestampMs = 3_500L, gpsAccuracyMeters = 5.0f)
        assertEquals(OffRouteStatus.ON_ROUTE, sBack.offRouteStatus)
        assertFalse(sBack.shouldRequestReroute)

        // GPS quá nhiễu (> 25m accuracy) đứng yên cũng không kích hoạt reroute giả
        val noisyOff = GeoMath.enuToGeoPoint(start, EnuVector(-25.0, 20.0))
        assertEquals(
            OffRouteStatus.DRIFTING,
            tracker.updatePosition(noisyOff, timestampMs = 9_500L, gpsAccuracyMeters = 32.0f).offRouteStatus
        )
        assertFalse(tracker.updatePosition(noisyOff, timestampMs = 14_500L, gpsAccuracyMeters = 32.0f).shouldRequestReroute)

        // Reset ON_ROUTE rồi lệch 22m liên tục >= 4s với GPS tin cậy -> OFF_ROUTE_CONFIRMED
        tracker.updatePosition(onPoint, timestampMs = 15_000L, gpsAccuracyMeters = 5.0f)
        val off2 = GeoMath.enuToGeoPoint(start, EnuVector(-22.0, 25.0))
        assertEquals(OffRouteStatus.DRIFTING, tracker.updatePosition(off2, timestampMs = 16_000L, gpsAccuracyMeters = 5.0f).offRouteStatus)
        assertFalse(tracker.updatePosition(off2, timestampMs = 19_500L, gpsAccuracyMeters = 5.0f).shouldRequestReroute)

        val confirmed = tracker.updatePosition(off2, timestampMs = 20_200L, gpsAccuracyMeters = 5.0f)
        assertEquals(OffRouteStatus.OFF_ROUTE_CONFIRMED, confirmed.offRouteStatus)
        assertTrue(confirmed.shouldRequestReroute)

        // Sau khi đánh dấu đã gọi reroute -> trong cooldown 15s không spam reroute lại
        tracker.markRerouteTriggered(20_200L)
        val cooldown = tracker.updatePosition(off2, timestampMs = 28_000L, gpsAccuracyMeters = 5.0f)
        assertEquals(OffRouteStatus.OFF_ROUTE_CONFIRMED, cooldown.offRouteStatus)
        assertFalse(cooldown.shouldRequestReroute)

        // Hết cooldown (35_500ms) -> cho phép reroute tiếp nếu vẫn chệch
        assertTrue(tracker.updatePosition(off2, timestampMs = 35_500L, gpsAccuracyMeters = 5.0f).shouldRequestReroute)
    }

    @Test
    fun `wrong way hysteresis ignores brief head turn and triggers visual U-turn loop only when reversed for 3s`() {
        val tracker = WalkPathTracker(buildSampleRoute())
        val onLeg1 = GeoMath.enuToGeoPoint(start, EnuVector(0.5, 20.0)) // Tuyến đi hướng Bắc (0 deg)

        // Xoay nhẹ 45 deg hay xoay ngược chỉ 1.5s chưa kích hoạt quay đầu
        assertFalse(tracker.updatePosition(onLeg1, timestampMs = 1_000L, userHeadingDegrees = 45.0, gpsAccuracyMeters = 5.0f).isWrongWay)
        assertFalse(tracker.updatePosition(onLeg1, timestampMs = 2_000L, userHeadingDegrees = 175.0, gpsAccuracyMeters = 5.0f).isWrongWay)
        assertFalse(tracker.updatePosition(onLeg1, timestampMs = 3_500L, userHeadingDegrees = 175.0, gpsAccuracyMeters = 5.0f).isWrongWay)

        // Tiếp tục quay ngược hướng 175 deg đủ >= 3s -> WRONG_WAY_UTURN
        val wrongWaySnap = tracker.updatePosition(onLeg1, timestampMs = 5_200L, userHeadingDegrees = 175.0, gpsAccuracyMeters = 5.0f)
        assertTrue(wrongWaySnap.isWrongWay)
        assertEquals(com.travelmate.arnav.domain.model.RibbonGuidanceMode.WRONG_WAY_UTURN, wrongWaySnap.guidanceMode)

        // Hysteresis: xoay nhẹ 105 deg vẫn giữ quay đầu; xoay về 30 deg (<= 95 deg) mới thoát quay đầu
        assertTrue(tracker.updatePosition(onLeg1, timestampMs = 6_000L, userHeadingDegrees = 105.0, gpsAccuracyMeters = 5.0f).isWrongWay)
        val recovered = tracker.updatePosition(onLeg1, timestampMs = 7_000L, userHeadingDegrees = 30.0, gpsAccuracyMeters = 5.0f)
        assertFalse(recovered.isWrongWay)
        assertEquals(com.travelmate.arnav.domain.model.RibbonGuidanceMode.NORMAL, recovered.guidanceMode)
    }
}
