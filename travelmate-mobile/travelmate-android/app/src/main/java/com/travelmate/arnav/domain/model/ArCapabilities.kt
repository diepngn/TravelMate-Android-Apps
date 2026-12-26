package com.travelmate.arnav.domain.model

/**
 * Trạng thái hỗ trợ Google Play Services for AR (ARCore) trên thiết bị.
 */
enum class ArCoreSupportStatus {
    READY,
    INSTALL_OR_UPDATE_REQUIRED,
    CHECKING,
    UNSUPPORTED_DEVICE,
    UNKNOWN_ERROR
}

/**
 * Trạng thái quyền runtime cần thiết cho TravelMate AI AR Navigation.
 */
enum class ArPermissionState {
    GRANTED,
    APPROXIMATE_LOCATION_ONLY,
    MISSING_CAMERA,
    MISSING_LOCATION,
    MISSING_BOTH
}

/**
 * Mức độ sẵn sàng tổng thể trước khi khởi tạo phiên dẫn đường AR.
 */
enum class ArReadinessLevel {
    FULL_AR_WITH_DEPTH,
    AR_WITHOUT_DEPTH,
    NEEDS_PERMISSION,
    NEEDS_ARCORE_INSTALL,
    NEEDS_LOCATION_SERVICE,
    CHECKING,
    UNAVAILABLE
}

/**
 * Kết quả kiểm tra phần cứng cảm biến & dịch vụ vị trí trên thiết bị.
 */
data class SensorDiagnostics(
    val hasRearCamera: Boolean,
    val hasAccelerometer: Boolean,
    val hasGyroscope: Boolean,
    val hasMagnetometer: Boolean,
    val hasGpsHardware: Boolean,
    val isLocationEnabled: Boolean
)

/**
 * Trạng thái hỗ trợ ARCore Depth API (chỉ biết chính xác khi đã tạo Session ARCore).
 */
data class DepthSupport(
    val automaticDepthSupported: Boolean,
    val rawDepthSupported: Boolean
)

/**
 * Báo cáo năng lực AR hợp nhất, tách biệt UI Customer App để Partner App tái sử dụng.
 */
data class ArCapabilityReport(
    val arCoreStatus: ArCoreSupportStatus,
    val permissionState: ArPermissionState,
    val sensors: SensorDiagnostics,
    val depthSupported: Boolean?,
    val rawDepthSupported: Boolean?,
    val readiness: ArReadinessLevel,
    val blockingReasons: List<String> = emptyList(),
    val fallbackWarnings: List<String> = emptyList()
) {
    fun canStartArSession(): Boolean =
        readiness == ArReadinessLevel.FULL_AR_WITH_DEPTH || readiness == ArReadinessLevel.AR_WITHOUT_DEPTH

    fun needsInstallOrUpdate(): Boolean = readiness == ArReadinessLevel.NEEDS_ARCORE_INSTALL

    fun needsPermissions(): Boolean = readiness == ArReadinessLevel.NEEDS_PERMISSION

    fun summaryMessage(): String {
        if (blockingReasons.isNotEmpty()) {
            return blockingReasons.first()
        }
        return when (readiness) {
            ArReadinessLevel.FULL_AR_WITH_DEPTH ->
                "Thiết bị sẵn sàng dẫn đường AR và hỗ trợ Depth bám mặt đường."
            ArReadinessLevel.AR_WITHOUT_DEPTH ->
                "Thiết bị sẵn sàng dẫn đường AR cơ bản (không hoặc chưa xác nhận Depth API)."
            ArReadinessLevel.CHECKING ->
                "Đang kiểm tra mức hỗ trợ ARCore trên thiết bị..."
            ArReadinessLevel.NEEDS_PERMISSION ->
                "Cần cấp quyền Camera và Vị trí chính xác để mở dẫn đường AR."
            ArReadinessLevel.NEEDS_ARCORE_INSTALL ->
                "Cần cài đặt hoặc cập nhật Google Play Services for AR."
            ArReadinessLevel.NEEDS_LOCATION_SERVICE ->
                "Vui lòng bật Dịch vụ Vị trí (GPS) trước khi dẫn đường AR."
            ArReadinessLevel.UNAVAILABLE ->
                "Thiết bị chưa đáp ứng yêu cầu phần cứng/ARCore cho dẫn đường AR."
        }
    }
}
