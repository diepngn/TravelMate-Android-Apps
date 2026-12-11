package com.travelmate.android.data.model

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.time.LocalDateTime

class TourDepartureSelectionPolicyTest {

    private val refNowMillis = LocalDateTime.of(2026, 12, 9, 20, 20)
        .atZone(TourDepartureSelectionPolicy.VIETNAM_ZONE)
        .toInstant()
        .toEpochMilli()

    @Test
    fun `expired DEP-DL1D-20261207 with 12 slots OPEN is excluded and never selected`() {
        val expired = TourDepartureDto(
            id = 1L,
            departureCode = "DEP-DL1D-20261207",
            departureDate = "2026-12-07",
            returnDate = "2026-12-07",
            departureTime = "07:30",
            adultPrice = 650000.0,
            maxCapacity = 16,
            bookedGuests = 4,
            remainingSlots = 12,
            status = "OPEN",
            bookable = true // simulate old cache or missing server flag
        )
        val validFuture = TourDepartureDto(
            id = 2L,
            departureCode = "DEP-DL1D-20261210",
            departureDate = "2026-12-10",
            returnDate = "2026-12-10",
            departureTime = "07:30",
            adultPrice = 720000.0,
            maxCapacity = 16,
            bookedGuests = 0,
            remainingSlots = 16,
            status = "OPEN",
            bookable = true
        )

        assertEquals("ENDED", TourDepartureSelectionPolicy.evaluateCode(expired, 1, refNowMillis))
        assertFalse(TourDepartureSelectionPolicy.isDepartureBookableLocally(expired, 1, refNowMillis))
        assertTrue(TourDepartureSelectionPolicy.isDepartureBookableLocally(validFuture, 1, refNowMillis))

        val filtered = TourDepartureSelectionPolicy.filterBookableDepartures(
            listOf(expired, validFuture), 1, refNowMillis
        )
        assertEquals(listOf(validFuture), filtered)

        // Never pick expired preferred id; falls back to valid future departure
        val picked = TourDepartureSelectionPolicy.pickDefaultBookableDepartureId(
            listOf(expired, validFuture),
            preferredDepartureId = 1L,
            requiredGuests = 1,
            nowEpochMillis = refNowMillis
        )
        assertEquals(2L, picked)
    }

    @Test
    fun `same day departure after cutoff time and closed cancelled full statuses are evaluated distinctly`() {
        val cutoffPassedToday = TourDepartureDto(
            id = 9L,
            departureCode = "DEP-PQ3N2D-20261209",
            departureDate = "2026-12-09",
            departureTime = "09:00",
            maxCapacity = 18,
            bookedGuests = 2,
            remainingSlots = 16,
            status = "OPEN"
        )
        val closed = TourDepartureDto(
            id = 10L,
            departureCode = "DEP-CLOSED",
            departureDate = "2026-12-15",
            remainingSlots = 12,
            status = "CLOSED"
        )
        val cancelled = TourDepartureDto(
            id = 11L,
            departureCode = "DEP-CANCEL",
            departureDate = "2026-12-15",
            remainingSlots = 12,
            status = "CANCELLED"
        )
        val open12 = TourDepartureDto(
            id = 12L,
            departureCode = "DEP-OPEN",
            departureDate = "2026-12-15",
            remainingSlots = 12,
            status = "OPEN"
        )

        assertEquals("BOOKING_DEADLINE_PASSED", TourDepartureSelectionPolicy.evaluateCode(cutoffPassedToday, 1, refNowMillis))
        assertEquals("CLOSED", TourDepartureSelectionPolicy.evaluateCode(closed, 1, refNowMillis))
        assertEquals("CANCELLED", TourDepartureSelectionPolicy.evaluateCode(cancelled, 1, refNowMillis))
        assertTrue(TourDepartureSelectionPolicy.isDepartureBookableLocally(open12, 1, refNowMillis))
        assertTrue(TourDepartureSelectionPolicy.isDepartureBookableLocally(open12, 12, refNowMillis))
        assertEquals("INSUFFICIENT_SLOTS", TourDepartureSelectionPolicy.evaluateCode(open12, 13, refNowMillis))
        assertNull(
            TourDepartureSelectionPolicy.pickDefaultBookableDepartureId(
                listOf(cutoffPassedToday, closed, cancelled), null, 1, refNowMillis
            )
        )
    }

    @Test
    fun `extractApiErrorMessage parses backend message from HttpException payload`() {
        val json = """{"success":false,"message":"Lịch khởi hành DEP-TEST đã kết thúc."}"""
        val errBody = json.toResponseBody("application/json".toMediaType())
        val httpEx = HttpException(Response.error<Any>(409, errBody))

        assertEquals(
            "Lịch khởi hành DEP-TEST đã kết thúc.",
            TourDepartureSelectionPolicy.extractApiErrorMessage(httpEx, "Fallback")
        )
    }
}
