package com.travelmate.arnav.routing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

class RouteRibbonGeometryTest {

    @Test
    fun `smoothAndResampleCenterline curves left and right turns smoothly without sharp 90deg corners`() {
        val leftTurn = listOf(
            floatArrayOf(0f, -1.45f, 0f),
            floatArrayOf(0f, -1.45f, -10f),
            floatArrayOf(-10f, -1.45f, -10f)
        )
        val curvedLeft = RouteRibbonGeometry.smoothAndResampleCenterline(leftTurn, cornerRadiusMeters = 3.0f, stepMeters = 0.5f)
        // Góc sắc (0, -10) được bo cong -> không còn điểm dính sát gốc góc (0, -10)
        val distToSharpCorner = curvedLeft.minOf { hypot((it[0] - 0f).toDouble(), (it[2] + 10f).toDouble()) }
        assertTrue("Phải bo tròn cung cua thay vì đỉnh nhọn 90 độ: dist=$distToSharpCorner", distToSharpCorner > 0.8)
        assertTrue(curvedLeft.last()[0] < -9.5f)

        val rightTurn = listOf(
            floatArrayOf(0f, -1.45f, 0f),
            floatArrayOf(0f, -1.45f, -10f),
            floatArrayOf(10f, -1.45f, -10f)
        )
        val curvedRight = RouteRibbonGeometry.smoothAndResampleCenterline(rightTurn, cornerRadiusMeters = 3.0f, stepMeters = 0.5f)
        assertTrue(curvedRight.last()[0] > 9.5f)
    }

    @Test
    fun `wrong way U-turn loop goes straight ahead then turns left twice to point opposite direction`() {
        // Đang nhìn về hướng Bắc (-Z)
        val loop = RouteRibbonGeometry.buildWrongWayUturnLoopWorld(
            startX = 0f,
            groundY = -1.45f,
            startZ = -1f,
            forwardX = 0f,
            forwardZ = -1f,
            straightMeters = 3.0f,
            turnRadiusMeters = 2.0f,
            returnLegMeters = 4.0f
        )

        assertTrue(loop.size >= 15)
        // Điểm bắt đầu đi thẳng tới -Z (~ -4m)
        assertTrue("Điểm đầu phải đi thẳng phía trước camera (-Z)", loop[2][2] < loop.first()[2])
        // Ở cung rẽ trái, tọa độ X phải dịch sang trái (-X) rõ rệt (bề rộng vòng ~4m)
        val minX = loop.minOf { it[0] }
        assertTrue("Vòng quay đầu phải uốn rẽ trái (-X): minX=$minX", minX <= -3.5f)
        // Phần cuối hướng ngược lại (+Z)
        val last = loop.last()
        val prev = loop[loop.lastIndex - 1]
        assertTrue("Đoạn cuối vòng quay đầu phải hướng ngược về phía sau (+Z)", last[2] > prev[2])
    }

    @Test
    fun `buildRibbonMesh maintains configured 1_5m width and valid triangle strip UVs`() {
        val straight = listOf(
            floatArrayOf(0f, -1.45f, 0f),
            floatArrayOf(0f, -1.45f, -5f),
            floatArrayOf(0f, -1.45f, -10f)
        )
        val mesh = RouteRibbonGeometry.buildRibbonMesh(straight, widthMeters = 1.50f)
        assertNotNull(mesh)
        assertEquals(6, mesh!!.vertexCount)
        assertEquals(10.0f, mesh.totalLengthMeters, 0.01f)

        // Kiểm tra bề rộng tại cặp vertex đầu tiên: leftX = -0.75, rightX = +0.75 -> width = 1.50m
        val leftX = mesh.positions[0]
        val rightX = mesh.positions[3]
        assertEquals(1.50f, abs(rightX - leftX), 0.01f)
        assertEquals(0.0f, mesh.texCoords[0], 1e-4f)
        assertEquals(1.0f, mesh.texCoords[2], 1e-4f)
    }

    @Test
    fun `clipAndLimitWorldPath trims near user feet and caps max ahead distance`() {
        val longLine = (0..100).map { floatArrayOf(0f, -1.45f, -it * 0.5f) } // 50m
        val clipped = RouteRibbonGeometry.clipAndLimitWorldPath(
            points = longLine,
            camX = 0f,
            camZ = 0f,
            startClipMeters = 1.2f,
            maxLengthMeters = 25.0f
        )
        assertTrue(clipped.isNotEmpty())
        assertTrue("Điểm đầu phải bắt đầu cách chân người dùng ~1.2m", abs(clipped.first()[2]) >= 1.15f)
        val tailDist = abs(clipped.last()[2] - clipped.first()[2])
        assertEquals(25.0f, tailDist, 0.6f)
    }

    @Test
    fun `arrival pad generates circular triangle fan centered on destination`() {
        val pad = RouteRibbonGeometry.buildArrivalPadMesh(centerX = 2.0f, groundY = -1.45f, centerZ = -8.0f, segments = 24)
        assertEquals(26, pad.vertexCount)
        assertEquals(2.0f, pad.positions[0], 1e-4f)
        assertEquals(-8.0f, pad.positions[2], 1e-4f)
    }

    @Test
    fun `offsetCenterlineRightXZ shifts walking lane to right curb without turning bowties and supports 45m ribbon`() {
        // Đi thẳng hướng Bắc (-Z) -> bên phải là hướng Đông (+X)
        val straightNorth = listOf(
            floatArrayOf(0f, -1.48f, 0f),
            floatArrayOf(0f, -1.48f, -30f),
            floatArrayOf(0f, -1.48f, -60f)
        )
        val shifted = RouteRibbonGeometry.offsetCenterlineRightXZ(straightNorth, rightOffsetMeters = 2.10f)
        assertEquals(3, shifted.size)
        for (pt in shifted) {
            assertEquals(2.10f, pt[0], 0.01f)
            assertEquals(-1.48f, pt[1], 0.001f)
        }

        // Mở rộng chiều dài dải dẫn đường thêm +15m (~45m)
        val resampled = RouteRibbonGeometry.smoothAndResampleCenterline(shifted)
        val clipped45m = RouteRibbonGeometry.clipAndLimitWorldPath(
            points = resampled,
            camX = 2.10f,
            camZ = 0f,
            startClipMeters = RouteRibbonGeometry.DEFAULT_START_CLIP_METERS,
            maxLengthMeters = 45.0f
        )
        val visibleLen = abs(clipped45m.last()[2] - clipped45m.first()[2])
        assertEquals(45.0f, visibleLen, 0.7f)

        // Khúc cua phải 90 độ (Bắc -> Đông): tiến liên tục theo tuyến không gấp ngược (monotonic Z<=0 rồi X>=0)
        val rightTurn = listOf(
            floatArrayOf(0f, -1.48f, 0f),
            floatArrayOf(0f, -1.48f, -20f),
            floatArrayOf(20f, -1.48f, -20f)
        )
        val rightShifted = RouteRibbonGeometry.smoothAndResampleCenterline(
            RouteRibbonGeometry.offsetCenterlineRightXZ(rightTurn, rightOffsetMeters = 2.10f)
        )
        assertTrue(rightShifted.first()[0] > 1.8f)
        assertTrue(rightShifted.last()[2] > -18.5f && rightShifted.last()[2] < -17.0f)
        for (i in 1 until rightShifted.size) {
            val dx = rightShifted[i][0] - rightShifted[i - 1][0]
            val dz = rightShifted[i][2] - rightShifted[i - 1][2]
            assertTrue("Phải rẽ mượt không quay ngược lùi (+Z hoặc -X): dx=$dx, dz=$dz", dx >= -0.05f && dz <= 0.05f)
        }

        // Thu mượt về điểm đích ở 8m cuối khi tới khách sạn
        val tapered = RouteRibbonGeometry.offsetCenterlineRightXZ(
            straightNorth,
            rightOffsetMeters = 2.10f,
            taperEndToZero = true,
            taperEndMeters = 8.0f
        )
        assertEquals(2.10f, tapered.first()[0], 0.01f)
        assertEquals(0.0f, tapered.last()[0], 0.01f)
    }
}
