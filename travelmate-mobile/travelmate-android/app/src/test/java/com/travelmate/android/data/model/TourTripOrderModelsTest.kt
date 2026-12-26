package com.travelmate.android.data.model

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TourTripOrderModelsTest {

    private val gson = Gson()

    @Test
    fun `tour detail parses stay included flag destinations and meeting point coordinates`() {
        val json = """
            {
              "id": 12,
              "tourCode": "TOUR-DLNT-01",
              "name": "Combo Đà Lạt - Nha Trang 4N3Đ",
              "tourType": "COMBO",
              "categoryCode": "COMBO_REST",
              "categoryName": "Combo nghỉ dưỡng",
              "destinations": [
                {"id": 1, "name": "Đà Lạt", "slug": "da-lat"},
                {"id": 2, "name": "Nha Trang", "slug": "nha-trang"}
              ],
              "staySegments": [
                {
                  "id": 21,
                  "segmentOrder": 1,
                  "title": "Chặng Đà Lạt",
                  "destinationCity": "Đà Lạt",
                  "nights": 2,
                  "requiredStay": true,
                  "stayIncludedInTourPrice": true
                },
                {
                  "id": 22,
                  "segmentOrder": 2,
                  "title": "Chặng Nha Trang",
                  "destinationCity": "Nha Trang",
                  "nights": 1,
                  "requiredStay": false,
                  "stayIncludedInTourPrice": false
                }
              ],
              "departures": [
                {
                  "id": 31,
                  "departureCode": "DEP-01",
                  "departureDate": "2026-12-20",
                  "adultPrice": 4200000,
                  "childPrice": 2800000,
                  "maxCapacity": 20,
                  "remainingSlots": 8,
                  "status": "OPEN",
                  "meetingLatitude": 11.9404,
                  "meetingLongitude": 108.4583,
                  "meetingCoordinateVerified": true
                }
              ]
            }
        """.trimIndent()

        val parsed = gson.fromJson(json, TourDetailDto::class.java)
        assertEquals(2, parsed.destinations.size)
        assertEquals("Nha Trang", parsed.destinations[1].name)
        assertTrue(parsed.staySegments[0].stayIncludedInTourPrice)
        assertFalse(parsed.staySegments[1].stayIncludedInTourPrice)
        assertTrue(parsed.departures[0].hasVerifiedMeetingCoordinates())
    }

    @Test
    fun `tour departure rejects null-island or unverified meeting coordinates`() {
        val dep = TourDepartureDto(
            id = 5L,
            departureCode = "DEP-ZERO",
            departureDate = "2026-12-25",
            meetingLatitude = 0.0,
            meetingLongitude = 0.0,
            meetingCoordinateVerified = true
        )
        assertFalse(dep.hasVerifiedMeetingCoordinates())
    }

    @Test
    fun `trip order voucher and summary dtos deserialize cleanly`() {
        val json = """
            {
              "id": 99,
              "tripCode": "TRIP-2026-0099",
              "orderType": "TOUR_WITH_HOTEL",
              "orderStatus": "CONFIRMED",
              "paymentStatus": "PAID",
              "paymentOption": "FULL_PAYMENT",
              "tourSubtotal": 4200000,
              "accommodationSubtotal": 1500000,
              "voucherCode": "TOUR20",
              "discountAmount": 300000,
              "totalAmount": 5400000,
              "primaryTourName": "Đà Lạt - Nha Trang",
              "roomBookingCount": 2,
              "canCancel": true,
              "canReview": false
            }
        """.trimIndent()
        val order = gson.fromJson(json, TripOrderSummaryDto::class.java)
        assertEquals("TRIP-2026-0099", order.tripCode)
        assertEquals(2, order.roomBookingCount)
        assertTrue(order.canCancel)
        assertEquals(5400000.0, order.totalAmount, 0.01)

        val voucherJson = """
            {
              "id": 7,
              "code": "TOUR100K",
              "name": "Giảm 100k Tour",
              "targetType": "TOUR_ONLY",
              "estimatedDiscount": 100000,
              "eligible": true
            }
        """.trimIndent()
        val voucher = gson.fromJson(voucherJson, TripOrderVoucherOptionDto::class.java)
        assertEquals("TOUR_ONLY", voucher.targetType)
        assertEquals(100000L, voucher.estimatedDiscount)
        assertTrue(voucher.eligible)
    }
}
