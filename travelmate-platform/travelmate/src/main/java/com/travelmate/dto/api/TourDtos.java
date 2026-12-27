package com.travelmate.dto.api;

import com.travelmate.entity.Tour;
import com.travelmate.entity.TourDeparture;
import com.travelmate.entity.TourItineraryDay;
import com.travelmate.entity.enums.ChildPricingType;
import com.travelmate.entity.enums.TourDepartureStatus;
import com.travelmate.entity.enums.TourStatus;
import com.travelmate.entity.enums.TourType;
import com.travelmate.service.CustomerLocalizationService;
import com.travelmate.service.pricing.PricingDtos.TourChildPolicyDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;

public final class TourDtos {

    private TourDtos() {
    }

    public record TourCategoryDto(
            Long id,
            String code,
            String name,
            String slug,
            String description,
            Integer displayOrder,
            boolean active,
            long tourCount
    ) {
        public static TourCategoryDto from(com.travelmate.entity.TourCategory c, long tourCount) {
            return new TourCategoryDto(
                    c.getId(),
                    c.getCode(),
                    CustomerLocalizationService.translate(c.getName()),
                    c.getSlug(),
                    CustomerLocalizationService.translate(c.getDescription()),
                    c.getDisplayOrder(),
                    Boolean.TRUE.equals(c.getActive()),
                    tourCount
            );
        }
    }

    public record TourCategoryUpsertRequest(
            @NotBlank(message = "Mã danh mục không được để trống")
            String code,
            @NotBlank(message = "Tên danh mục không được để trống")
            String name,
            String description,
            Integer displayOrder,
            Boolean active
    ) {
    }

    public record TourDestinationStopDto(
            Long id,
            String name,
            String slug,
            String region
    ) {
        public static TourDestinationStopDto from(com.travelmate.entity.TravelDestination d) {
            return new TourDestinationStopDto(
                    d.getId(),
                    CustomerLocalizationService.translate(d.getName()),
                    d.getSlug(),
                    d.getRegion() != null ? d.getRegion().name() : null);
        }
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
                    CustomerLocalizationService.translate(d.getTitle()),
                    CustomerLocalizationService.translate(d.getDestinationCity()),
                    CustomerLocalizationService.translate(d.getAttractions()),
                    CustomerLocalizationService.translate(d.getMeals()),
                    CustomerLocalizationService.translate(d.getStayCity()),
                    CustomerLocalizationService.translate(d.getDescription())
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
            boolean meetingCoordinateVerified,
            boolean bookable,
            String availabilityCode,
            String availabilityMessage,
            LocalDateTime bookingDeadline,
            BigDecimal infantPrice,
            BigDecimal adultPriceOverride,
            BigDecimal childPriceOverride,
            BigDecimal infantPriceOverride,
            BigDecimal childPricePercentageOverride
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
                    note, null, null, false,
                    "OPEN".equals(status) && (remainingSlots != null && remainingSlots > 0),
                    "OPEN".equals(status) && (remainingSlots != null && remainingSlots > 0) ? "BOOKABLE" : "CLOSED",
                    null, null, null, null, null, null, null);
        }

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
                String note,
                Double meetingLatitude,
                Double meetingLongitude,
                boolean meetingCoordinateVerified
        ) {
            this(id, tourId, departureCode, departureDate, returnDate, departureTime, meetingPoint,
                    adultPrice, childPrice, maxCapacity, bookedGuests, remainingSlots, status, statusLabel,
                    note, meetingLatitude, meetingLongitude, meetingCoordinateVerified,
                    "OPEN".equals(status) && (remainingSlots != null && remainingSlots > 0),
                    "OPEN".equals(status) && (remainingSlots != null && remainingSlots > 0) ? "BOOKABLE" : "CLOSED",
                    null, null, null, null, null, null, null);
        }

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
                String note,
                Double meetingLatitude,
                Double meetingLongitude,
                boolean meetingCoordinateVerified,
                boolean bookable,
                String availabilityCode,
                String availabilityMessage,
                LocalDateTime bookingDeadline
        ) {
            this(id, tourId, departureCode, departureDate, returnDate, departureTime, meetingPoint,
                    adultPrice, childPrice, maxCapacity, bookedGuests, remainingSlots, status, statusLabel,
                    note, meetingLatitude, meetingLongitude, meetingCoordinateVerified,
                    bookable, availabilityCode, availabilityMessage, bookingDeadline,
                    null, null, null, null, null);
        }

        public static TourDepartureDto from(TourDeparture dep) {
            return from(dep, LocalDateTime.now(TourDeparture.VIETNAM_ZONE));
        }

        public static TourDepartureDto from(TourDeparture dep, LocalDateTime referenceNow) {
            TourDepartureStatus st = dep.getStatus();
            Tour tour = dep.getTour();
            TourDeparture.AvailabilityEvaluation eval = dep.evaluateAvailability(null, 1, referenceNow);
            boolean en = CustomerLocalizationService.isEnLocale();
            String depStatusLabel = null;
            if (st != null) {
                depStatusLabel = en ? switch (st) {
                    case OPEN -> "Open";
                    case FULL -> "Sold out";
                    case CLOSED -> "Closed";
                    case CANCELLED -> "Cancelled";
                } : st.getDisplayName();
            }
            return new TourDepartureDto(
                    dep.getId(),
                    tour != null ? tour.getId() : null,
                    dep.getDepartureCode(),
                    dep.getDepartureDate(),
                    dep.getReturnDate(),
                    dep.getDepartureTime(),
                    CustomerLocalizationService.translate(dep.getMeetingPoint()),
                    dep.resolveEffectiveAdultPrice(tour),
                    dep.resolveEffectiveChildPrice(tour),
                    dep.getMaxCapacity(),
                    dep.getBookedGuests(),
                    dep.getRemainingSlots(),
                    st != null ? st.name() : null,
                    depStatusLabel,
                    CustomerLocalizationService.translate(dep.getNote()),
                    dep.getMeetingLatitude(),
                    dep.getMeetingLongitude(),
                    dep.hasUsableMeetingCoordinates(),
                    eval.bookable(),
                    eval.code().name(),
                    eval.message(),
                    eval.bookingDeadline(),
                    dep.resolveEffectiveInfantPrice(tour),
                    dep.getAdultPriceOverride(),
                    dep.getChildPriceOverride(),
                    dep.getInfantPriceOverride(),
                    dep.getChildPricePercentageOverride()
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
            boolean featured,
            Long categoryId,
            String categoryCode,
            String categoryName,
            BigDecimal baseInfantPrice,
            TourChildPolicyDto childPolicy
    ) {
        public TourSummaryDto(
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
            this(id, tourCode, name, slug, tourType, tourTypeLabel, departureLocation, destinationSummary,
                    primaryDestinationId, primaryDestinationName, primaryDestinationSlug, shortDescription,
                    thumbnailUrl, durationLabel, days, nights, requiresAccommodation, transportMode, organizerName,
                    startingAdultPrice, baseAdultPrice, baseChildPrice, nextDepartureDate, availableDeparturesCount,
                    totalRemainingSlots, rating, reviewCount, status, featured, null, null, null, null, null);
        }

        public TourSummaryDto(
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
                boolean featured,
                Long categoryId,
                String categoryCode,
                String categoryName
        ) {
            this(id, tourCode, name, slug, tourType, tourTypeLabel, departureLocation, destinationSummary,
                    primaryDestinationId, primaryDestinationName, primaryDestinationSlug, shortDescription,
                    thumbnailUrl, durationLabel, days, nights, requiresAccommodation, transportMode, organizerName,
                    startingAdultPrice, baseAdultPrice, baseChildPrice, nextDepartureDate, availableDeparturesCount,
                    totalRemainingSlots, rating, reviewCount, status, featured, categoryId, categoryCode, categoryName,
                    null, null);
        }

        public static TourSummaryDto from(Tour t, List<TourDeparture> departures, LocalDate referenceToday) {
            LocalDate today = referenceToday != null ? referenceToday : LocalDate.now(TourDeparture.VIETNAM_ZONE);
            LocalDateTime effectiveNow = today.equals(LocalDate.now(TourDeparture.VIETNAM_ZONE))
                    ? LocalDateTime.now(TourDeparture.VIETNAM_ZONE)
                    : LocalDateTime.of(today, LocalTime.MIDNIGHT);
            List<TourDeparture> openUpcoming = departures.stream()
                    .filter(d -> d.evaluateAvailability(null, 1, effectiveNow).bookable())
                    .toList();

            List<TourDeparture> visibleFuture = departures.stream()
                    .filter(d -> d.getDepartureDate() != null
                            && !d.getDepartureDate().isBefore(today)
                            && d.getStatus() != TourDepartureStatus.CANCELLED
                            && d.getStatus() != TourDepartureStatus.CLOSED)
                    .toList();

            BigDecimal minAdult = openUpcoming.stream()
                    .map(d -> d.resolveEffectiveAdultPrice(t))
                    .min(Comparator.naturalOrder())
                    .orElseGet(() -> visibleFuture.stream()
                            .map(d -> d.resolveEffectiveAdultPrice(t))
                            .min(Comparator.naturalOrder())
                            .orElse(t.getBaseAdultPrice()));

            LocalDate nextDep = openUpcoming.stream()
                    .map(TourDeparture::getDepartureDate)
                    .min(Comparator.naturalOrder())
                    .orElseGet(() -> visibleFuture.stream()
                            .map(TourDeparture::getDepartureDate)
                            .min(Comparator.naturalOrder())
                            .orElse(null));

            int totalRemaining = openUpcoming.stream()
                    .mapToInt(TourDeparture::getRemainingSlots)
                    .sum();

            return new TourSummaryDto(
                    t.getId(),
                    t.getTourCode(),
                    CustomerLocalizationService.translate(t.getName()),
                    t.getSlug(),
                    t.getTourType() != null ? t.getTourType().name() : null,
                    t.getTourType() != null ? CustomerLocalizationService.translate(t.getTourType().getDisplayName()) : null,
                    CustomerLocalizationService.translate(t.getDepartureLocation()),
                    CustomerLocalizationService.translate(t.getDestinationSummary()),
                    t.getPrimaryDestination() != null ? t.getPrimaryDestination().getId() : null,
                    t.getPrimaryDestination() != null ? CustomerLocalizationService.translate(t.getPrimaryDestination().getName()) : null,
                    t.getPrimaryDestination() != null ? t.getPrimaryDestination().getSlug() : null,
                    CustomerLocalizationService.translate(t.getShortDescription()),
                    t.getThumbnailUrl(),
                    CustomerLocalizationService.translate(t.getDurationLabel()),
                    t.getDays(),
                    t.getNights(),
                    Boolean.TRUE.equals(t.getRequiresAccommodation()),
                    CustomerLocalizationService.translate(t.getTransportMode()),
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
                    Boolean.TRUE.equals(t.getFeatured()),
                    t.getCategory() != null ? t.getCategory().getId() : null,
                    t.getCategory() != null ? t.getCategory().getCode() : null,
                    t.getCategory() != null ? CustomerLocalizationService.translate(t.getCategory().getName()) : null,
                    t.getBaseInfantPrice(),
                    TourChildPolicyDto.from(t, null)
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
            List<TourLinkDtos.TourStaySegmentDto> staySegments,
            Long categoryId,
            String categoryCode,
            String categoryName,
            List<TourDestinationStopDto> destinations,
            BigDecimal baseInfantPrice,
            TourChildPolicyDto childPolicy
    ) {
        public TourDetailDto(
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
            this(id, tourCode, name, slug, tourType, tourTypeLabel, departureLocation, destinationSummary,
                    primaryDestinationId, primaryDestinationName, primaryDestinationSlug, destinationsText,
                    shortDescription, description, thumbnailUrl, galleryUrls, durationLabel, days, nights,
                    requiresAccommodation, highlights, transportMode, organizerName, includedServices,
                    excludedServices, startingAdultPrice, baseAdultPrice, baseChildPrice, defaultMaxGuests,
                    cancellationPolicy, freeCancelHoursBefore, rating, reviewCount, status, featured,
                    createdAt, itineraryDays, departures, staySegments, null, null, null, List.of(), null, null);
        }

        public TourDetailDto(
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
                List<TourLinkDtos.TourStaySegmentDto> staySegments,
                Long categoryId,
                String categoryCode,
                String categoryName,
                List<TourDestinationStopDto> destinations
        ) {
            this(id, tourCode, name, slug, tourType, tourTypeLabel, departureLocation, destinationSummary,
                    primaryDestinationId, primaryDestinationName, primaryDestinationSlug, destinationsText,
                    shortDescription, description, thumbnailUrl, galleryUrls, durationLabel, days, nights,
                    requiresAccommodation, highlights, transportMode, organizerName, includedServices,
                    excludedServices, startingAdultPrice, baseAdultPrice, baseChildPrice, defaultMaxGuests,
                    cancellationPolicy, freeCancelHoursBefore, rating, reviewCount, status, featured,
                    createdAt, itineraryDays, departures, staySegments, categoryId, categoryCode, categoryName,
                    destinations, null, null);
        }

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
            LocalDate today = referenceToday != null ? referenceToday : LocalDate.now(TourDeparture.VIETNAM_ZONE);
            LocalDateTime effectiveNow = today.equals(LocalDate.now(TourDeparture.VIETNAM_ZONE))
                    ? LocalDateTime.now(TourDeparture.VIETNAM_ZONE)
                    : LocalDateTime.of(today, LocalTime.MIDNIGHT);
            BigDecimal minAdult = departures.stream()
                    .filter(d -> d.evaluateAvailability(null, 1, effectiveNow).bookable())
                    .map(d -> d.resolveEffectiveAdultPrice(t))
                    .min(Comparator.naturalOrder())
                    .orElse(t.getBaseAdultPrice());

            List<TourDestinationStopDto> destStops = t.getDestinations() != null
                    ? t.getDestinations().stream()
                        .filter(java.util.Objects::nonNull)
                        .map(TourDestinationStopDto::from)
                        .toList()
                    : List.of();

            return new TourDetailDto(
                    t.getId(),
                    t.getTourCode(),
                    CustomerLocalizationService.translate(t.getName()),
                    t.getSlug(),
                    t.getTourType() != null ? t.getTourType().name() : null,
                    t.getTourType() != null ? CustomerLocalizationService.translate(t.getTourType().getDisplayName()) : null,
                    CustomerLocalizationService.translate(t.getDepartureLocation()),
                    CustomerLocalizationService.translate(t.getDestinationSummary()),
                    t.getPrimaryDestination() != null ? t.getPrimaryDestination().getId() : null,
                    t.getPrimaryDestination() != null ? CustomerLocalizationService.translate(t.getPrimaryDestination().getName()) : null,
                    t.getPrimaryDestination() != null ? t.getPrimaryDestination().getSlug() : null,
                    CustomerLocalizationService.translate(t.getDestinationsText()),
                    CustomerLocalizationService.translate(t.getShortDescription()),
                    CustomerLocalizationService.translate(t.getDescription()),
                    t.getThumbnailUrl(),
                    t.resolveGalleryList(),
                    CustomerLocalizationService.translate(t.getDurationLabel()),
                    t.getDays(),
                    t.getNights(),
                    Boolean.TRUE.equals(t.getRequiresAccommodation()),
                    CustomerLocalizationService.translate(t.getHighlights()),
                    CustomerLocalizationService.translate(t.getTransportMode()),
                    t.getOrganizerName(),
                    CustomerLocalizationService.translate(t.getIncludedServices()),
                    CustomerLocalizationService.translate(t.getExcludedServices()),
                    minAdult,
                    t.getBaseAdultPrice(),
                    t.getBaseChildPrice(),
                    t.getDefaultMaxGuests(),
                    CustomerLocalizationService.translate(t.getCancellationPolicy()),
                    t.getFreeCancelHoursBefore(),
                    t.getRating(),
                    t.getReviewCount(),
                    t.getStatus() != null ? t.getStatus().name() : null,
                    Boolean.TRUE.equals(t.getFeatured()),
                    t.getCreatedAt(),
                    itinerary.stream().map(TourItineraryDayDto::from).toList(),
                    departures.stream().map(TourDepartureDto::from).toList(),
                    staySegments != null ? staySegments : List.of(),
                    t.getCategory() != null ? t.getCategory().getId() : null,
                    t.getCategory() != null ? t.getCategory().getCode() : null,
                    t.getCategory() != null ? CustomerLocalizationService.translate(t.getCategory().getName()) : null,
                    destStops,
                    t.getBaseInfantPrice(),
                    TourChildPolicyDto.from(t, null)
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

            @Min(value = 0, message = "Giá người lớn không hợp lệ")
            BigDecimal adultPrice,

            @Min(value = 0, message = "Giá trẻ em không hợp lệ")
            BigDecimal childPrice,

            @NotNull(message = "Thiếu sức chứa tối đa")
            @Min(value = 1, message = "Sức chứa phải >= 1")
            Integer maxCapacity,

            TourDepartureStatus status,
            String note,
            Double meetingLatitude,
            Double meetingLongitude,
            Boolean meetingCoordinateVerified,
            @Min(value = 0, message = "Giá trẻ nhỏ không hợp lệ")
            BigDecimal infantPrice,
            @Min(value = 0, message = "Giá người lớn ghi đè không hợp lệ")
            BigDecimal adultPriceOverride,
            @Min(value = 0, message = "Giá trẻ em ghi đè không hợp lệ")
            BigDecimal childPriceOverride,
            @Min(value = 0, message = "Giá trẻ nhỏ ghi đè không hợp lệ")
            BigDecimal infantPriceOverride,
            BigDecimal childPricePercentageOverride,
            Boolean inheritTourPrices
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
                    adultPrice, childPrice, maxCapacity, status, note, null, null, null,
                    null, null, null, null, null, null);
        }

        public TourDepartureUpsertRequest(
                String departureCode,
                LocalDate departureDate,
                String departureTime,
                String meetingPoint,
                BigDecimal adultPrice,
                BigDecimal childPrice,
                Integer maxCapacity,
                TourDepartureStatus status,
                String note,
                Double meetingLatitude,
                Double meetingLongitude,
                Boolean meetingCoordinateVerified
        ) {
            this(departureCode, departureDate, departureTime, meetingPoint,
                    adultPrice, childPrice, maxCapacity, status, note,
                    meetingLatitude, meetingLongitude, meetingCoordinateVerified,
                    null, null, null, null, null, null);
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
            List<TourDepartureUpsertRequest> departures,

            Long categoryId,
            List<Long> destinationIds,

            @Min(value = 0, message = "Giá trẻ nhỏ mặc định không hợp lệ")
            BigDecimal baseInfantPrice,
            ChildPricingType childPricingType,
            BigDecimal childPricePercentage,
            BigDecimal infantPricePercentage,
            @Min(value = 0)
            Integer infantMaxAge,
            @Min(value = 0)
            Integer childMinAge,
            @Min(value = 1)
            Integer adultMinAge,
            Boolean infantConsumesSlot,
            Boolean childConsumesSlot,
            Boolean childPolicyConfigured
    ) {
        public TourUpsertRequest(
                String tourCode,
                String name,
                String slug,
                TourType tourType,
                String departureLocation,
                String destinationSummary,
                Long primaryDestinationId,
                String destinationsText,
                String shortDescription,
                String description,
                String thumbnailUrl,
                List<String> galleryUrls,
                String durationLabel,
                Integer days,
                Integer nights,
                Boolean requiresAccommodation,
                String highlights,
                String transportMode,
                String organizerName,
                String includedServices,
                String excludedServices,
                BigDecimal baseAdultPrice,
                BigDecimal baseChildPrice,
                Integer defaultMaxGuests,
                String cancellationPolicy,
                Integer freeCancelHoursBefore,
                TourStatus status,
                Boolean featured,
                List<TourItineraryDayInput> itineraryDays,
                List<TourDepartureUpsertRequest> departures
        ) {
            this(tourCode, name, slug, tourType, departureLocation, destinationSummary, primaryDestinationId,
                    destinationsText, shortDescription, description, thumbnailUrl, galleryUrls, durationLabel,
                    days, nights, requiresAccommodation, highlights, transportMode, organizerName,
                    includedServices, excludedServices, baseAdultPrice, baseChildPrice, defaultMaxGuests,
                    cancellationPolicy, freeCancelHoursBefore, status, featured, itineraryDays, departures,
                    null, null, null, null, null, null, null, null, null, null, null, null);
        }

        public TourUpsertRequest(
                String tourCode,
                String name,
                String slug,
                TourType tourType,
                String departureLocation,
                String destinationSummary,
                Long primaryDestinationId,
                String destinationsText,
                String shortDescription,
                String description,
                String thumbnailUrl,
                List<String> galleryUrls,
                String durationLabel,
                Integer days,
                Integer nights,
                Boolean requiresAccommodation,
                String highlights,
                String transportMode,
                String organizerName,
                String includedServices,
                String excludedServices,
                BigDecimal baseAdultPrice,
                BigDecimal baseChildPrice,
                Integer defaultMaxGuests,
                String cancellationPolicy,
                Integer freeCancelHoursBefore,
                TourStatus status,
                Boolean featured,
                List<TourItineraryDayInput> itineraryDays,
                List<TourDepartureUpsertRequest> departures,
                Long categoryId,
                List<Long> destinationIds
        ) {
            this(tourCode, name, slug, tourType, departureLocation, destinationSummary, primaryDestinationId,
                    destinationsText, shortDescription, description, thumbnailUrl, galleryUrls, durationLabel,
                    days, nights, requiresAccommodation, highlights, transportMode, organizerName,
                    includedServices, excludedServices, baseAdultPrice, baseChildPrice, defaultMaxGuests,
                    cancellationPolicy, freeCancelHoursBefore, status, featured, itineraryDays, departures,
                    categoryId, destinationIds, null, null, null, null, null, null, null, null, null, null);
        }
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
            String sortBy,
            Long categoryId,
            String categoryCode,
            String departureLocation
    ) {
        public TourSearchCriteria(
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
                String sortBy,
                Long categoryId,
                String categoryCode
        ) {
            this(keyword, destinationId, destination, tourType, departureDate, guests, minPrice, maxPrice,
                    minDays, maxDays, hasAccommodation, availableOnly, minRating, sortBy, categoryId, categoryCode, null);
        }

        public TourSearchCriteria(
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
            this(keyword, destinationId, destination, tourType, departureDate, guests, minPrice, maxPrice,
                    minDays, maxDays, hasAccommodation, availableOnly, minRating, sortBy, null, null, null);
        }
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
            LocalDateTime createdAt,
            boolean hidden
    ) {
        public TourReviewDto(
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
            this(id, tourId, tourCode, tourName, authorName, authorAvatarUrl, rating, comment, createdAt, false);
        }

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
                    r.getCreatedAt(),
                    Boolean.TRUE.equals(r.getIsHidden())
            );
        }
    }
}
