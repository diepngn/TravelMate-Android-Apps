package com.travelmate.arnav.geo

import com.travelmate.arnav.domain.model.ArCoreSupportStatus
import com.travelmate.arnav.domain.model.ArPermissionState
import com.travelmate.arnav.domain.model.ArReadinessLevel
import com.travelmate.arnav.domain.model.DepthSupport
import com.travelmate.arnav.domain.model.SensorDiagnostics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArCapabilityEvaluatorTest {

    private val fullSensors = SensorDiagnostics(
        hasRearCamera = true,
        hasAccelerometer = true,
        hasGyroscope = true,
        hasMagnetometer = true,
        hasGpsHardware = true,
        isLocationEnabled = true
    )

    @Test
    fun `maps arcore availability names accurately`() {
        assertEquals(ArCoreSupportStatus.READY, ArCapabilityEvaluator.mapAvailabilityName("SUPPORTED_INSTALLED"))
        assertEquals(
            ArCoreSupportStatus.INSTALL_OR_UPDATE_REQUIRED,
            ArCapabilityEvaluator.mapAvailabilityName("SUPPORTED_NOT_INSTALLED")
        )
        assertEquals(
            ArCoreSupportStatus.INSTALL_OR_UPDATE_REQUIRED,
            ArCapabilityEvaluator.mapAvailabilityName("SUPPORTED_APK_TOO_OLD")
        )
        assertEquals(ArCoreSupportStatus.CHECKING, ArCapabilityEvaluator.mapAvailabilityName("UNKNOWN_CHECKING"))
        assertEquals(
            ArCoreSupportStatus.UNSUPPORTED_DEVICE,
            ArCapabilityEvaluator.mapAvailabilityName("UNSUPPORTED_DEVICE_NOT_CAPABLE")
        )
        assertEquals(ArCoreSupportStatus.UNKNOWN_ERROR, ArCapabilityEvaluator.mapAvailabilityName("UNKNOWN_TIMED_OUT"))
    }

    @Test
    fun `full ready with automatic depth returns full readiness`() {
        val report = ArCapabilityEvaluator.evaluate(
            arCoreStatus = ArCoreSupportStatus.READY,
            hasCameraPermission = true,
            hasFineLocationPermission = true,
            hasCoarseLocationPermission = true,
            sensors = fullSensors,
            depthSupport = DepthSupport(automaticDepthSupported = true, rawDepthSupported = true)
        )

        assertEquals(ArReadinessLevel.FULL_AR_WITH_DEPTH, report.readiness)
        assertEquals(ArPermissionState.GRANTED, report.permissionState)
        assertTrue(report.canStartArSession())
        assertTrue(report.blockingReasons.isEmpty())
        assertTrue(report.fallbackWarnings.isEmpty())
        assertEquals(true, report.depthSupported)
        assertEquals(true, report.rawDepthSupported)
    }

    @Test
    fun `ready before session depth check stays usable without falsely claiming depth`() {
        val report = ArCapabilityEvaluator.evaluate(
            arCoreStatus = ArCoreSupportStatus.READY,
            hasCameraPermission = true,
            hasFineLocationPermission = true,
            hasCoarseLocationPermission = true,
            sensors = fullSensors,
            depthSupport = null
        )

        assertEquals(ArReadinessLevel.AR_WITHOUT_DEPTH, report.readiness)
        assertTrue(report.canStartArSession())
        assertNull(report.depthSupported)
        assertTrue(report.fallbackWarnings.any { it.contains("Depth API") })
    }

    @Test
    fun `missing magnetometer warns without blocking basic AR session`() {
        val report = ArCapabilityEvaluator.evaluate(
            arCoreStatus = ArCoreSupportStatus.READY,
            hasCameraPermission = true,
            hasFineLocationPermission = true,
            hasCoarseLocationPermission = true,
            sensors = fullSensors.copy(hasMagnetometer = false),
            depthSupport = DepthSupport(automaticDepthSupported = false, rawDepthSupported = false)
        )

        assertEquals(ArReadinessLevel.AR_WITHOUT_DEPTH, report.readiness)
        assertTrue(report.canStartArSession())
        assertTrue(report.fallbackWarnings.any { it.contains("Từ kế") })
        assertTrue(report.fallbackWarnings.any { it.contains("không hỗ trợ ARCore Depth API") })
    }

    @Test
    fun `approximate location only blocks precise AR start with specific guidance`() {
        val report = ArCapabilityEvaluator.evaluate(
            arCoreStatus = ArCoreSupportStatus.READY,
            hasCameraPermission = true,
            hasFineLocationPermission = false,
            hasCoarseLocationPermission = true,
            sensors = fullSensors
        )

        assertEquals(ArPermissionState.APPROXIMATE_LOCATION_ONLY, report.permissionState)
        assertEquals(ArReadinessLevel.NEEDS_PERMISSION, report.readiness)
        assertFalse(report.canStartArSession())
        assertTrue(report.needsPermissions())
        assertTrue(report.blockingReasons.any { it.contains("Vị trí chính xác") })
    }

    @Test
    fun `unsupported device or missing gyroscope reports unavailable instead of faking AR`() {
        val unsupported = ArCapabilityEvaluator.evaluate(
            arCoreStatus = ArCoreSupportStatus.UNSUPPORTED_DEVICE,
            hasCameraPermission = true,
            hasFineLocationPermission = true,
            hasCoarseLocationPermission = true,
            sensors = fullSensors
        )
        assertEquals(ArReadinessLevel.UNAVAILABLE, unsupported.readiness)
        assertFalse(unsupported.canStartArSession())

        val noGyro = ArCapabilityEvaluator.evaluate(
            arCoreStatus = ArCoreSupportStatus.READY,
            hasCameraPermission = true,
            hasFineLocationPermission = true,
            hasCoarseLocationPermission = true,
            sensors = fullSensors.copy(hasGyroscope = false)
        )
        assertEquals(ArReadinessLevel.UNAVAILABLE, noGyro.readiness)
        assertFalse(noGyro.canStartArSession())
    }

    @Test
    fun `install required and disabled gps map to dedicated actionable states`() {
        val installNeeded = ArCapabilityEvaluator.evaluate(
            arCoreStatus = ArCoreSupportStatus.INSTALL_OR_UPDATE_REQUIRED,
            hasCameraPermission = true,
            hasFineLocationPermission = true,
            hasCoarseLocationPermission = true,
            sensors = fullSensors
        )
        assertEquals(ArReadinessLevel.NEEDS_ARCORE_INSTALL, installNeeded.readiness)
        assertTrue(installNeeded.needsInstallOrUpdate())
        assertFalse(installNeeded.canStartArSession())

        val gpsOff = ArCapabilityEvaluator.evaluate(
            arCoreStatus = ArCoreSupportStatus.READY,
            hasCameraPermission = true,
            hasFineLocationPermission = true,
            hasCoarseLocationPermission = true,
            sensors = fullSensors.copy(isLocationEnabled = false)
        )
        assertEquals(ArReadinessLevel.NEEDS_LOCATION_SERVICE, gpsOff.readiness)
        assertFalse(gpsOff.canStartArSession())
    }
}
