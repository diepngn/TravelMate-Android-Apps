package com.travelmate.android.ui.ar

import com.travelmate.android.data.model.AccommodationSummary
import com.travelmate.android.data.model.BookingSummary
import com.travelmate.arnav.domain.model.ArDestinationCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TravelMateDestinationAdapterTest {

    @Test
    fun `maps viewed accommodation with entrance pin priority`() {
        val acc = AccommodationSummary(
            id = 66L,
            name = "MyHome DiAn Hotel",
            address = "172 Nguyễn Trãi",
            city = "Dĩ An",
            description = null,
            propertyType = "HOTEL",
            thumbnailUrl = "/img.jpg",
            rating = 4.8,
            reviewCount = 10,
            minPrice = 500000.0,
            latitude = 10.903438,
            longitude = 106.755434,
            entranceLatitude = 10.903400,
            entranceLongitude = 106.755410,
            coordinateVerified = true
        )

        val dest = TravelMateDestinationAdapter.fromViewedAccommodation(acc, activelyViewing = true)
        assertEquals(ArDestinationCategory.CURRENTLY_VIEWED, dest.category)
        assertEquals("Đang xem", dest.badgeLabel)
        assertTrue(dest.isEntrancePin)
        assertEquals(10.903400, dest.latitude ?: 0.0, 1e-6)
    }

    @Test
    fun `filters out cancelled and past bookings`() {
        val today = LocalDate.of(2026, 12, 7)
        val bookings = listOf(
            BookingSummary(
                id = 1L,
                bookingCode = "TM-UPCOMING",
                accommodationId = 66L,
                accommodationName = "MyHome DiAn Hotel",
                accommodationCity = "Dĩ An",
                roomId = 146L,
                roomName = "Standard",
                checkIn = "2026-12-08",
                checkOut = "2026-12-10",
                adults = 2,
                children = 0,
                roomQuantity = 1,
                totalAmount = 600000.0,
                paidAmount = 600000.0,
                remainingAmount = 0.0,
                paymentOption = "FULL",
                bookingStatus = "CONFIRMED",
                paymentStatus = "PAID",
                accommodationLatitude = 10.903438,
                accommodationLongitude = 106.755434,
                accommodationCoordinateVerified = true
            ),
            BookingSummary(
                id = 2L,
                bookingCode = "TM-CANCEL",
                accommodationId = 1L,
                accommodationName = "Cancelled Hotel",
                accommodationCity = "HCM",
                roomId = 2L,
                roomName = "Std",
                checkIn = "2026-12-08",
                checkOut = "2026-12-09",
                adults = 2,
                children = 0,
                roomQuantity = 1,
                totalAmount = 500000.0,
                paidAmount = 0.0,
                remainingAmount = 500000.0,
                paymentOption = "FULL",
                bookingStatus = "CANCELLED",
                paymentStatus = "UNPAID"
            ),
            BookingSummary(
                id = 3L,
                bookingCode = "TM-PAST",
                accommodationId = 3L,
                accommodationName = "Past Hotel",
                accommodationCity = "HCM",
                roomId = 3L,
                roomName = "Std",
                checkIn = "2026-12-01",
                checkOut = "2026-12-05",
                adults = 2,
                children = 0,
                roomQuantity = 1,
                totalAmount = 500000.0,
                paidAmount = 500000.0,
                remainingAmount = 0.0,
                paymentOption = "FULL",
                bookingStatus = "CONFIRMED",
                paymentStatus = "PAID"
            )
        )

        val mapped = TravelMateDestinationAdapter.fromUpcomingBookings(bookings, today)
        assertEquals(1, mapped.size)
        assertEquals(66L, mapped.first().destinationId)
        assertEquals("Đơn sắp tới • TM-UPCOMING", mapped.first().badgeLabel)
        assertTrue(mapped.first().hasNavigableCoordinates())
    }
}
