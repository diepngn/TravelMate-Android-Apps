package com.travelmate.arnav.geo

import com.travelmate.arnav.domain.model.GeospatialLocalizationStatus
import com.travelmate.arnav.domain.model.VpsCoverageStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class GeospatialHysteresisTrackerTest {

    @Test
    fun `hysteresis prevents flickering at border thresholds`() {
        val tracker = GeospatialHysteresisTracker()

        // Ban đầu sai số 12m (> 10m) -> vẫn LOCALIZING
        assertEquals(
            GeospatialLocalizationStatus.LOCALIZING,
            tracker.evaluate(true, "ENABLED", VpsCoverageStatus.AVAILABLE, 12.0, 10.0)
        )

        // Sai số đạt chuẩn <= 10m & <= 15° -> vào LOCALIZED
        assertEquals(
            GeospatialLocalizationStatus.LOCALIZED,
            tracker.evaluate(true, "ENABLED", VpsCoverageStatus.AVAILABLE, 8.5, 12.0)
        )

        // Dao động lên 18m & 22° (chưa vượt 20m / 25°) -> GIỮ NGUYÊN LOCALIZED
        assertEquals(
            GeospatialLocalizationStatus.LOCALIZED,
            tracker.evaluate(true, "ENABLED", VpsCoverageStatus.AVAILABLE, 18.0, 22.0)
        )

        // Vượt ngưỡng thoát > 20m -> tụt về LOCALIZING
        assertEquals(
            GeospatialLocalizationStatus.LOCALIZING,
            tracker.evaluate(true, "ENABLED", VpsCoverageStatus.AVAILABLE, 21.5, 12.0)
        )
    }

    @Test
    fun `falls back cleanly when earth is not authorized or vps unavailable`() {
        val tracker = GeospatialHysteresisTracker()

        assertEquals(
            GeospatialLocalizationStatus.NOT_AUTHORIZED_FALLBACK,
            tracker.evaluate(false, "ERROR_NOT_AUTHORIZED", VpsCoverageStatus.UNKNOWN, null, null)
        )

        tracker.reset()
        assertEquals(
            GeospatialLocalizationStatus.UNAVAILABLE_FALLBACK,
            tracker.evaluate(false, "ENABLED", VpsCoverageStatus.UNAVAILABLE, null, null)
        )
    }

    @Test
    fun `compass world aligner maps cardinal directions and wraps circular smoothing`() {
        // Người dùng nhìn hướng Đông (compass = 90°), ARCore forward đang là -Z (azimuth = 0°) -> offset = 90°
        val offset = 90.0 - CompassWorldAligner.arcoreCameraHorizontalAzimuthDegrees(0f, -1f)
        assertEquals(90.0, offset, 1e-4)

        // Mục tiêu ở hướng Đông (east=10, north=0) phải nằm ngay phía trước camera (worldX=0, worldZ=-10)
        val (eastX, eastZ) = CompassWorldAligner.enuToArcoreHorizontal(10.0, 0.0, offset)
        assertEquals(0.0f, eastX, 0.01f)
        assertEquals(-10.0f, eastZ, 0.01f)

        // Mục tiêu ở hướng Nam (east=0, north=-10) phải nằm bên phải camera (worldX=+10, worldZ=0)
        val (southX, southZ) = CompassWorldAligner.enuToArcoreHorizontal(0.0, -10.0, offset)
        assertEquals(10.0f, southX, 0.01f)
        assertEquals(0.0f, southZ, 0.01f)

        // Làm mượt tuần hoàn qua mốc 350° -> 10° (lệch +20°, alpha=0.5 => 360° == 0°)
        val smoothed = CompassWorldAligner.updateSmoothedAngleDegrees(350.0, 10.0, alpha = 0.5)
        assertEquals(0.0, smoothed, 1e-4)
    }
}
