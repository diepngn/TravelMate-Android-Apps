package com.travelmate.arnav.geo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArSessionLifecycleTrackerTest {

    @Test
    fun `enforces gl pause before session pause and releases texture on close`() {
        val tracker = ArSessionLifecycleTracker()
        val callOrder = mutableListOf<String>()

        tracker.onResumeRequested()
        assertEquals(ArSessionState.INITIALIZING, tracker.state)

        tracker.onSessionResumed()
        assertEquals(ArSessionState.ACTIVE, tracker.state)
        assertTrue(tracker.markCameraTextureBound())
        assertFalse(tracker.markCameraTextureBound()) // chỉ bind 1 lần cho mỗi EGL surface

        tracker.onPauseSequence(
            pauseGl = { callOrder += "GL_PAUSE" },
            pauseSession = { callOrder += "SESSION_PAUSE" }
        )
        assertEquals(listOf("GL_PAUSE", "SESSION_PAUSE"), callOrder)
        assertEquals(ArSessionState.PAUSED, tracker.state)

        tracker.onSessionResumed()
        assertEquals(ArSessionState.ACTIVE, tracker.state)

        tracker.onCloseSequence(
            pauseGl = { callOrder += "GL_PAUSE_CLOSE" },
            pauseSession = { callOrder += "SESSION_PAUSE_CLOSE" },
            closeSession = { callOrder += "SESSION_CLOSE" }
        )
        assertEquals(
            listOf("GL_PAUSE", "SESSION_PAUSE", "GL_PAUSE_CLOSE", "SESSION_PAUSE_CLOSE", "SESSION_CLOSE"),
            callOrder
        )
        assertEquals(ArSessionState.CLOSED, tracker.state)
        assertFalse(tracker.hasBoundCameraTexture)

        // Sau khi đóng vĩnh viễn, không cho phép resume nhầm
        tracker.onResumeRequested()
        assertEquals(ArSessionState.CLOSED, tracker.state)
    }

    @Test
    fun `recreating GL surface allows rebinding camera texture cleanly`() {
        val tracker = ArSessionLifecycleTracker()
        tracker.onResumeRequested()
        tracker.onSessionResumed()
        assertTrue(tracker.markCameraTextureBound())

        tracker.onSurfaceRecreated()
        assertFalse(tracker.hasBoundCameraTexture)
        assertTrue(tracker.markCameraTextureBound())
    }
}
