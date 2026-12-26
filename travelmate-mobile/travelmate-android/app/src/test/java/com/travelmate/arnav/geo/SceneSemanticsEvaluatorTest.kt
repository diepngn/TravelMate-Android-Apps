package com.travelmate.arnav.geo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SceneSemanticsEvaluatorTest {

    @Test
    fun `warns on high vehicle or open road exposure before sky tilt`() {
        val traffic = SceneSemanticsEvaluator.evaluate(
            skyFraction = 0.70f,
            roadFraction = 0.50f,
            sidewalkFraction = 0.05f,
            vehicleFraction = 0.25f,
            semanticsSupported = true
        )
        assertEquals(SafetyAlertLevel.TRAFFIC_CAUTION, traffic.level)
        assertTrue(traffic.semanticsSupported)
        assertNotNull(traffic.message)
    }

    @Test
    fun `prompts user to tilt down when sky fills frame`() {
        val sky = SceneSemanticsEvaluator.evaluate(
            skyFraction = 0.72f,
            roadFraction = 0.10f,
            sidewalkFraction = 0.15f,
            vehicleFraction = 0.0f,
            semanticsSupported = true
        )
        assertEquals(SafetyAlertLevel.LOOK_DOWN_TO_ROAD, sky.level)
        assertNotNull(sky.message)
    }

    @Test
    fun `returns no warning on normal sidewalk view or unsupported hardware`() {
        val sidewalk = SceneSemanticsEvaluator.evaluate(
            skyFraction = 0.20f,
            roadFraction = 0.10f,
            sidewalkFraction = 0.55f,
            vehicleFraction = 0.05f,
            semanticsSupported = true
        )
        assertEquals(SafetyAlertLevel.NONE, sidewalk.level)
        assertNull(sidewalk.message)

        val unsupported = SceneSemanticsEvaluator.evaluate(
            skyFraction = 0.90f,
            roadFraction = 0.0f,
            sidewalkFraction = 0.0f,
            vehicleFraction = 0.0f,
            semanticsSupported = false
        )
        assertEquals(SafetyAlertLevel.NONE, unsupported.level)
        assertFalse(unsupported.semanticsSupported)
    }
}
