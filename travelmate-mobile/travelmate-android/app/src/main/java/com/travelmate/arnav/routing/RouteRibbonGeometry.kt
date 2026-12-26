package com.travelmate.arnav.routing

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Tiện ích hình học dựng dải dẫn đường AR (Route Ribbon):
 *  - Làm mượt góc ngoặt thành cung cong Quadratic Bezier (rẽ trái / rẽ phải hiển thị mượt trước khi tới nút giao)
 *  - Dựng vòng lặp quay đầu trực quan ("đi thẳng ngắn -> rẽ trái 2 lần quay ngược lại") khi đi sai hướng
 *  - Sinh mesh Triangle Strip + UV theo độ dài cung (mét) để shader cuộn mũi tên trắng bám tiếp tuyến đường cong
 */
object RouteRibbonGeometry {

    const val DEFAULT_RIBBON_WIDTH_METERS = 1.50f
    const val DEFAULT_CORNER_RADIUS_METERS = 0.90f
    const val DEFAULT_RESAMPLE_STEP_METERS = 0.45f
    const val DEFAULT_START_CLIP_METERS = 1.15f
    const val DEFAULT_MAX_RIBBON_LENGTH_METERS = 47.0f
    const val DEFAULT_RIGHT_LANE_OFFSET_METERS = 2.10f
    const val DEFAULT_DESTINATION_TAPER_METERS = 8.0f

    data class RibbonMeshData(
        val positions: FloatArray,
        val texCoords: FloatArray,
        val vertexCount: Int,
        val totalLengthMeters: Float
    )

    data class ArrivalPadData(
        val positions: FloatArray,
        val texCoords: FloatArray,
        val vertexCount: Int
    )

    /**
     * Dịch chuyển tim tuyến đường sang phía bên phải (theo hướng di chuyển trên mặt phẳng XZ)
     * để đặt dải dẫn đường đi bộ ở làn sát lề phải thay vì giữa lòng đường, đồng thời tránh
     * gập góc (bowtie) ở các khúc cua gắt và có thể thu dần về 0m ở đoạn sát cửa điểm đến.
     */
    fun offsetCenterlineRightXZ(
        rawPoints: List<FloatArray>,
        rightOffsetMeters: Float = DEFAULT_RIGHT_LANE_OFFSET_METERS,
        taperEndToZero: Boolean = false,
        taperEndMeters: Float = DEFAULT_DESTINATION_TAPER_METERS
    ): List<FloatArray> {
        if (rawPoints.size < 2 || rightOffsetMeters == 0f) {
            return rawPoints.map { floatArrayOf(it[0], it[1], it[2]) }
        }

        val cleaned = ArrayList<FloatArray>(rawPoints.size)
        for (pt in rawPoints) {
            if (cleaned.isEmpty()) {
                cleaned += floatArrayOf(pt[0], pt[1], pt[2])
            } else {
                val prev = cleaned.last()
                val d = hypot((pt[0] - prev[0]).toDouble(), (pt[2] - prev[2]).toDouble()).toFloat()
                if (d >= 0.15f) {
                    cleaned += floatArrayOf(pt[0], pt[1], pt[2])
                }
            }
        }
        if (cleaned.size < 2) {
            return cleaned
        }

        val segCount = cleaned.size - 1
        val segRx = FloatArray(segCount)
        val segRz = FloatArray(segCount)
        val segLen = FloatArray(segCount)
        for (i in 0 until segCount) {
            val dx = cleaned[i + 1][0] - cleaned[i][0]
            val dz = cleaned[i + 1][2] - cleaned[i][2]
            val len = hypot(dx.toDouble(), dz.toDouble()).toFloat().coerceAtLeast(1e-4f)
            val ux = dx / len
            val uz = dz / len
            // Vector vuông góc bên phải trong ARCore EUS (+X Đông, +Y Lên, +Z Nam): (-uz, ux)
            segRx[i] = -uz
            segRz[i] = ux
            segLen[i] = len
        }

        val distFromEnd = FloatArray(cleaned.size)
        for (i in cleaned.lastIndex - 1 downTo 0) {
            distFromEnd[i] = distFromEnd[i + 1] + segLen[i]
        }

        val out = ArrayList<FloatArray>(cleaned.size + 4)
        for (i in cleaned.indices) {
            val pt = cleaned[i]
            val localOffset = if (taperEndToZero && taperEndMeters > 0.1f && distFromEnd[i] < taperEndMeters) {
                rightOffsetMeters * (distFromEnd[i] / taperEndMeters).coerceIn(0f, 1f)
            } else {
                rightOffsetMeters
            }

            when (i) {
                0 -> out += floatArrayOf(pt[0] + segRx[0] * localOffset, pt[1], pt[2] + segRz[0] * localOffset)
                cleaned.lastIndex -> {
                    val lastSeg = segCount - 1
                    out += floatArrayOf(pt[0] + segRx[lastSeg] * localOffset, pt[1], pt[2] + segRz[lastSeg] * localOffset)
                }
                else -> {
                    val n1x = segRx[i - 1]
                    val n1z = segRz[i - 1]
                    val n2x = segRx[i]
                    val n2z = segRz[i]
                    val mx = n1x + n2x
                    val mz = n1z + n2z
                    val mLen = hypot(mx.toDouble(), mz.toDouble()).toFloat()
                    if (mLen < 0.35f) {
                        // Góc quay gắt (~180 độ): tách bevel mượt thay vì tạo mũi nhọn tự cắt
                        out += floatArrayOf(pt[0] + n1x * localOffset, pt[1], pt[2] + n1z * localOffset)
                        out += floatArrayOf(pt[0] + n2x * localOffset, pt[1], pt[2] + n2z * localOffset)
                    } else {
                        val uxM = mx / mLen
                        val uzM = mz / mLen
                        val cosHalf = (uxM * n1x + uzM * n1z).coerceAtLeast(0.50f)
                        val miterOffset = localOffset * min(1.45f, 1.0f / cosHalf)
                        out += floatArrayOf(pt[0] + uxM * miterOffset, pt[1], pt[2] + uzM * miterOffset)
                    }
                }
            }
        }
        return out
    }

    /**
     * Làm mượt các điểm gấp khúc (trái/phải) bằng cung cong Bezier và tái lấy mẫu đều theo khoảng cách.
     */
    fun smoothAndResampleCenterline(
        rawPoints: List<FloatArray>,
        cornerRadiusMeters: Float = DEFAULT_CORNER_RADIUS_METERS,
        stepMeters: Float = DEFAULT_RESAMPLE_STEP_METERS
    ): List<FloatArray> {
        if (rawPoints.size <= 2) {
            return resampleEvenlyXZ(rawPoints, stepMeters)
        }

        // Lọc điểm quá sát nhau (< 0.15m) trước khi bo góc
        val cleaned = ArrayList<FloatArray>(rawPoints.size)
        for (pt in rawPoints) {
            if (cleaned.isEmpty()) {
                cleaned += floatArrayOf(pt[0], pt[1], pt[2])
            } else {
                val prev = cleaned.last()
                val d = hypot((pt[0] - prev[0]).toDouble(), (pt[2] - prev[2]).toDouble()).toFloat()
                if (d >= 0.15f) {
                    cleaned += floatArrayOf(pt[0], pt[1], pt[2])
                }
            }
        }
        if (cleaned.size <= 2) {
            return resampleEvenlyXZ(cleaned, stepMeters)
        }

        val curved = ArrayList<FloatArray>(cleaned.size * 3)
        curved += cleaned.first()

        for (i in 1 until cleaned.lastIndex) {
            val prev = cleaned[i - 1]
            val curr = cleaned[i]
            val next = cleaned[i + 1]

            val inDx = curr[0] - prev[0]
            val inDz = curr[2] - prev[2]
            val outDx = next[0] - curr[0]
            val outDz = next[2] - curr[2]
            val inLen = hypot(inDx.toDouble(), inDz.toDouble()).toFloat()
            val outLen = hypot(outDx.toDouble(), outDz.toDouble()).toFloat()

            if (inLen < 0.35f || outLen < 0.35f) {
                curved += curr
                continue
            }

            val inUx = inDx / inLen
            val inUz = inDz / inLen
            val outUx = outDx / outLen
            val outUz = outDz / outLen
            val dot = (inUx * outUx + inUz * outUz).coerceIn(-1f, 1f)

            // Chỉ bo góc khi hướng thay đổi rõ (> ~16°), nhưng không bo góc quá gắt (hairpin/chật) hoặc đoạn quá ngắn để tránh cắt ngang công trình
            if (dot > 0.96f || dot < -0.35f || min(inLen, outLen) < 1.5f) {
                curved += curr
                continue
            }

            val trimDist = min(cornerRadiusMeters, min(inLen, outLen) * 0.35f)
            if (trimDist < 0.25f) {
                curved += curr
                continue
            }

            val pBeforeX = curr[0] - inUx * trimDist
            val pBeforeY = curr[1] - (curr[1] - prev[1]) * (trimDist / inLen)
            val pBeforeZ = curr[2] - inUz * trimDist

            val pAfterX = curr[0] + outUx * trimDist
            val pAfterY = curr[1] + (next[1] - curr[1]) * (trimDist / outLen)
            val pAfterZ = curr[2] + outUz * trimDist

            val arcSegments = 6
            for (s in 0..arcSegments) {
                val t = s.toFloat() / arcSegments.toFloat()
                val omt = 1f - t
                val bx = omt * omt * pBeforeX + 2f * omt * t * curr[0] + t * t * pAfterX
                val by = omt * omt * pBeforeY + 2f * omt * t * curr[1] + t * t * pAfterY
                val bz = omt * omt * pBeforeZ + 2f * omt * t * curr[2] + t * t * pAfterZ
                curved += floatArrayOf(bx, by, bz)
            }
        }
        curved += cleaned.last()
        return resampleEvenlyXZ(curved, stepMeters)
    }

    /**
     * Cắt bỏ đoạn sát chân người dùng theo tiến độ tuần tự dọc tuyến (không nhảy sang nhánh song song/cạnh chữ U phía sau tường)
     * và giới hạn chiều dài ribbon tối đa phía trước theo mức tin cậy định vị.
     */
    fun clipAndLimitWorldPath(
        points: List<FloatArray>,
        camX: Float,
        camZ: Float,
        startClipMeters: Float = DEFAULT_START_CLIP_METERS,
        maxLengthMeters: Float = DEFAULT_MAX_RIBBON_LENGTH_METERS
    ): List<FloatArray> {
        if (points.size < 2) return emptyList()

        // Quét tìm cực tiểu cục bộ đầu tiên dọc theo tiến độ tuyến, tránh nhảy sang nhánh vòng/song song ở xa
        var closestIdx = 0
        var closestDistSq = Float.MAX_VALUE
        var cumulativeWalk = 0f
        var minFoundAtWalk = 0f
        for (i in points.indices) {
            if (i > 0) {
                val prev = points[i - 1]
                val cur = points[i]
                cumulativeWalk += hypot((cur[0] - prev[0]).toDouble(), (cur[2] - prev[2]).toDouble()).toFloat()
            }
            val dx = points[i][0] - camX
            val dz = points[i][2] - camZ
            val d2 = dx * dx + dz * dz
            if (d2 < closestDistSq) {
                closestDistSq = d2
                closestIdx = i
                minFoundAtWalk = cumulativeWalk
            } else if (closestDistSq < 64.0f && (cumulativeWalk - minFoundAtWalk) > 8.0f && d2 > closestDistSq * 1.35f) {
                // Đã đi qua điểm gần camera nhất trên nhánh hiện tại (>= 8m) -> dừng để không nhảy cóc sang nhánh sau góc cua
                break
            }
        }

        val trimmedFromClosest = points.subList(closestIdx, points.size)
        if (trimmedFromClosest.size < 2) return emptyList()

        val result = ArrayList<FloatArray>(trimmedFromClosest.size)
        var acc = 0f
        var started = startClipMeters <= 0.05f
        if (started) {
            result += trimmedFromClosest.first()
        }

        for (i in 1 until trimmedFromClosest.size) {
            val a = trimmedFromClosest[i - 1]
            val b = trimmedFromClosest[i]
            val seg = hypot((b[0] - a[0]).toDouble(), (b[2] - a[2]).toDouble()).toFloat()
            if (seg < 1e-4f) continue

            val nextAcc = acc + seg
            if (!started) {
                if (nextAcc >= startClipMeters) {
                    val t = ((startClipMeters - acc) / seg).coerceIn(0f, 1f)
                    result += lerpPoint(a, b, t)
                    started = true
                }
            }

            if (started) {
                val lenSoFar = acc + seg - startClipMeters
                if (lenSoFar >= maxLengthMeters) {
                    val over = lenSoFar - maxLengthMeters
                    val t = (1f - (over / seg)).coerceIn(0f, 1f)
                    result += lerpPoint(a, b, t)
                    break
                } else {
                    result += floatArrayOf(b[0], b[1], b[2])
                }
            }
            acc = nextAcc
        }
        return if (result.size >= 2) result else emptyList()
    }

    /**
     * Dựng đường dẫn quay đầu trực quan phía trước camera trong không gian ARCore EUS:
     *  - Đi thẳng một đoạn ngắn (~3.2m) ngay trước mặt người dùng
     *  - Sau đó uốn cong rẽ trái 2 lần liên tiếp (2 cung 90° ngược chiều kim đồng hồ trong mặt phẳng XZ)
     *    tạo vòng quay đầu dễ hiểu, quay ngược trở lại hướng tuyến đúng.
     */
    fun buildWrongWayUturnLoopWorld(
        startX: Float,
        groundY: Float,
        startZ: Float,
        forwardX: Float,
        forwardZ: Float,
        straightMeters: Float = 2.0f,
        turnRadiusMeters: Float = 0.90f,
        returnLegMeters: Float = 2.5f
    ): List<FloatArray> {
        val fLen = hypot(forwardX.toDouble(), forwardZ.toDouble()).toFloat().coerceAtLeast(1e-4f)
        val fx = forwardX / fLen
        val fz = forwardZ / fLen
        // Trong ARCore EUS (+X Đông, +Y Lên, +Z Nam): rẽ trái 90° quanh trục +Y là (fz, -fx)
        val lx = fz
        val lz = -fx

        val points = ArrayList<FloatArray>(24)
        // Đoạn thẳng ngắn phía trước: 0m -> straightMeters
        val straightSteps = 4
        for (s in 0..straightSteps) {
            val d = straightMeters * (s.toFloat() / straightSteps.toFloat())
            points += floatArrayOf(startX + fx * d, groundY, startZ + fz * d)
        }

        // Tâm cung quay trái 180° (gồm rẽ trái 90° lần 1 + rẽ trái 90° lần 2)
        val endStraightX = startX + fx * straightMeters
        val endStraightZ = startZ + fz * straightMeters
        val centerX = endStraightX + lx * turnRadiusMeters
        val centerZ = endStraightZ + lz * turnRadiusMeters

        // Từ góc 0° (hướng -left -> đi tới +fwd) quay mượt 180° (rẽ trái 90° -> +left, rồi rẽ trái 90° -> -fwd)
        val arcSamples = 14
        for (i in 1..arcSamples) {
            val theta = (PI * i / arcSamples).toFloat()
            val c = cos(theta)
            val s = sin(theta)
            // Tại theta=0: (-lx, -lz) * R -> (endStraightX, endStraightZ)
            // Tại theta=PI/2 (rẽ trái 90° lần 1): (+fx, +fz) * R, tiếp tuyến (+lx, +lz) = LEFT!
            // Tại theta=PI (rẽ trái 90° lần 2): (+lx, +lz) * R, tiếp tuyến (-fx, -fz) = QUAY NGƯỢC!
            val px = centerX + (-lx * c + fx * s) * turnRadiusMeters
            val pz = centerZ + (-lz * c + fz * s) * turnRadiusMeters
            points += floatArrayOf(px, groundY, pz)
        }

        // Đoạn quay ngược trở lại
        val exitX = centerX + lx * turnRadiusMeters
        val exitZ = centerZ + lz * turnRadiusMeters
        val backSteps = 5
        for (s in 1..backSteps) {
            val d = returnLegMeters * (s.toFloat() / backSteps.toFloat())
            points += floatArrayOf(exitX - fx * d, groundY, exitZ - fz * d)
        }
        return resampleEvenlyXZ(points, stepMeters = DEFAULT_RESAMPLE_STEP_METERS)
    }

    /**
     * Tạo Triangle Strip cho dải route ribbon bề rộng `widthMeters` (mặc định 1.5m),
     * với `u in [0, 1]` ngang theo chiều rộng và `v` tăng đều theo mét dọc đường cong.
     */
    fun buildRibbonMesh(
        centerline: List<FloatArray>,
        widthMeters: Float = DEFAULT_RIBBON_WIDTH_METERS
    ): RibbonMeshData? {
        if (centerline.size < 2) return null
        val halfW = (widthMeters * 0.5f).coerceIn(0.35f, 1.5f)
        val n = centerline.size
        val positions = FloatArray(n * 2 * 3)
        val texCoords = FloatArray(n * 2 * 2)

        var cumulativeM = 0f
        var pIdx = 0
        var tIdx = 0

        for (i in 0 until n) {
            val curr = centerline[i]
            if (i > 0) {
                val prev = centerline[i - 1]
                cumulativeM += hypot((curr[0] - prev[0]).toDouble(), (curr[2] - prev[2]).toDouble()).toFloat()
            }

            // Vector tiếp tuyến mượt giữa điểm trước và điểm sau
            val prevPt = centerline[max(0, i - 1)]
            val nextPt = centerline[min(n - 1, i + 1)]
            val tx = nextPt[0] - prevPt[0]
            val tz = nextPt[2] - prevPt[2]
            val tLen = hypot(tx.toDouble(), tz.toDouble()).toFloat().coerceAtLeast(1e-4f)
            val ux = tx / tLen
            val uz = tz / tLen

            // Vector vuông góc bên phải trên mặt phẳng XZ: (-uz, ux)
            val rx = -uz
            val rz = ux

            val lx = curr[0] - rx * halfW
            val lz = curr[2] - rz * halfW
            val rpx = curr[0] + rx * halfW
            val rpz = curr[2] + rz * halfW

            positions[pIdx++] = lx; positions[pIdx++] = curr[1]; positions[pIdx++] = lz
            positions[pIdx++] = rpx; positions[pIdx++] = curr[1]; positions[pIdx++] = rpz

            texCoords[tIdx++] = 0f; texCoords[tIdx++] = cumulativeM
            texCoords[tIdx++] = 1f; texCoords[tIdx++] = cumulativeM
        }

        return RibbonMeshData(
            positions = positions,
            texCoords = texCoords,
            vertexCount = n * 2,
            totalLengthMeters = cumulativeM
        )
    }

    /**
     * Dựng đĩa/vòng tròn vùng đến nơi khi người dùng tiến sát đích (<= 15m).
     */
    fun buildArrivalPadMesh(
        centerX: Float,
        groundY: Float,
        centerZ: Float,
        radiusMeters: Float = 1.6f,
        segments: Int = 28
    ): ArrivalPadData {
        val count = segments + 2
        val positions = FloatArray(count * 3)
        val texCoords = FloatArray(count * 2)

        positions[0] = centerX; positions[1] = groundY + 0.01f; positions[2] = centerZ
        texCoords[0] = 0.5f; texCoords[1] = 0.5f

        var pIdx = 3
        var tIdx = 2
        for (i in 0..segments) {
            val angle = (2.0 * PI * i / segments).toFloat()
            val c = cos(angle)
            val s = sin(angle)
            positions[pIdx++] = centerX + c * radiusMeters
            positions[pIdx++] = groundY + 0.01f
            positions[pIdx++] = centerZ + s * radiusMeters
            texCoords[tIdx++] = 0.5f + 0.5f * c
            texCoords[tIdx++] = 0.5f + 0.5f * s
        }
        return ArrivalPadData(positions = positions, texCoords = texCoords, vertexCount = count)
    }

    fun resampleEvenlyXZ(points: List<FloatArray>, stepMeters: Float = DEFAULT_RESAMPLE_STEP_METERS): List<FloatArray> {
        if (points.size <= 1) return points.map { floatArrayOf(it[0], it[1], it[2]) }
        val step = stepMeters.coerceIn(0.2f, 2.0f)
        val out = ArrayList<FloatArray>(points.size * 2)
        out += floatArrayOf(points.first()[0], points.first()[1], points.first()[2])

        var lastKept = out.first()
        for (i in 1 until points.size) {
            val target = points[i]
            val dist = hypot((target[0] - lastKept[0]).toDouble(), (target[2] - lastKept[2]).toDouble()).toFloat()
            if (dist < step * 0.35f && i < points.lastIndex) continue
            if (dist <= step) {
                val copy = floatArrayOf(target[0], target[1], target[2])
                out += copy
                lastKept = copy
            } else {
                val n = max(1, kotlin.math.ceil((dist / step).toDouble()).toInt())
                for (k in 1..n) {
                    val pt = lerpPoint(lastKept, target, k.toFloat() / n.toFloat())
                    out += pt
                }
                lastKept = out.last()
            }
        }
        return out
    }

    private fun lerpPoint(a: FloatArray, b: FloatArray, t: Float): FloatArray {
        val ct = t.coerceIn(0f, 1f)
        return floatArrayOf(
            a[0] + (b[0] - a[0]) * ct,
            a[1] + (b[1] - a[1]) * ct,
            a[2] + (b[2] - a[2]) * ct
        )
    }
}
