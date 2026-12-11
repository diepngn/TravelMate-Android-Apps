package com.travelmate.android.data.model

import com.travelmate.android.ui.screens.SegmentSelectionState
import kotlin.math.ceil
import kotlin.math.max

enum class RoomSelectabilityStatus {
    AVAILABLE,
    MISSING_DATA,
    NOT_SELLING,
    SOLD_OUT,
    INSUFFICIENT_CAPACITY
}

data class RoomSelectability(
    val status: RoomSelectabilityStatus,
    val availableRooms: Int,
    val minRoomsNeeded: Int,
    val maxGuestsPossible: Int,
    val reason: String? = null
) {
    val canSelect: Boolean get() = status == RoomSelectabilityStatus.AVAILABLE
}

data class SegmentReconcileResult(
    val selections: Map<Long, SegmentSelectionState>,
    val soldOutRequiredSegmentIds: Set<Long>,
    val missingDataRequiredSegmentIds: Set<Long>
)

object TourBookingSelectionPolicy {

    fun minimumRoomsNeeded(totalGuests: Int, roomCapacity: Int): Int {
        val safeGuests = totalGuests.coerceAtLeast(1)
        val safeCapacity = roomCapacity.coerceAtLeast(1)
        return max(1, ceil(safeGuests.toDouble() / safeCapacity).toInt())
    }

    fun evaluateRoom(
        room: LinkedRoomOptionDto,
        totalGuests: Int,
        stayIncludedInTourPrice: Boolean = false
    ): RoomSelectability {
        val price = room.pricePerNight
        val effective = room.effectiveNightlyPrice
        val availNullable = room.availableQuantity
        val capNullable = room.capacity
        if (price == null || price <= 0.0 ||
            effective == null || effective < 0.0 ||
            availNullable == null || availNullable < 0 ||
            capNullable == null || capNullable < 1
        ) {
            return RoomSelectability(
                status = RoomSelectabilityStatus.MISSING_DATA,
                availableRooms = max(0, availNullable ?: 0),
                minRoomsNeeded = 1,
                maxGuestsPossible = 0,
                reason = "Thiếu dữ liệu giá hoặc tồn kho từ hệ thống"
            )
        }

        if (room.availableForBooking == false) {
            return RoomSelectability(
                status = RoomSelectabilityStatus.NOT_SELLING,
                availableRooms = availNullable,
                minRoomsNeeded = minimumRoomsNeeded(totalGuests, capNullable),
                maxGuestsPossible = availNullable * capNullable,
                reason = "Phòng tạm ngừng mở bán"
            )
        }

        if (availNullable == 0) {
            return RoomSelectability(
                status = RoomSelectabilityStatus.SOLD_OUT,
                availableRooms = 0,
                minRoomsNeeded = minimumRoomsNeeded(totalGuests, capNullable),
                maxGuestsPossible = 0,
                reason = "Hết phòng"
            )
        }

        val needed = minimumRoomsNeeded(totalGuests, capNullable)
        val maxGuestsPossible = availNullable * capNullable
        if (needed > availNullable) {
            return RoomSelectability(
                status = RoomSelectabilityStatus.INSUFFICIENT_CAPACITY,
                availableRooms = availNullable,
                minRoomsNeeded = needed,
                maxGuestsPossible = maxGuestsPossible,
                reason = "Còn $availNullable phòng (tối đa $maxGuestsPossible khách), cần $needed phòng cho ${totalGuests.coerceAtLeast(1)} khách"
            )
        }

        return RoomSelectability(
            status = RoomSelectabilityStatus.AVAILABLE,
            availableRooms = availNullable,
            minRoomsNeeded = needed,
            maxGuestsPossible = maxGuestsPossible,
            reason = if (stayIncludedInTourPrice) "Đã bao gồm trong giá Tour" else null
        )
    }

    fun accommodationHasBookableRoom(
        acc: LinkedAccommodationOptionDto,
        totalGuests: Int,
        stayIncludedInTourPrice: Boolean = false
    ): Boolean {
        if (!acc.active) return false
        return acc.availableRooms.any { evaluateRoom(it, totalGuests, stayIncludedInTourPrice).canSelect }
    }

    fun pickPreferredRoom(
        acc: LinkedAccommodationOptionDto,
        totalGuests: Int,
        stayIncludedInTourPrice: Boolean = false
    ): Pair<LinkedRoomOptionDto, RoomSelectability>? {
        if (!acc.active) return null
        val bookableRooms = acc.availableRooms.mapNotNull { room ->
            val eval = evaluateRoom(room, totalGuests, stayIncludedInTourPrice)
            if (eval.canSelect) room to eval else null
        }
        if (bookableRooms.isEmpty()) return null
        return bookableRooms.firstOrNull { it.first.defaultForTour } ?: bookableRooms.first()
    }

    fun reconcileSelections(
        segments: List<SegmentStayOptionsDto>,
        currentSelections: Map<Long, SegmentSelectionState>,
        totalGuests: Int
    ): SegmentReconcileResult {
        val nextSelections = mutableMapOf<Long, SegmentSelectionState>()
        val soldOutRequired = mutableSetOf<Long>()
        val missingDataRequired = mutableSetOf<Long>()

        segments.forEach { segWrap ->
            val seg = segWrap.segment
            val segId = seg.id
            val included = seg.stayIncludedInTourPrice

            val allRooms = segWrap.accommodations
                .filter { it.active }
                .flatMap { it.availableRooms }
            val hasAnyMissingData = allRooms.any {
                evaluateRoom(it, totalGuests, included).status == RoomSelectabilityStatus.MISSING_DATA
            }

            val existing = currentSelections[segId]
            if (existing?.accommodationId != null && existing.roomId != null) {
                val matchedAcc = segWrap.accommodations.firstOrNull {
                    it.active && it.accommodationId == existing.accommodationId
                }
                val matchedRoom = matchedAcc?.availableRooms?.firstOrNull {
                    it.roomId == existing.roomId
                }
                val eval = matchedRoom?.let { evaluateRoom(it, totalGuests, included) }
                if (matchedAcc != null && matchedRoom != null && eval != null && eval.canSelect) {
                    val clampedQty = existing.roomQuantity.coerceIn(eval.minRoomsNeeded, eval.availableRooms)
                    nextSelections[segId] = SegmentSelectionState(
                        accommodationId = matchedAcc.accommodationId,
                        roomId = matchedRoom.roomId,
                        roomQuantity = clampedQty
                    )
                    return@forEach
                }
            }

            val fallbackAcc = segWrap.accommodations
                .sortedByDescending { it.recommended }
                .firstOrNull { accommodationHasBookableRoom(it, totalGuests, included) }
            val picked = fallbackAcc?.let { pickPreferredRoom(it, totalGuests, included) }

            if (fallbackAcc != null && picked != null) {
                val (room, eval) = picked
                nextSelections[segId] = SegmentSelectionState(
                    accommodationId = fallbackAcc.accommodationId,
                    roomId = room.roomId,
                    roomQuantity = eval.minRoomsNeeded
                )
            } else if (seg.requiredStay) {
                if (hasAnyMissingData && allRooms.all {
                        val s = evaluateRoom(it, totalGuests, included).status
                        s == RoomSelectabilityStatus.MISSING_DATA || s == RoomSelectabilityStatus.SOLD_OUT
                    }
                ) {
                    missingDataRequired += segId
                }
                soldOutRequired += segId
            }
        }

        return SegmentReconcileResult(
            selections = nextSelections,
            soldOutRequiredSegmentIds = soldOutRequired,
            missingDataRequiredSegmentIds = missingDataRequired
        )
    }

    fun buildStayRequests(
        segments: List<SegmentStayOptionsDto>,
        selections: Map<Long, SegmentSelectionState>,
        totalGuests: Int
    ): List<StaySelectionRequest> {
        return segments.mapNotNull { segWrap ->
            val seg = segWrap.segment
            val sel = selections[seg.id] ?: return@mapNotNull null
            val acc = segWrap.accommodations.firstOrNull {
                it.active && it.accommodationId == sel.accommodationId
            } ?: return@mapNotNull null
            val room = acc.availableRooms.firstOrNull { it.roomId == sel.roomId } ?: return@mapNotNull null
            val eval = evaluateRoom(room, totalGuests, seg.stayIncludedInTourPrice)
            if (!eval.canSelect) return@mapNotNull null
            StaySelectionRequest(
                segmentId = seg.id,
                accommodationId = acc.accommodationId,
                roomId = room.roomId,
                roomQuantity = sel.roomQuantity.coerceIn(eval.minRoomsNeeded, eval.availableRooms)
            )
        }
    }

    fun buildQuoteSignature(
        tourId: Long,
        departureId: Long?,
        adults: Int,
        children: Int,
        paymentOption: String,
        voucherCode: String,
        stayRequests: List<StaySelectionRequest>
    ): String {
        val stayPart = stayRequests.sortedBy { it.segmentId ?: 0L }.joinToString("|") {
            "${it.segmentId}:${it.accommodationId}:${it.roomId}:${it.roomQuantity}"
        }
        return "$tourId|$departureId|$adults|$children|$paymentOption|${voucherCode.trim().uppercase()}|$stayPart"
    }

    fun canSubmitTripOrder(
        tour: TourDetailDto?,
        selectedDepartureId: Long?,
        stayOptions: TourStayOptionsResponse?,
        segmentSelections: Map<Long, SegmentSelectionState>,
        adults: Int,
        children: Int,
        quote: TripOrderQuoteResponse?,
        acceptedQuoteSignature: String?,
        currentSignature: String?,
        quoting: Boolean,
        submitting: Boolean,
        customerName: String,
        customerPhone: String,
        customerEmail: String,
        nowEpochMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (tour == null || selectedDepartureId == null || quoting || submitting) return false
        if (customerName.isBlank() || customerPhone.isBlank() || customerEmail.isBlank()) return false

        val totalGuests = adults + children
        if (adults < 1 || children < 0 || totalGuests < 1) return false

        val selectedDep = tour.departures.firstOrNull { it.id == selectedDepartureId } ?: return false
        if (!TourDepartureSelectionPolicy.isDepartureBookableLocally(selectedDep, totalGuests, nowEpochMillis)) return false

        val q = quote ?: return false
        if (!q.bookable) return false
        if (acceptedQuoteSignature == null || currentSignature == null || acceptedQuoteSignature != currentSignature) {
            return false
        }
        if (q.departureId != selectedDepartureId || q.adults != adults || q.children != children) return false

        val segs = stayOptions?.segments ?: return false
        for (segWrap in segs) {
            val seg = segWrap.segment
            val sel = segmentSelections[seg.id]
            if (seg.requiredStay) {
                if (sel?.accommodationId == null || sel.roomId == null) return false
            }
            if (sel?.accommodationId != null && sel.roomId != null) {
                val acc = segWrap.accommodations.firstOrNull {
                    it.active && it.accommodationId == sel.accommodationId
                } ?: return false
                val room = acc.availableRooms.firstOrNull { it.roomId == sel.roomId } ?: return false
                val eval = evaluateRoom(room, totalGuests, seg.stayIncludedInTourPrice)
                if (!eval.canSelect) return false
                if (sel.roomQuantity < eval.minRoomsNeeded || sel.roomQuantity > eval.availableRooms) return false

                val quotedSeg = q.staySegments.firstOrNull { it.segmentId == seg.id } ?: return false
                if (quotedSeg.accommodationId != acc.accommodationId ||
                    quotedSeg.roomId != room.roomId ||
                    quotedSeg.roomQuantity != sel.roomQuantity ||
                    !quotedSeg.capacitySufficient ||
                    quotedSeg.availableRoomsInRange < quotedSeg.roomQuantity ||
                    (!quotedSeg.stayIncludedInTourPrice && quotedSeg.effectivePricePerNight <= 0.0)
                ) {
                    return false
                }
            }
        }
        return true
    }
}
