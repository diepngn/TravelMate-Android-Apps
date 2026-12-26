package com.travelmate.android.data.model

import com.google.gson.JsonParser
import retrofit2.HttpException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Quy tắc nhất quán cho lịch khởi hành Tour trên Customer Android App,
 * đồng bộ theo múi giờ Việt Nam (Asia/Ho_Chi_Minh) và cờ `bookable` / `availabilityCode` từ Backend.
 */
object TourDepartureSelectionPolicy {

    val VIETNAM_ZONE: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")

    fun resolveDeadline(dep: TourDepartureDto): LocalDateTime? {
        val rawDeadline = dep.bookingDeadline?.trim()
        if (!rawDeadline.isNullOrBlank()) {
            runCatching { return LocalDateTime.parse(rawDeadline) }
        }
        val dateStr = dep.departureDate.trim()
        if (dateStr.isBlank()) return null
        val depDate = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: return null
        val timeParsed = parseDepartureTime(dep.departureTime)
        return LocalDateTime.of(depDate, timeParsed)
    }

    fun evaluateCode(
        dep: TourDepartureDto,
        requiredGuests: Int = 1,
        nowEpochMillis: Long = System.currentTimeMillis()
    ): String {
        val serverCode = dep.availabilityCode?.trim()?.uppercase()
        if (serverCode != null && serverCode != "BOOKABLE") {
            return serverCode
        }
        if (!dep.bookable) {
            return serverCode ?: when {
                dep.status == "CANCELLED" -> "CANCELLED"
                dep.status == "CLOSED" -> "CLOSED"
                dep.status == "FULL" || dep.remainingSlots <= 0 -> "SOLD_OUT"
                else -> "CLOSED"
            }
        }
        if (dep.status == "CANCELLED") return "CANCELLED"

        val now = LocalDateTime.ofInstant(Instant.ofEpochMilli(nowEpochMillis), VIETNAM_ZONE)
        val today = now.toLocalDate()
        val depDate = runCatching { LocalDate.parse(dep.departureDate.trim()) }.getOrNull()
        val retDate = dep.returnDate?.trim()?.takeIf { it.isNotBlank() }?.let {
            runCatching { LocalDate.parse(it) }.getOrNull()
        }
        if (depDate == null || depDate.isBefore(today) || (retDate != null && retDate.isBefore(today))) {
            return "ENDED"
        }

        val deadline = resolveDeadline(dep)
        if (deadline != null && !now.isBefore(deadline)) {
            return "BOOKING_DEADLINE_PASSED"
        }

        if (dep.status == "CLOSED") return "CLOSED"
        if (dep.status != "OPEN" || dep.remainingSlots <= 0) return "SOLD_OUT"
        if (dep.remainingSlots < requiredGuests.coerceAtLeast(1)) return "INSUFFICIENT_SLOTS"
        return "BOOKABLE"
    }

    fun isDepartureBookableLocally(
        dep: TourDepartureDto,
        requiredGuests: Int = 1,
        nowEpochMillis: Long = System.currentTimeMillis()
    ): Boolean = evaluateCode(dep, requiredGuests, nowEpochMillis) == "BOOKABLE"

    fun filterBookableDepartures(
        departures: List<TourDepartureDto>,
        requiredGuests: Int = 1,
        nowEpochMillis: Long = System.currentTimeMillis()
    ): List<TourDepartureDto> = departures.filter {
        isDepartureBookableLocally(it, requiredGuests, nowEpochMillis)
    }

    fun pickDefaultBookableDepartureId(
        departures: List<TourDepartureDto>,
        preferredDepartureId: Long? = null,
        requiredGuests: Int = 1,
        nowEpochMillis: Long = System.currentTimeMillis()
    ): Long? {
        val bookableList = filterBookableDepartures(departures, requiredGuests, nowEpochMillis)
        if (preferredDepartureId != null) {
            bookableList.firstOrNull { it.id == preferredDepartureId }?.let { return it.id }
        }
        return bookableList.firstOrNull()?.id
    }

    fun availabilityBadgeText(
        dep: TourDepartureDto,
        requiredGuests: Int = 1,
        nowEpochMillis: Long = System.currentTimeMillis()
    ): Pair<String, Boolean> {
        return when (val code = evaluateCode(dep, requiredGuests, nowEpochMillis)) {
            "BOOKABLE" -> "Còn ${dep.remainingSlots} suất" to true
            "ENDED" -> "Đã kết thúc" to false
            "BOOKING_DEADLINE_PASSED" -> "Hết hạn nhận đặt" to false
            "CANCELLED" -> "Đã hủy" to false
            "CLOSED" -> "Đã đóng bán" to false
            "SOLD_OUT" -> "Hết suất" to false
            "INSUFFICIENT_SLOTS" -> "Chỉ còn ${dep.remainingSlots} suất" to false
            else -> (dep.statusLabel ?: code) to false
        }
    }

    fun extractApiErrorMessage(err: Throwable, fallback: String): String {
        if (err is HttpException) {
            val rawBody = runCatching { err.response()?.errorBody()?.string() }.getOrNull()
            if (!rawBody.isNullOrBlank()) {
                val parsed = runCatching {
                    val obj = JsonParser.parseString(rawBody).asJsonObject
                    if (obj.has("message") && !obj.get("message").isJsonNull) {
                        obj.get("message").asString
                    } else null
                }.getOrNull()
                if (!parsed.isNullOrBlank()) return parsed
            }
        }
        return err.message?.takeIf { it.isNotBlank() } ?: fallback
    }

    private fun parseDepartureTime(raw: String?): LocalTime {
        val clean = raw?.trim().orEmpty()
        if (clean.isNotBlank()) {
            for (pattern in listOf("HH:mm", "H:mm")) {
                runCatching {
                    return LocalTime.parse(clean, DateTimeFormatter.ofPattern(pattern))
                }
            }
        }
        return LocalTime.of(7, 30)
    }
}
