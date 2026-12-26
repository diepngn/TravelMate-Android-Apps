package com.travelmate.android.ui.components

import androidx.compose.ui.graphics.Color

/**
 * Đặc tả kỹ thuật cho hiệu ứng sóng tròn đồng tâm của nút Chatbox AI.
 *
 * Đối chiếu trực tiếp từ Customer Web (`style.css`: `.ai-ring`, `@keyframes aiPulseRing`):
 * - Màu sắc vòng tròn: `rgba(0, 17, 253, 0.95)` -> `#0011FD`, alpha nền `0.95f`
 * - Số lượng vòng tròn: `3`
 * - Độ dày đường viền: `2.dp` (`2px`)
 * - Thời gian mỗi chu kỳ: `2400ms` (`2.4s`), Easing: `Linear`
 * - Độ trễ giữa các vòng: `800ms` (`0s`, `0.8s`, `1.6s`)
 * - Tỷ lệ phóng to: `0.35f -> 1.95f`
 * - Độ trong suốt theo keyframe: `0% -> 0.95`, `70% -> 0.35`, `100% -> 0.0`
 */
object ChatbotPulsePolicy {
    const val RING_COUNT = 3
    const val DURATION_MS = 2400
    const val PHASE_OFFSET_MS = 800
    const val STROKE_WIDTH_DP = 2f
    const val MIN_SCALE = 0.35f
    const val MAX_SCALE = 1.95f
    const val BASE_ALPHA = 0.95f
    val RingColor = Color(0xFF0011FD)

    /**
     * Tính pha `[0f, 1f)` cho vòng thứ [ringIndex] từ một biến tiến độ chung [masterProgress].
     */
    fun ringPhase(masterProgress: Float, ringIndex: Int): Float {
        val normalizedMaster = ((masterProgress % 1f) + 1f) % 1f
        val offsetFraction = ((ringIndex % RING_COUNT) + RING_COUNT) % RING_COUNT / RING_COUNT.toFloat()
        return (normalizedMaster + offsetFraction) % 1f
    }

    /**
     * Tỷ lệ bán kính của vòng tròn ở pha [phase] (`0f..1f`), tăng tuyến tính `0.35f -> 1.95f`.
     */
    fun ringScale(phase: Float): Float {
        val p = phase.coerceIn(0f, 1f)
        return MIN_SCALE + (MAX_SCALE - MIN_SCALE) * p
    }

    /**
     * Độ trong suốt hiệu dụng của vòng tròn ở pha [phase], kết hợp màu nền `0.95f`
     * và keyframe Web (`0% -> 0.95`, `70% -> 0.35`, `100% -> 0.0`).
     */
    fun ringAlpha(phase: Float): Float {
        val p = phase.coerceIn(0f, 1f)
        val keyframeOpacity = if (p <= 0.70f) {
            0.95f - (0.95f - 0.35f) * (p / 0.70f)
        } else {
            0.35f * (1f - (p - 0.70f) / 0.30f)
        }
        return (BASE_ALPHA * keyframeOpacity).coerceIn(0f, 1f)
    }

    /**
     * Chỉ cho phép chạy infinite transition khi nút đang hiển thị, ứng dụng đang foreground,
     * không mở hộp thoại Chatbox, không mở camera AR Navigation và thiết bị không tắt animation.
     */
    fun shouldAnimate(
        showFloatingActions: Boolean,
        showChatbot: Boolean,
        isArActive: Boolean,
        isAppForeground: Boolean,
        animatorDurationScale: Float
    ): Boolean {
        return showFloatingActions &&
            !showChatbot &&
            !isArActive &&
            isAppForeground &&
            animatorDurationScale > 0f
    }
}
