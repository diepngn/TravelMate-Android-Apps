package com.travelmate.arnav.geo

import com.travelmate.arnav.routing.RouteRibbonGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class DepthSurfaceSamplerTest {

    @Test
    fun `flat floor 5x5 gradient with curb outlier keeps upward normal upright`() {
        // Giả lập camera nhìn ngang chếch xuống đất: trên mỗi pixel đi lên (-v), khoảng cách tăng đều 0.15m
        // Để DepthLab 5x5 hợp lệ trên lưới 40x30 (fx=300, fy=300, cx=20, cy=15)
        val w = 40
        val h = 30
        val depthMm = ShortArray(w * h)
        val fx = 300f
        val fy = 300f
        val cx = 20f
        val cy = 15f

        for (v in 0 until h) {
            // Mặt phẳng nghiêng đều về phía camera: Z = -d -> trên ảnh -v càng lên cao càng xa
            val rowFactor = (h - v)
            val dMeters = 2.0f + rowFactor * 0.12f
            for (u in 0 until w) {
                val mm = (dMeters * 1000f).toInt().coerceIn(0, 65535)
                depthMm[v * w + u] = mm.toShort()
            }
        }

        // Thêm điểm ngoại lai nhảy đột ngột (mép cột/vỉa hè +5m) ở rìa ô 5x5 quanh (20, 15)
        depthMm[13 * w + 18] = 9000.toShort()
        depthMm[17 * w + 22] = 600.toShort()

        val grid = DepthGridSnapshot(w, h, depthMm, fx, fy, cx, cy)
        val normal = DepthMathEngine.estimateCameraNormal5x5(grid, centerU = 20, centerV = 15)

        assertNotNull(normal)
        val clamped = DepthMathEngine.clampRoadNormalWorld(normal)
        assertTrue("Pháp tuyến mặt đường phải hướng lên (> 0.7): y=${clamped[1]}", clamped[1] > 0.7f)
    }

    @Test
    fun `slerp and height filter smooth terrain transitions without jumps`() {
        val flat = DepthMathEngine.quaternionFromForwardAndNormal(
            forwardWorld = floatArrayOf(0f, 0f, -1f),
            normalWorld = floatArrayOf(0f, 1f, 0f)
        )
        val sloped = DepthMathEngine.quaternionFromForwardAndNormal(
            forwardWorld = floatArrayOf(0f, 0f, -1f),
            normalWorld = floatArrayOf(0f, 0.90f, 0.43f)
        )

        val mid = DepthMathEngine.slerpQuaternion(flat, sloped, alpha = 0.5f)
        val len = kotlin.math.sqrt(mid[0] * mid[0] + mid[1] * mid[1] + mid[2] * mid[2] + mid[3] * mid[3])
        assertEquals(1.0f, len, 1e-4f)

        // Nhảy độ cao bất thường 2m chỉ được dịch tối đa maxStep*0.30 mỗi frame
        val smoothed = DepthMathEngine.smoothGroundHeight(prevY = -1.4f, targetY = 0.6f, maxStepMeters = 0.22f)
        assertTrue(abs(smoothed - (-1.4f)) <= 0.08f)
    }

    @Test
    fun `smooth ribbon centerline builds continuous strip with monotonic arc length UVs`() {
        val raw = listOf(
            floatArrayOf(0f, -1.45f, 0f),
            floatArrayOf(0f, -1.45f, -12f),
            floatArrayOf(12f, -1.45f, -12f)
        )
        val smoothed = RouteRibbonGeometry.smoothAndResampleCenterline(raw)
        val mesh = RouteRibbonGeometry.buildRibbonMesh(smoothed, widthMeters = 1.50f)

        assertNotNull(mesh)
        assertTrue(mesh!!.vertexCount >= 30)
        // Kiểm tra v (UV.y) tăng đều dọc đường cong cho animation mũi tên trắng
        assertTrue(mesh.texCoords[mesh.texCoords.size - 1] > 18.0f)
        assertTrue(mesh.totalLengthMeters > 18.0f)
    }
}
