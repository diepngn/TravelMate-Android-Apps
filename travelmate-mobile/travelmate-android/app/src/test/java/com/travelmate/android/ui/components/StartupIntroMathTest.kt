package com.travelmate.android.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StartupIntroMathTest {

    @Test
    fun `aspect fit preserves exact video ratio on narrow portrait 9_20 screen without clipping width`() {
        // Video 9:16 (1080x1920) trên POCO X7 Pro ~9:20 (1220x2712)
        val (sx, sy) = StartupIntroMath.computeAspectFitScale(
            viewWidth = 1220f,
            viewHeight = 2712f,
            videoWidth = 1080f,
            videoHeight = 1920f
        )
        assertEquals(1.0f, sx, 1e-4f)
        assertTrue("Chiều cao hiển thị phải giữ nguyên tỷ lệ (sy < 1f): sy=$sy", sy < 0.90f && sy > 0.70f)
    }

    @Test
    fun `aspect fit scales gracefully on wider screens and guards zero inputs`() {
        val (sx, sy) = StartupIntroMath.computeAspectFitScale(
            viewWidth = 1800f,
            viewHeight = 1200f,
            videoWidth = 1080f,
            videoHeight = 1920f
        )
        assertEquals(1.0f, sy, 1e-4f)
        assertTrue(sx in 0.35f..0.42f)
        assertEquals(1f to 1f, StartupIntroMath.computeAspectFitScale(0f, 100f, 1080f, 1920f))
    }
}
