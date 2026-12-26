package com.travelmate.android.ui.ar

import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.AccommodationSummary
import com.travelmate.android.data.model.ArDestinationItemDto
import com.travelmate.android.data.model.BookingSummary
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.arnav.domain.model.ArDestination
import com.travelmate.arnav.domain.model.ArDestinationCategory
import com.travelmate.arnav.domain.model.ArDestinationSorter
import java.time.LocalDate

/**
 * Chuyển đổi dữ liệu Customer App (đang xem, đơn đặt sắp tới, API hệ thống) sang mô hình ArDestination.
 */
object TravelMateDestinationAdapter {

    private val inactiveBookingStatuses = setOf("CANCELLED", "REJECTED", "EXPIRED", "COMPLETED")

    fun fromViewedAccommodation(
        accommodation: AccommodationSummary,
        activelyViewing: Boolean
    ): ArDestination {
        val verified = accommodation.hasVerifiedCoordinates()
        val hasEntrance = accommodation.entranceLatitude != null && accommodation.entranceLongitude != null
        return ArDestination(
            destinationType = "ACCOMMODATION",
            destinationId = accommodation.id,
            name = accommodation.name,
            subtitle = accommodation.propertyType ?: "HOTEL",
            city = accommodation.city,
            address = accommodation.address,
            thumbnailPath = accommodation.thumbnailUrl,
            latitude = accommodation.resolveNavigationLatitude(),
            longitude = accommodation.resolveNavigationLongitude(),
            isEntrancePin = verified && hasEntrance,
            coordinateVerified = verified,
            category = ArDestinationCategory.CURRENTLY_VIEWED,
            badgeLabel = if (activelyViewing) "Đang xem" else "Vừa xem"
        )
    }

    fun fromUpcomingBookings(
        bookings: List<BookingSummary>,
        today: LocalDate = LocalDate.now()
    ): List<ArDestination> {
        return bookings.mapNotNull { booking ->
            val accId = booking.accommodationId ?: return@mapNotNull null
            val status = booking.bookingStatus?.trim()?.uppercase()
            if (status != null && status in inactiveBookingStatuses) return@mapNotNull null

            val checkOutDate = booking.checkOut?.let { raw -> runCatching { LocalDate.parse(raw) }.getOrNull() }
            if (checkOutDate != null && checkOutDate.isBefore(today)) return@mapNotNull null

            val verified = booking.hasVerifiedAccommodationCoordinates()
            val hasEntrance = booking.accommodationEntranceLatitude != null &&
                booking.accommodationEntranceLongitude != null
            ArDestination(
                destinationType = "ACCOMMODATION",
                destinationId = accId,
                name = booking.accommodationName ?: "Đơn đặt ${booking.bookingCode}",
                subtitle = booking.roomName ?: "Đặt phòng sắp tới",
                city = booking.accommodationCity,
                address = null,
                thumbnailPath = null,
                latitude = booking.resolveAccommodationNavigationLatitude(),
                longitude = booking.resolveAccommodationNavigationLongitude(),
                isEntrancePin = verified && hasEntrance,
                coordinateVerified = verified,
                category = ArDestinationCategory.UPCOMING_BOOKING,
                badgeLabel = "Đơn sắp tới • ${booking.bookingCode}"
            )
        }
    }

    fun fromBackendItem(item: ArDestinationItemDto): ArDestination {
        val verified = item.hasVerifiedCoordinates()
        val hasEntrance = item.entranceLatitude != null && item.entranceLongitude != null
        val isTour = item.destinationType.equals("TOUR_MEETING_POINT", ignoreCase = true)
        return ArDestination(
            destinationType = item.destinationType,
            destinationId = item.destinationId,
            name = item.name,
            subtitle = item.subtitle,
            city = item.city,
            address = item.address,
            thumbnailPath = item.thumbnailUrl,
            latitude = item.resolveNavigationLatitude(),
            longitude = item.resolveNavigationLongitude(),
            isEntrancePin = verified && hasEntrance,
            coordinateVerified = verified,
            category = if (isTour) {
                ArDestinationCategory.TOUR_MEETING_POINT
            } else {
                ArDestinationCategory.ACCOMMODATION
            },
            badgeLabel = if (isTour) "Điểm hẹn tour" else null
        )
    }

    suspend fun loadPrioritizedCatalog(
        api: TravelMateApi,
        sessionManager: SessionManager,
        viewedAccommodation: AccommodationSummary?,
        activelyViewing: Boolean
    ): List<ArDestination> {
        val combined = mutableListOf<ArDestination>()

        if (viewedAccommodation != null) {
            combined += fromViewedAccommodation(viewedAccommodation, activelyViewing)
        }

        if (sessionManager.getToken() != null) {
            runCatching { api.getMyBookings() }
                .getOrNull()
                ?.takeIf { it.success }
                ?.data
                ?.let { bookings -> combined += fromUpcomingBookings(bookings) }
        }

        val backendRes = api.getArDestinations("")
        if (backendRes.success) {
            backendRes.data.orEmpty().forEach { dto ->
                combined += fromBackendItem(dto)
            }
        } else {
            throw IllegalStateException(backendRes.message ?: "Không tải được danh sách điểm đến AR.")
        }

        return ArDestinationSorter.prioritizeAndFilter(combined)
    }
}
