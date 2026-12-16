package com.travelmate.android.data.model

import com.google.gson.Gson
import com.travelmate.android.ui.screens.SegmentSelectionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TourBookingSelectionPolicyTest {

    private val gson = Gson()

    @Test
    fun gsonDeserializesBackendLinkedRoomOptionDto_accuratelyWithoutZeroMasking() {
        val backendJson = """
            {
              "roomId": 1,
              "roomCode": "LATA-STD",
              "roomName": "Phòng Tiêu Chuẩn Giường King",
              "bedType": "1 giường cỡ King",
              "capacity": 2,
              "pricePerNight": 650000,
              "effectiveNightlyPrice": 617500,
              "availableQuantity": 7,
              "availableForBooking": true,
              "imageUrl": "/assets/images/accommodations/lata/rooms/standard-king/interior.jpg",
              "defaultForTour": true
            }
        """.trimIndent()

        val dto = gson.fromJson(backendJson, LinkedRoomOptionDto::class.java)
        assertEquals(650000.0, dto.pricePerNight!!, 0.01)
        assertEquals(617500.0, dto.effectiveNightlyPrice!!, 0.01)
        assertEquals(7, dto.availableQuantity)
        assertEquals(true, dto.availableForBooking)
        assertEquals(true, dto.defaultForTour)
        assertTrue(dto.hasCompletePricingAndInventory())
    }

    @Test
    fun gsonMissingPriceOrStock_leavesNullAndBlocksSelection() {
        val incompleteJson = """
            {
              "roomId": 11,
              "roomName": "Phòng Lỗi Thiếu Trường",
              "capacity": 2
            }
        """.trimIndent()

        val dto = gson.fromJson(incompleteJson, LinkedRoomOptionDto::class.java)
        assertNull(dto.pricePerNight)
        assertNull(dto.effectiveNightlyPrice)
        assertNull(dto.availableQuantity)
        assertFalse(dto.hasCompletePricingAndInventory())

        val eval = TourBookingSelectionPolicy.evaluateRoom(dto, totalGuests = 2)
        assertEquals(RoomSelectabilityStatus.MISSING_DATA, eval.status)
        assertFalse(eval.canSelect)
    }

    @Test
    fun reconcile_skipsSoldOutHotelAndClearsStaleSelectionWhenRoomSellsOut() {
        val soldOutHotel = LinkedAccommodationOptionDto(
            accommodationId = 1L,
            accommodationName = "KS Hết Phòng",
            active = true,
            availableRooms = listOf(
                LinkedRoomOptionDto(
                    roomId = 1L,
                    roomName = "Standard",
                    capacity = 2,
                    pricePerNight = 650000.0,
                    effectiveNightlyPrice = 617500.0,
                    availableQuantity = 0,
                    availableForBooking = true
                )
            )
        )
        val openHotel = LinkedAccommodationOptionDto(
            accommodationId = 2L,
            accommodationName = "Tulip Hotel 2 Dalat",
            active = true,
            availableRooms = listOf(
                LinkedRoomOptionDto(
                    roomId = 5L,
                    roomName = "Standard Twin",
                    capacity = 2,
                    pricePerNight = 480000.0,
                    effectiveNightlyPrice = 480000.0,
                    availableQuantity = 6,
                    availableForBooking = true
                )
            )
        )
        val seg = TourStaySegmentDto(
            id = 1L,
            title = "Chặng 1",
            destinationCity = "Đà Lạt",
            nights = 2,
            requiredStay = true
        )
        val options = listOf(SegmentStayOptionsDto(seg, listOf(soldOutHotel, openHotel)))

        // Previous stale selection pointed to sold-out hotel room 1 -> must replace with open hotel room 5
        val res = TourBookingSelectionPolicy.reconcileSelections(
            segments = options,
            currentSelections = mapOf(1L to SegmentSelectionState(1L, 1L, 1)),
            totalGuests = 2
        )
        assertEquals(2L, res.selections[1L]?.accommodationId)
        assertEquals(5L, res.selections[1L]?.roomId)
        assertTrue(res.soldOutRequiredSegmentIds.isEmpty())

        // If ALL hotels in required segment are sold out -> selection cleared & flagged
        val allSoldOut = listOf(SegmentStayOptionsDto(seg, listOf(soldOutHotel)))
        val resSoldOut = TourBookingSelectionPolicy.reconcileSelections(
            segments = allSoldOut,
            currentSelections = mapOf(1L to SegmentSelectionState(1L, 1L, 1)),
            totalGuests = 2
        )
        assertFalse(resSoldOut.selections.containsKey(1L))
        assertTrue(resSoldOut.soldOutRequiredSegmentIds.contains(1L))
    }

    @Test
    fun canSubmitTripOrder_enforcesFreshQuoteAndIncludedStayRules() {
        val seg = TourStaySegmentDto(
            id = 1L,
            title = "Chặng 1",
            destinationCity = "Đà Lạt",
            nights = 2,
            requiredStay = true,
            stayIncludedInTourPrice = true
        )
        val room = LinkedRoomOptionDto(
            roomId = 1L,
            roomName = "Standard King",
            capacity = 2,
            pricePerNight = 650000.0,
            effectiveNightlyPrice = 617500.0,
            availableQuantity = 3,
            availableForBooking = true
        )
        val acc = LinkedAccommodationOptionDto(
            accommodationId = 1L,
            accommodationName = "LATA Hotel & Apartments",
            active = true,
            availableRooms = listOf(room)
        )
        val stayOptions = TourStayOptionsResponse(
            tourId = 2L,
            tourCode = "TOUR-DL-3N2D",
            tourType = "MULTI_DAY_STAY",
            departureId = 5L,
            segments = listOf(SegmentStayOptionsDto(seg, listOf(acc)))
        )
        val dep = TourDepartureDto(
            id = 5L,
            departureCode = "DEP-DL3N2D-20261218",
            departureDate = "2026-12-18",
            adultPrice = 2390000.0,
            childPrice = 1600000.0,
            maxCapacity = 20,
            bookedGuests = 2,
            remainingSlots = 18,
            status = "OPEN",
            bookable = true
        )
        val tour = TourDetailDto(
            id = 2L,
            tourCode = "TOUR-DL-3N2D",
            name = "Tour Đà Lạt",
            tourType = "MULTI_DAY_STAY",
            departures = listOf(dep)
        )
        val selections = mapOf(1L to SegmentSelectionState(1L, 1L, 1))
        val stays = TourBookingSelectionPolicy.buildStayRequests(stayOptions.segments, selections, 2)
        val sig = TourBookingSelectionPolicy.buildQuoteSignature(2L, 5L, 2, 0, "FULL_PAYMENT", "", stays)

        val validQuote = TripOrderQuoteResponse(
            tourId = 2L,
            tourCode = "TOUR-DL-3N2D",
            tourName = "Tour Đà Lạt",
            tourType = "MULTI_DAY_STAY",
            departureId = 5L,
            departureCode = "DEP-DL3N2D-20261218",
            departureDate = "2026-12-18",
            adults = 2,
            children = 0,
            totalGuests = 2,
            remainingTourSlots = 18,
            tourSubtotal = 4780000.0,
            accommodationSubtotal = 0.0,
            totalAmount = 4780000.0,
            paidAmount = 4780000.0,
            staySegments = listOf(
                SegmentStayQuoteDto(
                    segmentId = 1L,
                    accommodationId = 1L,
                    roomId = 1L,
                    roomQuantity = 1,
                    basePricePerNight = 650000.0,
                    effectivePricePerNight = 617500.0,
                    staySubtotal = 0.0,
                    availableRoomsInRange = 3,
                    capacitySufficient = true,
                    stayIncludedInTourPrice = true
                )
            ),
            bookable = true
        )

        // Fresh signature + valid quote + included stay -> allowed
        val fixedNowMillis = 1796800000000L // 2026-12-09 in UTC (before 2026-12-18 departure)
        assertTrue(
            TourBookingSelectionPolicy.canSubmitTripOrder(
                tour = tour,
                selectedDepartureId = 5L,
                stayOptions = stayOptions,
                segmentSelections = selections,
                adults = 2,
                children = 0,
                quote = validQuote,
                acceptedQuoteSignature = sig,
                currentSignature = sig,
                quoting = false,
                submitting = false,
                customerName = "Nguyễn Văn An",
                customerPhone = "0912345678",
                customerEmail = "user@travelmate.vn",
                nowEpochMillis = fixedNowMillis
            )
        )

        // Signature mismatch (e.g. stale out-of-order response after user changed adults/room) -> blocked
        assertFalse(
            TourBookingSelectionPolicy.canSubmitTripOrder(
                tour = tour,
                selectedDepartureId = 5L,
                stayOptions = stayOptions,
                segmentSelections = selections,
                adults = 2,
                children = 0,
                quote = validQuote,
                acceptedQuoteSignature = "old-stale-signature",
                currentSignature = sig,
                quoting = false,
                submitting = false,
                customerName = "Nguyễn Văn An",
                customerPhone = "0912345678",
                customerEmail = "user@travelmate.vn",
                nowEpochMillis = fixedNowMillis
            )
        )
    }

    @Test
    fun deduplicateSegmentAccommodations_removesSameIdDuplicateWithoutMergingDifferentIdsWithSameName() {
        val explicitLata = LinkedAccommodationOptionDto(
            linkId = 7L,
            segmentId = 2L,
            accommodationId = 1L,
            accommodationName = "LATA Hotel & Apartments",
            recommended = true,
            active = true,
            comboDiscountPercent = 5.0
        )
        val strayNullSegLata = explicitLata.copy(
            linkId = 81L,
            segmentId = null,
            recommended = false
        )
        val distinctSameNameHotel = LinkedAccommodationOptionDto(
            linkId = 99L,
            segmentId = 2L,
            accommodationId = 250L,
            accommodationName = "LATA Hotel & Apartments",
            recommended = false,
            active = true,
            comboDiscountPercent = 0.0
        )

        val deduped = TourBookingSelectionPolicy.deduplicateSegmentAccommodations(
            listOf(strayNullSegLata, explicitLata, distinctSameNameHotel)
        )
        assertEquals(2, deduped.size)
        assertEquals(7L, deduped[0].linkId)
        assertEquals(2L, deduped[0].segmentId)
        assertEquals(250L, deduped[1].accommodationId)
    }

    @Test
    fun accordionAndSegmentFormatting_enforceSingleExpandedHotelAndCleanPrices() {
        val acc1 = LinkedAccommodationOptionDto(accommodationId = 1L, accommodationName = "LATA")
        val acc2 = LinkedAccommodationOptionDto(accommodationId = 2L, accommodationName = "Tulip")
        assertEquals(
            2L,
            TourBookingSelectionPolicy.resolveExpandedAccommodationId(
                selectedAccId = 1L,
                explicitExpandedAccId = 2L,
                accommodations = listOf(acc1, acc2)
            )
        )

        val seg = TourStaySegmentDto(
            id = 2L,
            segmentOrder = 1,
            title = "Chặng 1: 2 đêm nghỉ tại Đà Lạt",
            destinationCity = "Đà Lạt",
            nights = 2,
            resolvedCheckIn = "2026-12-14",
            resolvedCheckOut = "2026-12-16"
        )
        assertEquals("Chặng 1 – Đà Lạt", TourBookingSelectionPolicy.formatConciseSegmentTitle(seg))
        assertEquals("14/12 – 16/12/2026", TourBookingSelectionPolicy.formatStayDateRange(seg.resolvedCheckIn, seg.resolvedCheckOut))
        assertEquals("617.500\u00A0đ/đêm", TourBookingSelectionPolicy.formatPricePerNight(617500.0))
    }
}
