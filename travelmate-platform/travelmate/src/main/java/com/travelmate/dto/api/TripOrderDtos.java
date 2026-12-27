package com.travelmate.dto.api;

import com.travelmate.entity.*;
import com.travelmate.service.CustomerLocalizationService;
import com.travelmate.service.pricing.PricingDtos.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class TripOrderDtos {

    private TripOrderDtos() {
    }

    public record StaySelectionRequest(
            Long segmentId,

            @NotNull(message = "Thiếu mã cơ sở lưu trú")
            Long accommodationId,

            @NotNull(message = "Thiếu mã loại phòng")
            Long roomId,

            @Min(value = 1, message = "Số lượng phòng tối thiểu là 1")
            @Max(value = 20, message = "Số lượng phòng tối đa là 20")
            int roomQuantity,

            @Min(value = 0, message = "Số giường phụ không hợp lệ")
            Integer extraBedCount,

            @Valid
            List<RoomAllocationInput> roomAllocations
    ) {
        public StaySelectionRequest(
                Long segmentId,
                Long accommodationId,
                Long roomId,
                int roomQuantity
        ) {
            this(segmentId, accommodationId, roomId, roomQuantity, null, null);
        }
    }

    public record PassengerInput(
            @NotBlank(message = "Họ tên hành khách không được để trống")
            String fullName,

            @NotBlank(message = "Loại hành khách không được để trống")
            String passengerType,

            String gender,
            LocalDate dateOfBirth,
            String identityNumber,
            String phone,
            String note,
            Integer ageAtService
    ) {
        public PassengerInput(
                String fullName,
                String passengerType,
                String gender,
                LocalDate dateOfBirth,
                String identityNumber,
                String phone,
                String note
        ) {
            this(fullName, passengerType, gender, dateOfBirth, identityNumber, phone, note, null);
        }
    }

    public record TripOrderQuoteRequest(
            @NotNull(message = "Thiếu mã tour")
            Long tourId,

            @NotNull(message = "Thiếu mã lịch khởi hành")
            Long departureId,

            @Min(value = 1, message = "Số người lớn tối thiểu là 1")
            int adults,

            @Min(value = 0, message = "Số trẻ em không hợp lệ")
            int children,

            String paymentOption,
            Long linkedExistingBookingId,

            @Valid
            List<StaySelectionRequest> staySelections,

            String voucherCode,
            List<Integer> childrenAges,
            Boolean requireExplicitAges,
            Boolean ticketOnly
    ) {
        public TripOrderQuoteRequest(
                Long tourId,
                Long departureId,
                int adults,
                int children,
                String paymentOption,
                Long linkedExistingBookingId,
                List<StaySelectionRequest> staySelections,
                String voucherCode
        ) {
            this(tourId, departureId, adults, children, paymentOption, linkedExistingBookingId,
                    staySelections, voucherCode, null, null, null);
        }

        public TripOrderQuoteRequest(
                Long tourId,
                Long departureId,
                int adults,
                int children,
                String paymentOption,
                Long linkedExistingBookingId,
                List<StaySelectionRequest> staySelections,
                String voucherCode,
                List<Integer> childrenAges,
                Boolean requireExplicitAges
        ) {
            this(tourId, departureId, adults, children, paymentOption, linkedExistingBookingId,
                    staySelections, voucherCode, childrenAges, requireExplicitAges, null);
        }
    }

    public record TripOrderCreateRequest(
            @NotNull(message = "Thiếu mã tour")
            Long tourId,

            @NotNull(message = "Thiếu mã lịch khởi hành")
            Long departureId,

            @Min(value = 1, message = "Số người lớn tối thiểu là 1")
            int adults,

            @Min(value = 0, message = "Số trẻ em không hợp lệ")
            int children,

            @NotBlank(message = "Thiếu phương thức thanh toán")
            String paymentOption,

            @NotBlank(message = "Vui lòng nhập họ tên người liên hệ")
            String customerName,

            @NotBlank(message = "Vui lòng nhập số điện thoại")
            String customerPhone,

            @NotBlank(message = "Vui lòng nhập email")
            @Email(message = "Email không hợp lệ")
            String customerEmail,

            Long linkedExistingBookingId,

            @Valid
            List<StaySelectionRequest> staySelections,

            @Valid
            List<PassengerInput> passengers,

            String voucherCode,
            String note,
            String idempotencyKey,
            Integer expectedRemainingSlots,
            BigDecimal expectedAdultPrice,
            BigDecimal expectedChildPrice,
            List<Integer> childrenAges,
            BigDecimal expectedTotalAmount,
            String quoteSignature,
            Boolean requireExplicitAges
    ) {
        public TripOrderCreateRequest(
                Long tourId,
                Long departureId,
                int adults,
                int children,
                String paymentOption,
                String customerName,
                String customerPhone,
                String customerEmail,
                Long linkedExistingBookingId,
                List<StaySelectionRequest> staySelections,
                List<PassengerInput> passengers,
                String voucherCode,
                String note,
                String idempotencyKey
        ) {
            this(tourId, departureId, adults, children, paymentOption, customerName, customerPhone, customerEmail,
                    linkedExistingBookingId, staySelections, passengers, voucherCode, note, idempotencyKey,
                    null, null, null, null, null, null, null);
        }

        public TripOrderCreateRequest(
                Long tourId,
                Long departureId,
                int adults,
                int children,
                String paymentOption,
                String customerName,
                String customerPhone,
                String customerEmail,
                Long linkedExistingBookingId,
                List<StaySelectionRequest> staySelections,
                List<PassengerInput> passengers,
                String voucherCode,
                String note,
                String idempotencyKey,
                Integer expectedRemainingSlots,
                BigDecimal expectedAdultPrice,
                BigDecimal expectedChildPrice
        ) {
            this(tourId, departureId, adults, children, paymentOption, customerName, customerPhone, customerEmail,
                    linkedExistingBookingId, staySelections, passengers, voucherCode, note, idempotencyKey,
                    expectedRemainingSlots, expectedAdultPrice, expectedChildPrice, null, null, null, null);
        }
    }

    public record SegmentStayQuoteDto(
            Long segmentId,
            Integer segmentOrder,
            String segmentTitle,
            String destinationCity,
            LocalDate checkIn,
            LocalDate checkOut,
            int nights,
            Long accommodationId,
            String accommodationName,
            Long roomId,
            String roomName,
            int roomQuantity,
            BigDecimal basePricePerNight,
            BigDecimal comboDiscountPercent,
            BigDecimal effectivePricePerNight,
            BigDecimal staySubtotal,
            int availableRoomsInRange,
            boolean capacitySufficient,
            boolean stayIncludedInTourPrice,
            BigDecimal extraAdultFeeSubtotal,
            BigDecimal childSurchargeSubtotal,
            int extraBedCount,
            BigDecimal extraBedFeeSubtotal,
            String childPolicySummary,
            List<ChildAgeBreakdownDto> childBreakdowns
    ) {
        public SegmentStayQuoteDto(
                Long segmentId,
                Integer segmentOrder,
                String segmentTitle,
                String destinationCity,
                LocalDate checkIn,
                LocalDate checkOut,
                int nights,
                Long accommodationId,
                String accommodationName,
                Long roomId,
                String roomName,
                int roomQuantity,
                BigDecimal basePricePerNight,
                BigDecimal comboDiscountPercent,
                BigDecimal effectivePricePerNight,
                BigDecimal staySubtotal,
                int availableRoomsInRange,
                boolean capacitySufficient
        ) {
            this(segmentId, segmentOrder, segmentTitle, destinationCity, checkIn, checkOut, nights,
                    accommodationId, accommodationName, roomId, roomName, roomQuantity, basePricePerNight,
                    comboDiscountPercent, effectivePricePerNight, staySubtotal, availableRoomsInRange,
                    capacitySufficient, false, BigDecimal.ZERO, BigDecimal.ZERO, 0, BigDecimal.ZERO, null, List.of());
        }

        public SegmentStayQuoteDto(
                Long segmentId,
                Integer segmentOrder,
                String segmentTitle,
                String destinationCity,
                LocalDate checkIn,
                LocalDate checkOut,
                int nights,
                Long accommodationId,
                String accommodationName,
                Long roomId,
                String roomName,
                int roomQuantity,
                BigDecimal basePricePerNight,
                BigDecimal comboDiscountPercent,
                BigDecimal effectivePricePerNight,
                BigDecimal staySubtotal,
                int availableRoomsInRange,
                boolean capacitySufficient,
                boolean stayIncludedInTourPrice
        ) {
            this(segmentId, segmentOrder, segmentTitle, destinationCity, checkIn, checkOut, nights,
                    accommodationId, accommodationName, roomId, roomName, roomQuantity, basePricePerNight,
                    comboDiscountPercent, effectivePricePerNight, staySubtotal, availableRoomsInRange,
                    capacitySufficient, stayIncludedInTourPrice, BigDecimal.ZERO, BigDecimal.ZERO, 0, BigDecimal.ZERO,
                    null, List.of());
        }
    }

    public record TripOrderQuoteResponse(
            Long tourId,
            String tourCode,
            String tourName,
            String tourType,
            Long departureId,
            String departureCode,
            LocalDate departureDate,
            LocalDate returnDate,
            int adults,
            int children,
            int totalGuests,
            int remainingTourSlots,
            BigDecimal unitAdultPrice,
            BigDecimal unitChildPrice,
            BigDecimal tourSubtotal,
            BigDecimal accommodationSubtotal,
            BigDecimal totalBeforeDiscount,
            String voucherCode,
            BigDecimal discountAmount,
            BigDecimal totalAmount,
            String paymentOption,
            BigDecimal paidAmount,
            BigDecimal remainingAmount,
            List<SegmentStayQuoteDto> staySegments,
            boolean bookable,
            String availabilityMessage,
            int effectiveAdults,
            int effectiveChildren,
            int effectiveInfants,
            int promotedToAdultCount,
            BigDecimal unitInfantPrice,
            BigDecimal adultSubtotal,
            BigDecimal childSubtotal,
            BigDecimal infantSubtotal,
            TourChildPolicyDto tourChildPolicy,
            List<ChildAgeBreakdownDto> tourChildBreakdowns,
            List<PriceLineItemDto> lineItems,
            String quoteSignature
    ) {
        public TripOrderQuoteResponse(
                Long tourId,
                String tourCode,
                String tourName,
                String tourType,
                Long departureId,
                String departureCode,
                LocalDate departureDate,
                LocalDate returnDate,
                int adults,
                int children,
                int totalGuests,
                int remainingTourSlots,
                BigDecimal unitAdultPrice,
                BigDecimal unitChildPrice,
                BigDecimal tourSubtotal,
                BigDecimal accommodationSubtotal,
                BigDecimal totalBeforeDiscount,
                String voucherCode,
                BigDecimal discountAmount,
                BigDecimal totalAmount,
                String paymentOption,
                BigDecimal paidAmount,
                BigDecimal remainingAmount,
                List<SegmentStayQuoteDto> staySegments,
                boolean bookable,
                String availabilityMessage
        ) {
            this(tourId, tourCode, tourName, tourType, departureId, departureCode, departureDate, returnDate,
                    adults, children, totalGuests, remainingTourSlots, unitAdultPrice, unitChildPrice, tourSubtotal,
                    accommodationSubtotal, totalBeforeDiscount, voucherCode, discountAmount, totalAmount,
                    paymentOption, paidAmount, remainingAmount, staySegments, bookable, availabilityMessage,
                    adults, children, 0, 0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                    null, List.of(), List.of(), null);
        }
    }

    public record TourPassengerDto(
            Long id,
            String fullName,
            String passengerType,
            String gender,
            LocalDate dateOfBirth,
            String identityNumber,
            String phone,
            String note,
            Integer ageAtService
    ) {
        public TourPassengerDto(
                Long id,
                String fullName,
                String passengerType,
                String gender,
                LocalDate dateOfBirth,
                String identityNumber,
                String phone,
                String note
        ) {
            this(id, fullName, passengerType, gender, dateOfBirth, identityNumber, phone, note, null);
        }

        public static TourPassengerDto from(TourPassenger p) {
            return new TourPassengerDto(
                    p.getId(),
                    p.getFullName(),
                    p.getPassengerType(),
                    p.getGender(),
                    p.getDateOfBirth(),
                    p.getIdentityNumber(),
                    p.getPhone(),
                    p.getNote(),
                    p.getAgeAtService()
            );
        }
    }

    public record SegmentStayBookingDto(
            Long bookingId,
            String bookingCode,
            Long segmentId,
            String segmentTitle,
            Long accommodationId,
            String accommodationName,
            String accommodationCity,
            Long roomId,
            String roomName,
            LocalDate checkIn,
            LocalDate checkOut,
            Integer roomQuantity,
            BigDecimal comboDiscountPercent,
            BigDecimal totalAmount,
            BigDecimal paidAmount,
            BigDecimal remainingAmount,
            String bookingSource,
            String bookingStatus,
            String paymentStatus,
            String partnerStatus,
            boolean stayIncludedInTourPrice,
            String partnerStatusLabel,
            String accommodationAddress,
            String accommodationThumbnailUrl,
            Double accommodationLatitude,
            Double accommodationLongitude,
            Double accommodationEntranceLatitude,
            Double accommodationEntranceLongitude,
            boolean accommodationCoordinateVerified,
            int nights,
            Integer adults,
            Integer children,
            String remainingPaymentStatus,
            Integer extraBedCount,
            BigDecimal extraAdultFeeSnapshot,
            BigDecimal childSurchargeSnapshot,
            BigDecimal extraBedFeeSnapshot,
            String pricingPolicySummary
    ) {
        public SegmentStayBookingDto(
                Long bookingId,
                String bookingCode,
                Long segmentId,
                String segmentTitle,
                Long accommodationId,
                String accommodationName,
                String accommodationCity,
                Long roomId,
                String roomName,
                LocalDate checkIn,
                LocalDate checkOut,
                Integer roomQuantity,
                BigDecimal comboDiscountPercent,
                BigDecimal totalAmount,
                BigDecimal paidAmount,
                BigDecimal remainingAmount,
                String bookingSource,
                String bookingStatus,
                String paymentStatus,
                String partnerStatus,
                boolean stayIncludedInTourPrice,
                String partnerStatusLabel
        ) {
            this(bookingId, bookingCode, segmentId, segmentTitle, accommodationId, accommodationName,
                    accommodationCity, roomId, roomName, checkIn, checkOut, roomQuantity,
                    comboDiscountPercent, totalAmount, paidAmount, remainingAmount, bookingSource,
                    bookingStatus, paymentStatus, partnerStatus, stayIncludedInTourPrice, partnerStatusLabel,
                    null, null, null, null, null, null, false, 1, null, null, null,
                    0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, null);
        }

        public SegmentStayBookingDto(
                Long bookingId,
                String bookingCode,
                Long segmentId,
                String segmentTitle,
                Long accommodationId,
                String accommodationName,
                String accommodationCity,
                Long roomId,
                String roomName,
                LocalDate checkIn,
                LocalDate checkOut,
                Integer roomQuantity,
                BigDecimal comboDiscountPercent,
                BigDecimal totalAmount,
                BigDecimal paidAmount,
                BigDecimal remainingAmount,
                String bookingSource,
                String bookingStatus,
                String paymentStatus,
                String partnerStatus,
                boolean stayIncludedInTourPrice,
                String partnerStatusLabel,
                String accommodationAddress,
                String accommodationThumbnailUrl,
                Double accommodationLatitude,
                Double accommodationLongitude,
                Double accommodationEntranceLatitude,
                Double accommodationEntranceLongitude,
                boolean accommodationCoordinateVerified,
                int nights,
                Integer adults,
                Integer children,
                String remainingPaymentStatus
        ) {
            this(bookingId, bookingCode, segmentId, segmentTitle, accommodationId, accommodationName,
                    accommodationCity, roomId, roomName, checkIn, checkOut, roomQuantity,
                    comboDiscountPercent, totalAmount, paidAmount, remainingAmount, bookingSource,
                    bookingStatus, paymentStatus, partnerStatus, stayIncludedInTourPrice, partnerStatusLabel,
                    accommodationAddress, accommodationThumbnailUrl, accommodationLatitude, accommodationLongitude,
                    accommodationEntranceLatitude, accommodationEntranceLongitude, accommodationCoordinateVerified,
                    nights, adults, children, remainingPaymentStatus,
                    0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, null);
        }

        public static SegmentStayBookingDto from(Booking b) {
            String ps = b.getPartnerStatus() != null ? b.getPartnerStatus().name() : null;
            String psLabel = CustomerLocalizationService.partnerStatusLabel(ps);
            String segTitle = CustomerLocalizationService.translate(b.getStaySegmentTitleSnapshot() != null
                    ? b.getStaySegmentTitleSnapshot()
                    : (b.getTourStaySegment() != null ? b.getTourStaySegment().getTitle() : null));
            var acc = b.getAccommodation();
            String accName = b.getAccommodationNameSnapshot() != null
                    ? b.getAccommodationNameSnapshot()
                    : (acc != null ? acc.getName() : null);
            String accCity = CustomerLocalizationService.translate(b.getAccommodationCitySnapshot() != null
                    ? b.getAccommodationCitySnapshot()
                    : (acc != null ? acc.getCity() : null));
            String rmName = CustomerLocalizationService.translate(b.getRoomNameSnapshot() != null
                    ? b.getRoomNameSnapshot()
                    : (b.getRoom() != null ? b.getRoom().getRoomName() : null));
            int nights = (b.getCheckIn() != null && b.getCheckOut() != null)
                    ? (int) Math.max(1L, java.time.temporal.ChronoUnit.DAYS.between(b.getCheckIn(), b.getCheckOut()))
                    : 1;
            return new SegmentStayBookingDto(
                    b.getId(),
                    b.getBookingCode(),
                    b.getTourStaySegment() != null ? b.getTourStaySegment().getId() : null,
                    segTitle,
                    acc != null ? acc.getId() : null,
                    accName,
                    accCity,
                    b.getRoom() != null ? b.getRoom().getId() : null,
                    rmName,
                    b.getCheckIn(),
                    b.getCheckOut(),
                    b.getRoomQuantity(),
                    b.getComboDiscountPercent(),
                    b.getTotalAmount(),
                    b.getPaidAmount(),
                    b.getRemainingAmount(),
                    b.getBookingSource() != null ? b.getBookingSource().name() : null,
                    b.getBookingStatus() != null ? b.getBookingStatus().name() : null,
                    b.getPaymentStatus() != null ? b.getPaymentStatus().name() : null,
                    ps,
                    Boolean.TRUE.equals(b.getStayIncludedInTourPrice()),
                    psLabel,
                    CustomerLocalizationService.translate(acc != null ? acc.getAddress() : null),
                    acc != null ? acc.getThumbnailUrl() : null,
                    acc != null ? acc.getLatitude() : null,
                    acc != null ? acc.getLongitude() : null,
                    acc != null ? acc.getEntranceLatitude() : null,
                    acc != null ? acc.getEntranceLongitude() : null,
                    acc != null && acc.hasUsableCoordinates(),
                    nights,
                    b.getAdults(),
                    b.getChildren(),
                    b.getRemainingPaymentStatus() != null ? b.getRemainingPaymentStatus().name() : null,
                    b.getExtraBedCountSnapshot() != null ? b.getExtraBedCountSnapshot() : b.getRequestedExtraBeds(),
                    b.getExtraAdultFeeSnapshot(),
                    b.getChildSurchargeSnapshot(),
                    b.getExtraBedFeeSnapshot(),
                    CustomerLocalizationService.translate(b.getPricingPolicySummarySnapshot())
            );
        }
    }

    public record TourBookingSummaryDto(
            Long id,
            String tourBookingCode,
            Long tourId,
            String tourCode,
            String tourName,
            String tourType,
            Long departureId,
            String departureCode,
            LocalDate departureDate,
            LocalDate returnDate,
            Long linkedExistingBookingId,
            String linkedExistingBookingCode,
            Integer adults,
            Integer children,
            Integer totalGuests,
            BigDecimal unitAdultPrice,
            BigDecimal unitChildPrice,
            BigDecimal tourAmount,
            String status,
            List<TourPassengerDto> passengers,
            String durationLabel,
            String departureLocation,
            String destinationSummary,
            String departureTime,
            String meetingPoint,
            Double meetingLatitude,
            Double meetingLongitude,
            boolean meetingCoordinateVerified,
            String cancellationPolicy,
            Integer freeCancelHoursBefore,
            List<TourDtos.TourItineraryDayDto> itinerarySnapshot,
            Integer infants,
            List<Integer> childrenAges,
            BigDecimal unitInfantPrice,
            BigDecimal adultSubtotal,
            BigDecimal childSubtotal,
            BigDecimal infantSubtotal,
            Integer slotsConsumed,
            String pricingPolicySummary
    ) {
        public TourBookingSummaryDto(
                Long id,
                String tourBookingCode,
                Long tourId,
                String tourCode,
                String tourName,
                String tourType,
                Long departureId,
                String departureCode,
                LocalDate departureDate,
                LocalDate returnDate,
                Long linkedExistingBookingId,
                String linkedExistingBookingCode,
                Integer adults,
                Integer children,
                Integer totalGuests,
                BigDecimal unitAdultPrice,
                BigDecimal unitChildPrice,
                BigDecimal tourAmount,
                String status,
                List<TourPassengerDto> passengers,
                String durationLabel,
                String departureLocation,
                String destinationSummary,
                String departureTime,
                String meetingPoint,
                Double meetingLatitude,
                Double meetingLongitude,
                boolean meetingCoordinateVerified,
                String cancellationPolicy,
                Integer freeCancelHoursBefore,
                List<TourDtos.TourItineraryDayDto> itinerarySnapshot
        ) {
            this(id, tourBookingCode, tourId, tourCode, tourName, tourType, departureId, departureCode,
                    departureDate, returnDate, linkedExistingBookingId, linkedExistingBookingCode, adults, children,
                    totalGuests, unitAdultPrice, unitChildPrice, tourAmount, status, passengers, durationLabel,
                    departureLocation, destinationSummary, departureTime, meetingPoint, meetingLatitude,
                    meetingLongitude, meetingCoordinateVerified, cancellationPolicy, freeCancelHoursBefore,
                    itinerarySnapshot, 0, List.of(), BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                    BigDecimal.ZERO, totalGuests, null);
        }

        public static TourBookingSummaryDto from(TourBooking tb, List<TourPassenger> passengers) {
            return from(tb, passengers, List.of());
        }

        public static TourBookingSummaryDto from(TourBooking tb,
                                                 List<TourPassenger> passengers,
                                                 List<TourDtos.TourItineraryDayDto> itinerarySnapshot) {
            Tour tour = tb.getTour();
            TourDeparture dep = tb.getDeparture();
            String tCode = tb.getTourCodeSnapshot() != null ? tb.getTourCodeSnapshot() : (tour != null ? tour.getTourCode() : null);
            String tName = CustomerLocalizationService.translate(tb.getTourNameSnapshot() != null ? tb.getTourNameSnapshot() : (tour != null ? tour.getName() : null));
            String tType = tb.getTourTypeSnapshot() != null ? tb.getTourTypeSnapshot()
                    : (tour != null && tour.getTourType() != null ? tour.getTourType().name() : null);
            String dLabel = CustomerLocalizationService.translate(tb.getDurationLabelSnapshot() != null ? tb.getDurationLabelSnapshot()
                    : (tour != null ? tour.getDurationLabel() : null));
            String depLoc = CustomerLocalizationService.translate(tb.getDepartureLocationSnapshot() != null ? tb.getDepartureLocationSnapshot()
                    : (tour != null ? tour.getDepartureLocation() : null));
            String destSum = CustomerLocalizationService.translate(tb.getDestinationSummarySnapshot() != null ? tb.getDestinationSummarySnapshot()
                    : (tour != null ? tour.getDestinationSummary() : null));
            String depCode = tb.getDepartureCodeSnapshot() != null ? tb.getDepartureCodeSnapshot()
                    : (dep != null ? dep.getDepartureCode() : null);
            String depTime = tb.getDepartureTimeSnapshot() != null ? tb.getDepartureTimeSnapshot()
                    : (dep != null ? dep.getDepartureTime() : null);
            String mPoint = CustomerLocalizationService.translate(tb.getMeetingPointSnapshot() != null ? tb.getMeetingPointSnapshot()
                    : (dep != null ? dep.getMeetingPoint() : null));
            Double mLat = tb.getMeetingLatitudeSnapshot() != null ? tb.getMeetingLatitudeSnapshot()
                    : (dep != null ? dep.getMeetingLatitude() : null);
            Double mLng = tb.getMeetingLongitudeSnapshot() != null ? tb.getMeetingLongitudeSnapshot()
                    : (dep != null ? dep.getMeetingLongitude() : null);
            boolean mVerified = tb.getMeetingCoordinateVerifiedSnapshot() != null
                    ? Boolean.TRUE.equals(tb.getMeetingCoordinateVerifiedSnapshot())
                    : (dep != null && dep.hasUsableMeetingCoordinates());
            String cancelPol = CustomerLocalizationService.translate(tb.getCancellationPolicySnapshot() != null ? tb.getCancellationPolicySnapshot()
                    : (tour != null ? tour.getCancellationPolicy() : null));
            Integer cancelHrs = tb.getFreeCancelHoursSnapshot() != null ? tb.getFreeCancelHoursSnapshot()
                    : (tour != null ? tour.getFreeCancelHoursBefore() : 72);

            return new TourBookingSummaryDto(
                    tb.getId(),
                    tb.getTourBookingCode(),
                    tour != null ? tour.getId() : null,
                    tCode,
                    tName,
                    tType,
                    dep != null ? dep.getId() : null,
                    depCode,
                    tb.getDepartureDate(),
                    tb.getReturnDate(),
                    tb.getLinkedExistingBooking() != null ? tb.getLinkedExistingBooking().getId() : null,
                    tb.getLinkedExistingBooking() != null ? tb.getLinkedExistingBooking().getBookingCode() : null,
                    tb.getAdults(),
                    tb.getChildren(),
                    tb.getTotalGuests(),
                    tb.getUnitAdultPrice(),
                    tb.getUnitChildPrice(),
                    tb.getTourAmount(),
                    tb.getStatus() != null ? tb.getStatus().name() : null,
                    passengers.stream().map(TourPassengerDto::from).toList(),
                    dLabel,
                    depLoc,
                    destSum,
                    depTime,
                    mPoint,
                    mLat,
                    mLng,
                    mVerified,
                    cancelPol,
                    cancelHrs,
                    itinerarySnapshot != null ? itinerarySnapshot : List.of(),
                    tb.getInfants() != null ? tb.getInfants() : 0,
                    com.travelmate.service.pricing.PricingDtos.parseAgesJson(tb.getChildrenAgesJson()),
                    tb.getUnitInfantPrice() != null ? tb.getUnitInfantPrice() : BigDecimal.ZERO,
                    tb.getAdultSubtotal(),
                    tb.getChildSubtotal(),
                    tb.getInfantSubtotal() != null ? tb.getInfantSubtotal() : BigDecimal.ZERO,
                    tb.getSlotsConsumed() != null ? tb.getSlotsConsumed() : tb.getTotalGuests(),
                    tb.getPricingPolicySummarySnapshot()
            );
        }
    }

    public record TripOrderSummaryDto(
            Long id,
            String tripCode,
            String orderType,
            String orderStatus,
            String paymentStatus,
            String paymentOption,
            BigDecimal tourSubtotal,
            BigDecimal accommodationSubtotal,
            BigDecimal totalBeforeDiscount,
            String voucherCode,
            BigDecimal discountAmount,
            BigDecimal totalAmount,
            BigDecimal paidAmount,
            BigDecimal remainingAmount,
            String primaryTourName,
            LocalDate departureDate,
            LocalDate returnDate,
            int roomBookingCount,
            LocalDateTime expireAt,
            LocalDateTime createdAt,
            Long primaryTourId,
            String primaryTourCode,
            int totalGuests,
            BigDecimal refundAmount,
            BigDecimal cancellationFee,
            boolean reviewed,
            boolean canCancel,
            boolean canReview,
            String primaryTourImageUrl,
            String primaryTourDurationLabel,
            String primaryTourDestination,
            Integer adults,
            Integer children,
            Integer infants,
            List<Integer> childrenAges
    ) {
        public TripOrderSummaryDto(
                Long id,
                String tripCode,
                String orderType,
                String orderStatus,
                String paymentStatus,
                String paymentOption,
                BigDecimal tourSubtotal,
                BigDecimal accommodationSubtotal,
                BigDecimal totalBeforeDiscount,
                String voucherCode,
                BigDecimal discountAmount,
                BigDecimal totalAmount,
                BigDecimal paidAmount,
                BigDecimal remainingAmount,
                String primaryTourName,
                LocalDate departureDate,
                LocalDate returnDate,
                int roomBookingCount,
                LocalDateTime expireAt,
                LocalDateTime createdAt
        ) {
            this(id, tripCode, orderType, orderStatus, paymentStatus, paymentOption, tourSubtotal,
                    accommodationSubtotal, totalBeforeDiscount, voucherCode, discountAmount, totalAmount,
                    paidAmount, remainingAmount, primaryTourName, departureDate, returnDate, roomBookingCount,
                    expireAt, createdAt, null, null, 0, BigDecimal.ZERO, BigDecimal.ZERO, false, false, false,
                    null, null, null, null, null, null, List.of());
        }

        public TripOrderSummaryDto(
                Long id,
                String tripCode,
                String orderType,
                String orderStatus,
                String paymentStatus,
                String paymentOption,
                BigDecimal tourSubtotal,
                BigDecimal accommodationSubtotal,
                BigDecimal totalBeforeDiscount,
                String voucherCode,
                BigDecimal discountAmount,
                BigDecimal totalAmount,
                BigDecimal paidAmount,
                BigDecimal remainingAmount,
                String primaryTourName,
                LocalDate departureDate,
                LocalDate returnDate,
                int roomBookingCount,
                LocalDateTime expireAt,
                LocalDateTime createdAt,
                Long primaryTourId,
                String primaryTourCode,
                int totalGuests,
                BigDecimal refundAmount,
                BigDecimal cancellationFee,
                boolean reviewed,
                boolean canCancel,
                boolean canReview
        ) {
            this(id, tripCode, orderType, orderStatus, paymentStatus, paymentOption, tourSubtotal,
                    accommodationSubtotal, totalBeforeDiscount, voucherCode, discountAmount, totalAmount,
                    paidAmount, remainingAmount, primaryTourName, departureDate, returnDate, roomBookingCount,
                    expireAt, createdAt, primaryTourId, primaryTourCode, totalGuests, refundAmount,
                    cancellationFee, reviewed, canCancel, canReview, null, null, null,
                    null, null, null, List.of());
        }

        public TripOrderSummaryDto(
                Long id,
                String tripCode,
                String orderType,
                String orderStatus,
                String paymentStatus,
                String paymentOption,
                BigDecimal tourSubtotal,
                BigDecimal accommodationSubtotal,
                BigDecimal totalBeforeDiscount,
                String voucherCode,
                BigDecimal discountAmount,
                BigDecimal totalAmount,
                BigDecimal paidAmount,
                BigDecimal remainingAmount,
                String primaryTourName,
                LocalDate departureDate,
                LocalDate returnDate,
                int roomBookingCount,
                LocalDateTime expireAt,
                LocalDateTime createdAt,
                Long primaryTourId,
                String primaryTourCode,
                int totalGuests,
                BigDecimal refundAmount,
                BigDecimal cancellationFee,
                boolean reviewed,
                boolean canCancel,
                boolean canReview,
                String primaryTourImageUrl,
                String primaryTourDurationLabel,
                String primaryTourDestination
        ) {
            this(id, tripCode, orderType, orderStatus, paymentStatus, paymentOption, tourSubtotal,
                    accommodationSubtotal, totalBeforeDiscount, voucherCode, discountAmount, totalAmount,
                    paidAmount, remainingAmount, primaryTourName, departureDate, returnDate, roomBookingCount,
                    expireAt, createdAt, primaryTourId, primaryTourCode, totalGuests, refundAmount,
                    cancellationFee, reviewed, canCancel, canReview, primaryTourImageUrl,
                    primaryTourDurationLabel, primaryTourDestination, null, null, null, List.of());
        }
    }

    public record TripOrderDetailDto(
            Long id,
            String tripCode,
            String orderType,
            String orderStatus,
            String paymentStatus,
            String paymentOption,
            String customerName,
            String customerPhone,
            String customerEmail,
            BigDecimal tourSubtotal,
            BigDecimal accommodationSubtotal,
            BigDecimal totalBeforeDiscount,
            String voucherCode,
            BigDecimal discountAmount,
            BigDecimal totalAmount,
            BigDecimal paidAmount,
            BigDecimal remainingAmount,
            BigDecimal refundAmount,
            BigDecimal cancellationFee,
            String note,
            LocalDateTime expireAt,
            LocalDateTime createdAt,
            List<TourBookingSummaryDto> tourBookings,
            List<SegmentStayBookingDto> roomBookings,
            String vnpayUrl,
            String cancellationPolicy,
            Integer freeCancelHoursBefore,
            LocalDateTime confirmedAt,
            LocalDateTime completedAt,
            LocalDateTime cancelledAt,
            LocalDateTime refundedAt,
            String refundNote,
            boolean reviewed,
            boolean canCancel,
            boolean canReview,
            String vnpTxnRef,
            BookingDtos.PaymentSummaryDto latestPayment,
            String primaryTourImageUrl,
            Integer adults,
            Integer children,
            Integer infants,
            List<Integer> childrenAges
    ) {
        public TripOrderDetailDto(
                Long id,
                String tripCode,
                String orderType,
                String orderStatus,
                String paymentStatus,
                String paymentOption,
                String customerName,
                String customerPhone,
                String customerEmail,
                BigDecimal tourSubtotal,
                BigDecimal accommodationSubtotal,
                BigDecimal totalBeforeDiscount,
                String voucherCode,
                BigDecimal discountAmount,
                BigDecimal totalAmount,
                BigDecimal paidAmount,
                BigDecimal remainingAmount,
                BigDecimal refundAmount,
                BigDecimal cancellationFee,
                String note,
                LocalDateTime expireAt,
                LocalDateTime createdAt,
                List<TourBookingSummaryDto> tourBookings,
                List<SegmentStayBookingDto> roomBookings,
                String vnpayUrl
        ) {
            this(id, tripCode, orderType, orderStatus, paymentStatus, paymentOption, customerName, customerPhone,
                    customerEmail, tourSubtotal, accommodationSubtotal, totalBeforeDiscount, voucherCode,
                    discountAmount, totalAmount, paidAmount, remainingAmount, refundAmount, cancellationFee,
                    note, expireAt, createdAt, tourBookings, roomBookings, vnpayUrl, null, null, null, null,
                    null, null, null, false, false, false, null, null, null, null, null, null, List.of());
        }

        public TripOrderDetailDto(
                Long id,
                String tripCode,
                String orderType,
                String orderStatus,
                String paymentStatus,
                String paymentOption,
                String customerName,
                String customerPhone,
                String customerEmail,
                BigDecimal tourSubtotal,
                BigDecimal accommodationSubtotal,
                BigDecimal totalBeforeDiscount,
                String voucherCode,
                BigDecimal discountAmount,
                BigDecimal totalAmount,
                BigDecimal paidAmount,
                BigDecimal remainingAmount,
                BigDecimal refundAmount,
                BigDecimal cancellationFee,
                String note,
                LocalDateTime expireAt,
                LocalDateTime createdAt,
                List<TourBookingSummaryDto> tourBookings,
                List<SegmentStayBookingDto> roomBookings,
                String vnpayUrl,
                String cancellationPolicy,
                Integer freeCancelHoursBefore,
                LocalDateTime confirmedAt,
                LocalDateTime completedAt,
                LocalDateTime cancelledAt,
                LocalDateTime refundedAt,
                String refundNote,
                boolean reviewed,
                boolean canCancel,
                boolean canReview
        ) {
            this(id, tripCode, orderType, orderStatus, paymentStatus, paymentOption, customerName, customerPhone,
                    customerEmail, tourSubtotal, accommodationSubtotal, totalBeforeDiscount, voucherCode,
                    discountAmount, totalAmount, paidAmount, remainingAmount, refundAmount, cancellationFee,
                    note, expireAt, createdAt, tourBookings, roomBookings, vnpayUrl, cancellationPolicy,
                    freeCancelHoursBefore, confirmedAt, completedAt, cancelledAt, refundedAt, refundNote,
                    reviewed, canCancel, canReview, null, null, null, null, null, null, List.of());
        }

        public TripOrderDetailDto(
                Long id,
                String tripCode,
                String orderType,
                String orderStatus,
                String paymentStatus,
                String paymentOption,
                String customerName,
                String customerPhone,
                String customerEmail,
                BigDecimal tourSubtotal,
                BigDecimal accommodationSubtotal,
                BigDecimal totalBeforeDiscount,
                String voucherCode,
                BigDecimal discountAmount,
                BigDecimal totalAmount,
                BigDecimal paidAmount,
                BigDecimal remainingAmount,
                BigDecimal refundAmount,
                BigDecimal cancellationFee,
                String note,
                LocalDateTime expireAt,
                LocalDateTime createdAt,
                List<TourBookingSummaryDto> tourBookings,
                List<SegmentStayBookingDto> roomBookings,
                String vnpayUrl,
                String cancellationPolicy,
                Integer freeCancelHoursBefore,
                LocalDateTime confirmedAt,
                LocalDateTime completedAt,
                LocalDateTime cancelledAt,
                LocalDateTime refundedAt,
                String refundNote,
                boolean reviewed,
                boolean canCancel,
                boolean canReview,
                String vnpTxnRef,
                BookingDtos.PaymentSummaryDto latestPayment,
                String primaryTourImageUrl
        ) {
            this(id, tripCode, orderType, orderStatus, paymentStatus, paymentOption, customerName, customerPhone,
                    customerEmail, tourSubtotal, accommodationSubtotal, totalBeforeDiscount, voucherCode,
                    discountAmount, totalAmount, paidAmount, remainingAmount, refundAmount, cancellationFee,
                    note, expireAt, createdAt, tourBookings, roomBookings, vnpayUrl, cancellationPolicy,
                    freeCancelHoursBefore, confirmedAt, completedAt, cancelledAt, refundedAt, refundNote,
                    reviewed, canCancel, canReview, vnpTxnRef, latestPayment, primaryTourImageUrl,
                    null, null, null, List.of());
        }
    }

    public record TripOrderVoucherOptionDto(
            Long id,
            String code,
            String name,
            String description,
            String discountType,
            BigDecimal discountValue,
            BigDecimal maxDiscountAmount,
            BigDecimal minOrderAmount,
            String targetType,
            String targetTypeLabel,
            LocalDate startDate,
            LocalDate endDate,
            long estimatedDiscount,
            boolean eligible,
            String ineligibleReason
    ) {
    }
}
