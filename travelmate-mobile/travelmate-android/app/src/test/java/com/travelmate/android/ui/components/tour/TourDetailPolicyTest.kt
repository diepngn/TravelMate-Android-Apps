package com.travelmate.android.ui.components.tour

import com.travelmate.android.data.model.TourDepartureDto
import com.travelmate.android.data.model.TourDepartureSelectionPolicy
import com.travelmate.android.data.model.TourDetailDto
import com.travelmate.android.data.model.TourStaySegmentDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

import java.time.LocalDate

class TourDetailPolicyTest {

    @Test
    fun `badges compress long admin labels cleanly while preserving full names`() {
        val tour = TourDetailDto(
            id = 3L,
            tourCode = "TOUR-DLNT-4N3D",
            name = "Hành Trình Hoa & Biển",
            tourType = "MULTI_DAY_STAY",
            tourTypeLabel = "Tour nhiều ngày có lưu trú",
            categoryCode = "MULTI_STOP_JOURNEY",
            categoryName = "Liên tuyến & Nghỉ dưỡng"
        )

        val badges = TourDetailPolicy.resolveDetailBadges(tour)
        assertEquals(2, badges.size)
        assertEquals("Tour có lưu trú", badges[0].shortLabel)
        assertEquals("Tour nhiều ngày có lưu trú", badges[0].fullLabel)
        assertEquals("Liên tuyến", badges[1].shortLabel)
        assertEquals("Liên tuyến & Nghỉ dưỡng", badges[1].fullLabel)

        val dayTour = TourDetailDto(
            id = 1L,
            tourCode = "TOUR-DL1D",
            name = "Tour Đà Lạt 1 Ngày",
            tourType = "DAY_TOUR"
        )
        val dayBadges = TourDetailPolicy.resolveDetailBadges(dayTour)
        assertEquals(1, dayBadges.size)
        assertEquals("Tour trong ngày", dayBadges[0].shortLabel)
    }

    @Test
    fun `price formatter binds vnd unit with non-breaking space and date formats ddMMyyyy`() {
        assertEquals("3.290.000\u00A0đ", TourDetailPolicy.formatTourPrice(3290000.0))
        assertEquals("2.190.000\u00A0đ", TourDetailPolicy.formatTourPrice(2190000.0))
        assertEquals("0\u00A0đ", TourDetailPolicy.formatTourPrice(null))

        assertEquals("14/12/2026", TourDetailPolicy.formatDisplayDate("2026-12-14"))
        assertEquals("22/12/2026", TourDetailPolicy.formatDisplayDate("2026-12-22T05:30:00"))
        assertEquals("05:30", TourDetailPolicy.formatDepartureTime("05:30:00"))
    }

    @Test
    fun `meeting point splits place title and short address cleanly`() {
        val split = TourDetailPolicy.splitMeetingPoint("Nhà Văn Hóa Thanh Niên, Quận 1, TP.HCM")
        assertEquals("Nhà Văn Hóa Thanh Niên" to "Quận 1, TP.HCM", split)

        val single = TourDetailPolicy.splitMeetingPoint("Cổng chính Ga Sài Gòn")
        assertEquals("Cổng chính Ga Sài Gòn" to null, single)
        assertNull(TourDetailPolicy.splitMeetingPoint("  "))
    }

    @Test
    fun `stay segment resolves destination asset and itinerary strips redundant prefix and bullets`() {
        val segDalat = TourStaySegmentDto(
            id = 2L,
            segmentOrder = 1,
            title = "Chặng 1",
            destinationCity = "Đà Lạt",
            destinationSlug = "da-lat",
            nights = 2
        )
        val segNhaTrang = TourStaySegmentDto(
            id = 3L,
            segmentOrder = 2,
            title = "Chặng 2",
            destinationCity = "Nha Trang",
            destinationSlug = "nha-trang",
            nights = 1
        )

        assertEquals("/media/accommodations/demo/homestay-o-da-lat.jpg", TourDetailPolicy.resolveStaySegmentImage(segDalat))
        assertEquals("/media/destinations/demo/mientrung-nhatrang.jpg", TourDetailPolicy.resolveStaySegmentImage(segNhaTrang))

        assertEquals("01", TourDetailPolicy.formatDayNumberBadge(1))
        assertEquals("12", TourDetailPolicy.formatDayNumberBadge(12))
        assertEquals(
            "TP.HCM - Đà Lạt - Check-in Chặng 1",
            TourDetailPolicy.formatItineraryDayTitle("Ngày 1: TP.HCM - Đà Lạt - Check-in Chặng 1")
        )

        val parsed = TourDetailPolicy.parseServiceLines("• Xe du lịch;\n- Hướng dẫn viên\n* Vé tham quan")
        assertEquals(listOf("Xe du lịch", "Hướng dẫn viên", "Vé tham quan"), parsed)
        assertTrue(parsed.none { it.startsWith("•") || it.startsWith("-") || it.startsWith("*") })
    }

    @Test
    fun `admin overview keeps full content and avoids duplication`() {
        val distinct = TourDetailDto(
            id = 3L,
            tourCode = "TOUR-3",
            name = "Tour",
            tourType = "MULTI_DAY_STAY",
            shortDescription = "Đoạn ngắn.",
            description = "Mô tả chi tiết."
        )
        assertEquals("Đoạn ngắn.\n\nMô tả chi tiết.", TourDetailPolicy.buildFullAdminOverview(distinct))

        val contained = TourDetailDto(
            id = 4L,
            tourCode = "TOUR-4",
            name = "Tour",
            tourType = "DAY_TOUR",
            shortDescription = "Khám phá Đà Lạt",
            description = "Khám phá Đà Lạt trong 1 ngày cùng HDV bản địa."
        )
        assertEquals(
            "Khám phá Đà Lạt trong 1 ngày cùng HDV bản địa.",
            TourDetailPolicy.buildFullAdminOverview(contained)
        )
    }

    @Test
    fun `departure switch updates displayed price and rejects unbookable departures`() {
        val today = LocalDate.now()
        val dep1 = TourDepartureDto(
            id = 7L,
            departureCode = "DEP-1",
            departureDate = today.plusDays(10).toString(),
            adultPrice = 3290000.0,
            remainingSlots = 20,
            status = "OPEN",
            bookable = true,
            availabilityCode = "BOOKABLE"
        )
        val dep2 = TourDepartureDto(
            id = 8L,
            departureCode = "DEP-2",
            departureDate = today.plusDays(18).toString(),
            adultPrice = 3550000.0,
            remainingSlots = 20,
            status = "OPEN",
            bookable = true,
            availabilityCode = "BOOKABLE"
        )
        val soldOut = TourDepartureDto(
            id = 9L,
            departureCode = "DEP-3",
            departureDate = today.plusDays(24).toString(),
            adultPrice = 2990000.0,
            remainingSlots = 0,
            status = "OPEN",
            bookable = false,
            availabilityCode = "SOLD_OUT"
        )

        assertEquals(7L, TourDepartureSelectionPolicy.pickDefaultBookableDepartureId(listOf(soldOut, dep1, dep2)))
        assertEquals("3.290.000\u00A0đ", TourDetailPolicy.formatTourPrice(dep1.adultPrice))
        assertEquals("3.550.000\u00A0đ", TourDetailPolicy.formatTourPrice(dep2.adultPrice))
        assertFalse(TourDepartureSelectionPolicy.isDepartureBookableLocally(soldOut))
    }
}
