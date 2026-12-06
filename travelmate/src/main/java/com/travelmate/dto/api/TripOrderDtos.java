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
            String idempotencyKey
    ) {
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
            boolean capacitySufficient
    ) {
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
            String partnerStatus
    ) {
        public static SegmentStayBookingDto from(Booking b) {
            return new SegmentStayBookingDto(
                    b.getId(),
                    b.getBookingCode(),
                    b.getTourStaySegment() != null ? b.getTourStaySegment().getId() : null,
                    b.getTourStaySegment() != null ? b.getTourStaySegment().getTitle() : null,
                    b.getAccommodation() != null ? b.getAccommodation().getId() : null,
                    b.getAccommodation() != null ? b.getAccommodation().getName() : null,
                    b.getAccommodation() != null ? b.getAccommodation().getCity() : null,
                    b.getRoom() != null ? b.getRoom().getId() : null,
                    b.getRoom() != null ? b.getRoom().getRoomName() : null,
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
                    b.getPartnerStatus() != null ? b.getPartnerStatus().name() : null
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
            List<TourPassengerDto> passengers
    ) {
        public static TourBookingSummaryDto from(TourBooking tb, List<TourPassenger> passengers) {
            return new TourBookingSummaryDto(
                    tb.getId(),
                    tb.getTourBookingCode(),
                    tb.getTour() != null ? tb.getTour().getId() : null,
                    tb.getTour() != null ? tb.getTour().getTourCode() : null,
                    tb.getTour() != null ? tb.getTour().getName() : null,
                    tb.getTour() != null && tb.getTour().getTourType() != null
                            ? tb.getTour().getTourType().name() : null,
                    tb.getDeparture() != null ? tb.getDeparture().getId() : null,
                    tb.getDeparture() != null ? tb.getDeparture().getDepartureCode() : null,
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
                    passengers.stream().map(TourPassengerDto::from).toList()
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
            LocalDateTime createdAt
    ) {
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
            String vnpayUrl
    ) {
    }
}
