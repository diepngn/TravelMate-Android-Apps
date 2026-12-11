package com.travelmate.dto.api;

import com.travelmate.entity.*;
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
            int roomQuantity
    ) {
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
            String note
    ) {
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

            String voucherCode
    ) {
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
            BigDecimal expectedChildPrice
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
                    null, null, null);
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
            boolean stayIncludedInTourPrice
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
                    capacitySufficient, false);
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
            String availabilityMessage
    ) {
    }

    public record TourPassengerDto(
            Long id,
            String fullName,
            String passengerType,
            String gender,
            LocalDate dateOfBirth,
            String identityNumber,
            String phone,
            String note
    ) {
        public static TourPassengerDto from(TourPassenger p) {
            return new TourPassengerDto(
                    p.getId(),
                    p.getFullName(),
                    p.getPassengerType(),
                    p.getGender(),
                    p.getDateOfBirth(),
                    p.getIdentityNumber(),
                    p.getPhone(),
                    p.getNote()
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
            String partnerStatusLabel
    ) {
        public static SegmentStayBookingDto from(Booking b) {
            String ps = b.getPartnerStatus() != null ? b.getPartnerStatus().name() : null;
            String psLabel = ps == null ? "Chờ xử lý" : switch (ps) {
                case "PARTNER_CONFIRMED" -> "Đối tác đã giữ phòng";
                case "PARTNER_COMPLETED" -> "Đã check-out";
                case "PARTNER_CANCELLED" -> "Đối tác báo hủy";
                default -> "Chờ đối tác xác nhận";
            };
            String segTitle = b.getStaySegmentTitleSnapshot() != null
                    ? b.getStaySegmentTitleSnapshot()
                    : (b.getTourStaySegment() != null ? b.getTourStaySegment().getTitle() : null);
            String accName = b.getAccommodationNameSnapshot() != null
                    ? b.getAccommodationNameSnapshot()
                    : (b.getAccommodation() != null ? b.getAccommodation().getName() : null);
            String accCity = b.getAccommodationCitySnapshot() != null
                    ? b.getAccommodationCitySnapshot()
                    : (b.getAccommodation() != null ? b.getAccommodation().getCity() : null);
            String rmName = b.getRoomNameSnapshot() != null
                    ? b.getRoomNameSnapshot()
                    : (b.getRoom() != null ? b.getRoom().getRoomName() : null);
            return new SegmentStayBookingDto(
                    b.getId(),
                    b.getBookingCode(),
                    b.getTourStaySegment() != null ? b.getTourStaySegment().getId() : null,
                    segTitle,
                    b.getAccommodation() != null ? b.getAccommodation().getId() : null,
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
                    psLabel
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
            List<TourDtos.TourItineraryDayDto> itinerarySnapshot
    ) {
        public static TourBookingSummaryDto from(TourBooking tb, List<TourPassenger> passengers) {
            return from(tb, passengers, List.of());
        }

        public static TourBookingSummaryDto from(TourBooking tb,
                                                 List<TourPassenger> passengers,
                                                 List<TourDtos.TourItineraryDayDto> itinerarySnapshot) {
            Tour tour = tb.getTour();
            TourDeparture dep = tb.getDeparture();
            String tCode = tb.getTourCodeSnapshot() != null ? tb.getTourCodeSnapshot() : (tour != null ? tour.getTourCode() : null);
            String tName = tb.getTourNameSnapshot() != null ? tb.getTourNameSnapshot() : (tour != null ? tour.getName() : null);
            String tType = tb.getTourTypeSnapshot() != null ? tb.getTourTypeSnapshot()
                    : (tour != null && tour.getTourType() != null ? tour.getTourType().name() : null);
            String dLabel = tb.getDurationLabelSnapshot() != null ? tb.getDurationLabelSnapshot()
                    : (tour != null ? tour.getDurationLabel() : null);
            String depLoc = tb.getDepartureLocationSnapshot() != null ? tb.getDepartureLocationSnapshot()
                    : (tour != null ? tour.getDepartureLocation() : null);
            String destSum = tb.getDestinationSummarySnapshot() != null ? tb.getDestinationSummarySnapshot()
                    : (tour != null ? tour.getDestinationSummary() : null);
            String depCode = tb.getDepartureCodeSnapshot() != null ? tb.getDepartureCodeSnapshot()
                    : (dep != null ? dep.getDepartureCode() : null);
            String depTime = tb.getDepartureTimeSnapshot() != null ? tb.getDepartureTimeSnapshot()
                    : (dep != null ? dep.getDepartureTime() : null);
            String mPoint = tb.getMeetingPointSnapshot() != null ? tb.getMeetingPointSnapshot()
                    : (dep != null ? dep.getMeetingPoint() : null);
            Double mLat = tb.getMeetingLatitudeSnapshot() != null ? tb.getMeetingLatitudeSnapshot()
                    : (dep != null ? dep.getMeetingLatitude() : null);
            Double mLng = tb.getMeetingLongitudeSnapshot() != null ? tb.getMeetingLongitudeSnapshot()
                    : (dep != null ? dep.getMeetingLongitude() : null);
            boolean mVerified = tb.getMeetingCoordinateVerifiedSnapshot() != null
                    ? Boolean.TRUE.equals(tb.getMeetingCoordinateVerifiedSnapshot())
                    : (dep != null && dep.hasUsableMeetingCoordinates());
            String cancelPol = tb.getCancellationPolicySnapshot() != null ? tb.getCancellationPolicySnapshot()
                    : (tour != null ? tour.getCancellationPolicy() : null);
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
                    itinerarySnapshot != null ? itinerarySnapshot : List.of()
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
            boolean canReview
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
                    expireAt, createdAt, null, null, 0, BigDecimal.ZERO, BigDecimal.ZERO, false, false, false);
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
            boolean canReview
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
                    null, null, null, false, false, false);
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
