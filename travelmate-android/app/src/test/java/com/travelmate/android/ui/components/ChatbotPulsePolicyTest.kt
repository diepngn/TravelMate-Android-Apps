package com.travelmate.android.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatbotPulsePolicyTest {

    @Test
    fun `policy constants match Customer Web CSS pulse specification`() {
        assertEquals(3, ChatbotPulsePolicy.RING_COUNT)
        assertEquals(2400, ChatbotPulsePolicy.DURATION_MS)
        assertEquals(800, ChatbotPulsePolicy.PHASE_OFFSET_MS)
        assertEquals(2f, ChatbotPulsePolicy.STROKE_WIDTH_DP, 0.0001f)
        assertEquals(0.35f, ChatbotPulsePolicy.MIN_SCALE, 0.0001f)
        assertEquals(1.95f, ChatbotPulsePolicy.MAX_SCALE, 0.0001f)
        assertEquals(0xFF0011FD.toInt(), ChatbotPulsePolicy.RingColor.value.let {
            androidColorArgb(
                alpha = ChatbotPulsePolicy.RingColor.alpha,
                red = ChatbotPulsePolicy.RingColor.red,
                green = ChatbotPulsePolicy.RingColor.green,
                blue = ChatbotPulsePolicy.RingColor.blue
            )
        })
    }

    @Test
    fun `ring phases stagger evenly by one third cycle and wrap seamlessly`() {
        assertEquals(0f, ChatbotPulsePolicy.ringPhase(0f, 0), 0.0001f)
        assertEquals(1f / 3f, ChatbotPulsePolicy.ringPhase(0f, 1), 0.0001f)
        assertEquals(2f / 3f, ChatbotPulsePolicy.ringPhase(0f, 2), 0.0001f)

        // Wrap around when master progress crosses 1.0f
        assertEquals(ChatbotPulsePolicy.ringPhase(0f, 0), ChatbotPulsePolicy.ringPhase(1f, 0), 0.0001f)
        assertEquals(0.25f, ChatbotPulsePolicy.ringPhase(0.25f, 0), 0.0001f)
        assertEquals((0.75f + 2f / 3f) % 1f, ChatbotPulsePolicy.ringPhase(0.75f, 2), 0.0001f)
    }

    @Test
    fun `scale expands linearly and alpha tapers smoothly to zero at cycle end`() {
        assertEquals(0.35f, ChatbotPulsePolicy.ringScale(0f), 0.0001f)
        assertEquals(1.47f, ChatbotPulsePolicy.ringScale(0.70f), 0.0001f)
        assertEquals(1.95f, ChatbotPulsePolicy.ringScale(1f), 0.0001f)

        // Base RGBA 0.95 * keyframe opacity (0.95 -> 0.35 at 70% -> 0 at 100%)
        assertEquals(0.95f * 0.95f, ChatbotPulsePolicy.ringAlpha(0f), 0.001f)
        assertEquals(0.95f * 0.35f, ChatbotPulsePolicy.ringAlpha(0.70f), 0.001f)
        assertEquals(0f, ChatbotPulsePolicy.ringAlpha(1f), 0.0001f)

        // Strict monotonic decay without discontinuity
        assertTrue(ChatbotPulsePolicy.ringAlpha(0.2f) > ChatbotPulsePolicy.ringAlpha(0.70f))
        assertTrue(ChatbotPulsePolicy.ringAlpha(0.70f) > ChatbotPulsePolicy.ringAlpha(0.85f))
        assertTrue(ChatbotPulsePolicy.ringAlpha(0.85f) > ChatbotPulsePolicy.ringAlpha(1f))
    }

    @Test
    fun `shouldAnimate pauses when dialog open AR active backgrounded or reduce motion enabled`() {
        assertTrue(
            ChatbotPulsePolicy.shouldAnimate(
                showFloatingActions = true,
                showChatbot = false,
                isArActive = false,
                isAppForeground = true,
                animatorDurationScale = 1f
            )
        )
        assertFalse(
            ChatbotPulsePolicy.shouldAnimate(
                showFloatingActions = false,
                showChatbot = false,
                isArActive = false,
                isAppForeground = true,
                animatorDurationScale = 1f
            )
        )
        assertFalse(
            ChatbotPulsePolicy.shouldAnimate(
                showFloatingActions = true,
                showChatbot = true,
                isArActive = false,
                isAppForeground = true,
                animatorDurationScale = 1f
            )
        )
        assertFalse(
            ChatbotPulsePolicy.shouldAnimate(
                showFloatingActions = true,
                showChatbot = false,
                isArActive = true,
                isAppForeground = true,
                animatorDurationScale = 1f
            )
        )
        assertFalse(
            ChatbotPulsePolicy.shouldAnimate(
                showFloatingActions = true,
                showChatbot = false,
                isArActive = false,
                isAppForeground = false,
                animatorDurationScale = 1f
            )
        )
        assertFalse(
            ChatbotPulsePolicy.shouldAnimate(
                showFloatingActions = true,
                showChatbot = false,
                isArActive = false,
                isAppForeground = true,
                animatorDurationScale = 0f
            )
        )
    }

    private fun androidColorArgb(alpha: Float, red: Float, green: Float, blue: Float): Int {
        val a = (alpha * 255f + 0.5f).toInt() shl 24
        val r = (red * 255f + 0.5f).toInt() shl 16
        val g = (green * 255f + 0.5f).toInt() shl 8
        val b = (blue * 255f + 0.5f).toInt()
        return a or r or g or b
    }
}
