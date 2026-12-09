package com.travelmate.arnav

import com.travelmate.arnav.domain.model.DepthSupport
import com.travelmate.arnav.domain.model.GeospatialLocalizationStatus
import com.travelmate.arnav.domain.model.GeospatialSnapshot
import com.travelmate.arnav.domain.model.VpsCoverageStatus
import com.travelmate.arnav.geo.ArLiveSessionSnapshot
import com.travelmate.arnav.geo.ArSessionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArDiagnosticsSnapshotTest {

    @Test
    fun geospatialSnapshot_capturesVerticalAccuracyAndTerrainDiagnostics() {
        val snap = GeospatialSnapshot(
            status = GeospatialLocalizationStatus.LOCALIZED,
            vpsStatus = VpsCoverageStatus.AVAILABLE,
            vpsAvailabilityName = "AVAILABLE",
            horizontalAccuracyMeters = 2.4,
            verticalAccuracyMeters = 1.15,
            yawAccuracyDegrees = 4.2,
            activeTerrainAnchors = 3,
            terrainAnchorLastStateName = "SUCCESS",
            terrainAnchorPendingCount = 1,
            terrainAnchorFailedCount = 0,
            earthStateName = "ENABLED",
            earthTrackingStateName = "TRACKING",
            fallbackReason = null
        )

        assertTrue(snap.isGeospatialLocalized())
        assertEquals(2.4, snap.horizontalAccuracyMeters ?: 0.0, 1e-6)
        assertEquals(1.15, snap.verticalAccuracyMeters ?: 0.0, 1e-6)
        assertEquals(4.2, snap.yawAccuracyDegrees ?: 0.0, 1e-6)
        assertEquals("TRACKING", snap.earthTrackingStateName)
        assertEquals("SUCCESS", snap.terrainAnchorLastStateName)
    }

    @Test
    fun sessionSnapshot_distinguishesDepthSupportFromLiveDepthImageFrame() {
        val waitingFrame = ArLiveSessionSnapshot(
            sessionState = ArSessionState.ACTIVE,
            depthSupport = DepthSupport(automaticDepthSupported = true, rawDepthSupported = true),
            configuredDepthModeName = "AUTOMATIC",
            depthImageAvailable = false,
            renderFps = 59.8
        )
        assertTrue(waitingFrame.depthSupport?.automaticDepthSupported == true)
        assertEquals("AUTOMATIC", waitingFrame.configuredDepthModeName)
        assertFalse(waitingFrame.depthImageAvailable)

        val liveFrame = waitingFrame.copy(
            depthImageAvailable = true,
            depthImageWidth = 240,
            depthImageHeight = 180
        )
        assertTrue(liveFrame.depthImageAvailable)
        assertEquals(240, liveFrame.depthImageWidth)
        assertEquals(180, liveFrame.depthImageHeight)
    }
}
