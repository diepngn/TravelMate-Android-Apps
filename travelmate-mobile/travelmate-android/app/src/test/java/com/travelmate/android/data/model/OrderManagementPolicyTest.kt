package com.travelmate.android.data.model

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class OrderManagementPolicyTest {

    private fun sampleBooking(
        id: Long = 479L,
        code: String = "BK-TLP-STD-000479",
        accName: String = "Tulip Hotel 2 Dalat",
        bookingStatus: String = "PENDING_PAYMENT",
        paymentStatus: String = "PENDING_PAYMENT",
        paymentOption: String = "FULL_PAYMENT",
        expireAt: String? = "2026-12-12T23:55:00",
        tripOrderId: Long? = null,
        reviewed: Boolean = false
    ) = BookingSummary(
        id = id,
        bookingCode = code,
        accommodationId = 1L,
        accommodationName = accName,
        accommodationCity = "Đà Lạt",
        accommodationThumbnailUrl = "/media/accommodations/demo/tulip-hotel-2-dalat-cover.jpg",
        roomId = 10L,
        roomName = "Phòng Standard Twin",
        checkIn = "2026-12-12",
        checkOut = "2026-12-13",
        adults = 2,
        children = 0,
        roomQuantity = 1,
        totalAmount = 430_000.0,
        paidAmount = 430_000.0,
        remainingAmount = 0.0,
        paymentOption = paymentOption,
        bookingStatus = bookingStatus,
        paymentStatus = paymentStatus,
        expireAt = expireAt,
        reviewed = reviewed,
        tripOrderId = tripOrderId
    )

    private fun sampleTrip(
        id: Long = 176L,
        code: String = "TRP-DL3N2D-642CB8",
        tourCode: String = "TOUR-DL-3N2D",
        tourName: String = "Tour Đà Lạt 3 Ngày 2 Đêm",
        orderStatus: String = "CONFIRMED",
        paymentStatus: String = "APPROVED",
        paymentOption: String = "FULL_PAYMENT",
        depDate: String = "2026-12-20",
        retDate: String = "2026-12-22"
    ) = TripOrderSummaryDto(
        id = id,
        tripCode = code,
        orderType = "COMBO_TOUR_STAY",
        orderStatus = orderStatus,
        paymentStatus = paymentStatus,
        paymentOption = paymentOption,
        totalAmount = 5_484_200.0,
        paidAmount = 5_484_200.0,
        primaryTourName = tourName,
        departureDate = depDate,
        returnDate = retDate,
        roomBookingCount = 1,
        primaryTourCode = tourCode,
        totalGuests = 2
    )

    @Test
    fun `enum badge mapping maps every status to clean Vietnamese labels without English enum`() {
        val now = LocalDateTime.of(2026, 12, 12, 23, 0)
        assertEquals("Chờ thanh toán", OrderManagementPolicy.resolveStayBadge("PENDING_PAYMENT", "PENDING_PAYMENT", "2026-12-12T23:15:00", now).label)
        assertEquals("Hết hạn giữ chỗ", OrderManagementPolicy.resolveStayBadge("PENDING_PAYMENT", "PENDING_PAYMENT", "2026-12-12T22:55:00", now).label)
        assertEquals("Đã xác nhận", OrderManagementPolicy.resolveStayBadge("CONFIRMED", "APPROVED", null, now).label)
        assertEquals("Đang lưu trú", OrderManagementPolicy.resolveStayBadge("CHECKED_IN", "APPROVED", null, now).label)
        assertEquals("Hoàn thành", OrderManagementPolicy.resolveStayBadge("COMPLETED", "APPROVED", null, now).label)
        assertEquals("Đang hoàn tiền", OrderManagementPolicy.resolveStayBadge("CANCELLED", "REFUND_PENDING", null, now).label)
        assertEquals("Đã hoàn tiền", OrderManagementPolicy.resolveStayBadge("CANCELLED", "REFUNDED", null, now).label)
        assertEquals("Hết hạn giữ chỗ", OrderManagementPolicy.resolveStayBadge("CANCELLED", "EXPIRED", null, now).label)
        assertEquals("Đã hủy (mất cọc)", OrderManagementPolicy.resolveStayBadge("CANCELLED", "DEPOSIT_FORFEITED", null, now).label)
        assertEquals("Không đến (mất cọc)", OrderManagementPolicy.resolveStayBadge("NO_SHOW", "DEPOSIT_FORFEITED", null, now).label)
    }

    @Test
    fun `payment status distinguishes DEPOSIT_30 from FULL_PAYMENT`() {
        val depLabel = OrderManagementPolicy.resolvePaymentStatusLabel("APPROVED", "DEPOSIT_30")
        val fullLabel = OrderManagementPolicy.resolvePaymentStatusLabel("APPROVED", "FULL_PAYMENT")
        assertTrue(depLabel.contains("30%"))
        assertTrue(fullLabel.contains("100%"))
        assertEquals("Đã bao gồm trong giá Tour", OrderManagementPolicy.resolvePaymentStatusLabel("APPROVED", "FULL_PAYMENT", stayIncludedInTourPrice = true))
    }

    @Test
    fun `filterDisplayableBookings separates TripOrder component stays and synthetic test data while keeping BK-TLP-STD-000479`() {
        val realPending = sampleBooking(id = 479L, code = "BK-TLP-STD-000479", accName = "Tulip Hotel 2 Dalat")
        val tripComponent = sampleBooking(id = 429L, code = "BK-TMNDFAM-5BC0A5", accName = "Mộc Nhiên", tripOrderId = 176L)
        val synCancel = sampleBooking(id = 462L, code = "BK-TN12900-B62F55", accName = "KS Hủy Lịch ADMCAN12900")
        val synExp = sampleBooking(id = 461L, code = "BK-TP92300-542D65", accName = "KS Expiry EXP92300")
        val synLc = sampleBooking(id = 458L, code = "BK-T771000-9AF721", accName = "KS Đà Lạt A 771000")

        val visible = OrderManagementPolicy.filterDisplayableBookings(
            listOf(realPending, tripComponent, synCancel, synExp, synLc),
            hideSyntheticTestOrders = true
        )
        assertEquals(listOf(479L), visible.map { it.id })
    }

    @Test
    fun `filterDisplayableTripOrders keeps real TripOrders and hides synthetic lifecycle test tours`() {
        val real = sampleTrip(id = 176L, code = "TRP-DL3N2D-642CB8", tourCode = "TOUR-DL-3N2D")
        val synAdmin = sampleTrip(id = 201L, code = "TRP-N12900-CFBC7C", tourCode = "TOUR-ADMCAN12900", tourName = "Tour Hủy Lịch ADMCAN12900")
        val synExp = sampleTrip(id = 200L, code = "TRP-P92300-042F53", tourCode = "TOUR-EXP92300", tourName = "Tour Hết Hạn EXP92300")
        val synCombo = sampleTrip(id = 198L, code = "TRP-771000-0CD811", tourCode = "TOUR-LC-771000", tourName = "Combo Đà Lạt - Nha Trang 771000")

        val visible = OrderManagementPolicy.filterDisplayableTripOrders(
            listOf(synAdmin, synExp, synCombo, real),
            hideSyntheticTestOrders = true
        )
        assertEquals(listOf(176L), visible.map { it.id })
    }

    @Test
    fun `refund pending filter relies strictly on PaymentStatus REFUND_PENDING`() {
        val now = LocalDateTime.of(2026, 12, 12, 23, 0)
        val refundPending = sampleBooking(id = 79L, bookingStatus = "CANCELLED", paymentStatus = "REFUND_PENDING")
        val refunded = sampleBooking(id = 80L, bookingStatus = "CANCELLED", paymentStatus = "REFUNDED")
        val normalCancel = sampleBooking(id = 81L, bookingStatus = "CANCELLED", paymentStatus = "CANCELLED")

        assertTrue(OrderManagementPolicy.matchesStayFilter(refundPending, OrderFilterKey.REFUND_PENDING, now))
        assertFalse(OrderManagementPolicy.matchesStayFilter(refunded, OrderFilterKey.REFUND_PENDING, now))
        assertFalse(OrderManagementPolicy.matchesStayFilter(normalCancel, OrderFilterKey.REFUND_PENDING, now))
        assertTrue(OrderManagementPolicy.matchesStayFilter(refundPending, OrderFilterKey.CANCELLED, now))
    }

    @Test
    fun `in progress filter distinguishes active Tour dates vs CONFIRMED Tour`() {
        val today = LocalDate.of(2026, 12, 21)
        val ongoingTrip = sampleTrip(orderStatus = "CONFIRMED", depDate = "2026-12-20", retDate = "2026-12-22")
        val futureTrip = sampleTrip(orderStatus = "CONFIRMED", depDate = "2026-12-25", retDate = "2026-12-27")
        val cancelledTrip = sampleTrip(orderStatus = "CANCELLED", depDate = "2026-12-20", retDate = "2026-12-22")

        assertTrue(OrderManagementPolicy.matchesTripFilter(ongoingTrip, OrderFilterKey.IN_PROGRESS, today))
        assertFalse(OrderManagementPolicy.matchesTripFilter(futureTrip, OrderFilterKey.IN_PROGRESS, today))
        assertFalse(OrderManagementPolicy.matchesTripFilter(cancelledTrip, OrderFilterKey.IN_PROGRESS, today))
    }

    @Test
    fun `sortStayBookingsForDisplay puts active pending before checked in, confirmed, completed and cancelled`() {
        val now = LocalDateTime.of(2026, 12, 12, 23, 0)
        val cancelled = sampleBooking(id = 500L, bookingStatus = "CANCELLED", paymentStatus = "EXPIRED")
        val completed = sampleBooking(id = 499L, bookingStatus = "COMPLETED", paymentStatus = "APPROVED")
        val confirmed = sampleBooking(id = 498L, bookingStatus = "CONFIRMED", paymentStatus = "APPROVED")
        val activePending = sampleBooking(id = 479L, bookingStatus = "PENDING_PAYMENT", paymentStatus = "PENDING_PAYMENT", expireAt = "2026-12-12T23:20:00")

        val sorted = OrderManagementPolicy.sortStayBookingsForDisplay(
            listOf(cancelled, completed, confirmed, activePending),
            now
        )
        assertEquals(listOf(479L, 498L, 499L, 500L), sorted.map { it.id })
    }

    @Test
    fun `currency and date formatters prevent unit line wrap and format dd_MM_yyyy`() {
        assertEquals("430.000\u00A0đ", OrderManagementPolicy.formatVndCompact(430_000.0))
        assertEquals("12/12/2026", OrderManagementPolicy.formatDateVn("2026-12-12"))
        assertEquals("12/12 – 13/12/2026", OrderManagementPolicy.formatDateRangeCompactVn("2026-12-12", "2026-12-13"))
        assertEquals("30/12/2026 – 02/01/2027", OrderManagementPolicy.formatDateRangeCompactVn("2026-12-30", "2027-01-02"))
    }

    @Test
    fun `cancellation previews follow 70 percent refund for FULL_PAYMENT and deposit forfeit for DEPOSIT_30`() {
        val fullConfirmed = sampleBooking(bookingStatus = "CONFIRMED", paymentStatus = "APPROVED", paymentOption = "FULL_PAYMENT")
        val previewFull = OrderManagementPolicy.computeStayCancellationPreview(fullConfirmed)
        assertEquals(301_000.0, previewFull.estimatedRefund, 1.0)
        assertEquals(129_000.0, previewFull.estimatedFee, 1.0)

        val depConfirmed = sampleBooking(bookingStatus = "CONFIRMED", paymentStatus = "APPROVED", paymentOption = "DEPOSIT_30")
            .copy(paidAmount = 129_000.0)
        val previewDep = OrderManagementPolicy.computeStayCancellationPreview(depConfirmed)
        assertEquals(0.0, previewDep.estimatedRefund, 1.0)
        assertEquals(129_000.0, previewDep.estimatedFee, 1.0)
    }
}
