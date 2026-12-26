package com.travelmate.android.ui.components.home

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

enum class HomeServiceCategory(
    val typeCode: String,
    val label: String
) {
    HOTEL("HOTEL", "Khách sạn"),
    VILLA("VILLA", "Villa"),
    HOMESTAY("HOMESTAY", "Homestay"),
    RESORT("RESORT", "Resort"),
    TOUR("TOUR", "Tour");

    val isTour: Boolean get() = this == TOUR
}

/**
 * Quy tắc độ tuổi và giới hạn số lượng đồng bộ trực tiếp với Web TravelMate
 * (`templates/user/index.html` và `travelmate-web/src/pages/HomePage.jsx`):
 * - Người lớn: Từ 16 tuổi trở lên (mặc định 2, min 1, max 20)
 * - Trẻ em: Dưới 16 tuổi (0-15 tuổi, gộp trẻ em & em bé là 1; mặc định 0, min 0, max 10)
 * - Số phòng: mặc định 1 (min 1, max 10)
 */
object HomeGuestPolicy {
    const val ADULT_AGE_DESC = "Từ 16 tuổi"
    const val CHILD_AGE_DESC = "Dưới 16 tuổi"
    const val MIN_ADULTS = 1
    const val MAX_ADULTS = 20
    const val DEFAULT_ADULTS = 2

    const val MIN_CHILDREN = 0
    const val MAX_CHILDREN = 10
    const val DEFAULT_CHILDREN = 0

    const val MIN_ROOMS = 1
    const val MAX_ROOMS = 10
    const val DEFAULT_ROOMS = 1

    fun clampAdults(value: Int): Int = value.coerceIn(MIN_ADULTS, MAX_ADULTS)
    fun clampChildren(value: Int): Int = value.coerceIn(MIN_CHILDREN, MAX_CHILDREN)
    fun clampRooms(value: Int): Int = value.coerceIn(MIN_ROOMS, MAX_ROOMS)

    fun summaryRoomLine(rooms: Int): String = "${clampRooms(rooms)} phòng"

    fun summaryGuestLine(adults: Int, children: Int): String =
        "${clampAdults(adults)} người lớn, ${clampChildren(children)} trẻ em"

    fun normalizedChildAges(children: Int, currentAges: List<Int>): List<Int> {
        val safeCount = clampChildren(children)
        if (safeCount == 0) return emptyList()
        return List(safeCount) { idx ->
            (currentAges.getOrNull(idx) ?: 6).coerceIn(0, 15)
        }
    }
}

data class HomeSearchCriteria(
    val category: HomeServiceCategory = HomeServiceCategory.HOTEL,
    val keyword: String = "",
    val checkIn: LocalDate = LocalDate.now(),
    val checkOut: LocalDate = LocalDate.now().plusDays(1),
    val rooms: Int = HomeGuestPolicy.DEFAULT_ROOMS,
    val adults: Int = HomeGuestPolicy.DEFAULT_ADULTS,
    val children: Int = HomeGuestPolicy.DEFAULT_CHILDREN,
    val childAges: List<Int> = emptyList()
) {
    val nights: Long
        get() = ChronoUnit.DAYS.between(checkIn, checkOut).coerceAtLeast(1L)
}

object HomeDateRangeLogic {

    fun normalizeRange(
        start: LocalDate,
        end: LocalDate,
        today: LocalDate = LocalDate.now()
    ): Pair<LocalDate, LocalDate> {
        val safeStart = if (start.isBefore(today)) today else start
        val safeEnd = if (!end.isAfter(safeStart)) safeStart.plusDays(1) else end
        return safeStart to safeEnd
    }

    /**
     * Quy tắc chọn khoảng ngày trong bottom sheet:
     * - Bỏ qua ngày quá khứ (< today).
     * - Nếu đang có đủ (start, end) hoàn chỉnh, tap tiếp sẽ bắt đầu chọn lại (tappedDate, null).
     * - Nếu mới có start (end == null):
     *   + Nếu tappedDate > start -> hoàn thành khoảng (start, tappedDate).
     *   + Nếu tappedDate <= start -> coi tappedDate là ngày nhận phòng mới (tappedDate, null).
     */
    fun applyDateTap(
        currentStart: LocalDate?,
        currentEnd: LocalDate?,
        tappedDate: LocalDate,
        today: LocalDate = LocalDate.now()
    ): Pair<LocalDate, LocalDate?> {
        if (tappedDate.isBefore(today)) {
            val fallbackStart = currentStart?.takeUnless { it.isBefore(today) } ?: today
            return fallbackStart to currentEnd?.takeIf { it.isAfter(fallbackStart) }
        }
        if (currentStart == null || currentEnd != null) {
            return tappedDate to null
        }
        return if (tappedDate.isAfter(currentStart)) {
            currentStart to tappedDate
        } else {
            tappedDate to null
        }
    }

    fun calculateNights(start: LocalDate?, end: LocalDate?): Long {
        if (start == null || end == null || !end.isAfter(start)) return 0L
        return ChronoUnit.DAYS.between(start, end)
    }

    fun formatVietnameseDayOfWeek(date: LocalDate): String = when (date.dayOfWeek) {
        DayOfWeek.MONDAY -> "Thứ 2"
        DayOfWeek.TUESDAY -> "Thứ 3"
        DayOfWeek.WEDNESDAY -> "Thứ 4"
        DayOfWeek.THURSDAY -> "Thứ 5"
        DayOfWeek.FRIDAY -> "Thứ 6"
        DayOfWeek.SATURDAY -> "Thứ 7"
        DayOfWeek.SUNDAY -> "Chủ nhật"
    }

    fun formatShortWeekdayCode(date: LocalDate): String = when (date.dayOfWeek) {
        DayOfWeek.MONDAY -> "T2"
        DayOfWeek.TUESDAY -> "T3"
        DayOfWeek.WEDNESDAY -> "T4"
        DayOfWeek.THURSDAY -> "T5"
        DayOfWeek.FRIDAY -> "T6"
        DayOfWeek.SATURDAY -> "T7"
        DayOfWeek.SUNDAY -> "CN"
    }

    fun formatCardDate(date: LocalDate): String =
        "%02d-%02d-%04d".format(date.dayOfMonth, date.monthValue, date.year)

    fun formatShortSheetDate(date: LocalDate): String =
        "${formatShortWeekdayCode(date)}, %02d/%02d".format(date.dayOfMonth, date.monthValue)

    fun formatMonthHeader(month: YearMonth): String =
        "Tháng ${month.monthValue} ${month.year}"

    /**
     * Trả về danh sách 7*N ô cho lịch tháng theo chuẩn Thứ 2 -> Chủ nhật.
     */
    fun buildMonthCells(month: YearMonth): List<LocalDate?> {
        val firstDay = month.atDay(1)
        val leadingEmpty = firstDay.dayOfWeek.value - 1 // MONDAY=1 -> 0, SUNDAY=7 -> 6
        val daysInMonth = month.lengthOfMonth()
        val cells = ArrayList<LocalDate?>(leadingEmpty + daysInMonth + 6)
        repeat(leadingEmpty) { cells.add(null) }
        for (day in 1..daysInMonth) {
            cells.add(month.atDay(day))
        }
        while (cells.size % 7 != 0) {
            cells.add(null)
        }
        return cells
    }
}
