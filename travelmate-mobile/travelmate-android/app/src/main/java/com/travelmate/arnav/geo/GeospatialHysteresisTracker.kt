package com.travelmate.arnav.geo

import com.travelmate.arnav.domain.model.GeospatialLocalizationStatus
import com.travelmate.arnav.domain.model.VpsCoverageStatus
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Máy trạng thái trễ (Hysteresis) theo mẫu ARCore GeospatialActivity.java:
 *  - Chỉ vào LOCALIZED khi sai số ngang <= 10m VÀ sai số hướng <= 15°
 *  - Chỉ tụt lại LOCALIZING khi vượt ngưỡng > 20m HOẶC > 25°
 *  - Tự động rơi về fallback GPS + La bàn khi thiếu xác thực Google Cloud hoặc ngoài vùng phủ VPS
 */
class GeospatialHysteresisTracker(
    private val enterHorizontalAccuracyMeters: Double = ENTER_HORIZONTAL_ACCURACY_M,
    private val enterYawAccuracyDegrees: Double = ENTER_YAW_ACCURACY_DEG,
    private val exitHorizontalAccuracyMeters: Double = EXIT_HORIZONTAL_ACCURACY_M,
    private val exitYawAccuracyDegrees: Double = EXIT_YAW_ACCURACY_DEG
) {
    var status: GeospatialLocalizationStatus = GeospatialLocalizationStatus.LOCALIZING
        private set

    fun evaluate(
        earthTracking: Boolean,
        earthStateName: String?,
        vpsStatus: VpsCoverageStatus,
        horizontalAccuracyMeters: Double?,
        yawAccuracyDegrees: Double?
    ): GeospatialLocalizationStatus {
        val cleanState = earthStateName?.trim()?.uppercase()
        if (cleanState == "ERROR_NOT_AUTHORIZED" || vpsStatus == VpsCoverageStatus.NOT_AUTHORIZED) {
            status = GeospatialLocalizationStatus.NOT_AUTHORIZED_FALLBACK
            return status
        }
        if (cleanState == "ERROR_RESOURCES_EXHAUSTED" ||
            cleanState == "ERROR_INTERNAL" ||
            cleanState == "ERROR_GEOSPATIAL_MODE_DISABLED" ||
            cleanState == "ERROR_APK_VERSION_TOO_OLD" ||
            vpsStatus == VpsCoverageStatus.UNAVAILABLE
        ) {
            status = GeospatialLocalizationStatus.UNAVAILABLE_FALLBACK
            return status
        }
        if (!earthTracking || horizontalAccuracyMeters == null || yawAccuracyDegrees == null) {
            status = GeospatialLocalizationStatus.LOCALIZING
            return status
        }

        status = when (status) {
            GeospatialLocalizationStatus.LOCALIZED -> {
                if (horizontalAccuracyMeters > exitHorizontalAccuracyMeters ||
                    yawAccuracyDegrees > exitYawAccuracyDegrees
                ) {
                    GeospatialLocalizationStatus.LOCALIZING
                } else {
                    GeospatialLocalizationStatus.LOCALIZED
                }
            }
            else -> {
                if (horizontalAccuracyMeters <= enterHorizontalAccuracyMeters &&
                    yawAccuracyDegrees <= enterYawAccuracyDegrees
                ) {
                    GeospatialLocalizationStatus.LOCALIZED
                } else {
                    GeospatialLocalizationStatus.LOCALIZING
                }
            }
        }
        return status
    }

    fun reset() {
        status = GeospatialLocalizationStatus.LOCALIZING
    }

    companion object {
        const val ENTER_HORIZONTAL_ACCURACY_M = 10.0
        const val ENTER_YAW_ACCURACY_DEG = 15.0
        const val EXIT_HORIZONTAL_ACCURACY_M = 20.0
        const val EXIT_YAW_ACCURACY_DEG = 25.0
    }
}

/**
 * Căn chỉnh hệ tọa độ địa lý ENU (Đông, Bắc) sang mặt phẳng XZ của thế giới ARCore (+X phải, -Z hướng nhìn gốc)
 * khi sử dụng chế độ dự phòng GPS + La bàn (không phụ thuộc VPS).
 */
object CompassWorldAligner {

    fun updateSmoothedAngleDegrees(currentDeg: Double?, targetDeg: Double, alpha: Double = 0.18): Double {
        val normalizedTarget = normalize360(targetDeg)
        if (currentDeg == null) return normalizedTarget
        val delta = GeoMath.shortestAngleDeltaDegrees(currentDeg, normalizedTarget)
        return normalize360(currentDeg + alpha * delta)
    }

    fun arcoreCameraHorizontalAzimuthDegrees(cameraForwardX: Float, cameraForwardZ: Float): Double {
        val len = hypot(cameraForwardX.toDouble(), cameraForwardZ.toDouble())
        if (len < 1e-4) return 0.0
        val deg = Math.toDegrees(atan2(cameraForwardX.toDouble(), -cameraForwardZ.toDouble()))
        return normalize360(deg)
    }

    /**
     * Đổi vector (eastMeters, northMeters) sang tọa độ ngang ARCore (worldX, worldZ)
     * với offset northToArcoreDeg = compassHeadingDeg - arcoreCameraAzimuthDeg.
     */
    fun enuToArcoreHorizontal(
        eastMeters: Double,
        northMeters: Double,
        northToArcoreOffsetDeg: Double
    ): Pair<Float, Float> {
        val dist = hypot(eastMeters, northMeters)
        if (dist < 1e-5) return 0f to 0f

        val geoBearingDeg = normalize360(Math.toDegrees(atan2(eastMeters, northMeters)))
        val arcoreBearingRad = (geoBearingDeg - northToArcoreOffsetDeg) * PI / 180.0
        val worldX = (dist * sin(arcoreBearingRad)).toFloat()
        val worldZ = (-dist * cos(arcoreBearingRad)).toFloat()
        return worldX to worldZ
    }

    private fun normalize360(deg: Double): Double = ((deg % 360.0) + 360.0) % 360.0
}
