package com.travelmate.dto.api;

import com.travelmate.entity.Tour;
import com.travelmate.entity.TourDeparture;
import com.travelmate.entity.TourItineraryDay;
import com.travelmate.entity.enums.TourDepartureStatus;
import com.travelmate.entity.enums.TourStatus;
import com.travelmate.entity.enums.TourType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

public final class TourDtos {

    private TourDtos() {
    }

    public record TourItineraryDayDto(
            Long id,
            Integer dayNumber,
            String title,
            String destinationCity,
            String attractions,
            String meals,
            String stayCity,
            String description
    ) {
        public static TourItineraryDayDto from(TourItineraryDay d) {
            return new TourItineraryDayDto(
                    d.getId(),
                    d.getDayNumber(),
                    d.getTitle(),
                    d.getDestinationCity(),
                    d.getAttractions(),
                    d.getMeals(),
                    d.getStayCity(),
                    d.getDescription()
            );
        }
    }

    public record TourDepartureDto(
            Long id,
            Long tourId,
            String departureCode,
            LocalDate departureDate,
            LocalDate returnDate,
            String departureTime,
            String meetingPoint,
            BigDecimal adultPrice,
            BigDecimal childPrice,
            Integer maxCapacity,
            Integer bookedGuests,
            Integer remainingSlots,
            String status,
            String statusLabel,
            String note,
            Double meetingLatitude,
            Double meetingLongitude,
            boolean meetingCoordinateVerified
    ) {
        public TourDepartureDto(
                Long id,
                Long tourId,
                String departureCode,
                LocalDate departureDate,
                LocalDate returnDate,
                String departureTime,
                String meetingPoint,
                BigDecimal adultPrice,
                BigDecimal childPrice,
                Integer maxCapacity,
                Integer bookedGuests,
                Integer remainingSlots,
                String status,
                String statusLabel,
                String note
        ) {
            this(id, tourId, departureCode, departureDate, returnDate, departureTime, meetingPoint,
                    adultPrice, childPrice, maxCapacity, bookedGuests, remainingSlots, status, statusLabel,
                    note, null, null, false);
        }

        public static TourDepartureDto from(TourDeparture dep) {
            TourDepartureStatus st = dep.getStatus();
            return new TourDepartureDto(
                    dep.getId(),
                    dep.getTour() != null ? dep.getTour().getId() : null,
                    dep.getDepartureCode(),
                    dep.getDepartureDate(),
                    dep.getReturnDate(),
                    dep.getDepartureTime(),
                    dep.getMeetingPoint(),
                    dep.getAdultPrice(),
                    dep.getChildPrice(),
                    dep.getMaxCapacity(),
                    dep.getBookedGuests(),
                    dep.getRemainingSlots(),
                    st != null ? st.name() : null,
                    st != null ? st.getDisplayName() : null,
                    dep.getNote(),
                    dep.getMeetingLatitude(),
                    dep.getMeetingLongitude(),
                    dep.hasUsableMeetingCoordinates()
            );
        }
    }

    public record TourSummaryDto(
            Long id,
            String tourCode,
            String name,
            String slug,
            String tourType,
            String tourTypeLabel,
            String departureLocation,
            String destinationSummary,
            Long primaryDestinationId,
            String primaryDestinationName,
            String primaryDestinationSlug,
            String shortDescription,
            String thumbnailUrl,
            String durationLabel,
            Integer days,
            Integer nights,
            boolean requiresAccommodation,
            String transportMode,
            String organizerName,
            BigDecimal startingAdultPrice,
            BigDecimal baseAdultPrice,
            BigDecimal baseChildPrice,
            LocalDate nextDepartureDate,
            int availableDeparturesCount,
            int totalRemainingSlots,
            BigDecimal rating,
            Integer reviewCount,
            String status,
            boolean featured
    ) {
        public static TourSummaryDto from(Tour t, List<TourDeparture> departures, LocalDate referenceToday) {
            LocalDate today = referenceToday != null ? referenceToday : LocalDate.now();
            List<TourDeparture> openUpcoming = departures.stream()
                    .filter(d -> d.getStatus() == TourDepartureStatus.OPEN
                            && d.getDepartureDate() != null
                            && !d.getDepartureDate().isBefore(today)
                            && d.getRemainingSlots() > 0)
                    .toList();

            BigDecimal minAdult = openUpcoming.stream()
                    .map(TourDeparture::getAdultPrice)
                    .min(Comparator.naturalOrder())
                    .orElse(t.getBaseAdultPrice());

            LocalDate nextDep = openUpcoming.stream()
                    .map(TourDeparture::getDepartureDate)
                    .min(Comparator.naturalOrder())
                    .orElse(null);

            int totalRemaining = openUpcoming.stream()
                    .mapToInt(TourDeparture::getRemainingSlots)
                    .sum();

            return new TourSummaryDto(
                    t.getId(),
                    t.getTourCode(),
                    t.getName(),
                    t.getSlug(),
                    t.getTourType() != null ? t.getTourType().name() : null,
                    t.getTourType() != null ? t.getTourType().getDisplayName() : null,
                    t.getDepartureLocation(),
                    t.getDestinationSummary(),
                    t.getPrimaryDestination() != null ? t.getPrimaryDestination().getId() : null,
                    t.getPrimaryDestination() != null ? t.getPrimaryDestination().getName() : null,
                    t.getPrimaryDestination() != null ? t.getPrimaryDestination().getSlug() : null,
                    t.getShortDescription(),
                    t.getThumbnailUrl(),
                    t.getDurationLabel(),
                    t.getDays(),
                    t.getNights(),
                    Boolean.TRUE.equals(t.getRequiresAccommodation()),
                    t.getTransportMode(),
                    t.getOrganizerName(),
                    minAdult,
                    t.getBaseAdultPrice(),
                    t.getBaseChildPrice(),
                    nextDep,
                    openUpcoming.size(),
                    totalRemaining,
                    t.getRating(),
                    t.getReviewCount(),
                    t.getStatus() != null ? t.getStatus().name() : null,
                    Boolean.TRUE.equals(t.getFeatured())
            );
        }
    }

    public record TourDetailDto(
            Long id,
            String tourCode,
            String name,
            String slug,
            String tourType,
            String tourTypeLabel,
            String departureLocation,
            String destinationSummary,
            Long primaryDestinationId,
            String primaryDestinationName,
            String primaryDestinationSlug,
            String destinationsText,
            String shortDescription,
            String description,
            String thumbnailUrl,
            List<String> galleryUrls,
            String durationLabel,
            Integer days,
            Integer nights,
            boolean requiresAccommodation,
            String highlights,
            String transportMode,
            String organizerName,
            String includedServices,
            String excludedServices,
            BigDecimal startingAdultPrice,
            BigDecimal baseAdultPrice,
            BigDecimal baseChildPrice,
            Integer defaultMaxGuests,
            String cancellationPolicy,
            Integer freeCancelHoursBefore,
            BigDecimal rating,
            Integer reviewCount,
            String status,
            boolean featured,
            LocalDateTime createdAt,
            List<TourItineraryDayDto> itineraryDays,
            List<TourDepartureDto> departures,
            List<TourLinkDtos.TourStaySegmentDto> staySegments
    ) {
        public static TourDetailDto from(Tour t,
                                         List<TourItineraryDay> itinerary,
                                         List<TourDeparture> departures,
                                         LocalDate referenceToday) {
            return from(t, itinerary, departures, List.of(), referenceToday);
        }

        public static TourDetailDto from(Tour t,
                                         List<TourItineraryDay> itinerary,
                                         List<TourDeparture> departures,
                                         List<TourLinkDtos.TourStaySegmentDto> staySegments,
                                         LocalDate referenceToday) {
            LocalDate today = referenceToday != null ? referenceToday : LocalDate.now();
            BigDecimal minAdult = departures.stream()
                    .filter(d -> d.getStatus() == TourDepartureStatus.OPEN
                            && d.getDepartureDate() != null
                            && !d.getDepartureDate().isBefore(today)
                            && d.getRemainingSlots() > 0)
                    .map(TourDeparture::getAdultPrice)
                    .min(Comparator.naturalOrder())
                    .orElse(t.getBaseAdultPrice());

            return new TourDetailDto(
                    t.getId(),
                    t.getTourCode(),
                    t.getName(),
                    t.getSlug(),
                    t.getTourType() != null ? t.getTourType().name() : null,
                    t.getTourType() != null ? t.getTourType().getDisplayName() : null,
                    t.getDepartureLocation(),
                    t.getDestinationSummary(),
                    t.getPrimaryDestination() != null ? t.getPrimaryDestination().getId() : null,
                    t.getPrimaryDestination() != null ? t.getPrimaryDestination().getName() : null,
                    t.getPrimaryDestination() != null ? t.getPrimaryDestination().getSlug() : null,
                    t.getDestinationsText(),
                    t.getShortDescription(),
                    t.getDescription(),
                    t.getThumbnailUrl(),
                    t.resolveGalleryList(),
                    t.getDurationLabel(),
                    t.getDays(),
                    t.getNights(),
                    Boolean.TRUE.equals(t.getRequiresAccommodation()),
                    t.getHighlights(),
                    t.getTransportMode(),
                    t.getOrganizerName(),
                    t.getIncludedServices(),
                    t.getExcludedServices(),
                    minAdult,
                    t.getBaseAdultPrice(),
                    t.getBaseChildPrice(),
                    t.getDefaultMaxGuests(),
                    t.getCancellationPolicy(),
                    t.getFreeCancelHoursBefore(),
                    t.getRating(),
                    t.getReviewCount(),
                    t.getStatus() != null ? t.getStatus().name() : null,
                    Boolean.TRUE.equals(t.getFeatured()),
                    t.getCreatedAt(),
                    itinerary.stream().map(TourItineraryDayDto::from).toList(),
                    departures.stream().map(TourDepartureDto::from).toList(),
                    staySegments != null ? staySegments : List.of()
            );
        }
    }

    public record TourItineraryDayInput(
            @NotNull(message = "Thiếu thứ tự ngày lịch trình")
            @Min(value = 1, message = "Ngày lịch trình phải >= 1")
            Integer dayNumber,

            @NotBlank(message = "Thiếu tiêu đề ngày lịch trình")
            String title,

            String destinationCity,
            String attractions,
            String meals,
            String stayCity,
            String description
    ) {
    }

    public record TourDepartureUpsertRequest(
            String departureCode,

            @NotNull(message = "Thiếu ngày khởi hành")
            LocalDate departureDate,

            String departureTime,
            String meetingPoint,

            @NotNull(message = "Thiếu giá người lớn")
            @Min(value = 0, message = "Giá người lớn không hợp lệ")
            BigDecimal adultPrice,

            @NotNull(message = "Thiếu giá trẻ em")
            @Min(value = 0, message = "Giá trẻ em không hợp lệ")
            BigDecimal childPrice,

            @NotNull(message = "Thiếu sức chứa tối đa")
            @Min(value = 1, message = "Sức chứa phải >= 1")
            Integer maxCapacity,

            TourDepartureStatus status,
            String note,
            Double meetingLatitude,
            Double meetingLongitude,
            Boolean meetingCoordinateVerified
    ) {
        public TourDepartureUpsertRequest(
                String departureCode,
                LocalDate departureDate,
                String departureTime,
                String meetingPoint,
                BigDecimal adultPrice,
                BigDecimal childPrice,
                Integer maxCapacity,
                TourDepartureStatus status,
                String note
        ) {
            this(departureCode, departureDate, departureTime, meetingPoint,
                    adultPrice, childPrice, maxCapacity, status, note, null, null, null);
        }
    }

    public record TourUpsertRequest(
            @NotBlank(message = "Thiếu mã tour")
            String tourCode,

            @NotBlank(message = "Thiếu tên tour")
            String name,

            String slug,

            @NotNull(message = "Thiếu phân loại tour")
            TourType tourType,

            @NotBlank(message = "Thiếu điểm khởi hành")
            String departureLocation,

            @NotBlank(message = "Thiếu điểm đến")
            String destinationSummary,

            Long primaryDestinationId,
            String destinationsText,
            String shortDescription,
            String description,
            String thumbnailUrl,
            List<String> galleryUrls,
            String durationLabel,

            @NotNull(message = "Thiếu số ngày")
            @Min(value = 1, message = "Số ngày phải >= 1")
            Integer days,

            @NotNull(message = "Thiếu số đêm")
            @Min(value = 0, message = "Số đêm không hợp lệ")
            Integer nights,

            Boolean requiresAccommodation,
            String highlights,
            String transportMode,
            String organizerName,
            String includedServices,
            String excludedServices,

            @NotNull(message = "Thiếu giá người lớn mặc định")
            @Min(value = 0, message = "Giá người lớn không hợp lệ")
            BigDecimal baseAdultPrice,

            @NotNull(message = "Thiếu giá trẻ em mặc định")
            @Min(value = 0, message = "Giá trẻ em không hợp lệ")
            BigDecimal baseChildPrice,

            @NotNull(message = "Thiếu số khách tối đa mặc định")
            @Min(value = 1, message = "Số khách tối đa phải >= 1")
            Integer defaultMaxGuests,

            String cancellationPolicy,
            Integer freeCancelHoursBefore,
            TourStatus status,
            Boolean featured,

            @Valid
            List<TourItineraryDayInput> itineraryDays,

            @Valid
            List<TourDepartureUpsertRequest> departures
    ) {
    }

    public record TourStatusUpdateRequest(
            @NotNull(message = "Thiếu trạng thái tour")
            TourStatus status
    ) {
    }

    public record TourSearchCriteria(
            String keyword,
            Long destinationId,
            String destination,
            TourType tourType,
            LocalDate departureDate,
            Integer guests,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Integer minDays,
            Integer maxDays,
            Boolean hasAccommodation,
            Boolean availableOnly,
            BigDecimal minRating,
            String sortBy
    ) {
    }

    public record CreateTourReviewRequest(
            @NotNull(message = "Vui lòng chọn số sao đánh giá")
            @Min(value = 1, message = "Số sao phải từ 1 đến 5")
            @jakarta.validation.constraints.Max(value = 5, message = "Số sao phải từ 1 đến 5")
            Integer rating,
            String comment
    ) {
    }

    public record TourReviewDto(
            Long id,
            Long tourId,
            String tourCode,
            String tourName,
            String authorName,
            String authorAvatarUrl,
            Integer rating,
            String comment,
            LocalDateTime createdAt
    ) {
        public static TourReviewDto from(com.travelmate.entity.TourReview r) {
            return new TourReviewDto(
                    r.getId(),
                    r.getTour() != null ? r.getTour().getId() : null,
                    r.getTour() != null ? r.getTour().getTourCode() : null,
                    r.getTour() != null ? r.getTour().getName() : null,
                    r.getUser() != null ? r.getUser().getName() : "Khách hàng",
                    r.getUser() != null ? r.getUser().getAvatarUrl() : null,
                    r.getRating(),
                    r.getComment(),
                    r.getCreatedAt()
            );
        }
    }
}
