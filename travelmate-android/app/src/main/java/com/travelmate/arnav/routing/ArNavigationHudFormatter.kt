package com.travelmate.arnav.routing

import com.travelmate.arnav.domain.model.NavManeuver
import com.travelmate.arnav.domain.model.RouteStep
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Thông tin hiển thị ngắn gọn cho thẻ gợi ý khúc rẽ kế tiếp ("Sau đó ...").
 */
data class NextTurnBadgeSpec(
    val maneuver: NavManeuver,
    val distanceText: String? = null,
    val streetName: String? = null
)

/**
 * Định dạng HUD dẫn đường AR tối giản (kiểu bản đồ Turn-by-Turn):
 *  - Chỉ giữ hướng đi / tên đường đang đi hoặc sắp rẽ vào
 *  - Khoảng cách: dưới 1 km hiển thị "m", từ 1 km trở lên hiển thị "km"
 *  - Thời gian: "X phút" hoặc "X giờ Y phút"
 */
object ArNavigationHudFormatter {

    fun formatRemainingDistance(meters: Double): String {
        if (!meters.isFinite()) return "0 m"
        val roundedMeters = meters.roundToInt().coerceAtLeast(0)
        if (roundedMeters < 1000) {
            return "$roundedMeters m"
        }
        val tenthsKm = ((roundedMeters / 1000.0) * 10.0).roundToInt()
        return if (tenthsKm % 10 == 0 || tenthsKm >= 100) {
            "${tenthsKm / 10} km"
        } else {
            String.format(Locale.US, "%.1f km", tenthsKm / 10.0)
        }
    }

    fun formatRemainingDuration(seconds: Int, hasArrived: Boolean): String {
        if (hasArrived) return "Đã đến"
        val totalMinutes = ((seconds.coerceAtLeast(0) + 59) / 60).coerceAtLeast(1)
        if (totalMinutes < 60) {
            return "$totalMinutes phút"
        }
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return if (minutes == 0) "$hours giờ" else "$hours giờ $minutes phút"
    }

    fun extractStreet(step: RouteStep?): String? {
        if (step == null) return null
        val direct = step.streetName?.trim()?.takeIf { it.isNotBlank() && it != "-" }
        if (direct != null) return direct
        return extractStreetFromInstruction(step.instruction)
    }

    fun formatPrimaryTurnBanner(
        step: RouteStep?,
        isWrongWay: Boolean,
        hasArrived: Boolean,
        destinationName: String
    ): String {
        if (hasArrived) return "Đã đến $destinationName"
        if (isWrongWay) return "Quay đầu lại"
        if (step == null) return "Đi thẳng"

        val street = extractStreet(step)
        val raw = step.instruction.trim()
        val rawLower = raw.lowercase(Locale.ROOT)

        return when (step.maneuver) {
            NavManeuver.DEPART, NavManeuver.STRAIGHT -> when {
                street != null -> "Về hướng $street"
                step.maneuver == NavManeuver.DEPART -> {
                    extractCardinalVi(rawLower)?.let { "Về hướng $it" } ?: "Đi thẳng"
                }
                else -> "Đi thẳng"
            }
            NavManeuver.TURN_LEFT -> street?.let { "Rẽ trái vào $it" } ?: "Rẽ trái"
            NavManeuver.TURN_RIGHT -> street?.let { "Rẽ phải vào $it" } ?: "Rẽ phải"
            NavManeuver.SLIGHT_LEFT, NavManeuver.KEEP_LEFT -> street?.let { "Chếch trái vào $it" } ?: "Chếch trái"
            NavManeuver.SLIGHT_RIGHT, NavManeuver.KEEP_RIGHT -> street?.let { "Chếch phải vào $it" } ?: "Chếch phải"
            NavManeuver.SHARP_LEFT -> street?.let { "Quẹo trái vào $it" } ?: "Quẹo trái"
            NavManeuver.SHARP_RIGHT -> street?.let { "Quẹo phải vào $it" } ?: "Quẹo phải"
            NavManeuver.U_TURN -> street?.let { "Quay đầu trên $it" } ?: "Quay đầu"
            NavManeuver.ROUNDABOUT -> street?.let { "Vào vòng xoay $it" } ?: "Vào vòng xoay"
            NavManeuver.ARRIVE -> "Đến $destinationName"
            NavManeuver.UNKNOWN -> when {
                street != null -> "Về hướng $street"
                raw.isNotBlank() && !looksEnglish(rawLower) -> raw
                else -> "Đi thẳng"
            }
        }
    }

    fun buildNextTurnBadge(
        nextStep: RouteStep?,
        distanceToManeuverMeters: Double?,
        hasArrived: Boolean,
        isWrongWay: Boolean
    ): NextTurnBadgeSpec? {
        if (hasArrived || isWrongWay || nextStep == null) return null
        if (nextStep.maneuver == NavManeuver.ARRIVE || nextStep.maneuver == NavManeuver.DEPART) return null
        val distText = distanceToManeuverMeters
            ?.takeIf { it.isFinite() && it >= 1.0 }
            ?.let(::formatRemainingDistance)
        return NextTurnBadgeSpec(
            maneuver = nextStep.maneuver,
            distanceText = distText,
            streetName = extractStreet(nextStep)
        )
    }

    internal fun extractStreetFromInstruction(rawInstruction: String?): String? {
        val raw = rawInstruction?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val stripped = raw
            .replace(Regex(",\\s*(on the left|on the right|bên trái|bên phải).*$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+toward\\s+.*$", RegexOption.IGNORE_CASE), "")
            .trim()
        val markers = listOf(" onto ", " on ", " vào ", " trên ")
        val lower = stripped.lowercase(Locale.ROOT)
        for (marker in markers) {
            val idx = lower.indexOf(marker)
            if (idx >= 0) {
                val tail = stripped.substring(idx + marker.length).trim()
                if (tail.isNotBlank() && tail != "-" && !isGenericDestinationText(tail)) {
                    return tail
                }
            }
        }
        return null
    }

    private fun isGenericDestinationText(text: String): Boolean {
        val lower = text.lowercase(Locale.ROOT)
        return lower == "your destination" || lower == "destination" || lower == "điểm đến"
    }

    private fun extractCardinalVi(lower: String): String? = when {
        lower.contains("northeast") || lower.contains("đông bắc") -> "Đông Bắc"
        lower.contains("northwest") || lower.contains("tây bắc") -> "Tây Bắc"
        lower.contains("southeast") || lower.contains("đông nam") -> "Đông Nam"
        lower.contains("southwest") || lower.contains("tây nam") -> "Tây Nam"
        lower.contains("north") || lower.contains("hướng bắc") -> "Bắc"
        lower.contains("south") || lower.contains("hướng nam") -> "Nam"
        lower.contains("east") || lower.contains("hướng đông") -> "Đông"
        lower.contains("west") || lower.contains("hướng tây") -> "Tây"
        else -> null
    }

    private fun looksEnglish(lower: String): Boolean =
        lower.startsWith("head ") || lower.startsWith("turn ") ||
            lower.startsWith("keep ") || lower.startsWith("enter ") ||
            lower.startsWith("exit ") || lower.startsWith("make a ") ||
            lower.startsWith("arrive ") || lower.startsWith("continue ")
}
