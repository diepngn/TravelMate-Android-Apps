package com.travelmate.android.ui.components.home

import com.travelmate.android.data.model.TourSummaryDto
import com.travelmate.android.data.model.VoucherDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeFeedPolicyTest {

    @Test
    fun `concise tour title strips long subtitle and normalizes days-nights`() {
        assertEquals(
            "Đà Lạt – Nha Trang 4N3Đ",
            HomeFeedPolicy.formatConciseTourTitle("Hành Trình Hoa & Biển: Đà Lạt – Nha Trang 4 Ngày 3 Đêm")
        )
        assertEquals(
            "Tour Đà Lạt Trong Ngày",
            HomeFeedPolicy.formatConciseTourTitle("Tour Đà Lạt Trong Ngày: Săn Mây, Thác Datanla & Đường Hầm Điêu Khắc")
        )
        assertEquals(
            "Tour Đà Lạt 3N2Đ",
            HomeFeedPolicy.formatConciseTourTitle("Tour Đà Lạt 3 Ngày 2 Đêm: Cao Nguyên Hoa & Nghỉ Dưỡng Trung Tâm")
        )
        assertEquals(
            "Combo Tour & Resort Phú Quốc 3N2Đ",
            HomeFeedPolicy.formatConciseTourTitle("Combo Tour & Resort Phú Quốc 3N2Đ: Cano 4 Đảo & Sunset Town")
        )
    }

    @Test
    fun `tour cover path prefers backend url and falls back by destination or type`() {
        val withThumb = TourSummaryDto(
            id = 1L,
            tourCode = "T1",
            name = "Tour Đà Lạt",
            tourType = "DAY_TOUR",
            thumbnailUrl = "/media/destinations/demo/mientrung-nhatrang.jpg"
        )
        assertEquals("/media/destinations/demo/mientrung-nhatrang.jpg", HomeFeedPolicy.resolveTourCoverPath(withThumb))

        val noImgCombo = TourSummaryDto(
            id = 2L,
            tourCode = "T2",
            name = "Combo Phú Quốc",
            tourType = "COMBO_TOUR_STAY",
            thumbnailUrl = null
        )
        assertEquals("/media/accommodations/demo/resort.jpg", HomeFeedPolicy.resolveTourCoverPath(noImgCombo))

        val noImgSapa = TourSummaryDto(
            id = 3L,
            tourCode = "T3",
            name = "Khám phá Sapa",
            tourType = "MULTI_DAY_STAY",
            thumbnailUrl = ""
        )
        assertEquals("/media/destinations/demo/mienbac-sapa.jpg", HomeFeedPolicy.resolveTourCoverPath(noImgSapa))
    }

    @Test
    fun `tour meta, badges and vnd compact formatting stay short and readable`() {
        val multi = TourSummaryDto(
            id = 3L,
            tourCode = "TOUR-DLNT",
            name = "Đà Lạt – Nha Trang",
            tourType = "MULTI_DAY_STAY",
            days = 4,
            nights = 3,
            totalRemainingSlots = 40,
            startingAdultPrice = 3290000.0
        )
        assertEquals("Tour nhiều ngày", HomeFeedPolicy.resolveTourBadgeText(multi))
        assertEquals("4N3Đ • Còn 40 chỗ", HomeFeedPolicy.formatConciseTourMeta(multi))
        assertEquals("3.290.000đ", HomeFeedPolicy.formatVndCompact(multi.startingAdultPrice))
        assertEquals("4.9", HomeFeedPolicy.formatTourRating(4.9))

        val day = TourSummaryDto(
            id = 1L,
            tourCode = "TOUR-DL1D",
            name = "Đà Lạt 1 ngày",
            tourType = "DAY_TOUR",
            days = 1,
            nights = 0,
            totalRemainingSlots = 34,
            startingAdultPrice = 650000.0
        )
        assertEquals("Tour trong ngày", HomeFeedPolicy.resolveTourBadgeText(day))
        assertEquals("1 ngày • Còn 34 chỗ", HomeFeedPolicy.formatConciseTourMeta(day))
        assertEquals("650.000đ", HomeFeedPolicy.formatVndCompact(day.startingAdultPrice))
    }

    @Test
    fun `voucher summaries format concise title, badge, cap and expiry`() {
        val combo = VoucherDto(
            id = 281L,
            code = "COMBO15",
            name = "Ưu đãi Combo Tour & Lưu Trú -15%",
            description = "Giảm 15% (tối đa 500.000đ) cho gói Combo Tour & Khách sạn/Resort TravelMate.",
            discountType = "PERCENT",
            discountValue = 15.0,
            maxDiscountAmount = 500000.0,
            minOrderAmount = 1500000.0,
            startDate = "2026-12-03",
            endDate = "2027-12-04"
        )
        assertEquals("Combo Tour & Lưu Trú", HomeFeedPolicy.formatConciseVoucherTitle(combo))
        assertEquals("-15%", HomeFeedPolicy.formatVoucherBadgeLabel(combo))
        assertEquals("Giảm 15% • tối đa 500.000đ", HomeFeedPolicy.formatVoucherDiscountSummary(combo))
        assertEquals("HSD: 04/12/2027", HomeFeedPolicy.formatVoucherExpiry(combo.endDate))

        val fixed = VoucherDto(
            id = 2L,
            code = "WELCOME50",
            name = "Chào mừng 50K",
            description = null,
            discountType = "FIXED_AMOUNT",
            discountValue = 50000.0,
            maxDiscountAmount = null,
            minOrderAmount = 200000.0,
            startDate = null,
            endDate = "2026-12-18"
        )
        assertEquals("Chào mừng 50K", HomeFeedPolicy.formatConciseVoucherTitle(fixed))
        assertEquals("-50K", HomeFeedPolicy.formatVoucherBadgeLabel(fixed))
        assertEquals("Giảm 50.000đ • đơn từ 200.000đ", HomeFeedPolicy.formatVoucherDiscountSummary(fixed))
        val summer = VoucherDto(
            id = 1L,
            code = "SUMMER10",
            name = "Ưu đãi Hè 10%",
            description = null,
            discountType = "PERCENT",
            discountValue = 10.0,
            maxDiscountAmount = 500000.0,
            minOrderAmount = 500000.0,
            startDate = null,
            endDate = "2027-02-16"
        )
        assertEquals("Ưu đãi Hè 10%", HomeFeedPolicy.formatConciseVoucherTitle(summer))
        assertEquals("HSD: 18/12/2026", HomeFeedPolicy.formatVoucherExpiry(fixed.endDate))
        assertNull(HomeFeedPolicy.formatVoucherExpiry(null))
    }
}
