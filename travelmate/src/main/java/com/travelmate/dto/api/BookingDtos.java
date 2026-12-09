package com.travelmate.dto.api;

import com.travelmate.entity.Booking;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public final class BookingDtos {

    private BookingDtos() {
    }

    public record CreateBookingRequest(
            @NotNull(message = "Thiếu mã phòng")
            Long roomId,

            @NotNull(message = "Thiếu ngày nhận phòng")
            LocalDate checkIn,

            @NotNull(message = "Thiếu ngày trả phòng")
            LocalDate checkOut,

            @Min(value = 1, message = "Số người lớn tối thiểu là 1")
            int adults,

            @Min(value = 0, message = "Số trẻ em không hợp lệ")
            int children,

            @Min(value = 1, message = "Số phòng tối thiểu là 1")
            @Max(value = 20, message = "Số phòng tối đa là 20")
            int roomQuantity,

            @NotBlank(message = "Thiếu phương thức thanh toán")
            String paymentOption,

            @NotBlank(message = "Vui lòng nhập họ tên khách hàng")
            String customerName,

            @NotBlank(message = "Vui lòng nhập số điện thoại")
            String customerPhone,

            @NotBlank(message = "Vui lòng nhập email")
            @Email(message = "Email không hợp lệ")
            String customerEmail,

            String voucherCode,

            String partnerVoucherCode
    ) {
    }

    public record CreateReviewRequest(
            @Min(value = 1, message = "Số sao tối thiểu là 1")
            @Max(value = 5, message = "Số sao tối đa là 5")
            int rating,

            @NotBlank(message = "Vui lòng nhập nội dung đánh giá")
            String comment
    ) {
    }

    public record UpdateProfileRequest(
            @NotBlank(message = "Họ tên không được để trống")
            String fullName,
            String phone
    ) {
    }

    public record BookingSummaryDto(
            Long id,
            String bookingCode,
            Long accommodationId,
            String accommodationName,
            String accommodationCity,
            String accommodationThumbnailUrl,
            Long roomId,
            String roomName,
            LocalDate checkIn,
            LocalDate checkOut,
            Integer adults,
            Integer children,
            Integer roomQuantity,
            BigDecimal totalAmount,
            BigDecimal paidAmount,
            BigDecimal remainingAmount,
            BigDecimal discountAmount,
            String voucherCode,
            String paymentOption,
            String bookingStatus,
            String paymentStatus,
            String partnerStatus,
            LocalDateTime expireAt,
            LocalDateTime createdAt,
            boolean reviewed,
            Double accommodationLatitude,
            Double accommodationLongitude,
            Double accommodationEntranceLatitude,
            Double accommodationEntranceLongitude,
            boolean accommodationCoordinateVerified
    ) {
        public BookingSummaryDto(
                Long id,
                String bookingCode,
                Long accommodationId,
                String accommodationName,
                String accommodationCity,
                String accommodationThumbnailUrl,
                Long roomId,
                String roomName,
                LocalDate checkIn,
                LocalDate checkOut,
                Integer adults,
                Integer children,
                Integer roomQuantity,
                BigDecimal totalAmount,
                BigDecimal paidAmount,
                BigDecimal remainingAmount,
                BigDecimal discountAmount,
                String voucherCode,
                String paymentOption,
                String bookingStatus,
                String paymentStatus,
                String partnerStatus,
                LocalDateTime expireAt,
                LocalDateTime createdAt,
                boolean reviewed
        ) {
            this(id, bookingCode, accommodationId, accommodationName, accommodationCity,
                    accommodationThumbnailUrl, roomId, roomName, checkIn, checkOut,
                    adults, children, roomQuantity, totalAmount, paidAmount, remainingAmount,
                    discountAmount, voucherCode, paymentOption, bookingStatus, paymentStatus,
                    partnerStatus, expireAt, createdAt, reviewed,
                    null, null, null, null, false);
        }

        public static BookingSummaryDto from(Booking b, boolean reviewed) {
            var acc = b.getAccommodation();
            return new BookingSummaryDto(
                    b.getId(),
                    b.getBookingCode(),
                    acc != null ? acc.getId() : null,
                    acc != null ? acc.getName() : null,
                    acc != null ? acc.getCity() : null,
                    acc != null ? acc.getThumbnailUrl() : null,
                    b.getRoom() != null ? b.getRoom().getId() : null,
                    b.getRoom() != null ? b.getRoom().getRoomName() : null,
                    b.getCheckIn(),
                    b.getCheckOut(),
                    b.getAdults(),
                    b.getChildren(),
                    b.getRoomQuantity(),
                    b.getTotalAmount(),
                    b.getPaidAmount(),
                    b.getRemainingAmount(),
                    b.getDiscountAmount(),
                    b.getVoucherCode(),
                    b.getPaymentOption() != null ? b.getPaymentOption().name() : null,
                    b.getBookingStatus() != null ? b.getBookingStatus().name() : null,
                    b.getPaymentStatus() != null ? b.getPaymentStatus().name() : null,
                    b.getPartnerStatus() != null ? b.getPartnerStatus().name() : null,
                    b.getExpireAt(),
                    b.getCreatedAt(),
                    reviewed,
                    acc != null ? acc.getLatitude() : null,
                    acc != null ? acc.getLongitude() : null,
                    acc != null ? acc.getEntranceLatitude() : null,
                    acc != null ? acc.getEntranceLongitude() : null,
                    acc != null && acc.hasUsableCoordinates()
            );
        }
    }

    public record CreateBookingResponse(
            BookingSummaryDto booking,
            String vnpayUrl
    ) {
    }
}
