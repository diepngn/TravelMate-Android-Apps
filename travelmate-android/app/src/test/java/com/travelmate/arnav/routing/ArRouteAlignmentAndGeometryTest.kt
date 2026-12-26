package com.travelmate.arnav.routing

import com.travelmate.arnav.domain.model.EnuVector
import com.travelmate.arnav.domain.model.GeoPoint
import com.travelmate.arnav.domain.model.GeospatialLocalizationStatus
import com.travelmate.arnav.domain.model.GeospatialSnapshot
import com.travelmate.arnav.domain.model.NavManeuver
import com.travelmate.arnav.domain.model.OffRouteStatus
import com.travelmate.arnav.domain.model.RouteStep
import com.travelmate.arnav.domain.model.VpsCoverageStatus
import com.travelmate.arnav.domain.model.WalkRoute
import com.travelmate.arnav.geo.ArRouteDebugExporter
import com.travelmate.arnav.geo.ConfidenceRibbonPolicy
import com.travelmate.arnav.geo.ConfidenceTier
import com.travelmate.arnav.geo.GeoMath
import com.travelmate.arnav.geo.RouteAlignmentDiagnostics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
import kotlin.math.max

/**
 * Bộ kiểm thử hình học tuyến đường bản đồ (Stage XIV):
 *  - Thẳng, chữ L, chữ Z, chữ U, 2 tuyến song song, ngã ba, ngã tư, góc cua hẹp, đi vòng quanh công trình
 *  - Bảo toàn đỉnh góc rẽ (không nối tắt xuyên nhà), không trôi khi đứng yên xoay camera, không báo đến nơi sớm
 *  - Độ dài thích ứng theo độ tin cậy, badge ±0.Xm chính xác, chỉ dẫn tiếng Việt + khoảng cách tới bước kế tiếp
 */
class ArRouteAlignmentAndGeometryTest {

    private val origin = GeoPoint(10.903800, 106.754400, 31.5)

    private fun enuPt(east: Double, north: Double): GeoPoint =
        GeoMath.enuToGeoPoint(origin, EnuVector(eastMeters = east, northMeters = north))

    private fun buildRouteFromEnu(
        vertices: List<Pair<Double, Double>>,
        entranceVerified: Boolean = false,
        steps: List<RouteStep> = emptyList()
    ): WalkRoute {
        val raw = vertices.map { enuPt(it.first, it.second) }
        val totalDist = GeoMath.polylineLengthMeters(raw).toInt()
        return WalkRoute(
            destinationKey = "ACCOMMODATION:66",
            destinationName = "MyHome DiAn Hotel",
            destinationPoint = raw.last(),
            totalDistanceMeters = max(1, totalDist),
            totalDurationSeconds = max(1, (totalDist / 1.35).toInt()),
            rawWaypoints = raw,
            steps = steps,
            provider = "OPENROUTESERVICE",
            entranceVerified = entranceVerified
        )
    }

    @Test
    fun `straight, L-shape, Z-shape, T-junction and 4-way routes preserve all turn vertices without shortcuts`() {
        val shapes = listOf(
            "Straight" to listOf(0.0 to 0.0, 0.0 to 40.0),
            "L-shape" to listOf(0.0 to 0.0, 0.0 to 25.0, 25.0 to 25.0),
            "Z-shape" to listOf(0.0 to 0.0, 20.0 to 0.0, 20.0 to 18.0, 45.0 to 18.0),
            "T-junction" to listOf(0.0 to 0.0, 0.0 to 22.0, -18.0 to 22.0),
            "4-way" to listOf(0.0 to 0.0, 0.0 to 20.0, 15.0 to 20.0, 15.0 to 38.0)
        )
        for ((name, coords) in shapes) {
            val route = buildRouteFromEnu(coords)
            val tracker = WalkPathTracker(route)
            for (rawPt in route.rawWaypoints) {
                assertTrue("$name mất đỉnh góc rẽ gốc", tracker.resampledWaypoints.contains(rawPt))
            }
            assertEquals("$name độ dài sau resample lệch chuẩn", tracker.rawRouteLengthMeters, tracker.resampledRouteLengthMeters, 0.05)

            // Trên tuyến chữ Z/L, kiểm tra đường nối từ đầu tới cuối ngắn hơn nhiều chiều dài đường đi bộ -> không bị nối tắt
            if (name != "Straight") {
                val chord = GeoMath.haversineDistanceMeters(route.rawWaypoints.first(), route.rawWaypoints.last())
                assertTrue("$name bị co ngắn thành đường chim bay", tracker.resampledRouteLengthMeters > chord + 3.0)
            }
        }
    }

    @Test
    fun `U-shape detour around building prevents premature arrival behind wall and avoids world clip shortcut`() {
        // Tuyến đi vòng qua công trình 24x16m: Bắc 24m -> Đông 20m -> Nam 22m (đoạn đầu gần người ở x=0, đoạn cuối ở x=20m)
        val uVertices = listOf(
            0.0 to 0.0,
            0.0 to 24.0,
            20.0 to 24.0,
            20.0 to 2.0
        )
        // Đặt destinationPoint ở tâm tòa nhà (x=10, y=5) chỉ cách xuất phát 11m đường chim bay!
        val route = buildRouteFromEnu(uVertices, entranceVerified = false).copy(
            destinationPoint = enuPt(10.0, 5.0),
            accessibleEndpointGapMeters = 10.4
        )
        val tracker = WalkPathTracker(route)

        // Người dùng mới đứng tại (0, 2) ở bên kia tòa nhà (cách destinationPoint 10.4m nhưng còn ~64m đi bộ vòng)
        val earlyPos = enuPt(0.0, 2.0)
        val earlySnap = tracker.updatePosition(earlyPos, timestampMs = 1_000L, gpsAccuracyMeters = 4.0f)
        assertFalse("Không được báo đã đến nơi khi mới đi ở cạnh bên kia tòa nhà!", earlySnap.hasArrived)
        assertTrue(earlySnap.distanceRemainingMeters > 55.0)
        assertTrue(earlySnap.activeSegmentIndex < 5)

        // Dải Ribbon world trên tuyến chữ U không được cắt chéo từ (0,0) nhảy thẳng sang nhánh cuối (20,2)
        val uWorld = listOf(
            floatArrayOf(0f, -1.45f, 0f),
            floatArrayOf(0f, -1.45f, -24f),
            floatArrayOf(20f, -1.45f, -24f),
            floatArrayOf(20f, -1.45f, -2f)
        )
        // Đi lùi về trước 3m nếu ở sát chân gần (0, -2) vẫn phải cắt từ nhánh đầu (x ~ 0) chứ không nhảy qua nhánh cuối
        val hairPinCloseWorld = listOf(
            floatArrayOf(0f, -1.45f, 0f),
            floatArrayOf(0f, -1.45f, -10f),
            floatArrayOf(3f, -1.45f, -10f),
            floatArrayOf(3f, -1.45f, -1f)
        )
        val smoothU = RouteRibbonGeometry.smoothAndResampleCenterline(hairPinCloseWorld, cornerRadiusMeters = 0.9f, stepMeters = 0.5f)
        val clipped = RouteRibbonGeometry.clipAndLimitWorldPath(smoothU, camX = 0f, camZ = -1f, startClipMeters = 0.5f, maxLengthMeters = 30f)
        assertTrue("Phải giữ lại điểm đi lên phía Bắc trước khi vòng", clipped.any { it[2] < -8.0f })
        assertTrue("Điểm đầu ribbon phải nằm trên nhánh 1 (x gần 0), không nhảy sang nhánh quay về (x=3)", kotlin.math.abs(clipped.first()[0]) < 1.0f)
    }

    @Test
    fun `parallel street legs do not jump across walls when moving in lane`() {
        // Tuyến đi Bắc 20m ở x=0, rẽ qua 4.5m sang x=4.5, rồi đi ngược về Nam ở x=4.5
        val parallelRoute = buildRouteFromEnu(
            listOf(
                0.0 to 0.0,
                0.0 to 22.0,
                5.0 to 22.0,
                5.0 to 0.0
            )
        )
        val tracker = WalkPathTracker(parallelRoute)

        // Người dùng đi tiến về hướng Bắc tại (x=1.2, y=10) dù hơi lệch về phía nhánh về x=5 vẫn phải bám nhánh Bắc!
        tracker.updatePosition(enuPt(0.5, 4.0), timestampMs = 1_000L, gpsAccuracyMeters = 3.0f)
        tracker.updatePosition(enuPt(0.8, 7.0), timestampMs = 3_000L, gpsAccuracyMeters = 3.0f)
        val snap = tracker.updatePosition(enuPt(1.8, 10.0), timestampMs = 5_000L, userHeadingDegrees = 0.0, gpsAccuracyMeters = 3.0f)
        assertTrue("Nhảy nhầm sang nhánh song song phía đối diện!", snap.activeSegmentIndex <= 8)
    }

    @Test
    fun `tight angle turn disables aggressive bezier shortcutting`() {
        // Góc rẽ hẹp chữ V (quay gắt 135 độ: lên Bắc rồi quặt Đông-Nam)
        val tightTurn = listOf(
            floatArrayOf(0f, -1.45f, 0f),
            floatArrayOf(0f, -1.45f, -6f),
            floatArrayOf(3f, -1.45f, -1f)
        )
        val smoothed = RouteRibbonGeometry.smoothAndResampleCenterline(tightTurn)
        // Vì góc gắt (dot < -0.35), phải giữ sát đỉnh góc (0, -6) để dải không cắt chéo vào trong góc công trình
        val minDistToVertex = smoothed.minOf { hypot((it[0] - 0f).toDouble(), (it[2] + 6f).toDouble()) }
        assertTrue("Góc cua hẹp bị gọt mất đỉnh góc rẽ! minDist=$minDistToVertex", minDistToVertex < 0.25)
    }

    @Test
    fun `stationary camera rotation preserves active segment and avoids false reroute`() {
        val lRoute = buildRouteFromEnu(listOf(0.0 to 0.0, 0.0 to 30.0, 30.0 to 30.0))
        val tracker = WalkPathTracker(lRoute)
        val pos = enuPt(0.3, 12.0)

        val initial = tracker.updatePosition(pos, timestampMs = 1_000L, userHeadingDegrees = 0.0, gpsAccuracyMeters = 4.0f)
        val seg = initial.activeSegmentIndex

        // Đứng yên tại chỗ xoay camera trái/phải nhanh (<3s) -> đoạn tuyến không đổi, không reroute
        val rotLeft = tracker.updatePosition(pos, timestampMs = 2_000L, userHeadingDegrees = 290.0, gpsAccuracyMeters = 4.0f)
        val rotRight = tracker.updatePosition(pos, timestampMs = 2_800L, userHeadingDegrees = 85.0, gpsAccuracyMeters = 4.0f)
        assertTrue(rotLeft.isStandingStill)
        assertEquals(seg, rotLeft.activeSegmentIndex)
        assertEquals(seg, rotRight.activeSegmentIndex)
        assertFalse(rotRight.shouldRequestReroute)
    }

    @Test
    fun `next maneuver uses cumulative route distance and Vietnamese formatting instead of zero`() {
        // Tuyến thẳng 120m tới MyHome DiAn Hotel gồm 2 bước ORS: DEPART [0,1] 120m và ARRIVE [1,1] 0m
        val step0 = RouteStep(0, "Head east on Đường số 13", NavManeuver.DEPART, "Đường số 13", 120, 86, wayPointStartIndex = 0, wayPointEndIndex = 1)
        val step1 = RouteStep(1, "Arrive at Đường số 13, on the left", NavManeuver.ARRIVE, null, 0, 0, wayPointStartIndex = 1, wayPointEndIndex = 1)
        val route = buildRouteFromEnu(listOf(0.0 to 0.0, 120.0 to 0.0), steps = listOf(step0, step1))
        val tracker = WalkPathTracker(route)

        val snap = tracker.updatePosition(enuPt(1.0, 0.0), timestampMs = 1_000L, gpsAccuracyMeters = 3.0f)
        assertNotNull(snap.distanceToNextManeuverMeters)
        assertTrue("Khoảng cách tới điểm đến phải ~119m chứ không phải 0m!", snap.distanceToNextManeuverMeters!! in 115.0..121.0)
        assertEquals("Đi thẳng về hướng Đông trên Đường số 13", snap.maneuverDisplayTitle)
        assertTrue(snap.nextManeuverDisplayTitle!!.contains("Còn 119m") || snap.nextManeuverDisplayTitle!!.contains("Còn 118m"))
        assertTrue(snap.nextManeuverDisplayTitle!!.contains("Đường số 13"))
        assertTrue(snap.nextManeuverDisplayTitle!!.contains("bên trái"))
    }

    @Test
    fun `geospatial badge formats sub-meter accuracy without truncating to zero and confidence policy adapts range`() {
        val snapHigh = GeospatialSnapshot(
            status = GeospatialLocalizationStatus.LOCALIZED,
            vpsStatus = VpsCoverageStatus.AVAILABLE,
            horizontalAccuracyMeters = 0.84,
            yawAccuracyDegrees = 8.0,
            compassHeadingDegrees = 90.0
        )
        assertEquals("VPS Chính xác (±0.8m)", snapHigh.badgeLabel())
        val highPolicy = ConfidenceRibbonPolicy.evaluate(snapHigh, gpsAccuracyMeters = 3.0f, isCameraTracking = true)
        assertTrue(highPolicy.visible)
        assertEquals(ConfidenceTier.HIGH, highPolicy.tier)
        assertTrue(highPolicy.maxLengthMeters >= 40.0f)

        val snapMedium = snapHigh.copy(horizontalAccuracyMeters = 9.5, yawAccuracyDegrees = 18.0)
        val medPolicy = ConfidenceRibbonPolicy.evaluate(snapMedium, gpsAccuracyMeters = 8.0f, isCameraTracking = true)
        assertEquals(ConfidenceTier.MEDIUM, medPolicy.tier)
        assertTrue(medPolicy.maxLengthMeters in 28.0f..38.0f)

        val snapWeak = snapHigh.copy(status = GeospatialLocalizationStatus.UNAVAILABLE_FALLBACK, horizontalAccuracyMeters = null, yawAccuracyDegrees = null)
        val weakPolicy = ConfidenceRibbonPolicy.evaluate(snapWeak, gpsAccuracyMeters = 20.0f, isCameraTracking = true)
        assertEquals(ConfidenceTier.LOW, weakPolicy.tier)
        assertTrue(weakPolicy.maxLengthMeters in 20.0f..28.0f)

        val hiddenPolicy = ConfidenceRibbonPolicy.evaluate(snapHigh, gpsAccuracyMeters = 3.0f, isCameraTracking = false)
        assertFalse(hiddenPolicy.visible)
        assertEquals(ConfidenceTier.HIDDEN, hiddenPolicy.tier)

        // Kiểm tra xuất 3 lớp dữ liệu đối chiếu
        val route = buildRouteFromEnu(listOf(0.0 to 0.0, 20.0 to 0.0, 20.0 to 20.0))
        val geoJson = ArRouteDebugExporter.buildThreeLayerGeoJsonReport(
            route = route,
            progress = null,
            worldCenterlinePoints = listOf(floatArrayOf(0f, 0f, 0f), floatArrayOf(20f, 0f, 0f), floatArrayOf(20f, 0f, -20f)),
            alignmentDiag = RouteAlignmentDiagnostics(transformMode = "EARTH_POSE")
        )
        assertTrue(geoJson.contains("1_ors_raw"))
        assertTrue(geoJson.contains("2_tracker_processed"))
        assertTrue(geoJson.contains("EARTH_POSE"))
    }
}
