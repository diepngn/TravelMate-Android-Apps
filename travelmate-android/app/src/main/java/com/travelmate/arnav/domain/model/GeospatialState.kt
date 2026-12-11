package com.travelmate.arnav.domain.model

enum class GeospatialLocalizationStatus {
    DISABLED,
    NOT_AUTHORIZED_FALLBACK,
    UNAVAILABLE_FALLBACK,
    LOCALIZING,
    LOCALIZED
}

enum class VpsCoverageStatus {
    UNKNOWN,
    CHECKING,
    AVAILABLE,
    UNAVAILABLE,
    NOT_AUTHORIZED,
    ERROR
}

data class GeospatialSnapshot(
    val status: GeospatialLocalizationStatus = GeospatialLocalizationStatus.DISABLED,
    val vpsStatus: VpsCoverageStatus = VpsCoverageStatus.UNKNOWN,
    val vpsAvailabilityName: String = "UNKNOWN",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val altitudeMeters: Double? = null,
    val horizontalAccuracyMeters: Double? = null,
    val verticalAccuracyMeters: Double? = null,
    val yawAccuracyDegrees: Double? = null,
    val compassHeadingDegrees: Double? = null,
    val activeTerrainAnchors: Int = 0,
    val terrainAnchorLastStateName: String? = null,
    val terrainAnchorPendingCount: Int = 0,
    val terrainAnchorFailedCount: Int = 0,
    val earthStateName: String? = null,
    val earthTrackingStateName: String? = null,
    val fallbackReason: String? = null
) {
    fun isGeospatialLocalized(): Boolean = status == GeospatialLocalizationStatus.LOCALIZED

    fun badgeLabel(): String = when (status) {
        GeospatialLocalizationStatus.LOCALIZED -> {
            val acc = horizontalAccuracyMeters?.let {
                String.format(java.util.Locale.US, "±%.1fm", it)
            } ?: "VPS"
            "VPS Chính xác ($acc)"
        }
        GeospatialLocalizationStatus.LOCALIZING -> "Đang định vị Geospatial..."
        GeospatialLocalizationStatus.NOT_AUTHORIZED_FALLBACK -> "GPS + La bàn (Chưa cấu hình VPS Cloud)"
        GeospatialLocalizationStatus.UNAVAILABLE_FALLBACK -> "GPS + La bàn (Không có phủ VPS)"
        GeospatialLocalizationStatus.DISABLED -> "Chế độ AR cục bộ (GPS + La bàn)"
    }
}
