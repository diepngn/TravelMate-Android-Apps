package com.travelmate.android.ui.components.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class HomeSearchStateTest {

    @Test
    fun `default criteria uses today to tomorrow, 1 night, 1 room, 2 adults, 0 children`() {
        val today = LocalDate.of(2026, 12, 12)
        val criteria = HomeSearchCriteria(checkIn = today, checkOut = today.plusDays(1))
        assertEquals(HomeServiceCategory.HOTEL, criteria.category)
        assertEquals(1L, criteria.nights)
        assertEquals(1, criteria.rooms)
        assertEquals(2, criteria.adults)
        assertEquals(0, criteria.children)
        assertEquals("1 phòng", HomeGuestPolicy.summaryRoomLine(criteria.rooms))
        assertEquals("2 người lớn, 0 trẻ em", HomeGuestPolicy.summaryGuestLine(criteria.adults, criteria.children))
    }

    @Test
    fun `service categories match 5 required tabs in order`() {
        assertEquals(
            listOf("Khách sạn", "Villa", "Homestay", "Resort", "Tour"),
            HomeServiceCategory.entries.map { it.label }
        )
    }

    @Test
    fun `guest age labels and clamping match TravelMate Web policy`() {
        assertEquals("Từ 16 tuổi", HomeGuestPolicy.ADULT_AGE_DESC)
        assertEquals("Dưới 16 tuổi (0–15 tuổi)", HomeGuestPolicy.CHILD_AGE_DESC)
        assertEquals(1, HomeGuestPolicy.clampAdults(0))
        assertEquals(20, HomeGuestPolicy.clampAdults(30))
        assertEquals(0, HomeGuestPolicy.clampChildren(-1))
        assertEquals(10, HomeGuestPolicy.clampChildren(99))
        assertEquals(1, HomeGuestPolicy.clampRooms(0))
        assertEquals(10, HomeGuestPolicy.clampRooms(25))
    }

    @Test
    fun `date tap state machine selects range and handles checkout before checkin cleanly`() {
        val today = LocalDate.of(2026, 12, 12)
        val d12 = LocalDate.of(2026, 12, 12)
        val d13 = LocalDate.of(2026, 12, 13)
        val d15 = LocalDate.of(2026, 12, 15)
        val d20 = LocalDate.of(2026, 12, 20)
        val past = LocalDate.of(2026, 12, 10)

        // Đang có sẵn (12, 13): bấm 15 -> bắt đầu chọn mới (15, null)
        val step1 = HomeDateRangeLogic.applyDateTap(d12, d13, d15, today)
        assertEquals(d15, step1.first)
        assertNull(step1.second)

        // Đang đợi trả phòng từ 15: bấm 13 (trước 15) -> đặt lại ngày nhận phòng mới là 13
        val step2 = HomeDateRangeLogic.applyDateTap(step1.first, step1.second, d13, today)
        assertEquals(d13, step2.first)
        assertNull(step2.second)

        // Tiếp tục bấm 20 -> hoàn thành khoảng 13..20 = 7 đêm
        val step3 = HomeDateRangeLogic.applyDateTap(step2.first, step2.second, d20, today)
        assertEquals(d13, step3.first)
        assertEquals(d20, step3.second)
        assertEquals(7L, HomeDateRangeLogic.calculateNights(step3.first, step3.second))

        // Bấm ngày quá khứ -> bị bỏ qua
        val ignored = HomeDateRangeLogic.applyDateTap(d13, d20, past, today)
        assertEquals(d13, ignored.first)
        assertEquals(d20, ignored.second)
    }

    @Test
    fun `december 2026 calendar grid aligns Monday-first and formats titles`() {
        val dec2026 = YearMonth.of(2026, 12)
        val cells = HomeDateRangeLogic.buildMonthCells(dec2026)
        assertEquals(35, cells.size)
        assertNull(cells[0]) // Thứ 2 trống vì 01/12/2026 là Thứ 3
        assertEquals(LocalDate.of(2026, 12, 1), cells[1])
        assertEquals(LocalDate.of(2026, 12, 31), cells[31])
        assertEquals("Tháng 12 2026", HomeDateRangeLogic.formatMonthHeader(dec2026))
        assertEquals("T7, 12/12", HomeDateRangeLogic.formatShortSheetDate(LocalDate.of(2026, 12, 12)))
        assertEquals("12-12-2026", HomeDateRangeLogic.formatCardDate(LocalDate.of(2026, 12, 12)))
        assertEquals("Thứ 7", HomeDateRangeLogic.formatVietnameseDayOfWeek(LocalDate.of(2026, 12, 12)))
    }
}
