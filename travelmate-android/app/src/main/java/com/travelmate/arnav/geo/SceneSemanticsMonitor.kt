package com.travelmate.arnav.geo

import com.google.ar.core.Config
import com.google.ar.core.Frame
import com.google.ar.core.SemanticLabel
import com.google.ar.core.Session

enum class SafetyAlertLevel {
    NONE,
    LOOK_DOWN_TO_ROAD,
    TRAFFIC_CAUTION
}

data class SceneSafetyHint(
    val level: SafetyAlertLevel = SafetyAlertLevel.NONE,
    val message: String? = null,
    val semanticsSupported: Boolean = false
)

/**
 * Đánh giá ngữ cảnh mặt đường/bầu trời/xe cộ từ ARCore Scene Semantics (pure Kotlin, JVM unit testable),
 * không gọi bất kỳ API LLM ngoài nào cho từng khung hình.
 */
object SceneSemanticsEvaluator {

    const val SKY_TOO_HIGH_THRESHOLD = 0.65f
    const val VEHICLE_CAUTION_THRESHOLD = 0.22f
    const val ROAD_CAUTION_THRESHOLD = 0.45f

    fun evaluate(
        skyFraction: Float,
        roadFraction: Float,
        sidewalkFraction: Float,
        vehicleFraction: Float,
        semanticsSupported: Boolean
    ): SceneSafetyHint {
        if (!semanticsSupported) {
            return SceneSafetyHint(level = SafetyAlertLevel.NONE, message = null, semanticsSupported = false)
        }

        return when {
            vehicleFraction >= VEHICLE_CAUTION_THRESHOLD ||
                (roadFraction >= ROAD_CAUTION_THRESHOLD && sidewalkFraction < 0.12f) ->
                SceneSafetyHint(
                    level = SafetyAlertLevel.TRAFFIC_CAUTION,
                    message = "Chú ý phương tiện & quan sát giao thông thực tế quanh lòng đường.",
                    semanticsSupported = true
                )
            skyFraction >= SKY_TOO_HIGH_THRESHOLD ->
                SceneSafetyHint(
                    level = SafetyAlertLevel.LOOK_DOWN_TO_ROAD,
                    message = "Hướng nhẹ camera xuống mặt đường để mũi tên 3D bám đất ổn định.",
                    semanticsSupported = true
                )
            else ->
                SceneSafetyHint(
                    level = SafetyAlertLevel.NONE,
                    message = null,
                    semanticsSupported = true
                )
        }
    }
}

/**
 * Lấy tỉ lệ nhãn ngữ nghĩa nhẹ từ ARCore (chỉ cập nhật mỗi 500ms để tiết kiệm CPU/pin).
 */
class SceneSemanticsTracker(
    private val sampleIntervalMs: Long = 500L
) {
    @Volatile
    var semanticsSupported: Boolean = false
        private set

    private var lastSampledAtMs: Long = 0L
    private var lastHint: SceneSafetyHint = SceneSafetyHint()

    fun tryEnable(session: Session, config: Config): Boolean {
        val supported = runCatching {
            session.isSemanticModeSupported(Config.SemanticMode.ENABLED)
        }.getOrDefault(false)
        semanticsSupported = supported
        if (supported) {
            config.semanticMode = Config.SemanticMode.ENABLED
        }
        return supported
    }

    fun disableOnFallback() {
        semanticsSupported = false
        lastHint = SceneSafetyHint(semanticsSupported = false)
    }

    fun updateIfDue(frame: Frame, nowMs: Long = System.currentTimeMillis()): SceneSafetyHint {
        if (!semanticsSupported) return lastHint
        if (nowMs - lastSampledAtMs < sampleIntervalMs) return lastHint
        lastSampledAtMs = nowMs

        val updated = runCatching {
            val sky = frame.getSemanticLabelFraction(SemanticLabel.SKY)
            val road = frame.getSemanticLabelFraction(SemanticLabel.ROAD)
            val sidewalk = frame.getSemanticLabelFraction(SemanticLabel.SIDEWALK)
            val vehicle = frame.getSemanticLabelFraction(SemanticLabel.VEHICLE)
            SceneSemanticsEvaluator.evaluate(
                skyFraction = sky,
                roadFraction = road,
                sidewalkFraction = sidewalk,
                vehicleFraction = vehicle,
                semanticsSupported = true
            )
        }.getOrDefault(lastHint)

        lastHint = updated
        return updated
    }
}
