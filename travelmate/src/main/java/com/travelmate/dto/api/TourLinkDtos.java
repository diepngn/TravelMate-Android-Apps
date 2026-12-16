package com.travelmate.dto.api;

import com.travelmate.entity.enums.TourAccommodationRole;
import com.travelmate.service.pricing.PricingDtos.RoomChildPolicyDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class TourLinkDtos {

    private TourLinkDtos() {
    }

    public record TourStaySegmentDto(
            Long id,
            Long tourId,
            Integer segmentOrder,
            String title,
            String destinationCity,
            Long destinationId,
            String destinationSlug,
            Integer checkInOffsetDays,
            Integer nights,
            boolean requiredStay,
            String note,
            LocalDate resolvedCheckIn,
            LocalDate resolvedCheckOut,
            boolean stayIncludedInTourPrice
    ) {
        public TourStaySegmentDto(
                Long id,
                Long tourId,
                Integer segmentOrder,
                String title,
                String destinationCity,
                Long destinationId,
                String destinationSlug,
                Integer checkInOffsetDays,
                Integer nights,
                boolean requiredStay,
                String note,
                LocalDate resolvedCheckIn,
                LocalDate resolvedCheckOut
        ) {
            this(id, tourId, segmentOrder, title, destinationCity, destinationId, destinationSlug,
                    checkInOffsetDays, nights, requiredStay, note, resolvedCheckIn, resolvedCheckOut, false);
        }
    }

    public record LinkedRoomOptionDto(
            Long roomId,
            String roomCode,
            String roomName,
            String bedType,
            Integer capacity,
            BigDecimal pricePerNight,
            BigDecimal effectiveNightlyPrice,
            Integer availableQuantity,
            boolean availableForBooking,
            String imageUrl,
            boolean defaultForTour,
            RoomChildPolicyDto childPolicy
    ) {
        public LinkedRoomOptionDto(
                Long roomId,
                String roomCode,
                String roomName,
                String bedType,
                Integer capacity,
                BigDecimal pricePerNight,
                BigDecimal effectiveNightlyPrice,
                Integer availableQuantity,
                boolean availableForBooking,
                String imageUrl,
                boolean defaultForTour
        ) {
            this(roomId, roomCode, roomName, bedType, capacity, pricePerNight, effectiveNightlyPrice,
                    availableQuantity, availableForBooking, imageUrl, defaultForTour, null);
        }
    }

    public record LinkedAccommodationOptionDto(
            Long linkId,
            Long tourId,
            Long segmentId,
            Long accommodationId,
            String accommodationName,
            String propertyType,
            String city,
            String address,
            String thumbnailUrl,
            Double rating,
            Integer starRating,
            Integer reviewCount,
            String packageRole,
            String packageRoleLabel,
            BigDecimal comboDiscountPercent,
            boolean recommended,
            boolean active,
            String specialNote,
            BigDecimal minRoomPrice,
            List<LinkedRoomOptionDto> availableRooms,
            Double latitude,
            Double longitude,
            Double entranceLatitude,
            Double entranceLongitude,
            boolean coordinateVerified
    ) {
        public LinkedAccommodationOptionDto(
                Long linkId,
                Long tourId,
                Long segmentId,
                Long accommodationId,
                String accommodationName,
                String propertyType,
                String city,
                String address,
                String thumbnailUrl,
                Double rating,
                Integer starRating,
                Integer reviewCount,
                String packageRole,
                String packageRoleLabel,
                BigDecimal comboDiscountPercent,
                boolean recommended,
                boolean active,
                String specialNote,
                BigDecimal minRoomPrice,
                List<LinkedRoomOptionDto> availableRooms
        ) {
            this(linkId, tourId, segmentId, accommodationId, accommodationName, propertyType, city, address,
                    thumbnailUrl, rating, starRating, reviewCount, packageRole, packageRoleLabel,
                    comboDiscountPercent, recommended, active, specialNote, minRoomPrice, availableRooms,
                    null, null, null, null, false);
        }
    }

    public record SegmentStayOptionsDto(
            TourStaySegmentDto segment,
            List<LinkedAccommodationOptionDto> accommodations
    ) {
    }

    public record TourStayOptionsResponse(
            Long tourId,
            String tourCode,
            String tourType,
            Long departureId,
            LocalDate departureDate,
            LocalDate returnDate,
            List<SegmentStayOptionsDto> segments,
            List<LinkedAccommodationOptionDto> dayTourSuggestedAccommodations
    ) {
    }

    public record RecommendedTourSuggestionDto(
            Long tourId,
            String tourCode,
            String name,
            String slug,
            String tourType,
            String tourTypeLabel,
            String durationLabel,
            String departureLocation,
            String destinationSummary,
            String thumbnailUrl,
            BigDecimal startingAdultPrice,
            LocalDate nextDepartureDate,
            int availableSlotsOnNextDeparture,
            BigDecimal rating,
            Integer reviewCount,
            String relationType,
            String relationReason,
            BigDecimal comboDiscountPercent
    ) {
    }

    public record MatchingDayTourDepartureDto(
            Long departureId,
            String departureCode,
            LocalDate departureDate,
            String departureTime,
            String meetingPoint,
            BigDecimal adultPrice,
            BigDecimal childPrice,
            int remainingSlots
    ) {
    }

    public record SuggestedDayTourItemDto(
            Long tourId,
            String tourCode,
            String name,
            String durationLabel,
            String highlights,
            String transportMode,
            String thumbnailUrl,
            BigDecimal rating,
            Integer reviewCount,
            List<MatchingDayTourDepartureDto> matchingDepartures
    ) {
    }

    public record SuggestedDayToursForBookingResponse(
            Long bookingId,
            String bookingCode,
            Long accommodationId,
            String accommodationName,
            String city,
            LocalDate checkIn,
            LocalDate checkOut,
            int guests,
            List<SuggestedDayTourItemDto> suggestedTours
    ) {
    }

    public record StaySegmentUpsertRequest(
            @NotNull(message = "Thiếu thứ tự chặng lưu trú")
            @Min(value = 1, message = "Thứ tự chặng phải >= 1")
            Integer segmentOrder,

            @NotBlank(message = "Thiếu tiêu đề chặng lưu trú")
            String title,

            @NotBlank(message = "Thiếu thành phố lưu trú")
            String destinationCity,

            Long destinationId,

            @NotNull(message = "Thiếu số ngày lệch check-in")
            @Min(value = 0, message = "Số ngày lệch không hợp lệ")
            Integer checkInOffsetDays,

            @NotNull(message = "Thiếu số đêm lưu trú")
            @Min(value = 1, message = "Mỗi chặng phải có ít nhất 1 đêm")
            Integer nights,

            Boolean requiredStay,
            String note,
            Boolean stayIncludedInTourPrice
    ) {
        public StaySegmentUpsertRequest(
                Integer segmentOrder,
                String title,
                String destinationCity,
                Long destinationId,
                Integer checkInOffsetDays,
                Integer nights,
                Boolean requiredStay,
                String note
        ) {
            this(segmentOrder, title, destinationCity, destinationId, checkInOffsetDays, nights, requiredStay, note, false);
        }
    }

    public record ReplaceStaySegmentsRequest(
            @Valid
            List<StaySegmentUpsertRequest> segments
    ) {
    }

    public record LinkAccommodationRequest(
            Long segmentId,

            @NotNull(message = "Thiếu mã cơ sở lưu trú")
            Long accommodationId,

            Long defaultRoomId,

            TourAccommodationRole packageRole,

            @DecimalMin(value = "0.0", message = "Giảm giá combo phải >= 0%")
            @DecimalMax(value = "50.0", message = "Giảm giá combo tối đa 50%")
            BigDecimal comboDiscountPercent,

            Integer displayOrder,
            Boolean recommended,
            Boolean active,
            String specialNote
    ) {
    }
}
