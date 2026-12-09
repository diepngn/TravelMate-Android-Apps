package com.travelmate.arnav.geo

import com.travelmate.arnav.domain.model.ArCapabilityReport
import com.travelmate.arnav.domain.model.ArCoreSupportStatus
import com.travelmate.arnav.domain.model.ArPermissionState
import com.travelmate.arnav.domain.model.ArReadinessLevel
import com.travelmate.arnav.domain.model.DepthSupport
import com.travelmate.arnav.domain.model.SensorDiagnostics

/**
 * Logic thuần Kotlin đánh giá mức độ sẵn sàng AR, tách khỏi Context Android để Unit Test 100% trên JVM.
 */
object ArCapabilityEvaluator {

    fun mapAvailabilityName(availabilityName: String?): ArCoreSupportStatus {
        return when (availabilityName?.trim()?.uppercase()) {
            "SUPPORTED_INSTALLED" -> ArCoreSupportStatus.READY
            "SUPPORTED_NOT_INSTALLED", "SUPPORTED_APK_TOO_OLD" -> ArCoreSupportStatus.INSTALL_OR_UPDATE_REQUIRED
            "UNKNOWN_CHECKING" -> ArCoreSupportStatus.CHECKING
            "UNSUPPORTED_DEVICE_NOT_CAPABLE" -> ArCoreSupportStatus.UNSUPPORTED_DEVICE
            else -> ArCoreSupportStatus.UNKNOWN_ERROR
        }
    }

    fun resolvePermissionState(
        hasCameraPermission: Boolean,
        hasFineLocationPermission: Boolean,
        hasCoarseLocationPermission: Boolean
    ): ArPermissionState {
        return when {
            !hasCameraPermission && !hasFineLocationPermission -> ArPermissionState.MISSING_BOTH
            !hasCameraPermission -> ArPermissionState.MISSING_CAMERA
            !hasFineLocationPermission && hasCoarseLocationPermission -> ArPermissionState.APPROXIMATE_LOCATION_ONLY
            !hasFineLocationPermission -> ArPermissionState.MISSING_LOCATION
            else -> ArPermissionState.GRANTED
        }
    }

    fun evaluate(
        arCoreStatus: ArCoreSupportStatus,
        hasCameraPermission: Boolean,
        hasFineLocationPermission: Boolean,
        hasCoarseLocationPermission: Boolean,
        sensors: SensorDiagnostics,
        depthSupport: DepthSupport? = null
    ): ArCapabilityReport {
        val permissionState = resolvePermissionState(
            hasCameraPermission = hasCameraPermission,
            hasFineLocationPermission = hasFineLocationPermission,
            hasCoarseLocationPermission = hasCoarseLocationPermission
        )

        val blockingReasons = mutableListOf<String>()
        val fallbackWarnings = mutableListOf<String>()

        val hardwareSupported = sensors.hasRearCamera && sensors.hasAccelerometer && sensors.hasGyroscope
        if (!sensors.hasRearCamera) {
            blockingReasons += "Thiết bị không có camera sau phù hợp cho dẫn đường AR."
        }
        if (!sensors.hasAccelerometer || !sensors.hasGyroscope) {
            blockingReasons += "Thiết bị thiếu cảm biến chuyển động (Gia tốc kế / Con quay hồi chuyển) cho ARCore."
        }

        when (arCoreStatus) {
            ArCoreSupportStatus.UNSUPPORTED_DEVICE ->
                blockingReasons += "Thiết bị không hỗ trợ Google Play Services for AR (ARCore)."
            ArCoreSupportStatus.UNKNOWN_ERROR ->
                blockingReasons += "Không thể xác minh trạng thái ARCore (kiểm tra kết nối mạng hoặc Google Play Services)."
            ArCoreSupportStatus.INSTALL_OR_UPDATE_REQUIRED ->
                blockingReasons += "Cần cài đặt hoặc cập nhật Google Play Services for AR trên thiết bị."
            ArCoreSupportStatus.CHECKING ->
                blockingReasons += "Đang kiểm tra khả năng hỗ trợ ARCore của thiết bị..."
            ArCoreSupportStatus.READY -> Unit
        }

        when (permissionState) {
            ArPermissionState.MISSING_CAMERA ->
                blockingReasons += "Chưa cấp quyền Camera để hiển thị không gian AR."
            ArPermissionState.MISSING_LOCATION ->
                blockingReasons += "Chưa cấp quyền Vị trí chính xác (GPS) để xác định điểm bắt đầu."
            ArPermissionState.APPROXIMATE_LOCATION_ONLY ->
                blockingReasons += "Ứng dụng mới có vị trí gần đúng; vui lòng bật Vị trí chính xác (Precise Location)."
            ArPermissionState.MISSING_BOTH ->
                blockingReasons += "Chưa cấp quyền Camera và Vị trí chính xác (GPS)."
            ArPermissionState.GRANTED -> Unit
        }

        if (!sensors.isLocationEnabled) {
            blockingReasons += "Dịch vụ Vị trí (GPS) trên máy đang tắt; cần bật GPS để dẫn đường."
        }

        if (!sensors.hasMagnetometer) {
            fallbackWarnings += "Không phát hiện Từ kế (La bàn); hướng Geospatial/dự phòng la bàn có thể kém chính xác."
        }
        if (!sensors.hasGpsHardware) {
            fallbackWarnings += "Thiết bị không có phần cứng GPS chuyên dụng; độ chính xác ngoài trời có thể giảm."
        }

        when {
            depthSupport == null ->
                fallbackWarnings += "Chưa kiểm tra Depth API (sẽ xác minh khi khởi tạo ARCore Session ở chế độ AR)."
            !depthSupport.automaticDepthSupported && !depthSupport.rawDepthSupported ->
                fallbackWarnings += "Thiết bị không hỗ trợ ARCore Depth API; mũi tên 3D sẽ bám mặt phẳng cơ bản và không che khuất theo chiều sâu."
            !depthSupport.rawDepthSupported && depthSupport.automaticDepthSupported ->
                fallbackWarnings += "Thiết bị hỗ trợ Depth tự động nhưng không hỗ trợ Raw Depth; ưu tiên dùng Depth tự động."
        }

        val readiness = when {
            !hardwareSupported ||
                arCoreStatus == ArCoreSupportStatus.UNSUPPORTED_DEVICE ||
                arCoreStatus == ArCoreSupportStatus.UNKNOWN_ERROR -> ArReadinessLevel.UNAVAILABLE
            arCoreStatus == ArCoreSupportStatus.INSTALL_OR_UPDATE_REQUIRED -> ArReadinessLevel.NEEDS_ARCORE_INSTALL
            arCoreStatus == ArCoreSupportStatus.CHECKING -> ArReadinessLevel.CHECKING
            permissionState != ArPermissionState.GRANTED -> ArReadinessLevel.NEEDS_PERMISSION
            !sensors.isLocationEnabled -> ArReadinessLevel.NEEDS_LOCATION_SERVICE
            depthSupport?.automaticDepthSupported == true || depthSupport?.rawDepthSupported == true ->
                ArReadinessLevel.FULL_AR_WITH_DEPTH
            else -> ArReadinessLevel.AR_WITHOUT_DEPTH
        }

        return ArCapabilityReport(
            arCoreStatus = arCoreStatus,
            permissionState = permissionState,
            sensors = sensors,
            depthSupported = depthSupport?.automaticDepthSupported,
            rawDepthSupported = depthSupport?.rawDepthSupported,
            readiness = readiness,
            blockingReasons = blockingReasons,
            fallbackWarnings = fallbackWarnings
        )
    }
}
