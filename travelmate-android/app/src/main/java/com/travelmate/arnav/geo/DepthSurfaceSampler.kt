package com.travelmate.arnav.geo

import android.media.Image
import com.google.ar.core.Coordinates2d
import com.google.ar.core.Frame
import com.google.ar.core.Pose
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Ảnh chiều sâu CPU 16-bit chuẩn hóa (từ acquireDepthImage16Bits, đơn vị mm).
 */
data class DepthGridSnapshot(
    val width: Int,
    val height: Int,
    val depthMm: ShortArray,
    val fx: Float,
    val fy: Float,
    val cx: Float,
    val cy: Float
)

data class SurfaceSampleResult(
    val groundY: Float,
    val normalWorld: FloatArray
)

/**
 * Thuật toán hình học Depth thuần Kotlin trích xuất từ Google ARCore Depth Lab (DepthSurfaceSampler):
 *  - Tính pháp tuyến bề mặt từ cửa sổ 5x5 có lọc điểm ngoại lai |Δd| > 0.2 * d
 *  - Nội suy tia dọc (RaycastDepth) bám theo độ dốc/vỉa hè/bậc thang
 *  - Chặn nhảy vọt độ cao và làm mượt góc nghiêng bằng quaternion Slerp
 */
object DepthMathEngine {

    private const val OUTLIER_REL_THRESHOLD = 0.20f
    private const val MIN_VALID_DEPTH_M = 0.35f
    private const val MAX_VALID_DEPTH_M = 40.0f
    private const val MAX_TERRAIN_SLOPE_SIN = 0.57f // ~35 độ dốc tối đa cho mặt đường

    fun sampleDepthMeters(grid: DepthGridSnapshot, uPx: Int, vPx: Int): Float {
        if (uPx !in 0 until grid.width || vPx !in 0 until grid.height) return 0f
        val mm = grid.depthMm[vPx * grid.width + uPx].toInt() and 0xFFFF
        return mm * 0.001f
    }

    /**
     * Ước lượng vector pháp tuyến trong không gian Camera (+X phải, +Y lên, -Z sâu vào cảnh)
     * dùng lân cận 5x5 và loại bỏ các cạnh vật cản / bó vỉa hè.
     */
    fun estimateCameraNormal5x5(grid: DepthGridSnapshot, centerU: Int, centerV: Int): FloatArray? {
        val centerDepth = sampleDepthMeters(grid, centerU, centerV)
        if (centerDepth < MIN_VALID_DEPTH_M || centerDepth > MAX_VALID_DEPTH_M) return null

        var sumTxX = 0f
        var sumTxY = 0f
        var sumTxZ = 0f
        var countTx = 0

        var sumTyX = 0f
        var sumTyY = 0f
        var sumTyZ = 0f
        var countTy = 0

        for (dv in -2..2) {
            val v = centerV + dv
            if (v !in 0 until grid.height) continue
            for (du in -1..1) {
                val uLeft = centerU + du - 1
                val uRight = centerU + du + 1
                if (uLeft !in 0 until grid.width || uRight !in 0 until grid.width) continue
                val dLeft = sampleDepthMeters(grid, uLeft, v)
                val dRight = sampleDepthMeters(grid, uRight, v)
                if (isConsistentNeighbor(dLeft, centerDepth) && isConsistentNeighbor(dRight, centerDepth)) {
                    val pL = unprojectCameraPoint(grid, uLeft, v, dLeft)
                    val pR = unprojectCameraPoint(grid, uRight, v, dRight)
                    sumTxX += (pR[0] - pL[0])
                    sumTxY += (pR[1] - pL[1])
                    sumTxZ += (pR[2] - pL[2])
                    countTx++
                }
            }
        }

        for (du in -2..2) {
            val u = centerU + du
            if (u !in 0 until grid.width) continue
            for (dv in -1..1) {
                val vUp = centerV + dv - 1   // Hàng phía trên trên ảnh (-v) là xa hơn dọc mặt đường
                val vDown = centerV + dv + 1
                if (vUp !in 0 until grid.height || vDown !in 0 until grid.height) continue
                val dUp = sampleDepthMeters(grid, u, vUp)
                val dDown = sampleDepthMeters(grid, u, vDown)
                if (isConsistentNeighbor(dUp, centerDepth) && isConsistentNeighbor(dDown, centerDepth)) {
                    val pUp = unprojectCameraPoint(grid, u, vUp, dUp)
                    val pDown = unprojectCameraPoint(grid, u, vDown, dDown)
                    sumTyX += (pUp[0] - pDown[0])
                    sumTyY += (pUp[1] - pDown[1])
                    sumTyZ += (pUp[2] - pDown[2])
                    countTy++
                }
            }
        }

        if (countTx < 2 || countTy < 2) return null

        val tx = normalize3(floatArrayOf(sumTxX / countTx, sumTxY / countTx, sumTxZ / countTx)) ?: return null
        val ty = normalize3(floatArrayOf(sumTyX / countTy, sumTyY / countTy, sumTyZ / countTy)) ?: return null
        // tx (phải) x ty (tiến/lên trên ảnh) hướng ra ngoài mặt đường về phía camera (+Y/+Z)
        return normalize3(cross3(tx, ty))
    }

    /**
     * Giới hạn góc nghiêng pháp tuyến thế giới theo phương thẳng đứng để tránh dựng đứng trên vật cản.
     */
    fun clampRoadNormalWorld(normalWorld: FloatArray?): FloatArray {
        if (normalWorld == null || normalWorld.size < 3) return floatArrayOf(0f, 1f, 0f)
        val n = normalize3(normalWorld) ?: return floatArrayOf(0f, 1f, 0f)
        if (n[1] <= 0.25f) return floatArrayOf(0f, 1f, 0f)

        val horizLen = hypot(n[0].toDouble(), n[2].toDouble()).toFloat()
        if (horizLen <= MAX_TERRAIN_SLOPE_SIN) return n

        val scale = MAX_TERRAIN_SLOPE_SIN / horizLen
        val clampedY = sqrt((1f - MAX_TERRAIN_SLOPE_SIN * MAX_TERRAIN_SLOPE_SIN).coerceAtLeast(0.01f))
        return normalize3(floatArrayOf(n[0] * scale, clampedY, n[2] * scale)) ?: floatArrayOf(0f, 1f, 0f)
    }

    /**
     * Dựng quaternion xoay cho mô hình mũi tên có trục cục bộ -Z hướng forward, +Y hướng normal mặt đường.
     */
    fun quaternionFromForwardAndNormal(forwardWorld: FloatArray, normalWorld: FloatArray): FloatArray {
        val up = normalize3(normalWorld) ?: floatArrayOf(0f, 1f, 0f)
        val fwdInput = normalize3(forwardWorld) ?: floatArrayOf(0f, 0f, -1f)
        val right = normalize3(cross3(fwdInput, up)) ?: return floatArrayOf(0f, 0f, 0f, 1f)
        val backZ = normalize3(cross3(right, up)) ?: floatArrayOf(0f, 0f, 1f)
        // Trục cục bộ: +X = right, +Y = up, +Z = -orthoForward = backZ (vì mũi tên hướng -Z)
        return rotationMatrixToQuaternion(
            m00 = right[0], m01 = up[0], m02 = backZ[0],
            m10 = right[1], m11 = up[1], m12 = backZ[1],
            m20 = right[2], m21 = up[2], m22 = backZ[2]
        )
    }

    fun slerpQuaternion(q1: FloatArray, q2: FloatArray, alpha: Float): FloatArray {
        val t = alpha.coerceIn(0f, 1f)
        var x2 = q2[0]
        var y2 = q2[1]
        var z2 = q2[2]
        var w2 = q2[3]

        var dot = q1[0] * x2 + q1[1] * y2 + q1[2] * z2 + q1[3] * w2
        if (dot < 0f) {
            dot = -dot
            x2 = -x2
            y2 = -y2
            z2 = -z2
            w2 = -w2
        }

        if (dot > 0.9995f) {
            return normalizeQuat(
                floatArrayOf(
                    q1[0] + t * (x2 - q1[0]),
                    q1[1] + t * (y2 - q1[1]),
                    q1[2] + t * (z2 - q1[2]),
                    q1[3] + t * (w2 - q1[3])
                )
            )
        }

        val theta0 = acos(dot.coerceIn(-1f, 1f))
        val sinTheta0 = sin(theta0)
        val s0 = sin((1f - t) * theta0) / sinTheta0
        val s1 = sin(t * theta0) / sinTheta0
        return normalizeQuat(
            floatArrayOf(
                s0 * q1[0] + s1 * x2,
                s0 * q1[1] + s1 * y2,
                s0 * q1[2] + s1 * z2,
                s0 * q1[3] + s1 * w2
            )
        )
    }

    fun smoothGroundHeight(prevY: Float?, targetY: Float, maxStepMeters: Float = 0.22f): Float {
        if (prevY == null) return targetY
        val diff = targetY - prevY
        if (abs(diff) < 0.015f) return prevY
        val clampedStep = diff.coerceIn(-maxStepMeters, maxStepMeters)
        return prevY + 0.30f * clampedStep
    }

    private fun isConsistentNeighbor(d: Float, center: Float): Boolean =
        d in MIN_VALID_DEPTH_M..MAX_VALID_DEPTH_M && abs(d - center) <= OUTLIER_REL_THRESHOLD * center

    private fun unprojectCameraPoint(grid: DepthGridSnapshot, u: Int, v: Int, depthM: Float): FloatArray {
        val x = depthM * (u - grid.cx) / grid.fx.coerceAtLeast(1f)
        val y = depthM * (grid.cy - v) / grid.fy.coerceAtLeast(1f)
        val z = -depthM
        return floatArrayOf(x, y, z)
    }

    private fun cross3(a: FloatArray, b: FloatArray): FloatArray = floatArrayOf(
        a[1] * b[2] - a[2] * b[1],
        a[2] * b[0] - a[0] * b[2],
        a[0] * b[1] - a[1] * b[0]
    )

    private fun normalize3(v: FloatArray): FloatArray? {
        val len = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
        if (len < 1e-5f) return null
        return floatArrayOf(v[0] / len, v[1] / len, v[2] / len)
    }

    private fun normalizeQuat(q: FloatArray): FloatArray {
        val len = sqrt(q[0] * q[0] + q[1] * q[1] + q[2] * q[2] + q[3] * q[3])
        if (len < 1e-6f) return floatArrayOf(0f, 0f, 0f, 1f)
        return floatArrayOf(q[0] / len, q[1] / len, q[2] / len, q[3] / len)
    }

    private fun rotationMatrixToQuaternion(
        m00: Float, m01: Float, m02: Float,
        m10: Float, m11: Float, m12: Float,
        m20: Float, m21: Float, m22: Float
    ): FloatArray {
        val trace = m00 + m11 + m22
        return when {
            trace > 0f -> {
                val s = sqrt(trace + 1f) * 2f
                normalizeQuat(floatArrayOf((m21 - m12) / s, (m02 - m20) / s, (m10 - m01) / s, 0.25f * s))
            }
            m00 > m11 && m00 > m22 -> {
                val s = sqrt(1f + m00 - m11 - m22) * 2f
                normalizeQuat(floatArrayOf(0.25f * s, (m01 + m10) / s, (m02 + m20) / s, (m21 - m12) / s))
            }
            m11 > m22 -> {
                val s = sqrt(1f + m11 - m00 - m22) * 2f
                normalizeQuat(floatArrayOf((m01 + m10) / s, 0.25f * s, (m12 + m21) / s, (m02 - m20) / s))
            }
            else -> {
                val s = sqrt(1f + m22 - m00 - m11) * 2f
                normalizeQuat(floatArrayOf((m02 + m20) / s, (m12 + m21) / s, 0.25f * s, (m10 - m01) / s))
            }
        }
    }
}

/**
 * Trích xuất an toàn Depth 16-bit từ ARCore Frame (luôn Image.close() ngay trong frame),
 * cung cấp buffer RG8 cho shader occlusion và lấy mẫu mặt đường cho từng mũi tên 3D.
 */
class DepthSurfaceSampler {

    @Volatile
    var snapshot: DepthGridSnapshot? = null
        private set

    @Volatile
    var rawRgBytes: ByteBuffer? = null
        private set

    @Volatile
    var hasNewDepthTextureData: Boolean = false

    @Volatile
    var depthImageWidth: Int = 0
        private set

    @Volatile
    var depthImageHeight: Int = 0
        private set

    @Volatile
    var lastDepthError: String? = null
        private set

    val isDepthImageAvailable: Boolean
        get() = snapshot != null && depthImageWidth > 0 && depthImageHeight > 0

    val quadDepthUv: FloatBuffer = allocateDirectFloatBuffer(FloatArray(8))
    private val quadNdc: FloatBuffer = allocateDirectFloatBuffer(
        floatArrayOf(-1f, -1f, +1f, -1f, -1f, +1f, +1f, +1f)
    )
    private var lastDepthTimestampNs: Long = -1L
    private var uvInitialized = false
    private val rayPointWorld = FloatArray(3)
    private val rayPointCam = FloatArray(3)
    private val rotatedNormalVec = FloatArray(3)
    private val defaultUpNormal = floatArrayOf(0f, 1f, 0f)

    fun updateFromFrame(frame: Frame) {
        if (frame.hasDisplayGeometryChanged() || !uvInitialized) {
            quadNdc.position(0)
            quadDepthUv.position(0)
            runCatching {
                frame.transformCoordinates2d(
                    Coordinates2d.OPENGL_NORMALIZED_DEVICE_COORDINATES,
                    quadNdc,
                    Coordinates2d.TEXTURE_NORMALIZED,
                    quadDepthUv
                )
                uvInitialized = true
            }
        }

        runCatching {
            frame.acquireDepthImage16Bits().use { img ->
                lastDepthError = null
                depthImageWidth = img.width
                depthImageHeight = img.height
                if (img.timestamp == lastDepthTimestampNs) return@use
                lastDepthTimestampNs = img.timestamp
                copyDepthImage(frame, img)
            }
        }.onFailure { err ->
            val name = err.javaClass.simpleName
            if (name != "NotYetAvailableException") {
                lastDepthError = "$name: ${err.message ?: "depth_acquire_error"}"
            }
        }
    }

    fun sampleTerrainAtWorldXZ(
        cameraPose: Pose,
        worldX: Float,
        baselineGroundY: Float,
        worldZ: Float
    ): SurfaceSampleResult {
        val grid = snapshot ?: return SurfaceSampleResult(baselineGroundY, defaultUpNormal)
        val invCam = cameraPose.inverse()

        var hitY: Float? = null
        var hitU = -1
        var hitV = -1

        // Raycast thẳng đứng theo mẫu Depth Lab (tái sử dụng bộ đệm tránh cấp phát bộ nhớ trên luồng GL)
        rayPointWorld[0] = worldX
        rayPointWorld[2] = worldZ
        var y = baselineGroundY + 0.75f
        val minY = baselineGroundY - 0.85f
        while (y >= minY) {
            rayPointWorld[1] = y
            invCam.transformPoint(rayPointWorld, 0, rayPointCam, 0)
            val testDepth = -rayPointCam[2]
            if (testDepth > 0.4f && testDepth < 35.0f) {
                val u = (rayPointCam[0] * grid.fx / testDepth + grid.cx).toInt()
                val v = (-rayPointCam[1] * grid.fy / testDepth + grid.cy).toInt()
                val realDepth = DepthMathEngine.sampleDepthMeters(grid, u, v)
                if (realDepth > 0.4f && testDepth >= realDepth) {
                    hitY = y
                    hitU = u
                    hitV = v
                    break
                }
            }
            y -= 0.04f
        }

        if (hitY == null) {
            return SurfaceSampleResult(baselineGroundY, defaultUpNormal)
        }

        val camNormal = DepthMathEngine.estimateCameraNormal5x5(grid, hitU, hitV)
        val worldNormal = if (camNormal != null) {
            cameraPose.rotateVector(camNormal, 0, rotatedNormalVec, 0)
            DepthMathEngine.clampRoadNormalWorld(rotatedNormalVec)
        } else {
            defaultUpNormal
        }
        return SurfaceSampleResult(hitY, worldNormal)
    }

    private fun copyDepthImage(frame: Frame, img: Image) {
        val w = img.width
        val h = img.height
        if (w <= 0 || h <= 0) return

        val plane = img.planes[0]
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        val srcBuf = plane.buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)

        val shortArray = ShortArray(w * h)
        val byteCapacity = w * h * 2
        val gpuBuf = rawRgBytes?.takeIf { it.capacity() == byteCapacity }
            ?: ByteBuffer.allocateDirect(byteCapacity).order(ByteOrder.nativeOrder())
        gpuBuf.position(0)

        for (y in 0 until h) {
            val rowOffset = y * rowStride
            for (x in 0 until w) {
                val byteIdx = rowOffset + x * pixelStride
                val rawShort = srcBuf.getShort(byteIdx)
                shortArray[y * w + x] = rawShort
                gpuBuf.put((rawShort.toInt() and 0xFF).toByte())
                gpuBuf.put(((rawShort.toInt() ushr 8) and 0xFF).toByte())
            }
        }
        gpuBuf.position(0)
        rawRgBytes = gpuBuf
        hasNewDepthTextureData = true

        val intrinsics = frame.camera.textureIntrinsics
        val texDims = intrinsics.imageDimensions
        val sx = if (texDims[0] > 0) w.toFloat() / texDims[0].toFloat() else 1f
        val sy = if (texDims[1] > 0) h.toFloat() / texDims[1].toFloat() else 1f
        val focal = intrinsics.focalLength
        val principal = intrinsics.principalPoint

        snapshot = DepthGridSnapshot(
            width = w,
            height = h,
            depthMm = shortArray,
            fx = focal[0] * sx,
            fy = focal[1] * sy,
            cx = principal[0] * sx,
            cy = principal[1] * sy
        )
    }

    private fun allocateDirectFloatBuffer(data: FloatArray): FloatBuffer {
        val bb = ByteBuffer.allocateDirect(data.size * Float.SIZE_BYTES).order(ByteOrder.nativeOrder())
        return bb.asFloatBuffer().apply {
            put(data)
            position(0)
        }
    }
}
