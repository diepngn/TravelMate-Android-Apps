package com.travelmate.dto.api;

import com.travelmate.entity.Booking;
import com.travelmate.entity.Payment;
import com.travelmate.entity.enums.BookingStatus;
import com.travelmate.entity.enums.PaymentStatus;
import com.travelmate.service.CustomerLocalizationService;
import com.travelmate.service.pricing.PricingDtos.ChildAgeBreakdownDto;
import com.travelmate.service.pricing.PricingDtos.PriceLineItemDto;
import com.travelmate.service.pricing.PricingDtos.RoomAllocationInput;
import com.travelmate.service.pricing.PricingDtos.RoomChildPolicyDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

public final class BookingDtos {

    private BookingDtos() {
    }

    public record BookingQuoteRequest(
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

            List<Integer> childrenAges,

            @Min(value = 1, message = "Số phòng tối thiểu là 1")
            @Max(value = 20, message = "Số phòng tối đa là 20")
            int roomQuantity,

            Integer extraBedCount,

            @Valid
            List<RoomAllocationInput> roomAllocations,

            String paymentOption,
            String voucherCode,
            String partnerVoucherCode,
            Boolean requireExplicitAges
    ) {
    }

    public record BookingQuoteResponse(
            Long roomId,
            Long accommodationId,
            String accommodationName,
            String roomName,
            LocalDate checkIn,
            LocalDate checkOut,
            int nights,
            int roomQuantity,
            int adults,
            int children,
            List<Integer> childrenAges,
            int effectiveAdults,
            int freeChildrenCount,
            int chargedChildrenCount,
            int promotedFromChildrenCount,
            int extraAdultCount,
            int extraBedCount,
            BigDecimal unitPricePerNight,
            BigDecimal roomBaseSubtotal,
            BigDecimal extraAdultFeeSubtotal,
            BigDecimal childSurchargeSubtotal,
            BigDecimal extraBedFeeSubtotal,
            BigDecimal totalBeforeDiscount,
            BigDecimal partnerDiscount,
            BigDecimal systemDiscount,
            BigDecimal discountAmount,
            BigDecimal totalAmount,
            String paymentOption,
            BigDecimal depositAmount,
            BigDecimal paidAmount,
            BigDecimal remainingAmount,
            boolean depositAllowed,
            String depositRejectedReason,
            boolean bookable,
            String rejectionReason,
            boolean policyNeedsSetup,
            String pricingPolicySummary,
            RoomChildPolicyDto childPolicy,
            List<ChildAgeBreakdownDto> childBreakdowns,
            List<PriceLineItemDto> lineItems,
            int policyVersion,
            String quoteSignature
    ) {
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

            String partnerVoucherCode,

            List<Integer> childrenAges,
            Integer extraBedCount,
            @Valid List<RoomAllocationInput> roomAllocations,
            BigDecimal expectedTotalAmount,
            String quoteSignature,
            Boolean requireExplicitAges
    ) {
        public CreateBookingRequest(
                Long roomId,
                LocalDate checkIn,
                LocalDate checkOut,
                int adults,
                int children,
                int roomQuantity,
                String paymentOption,
                String customerName,
                String customerPhone,
                String customerEmail,
                String voucherCode,
                String partnerVoucherCode
        ) {
            this(roomId, checkIn, checkOut, adults, children, roomQuantity, paymentOption,
                    customerName, customerPhone, customerEmail, voucherCode, partnerVoucherCode,
                    null, null, null, null, null, null);
        }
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
            String fullName,
            String phone,
            LocalDate dateOfBirth,
            Boolean clearDateOfBirth,
            String gender
    ) {
        public UpdateProfileRequest(String fullName, String phone) {
            this(fullName, phone, null, false, null);
        }
    }

    public record PaymentSummaryDto(
            Long id,
            String transactionCode,
            String vnpTxnRef,
            String vnpTransactionNo,
            String vnpBankCode,
            String vnpPayDate,
            String gateway,
            String paymentOption,
            String paymentStatus,
            BigDecimal amount,
            LocalDateTime paidAt,
            LocalDateTime vnpayLaunchedAt,
            LocalDateTime lastQueriedAt,
            LocalDateTime refundedAt,
            String refundNote,
            String note
    ) {
        public static PaymentSummaryDto from(Payment p) {
            if (p == null) return null;
            return new PaymentSummaryDto(
                    p.getId(),
                    p.getTransactionCode(),
                    p.getVnpTxnRef(),
                    p.getVnpTransactionNo(),
                    p.getVnpBankCode(),
                    p.getVnpPayDate(),
                    p.getGateway(),
                    p.getPaymentOption() != null ? p.getPaymentOption().name() : null,
                    p.getPaymentStatus() != null ? p.getPaymentStatus().name() : null,
                    p.getAmount(),
                    p.getPaidAt(),
                    p.getVnpayLaunchedAt(),
                    p.getLastQueriedAt(),
                    p.getRefundedAt(),
                    p.getRefundNote(),
                    p.getNote()
            );
        }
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
            boolean accommodationCoordinateVerified,
            String accommodationAddress,
            Integer nights,
            String customerName,
            String customerPhone,
            String customerEmail,
            String note,
            BigDecimal totalBeforeDiscount,
            String partnerVoucherCode,
            BigDecimal refundAmount,
            BigDecimal cancellationFee,
            String bookingSource,
            Long tripOrderId,
            String tripCode,
            boolean stayIncludedInTourPrice,
            String remainingPaymentStatus,
            String cancellationPolicy,
            boolean canPay,
            boolean canCancel,
            boolean canReview,
            String vnpTxnRef,
            PaymentSummaryDto latestPayment,
            Integer infants,
            List<Integer> childrenAges,
            Integer requestedExtraBeds,
            BigDecimal unitPricePerNightSnapshot,
            BigDecimal roomBaseSubtotalSnapshot,
            Integer extraAdultCountSnapshot,
            BigDecimal extraAdultFeeSnapshot,
            Integer chargedChildCountSnapshot,
            Integer freeChildCountSnapshot,
            BigDecimal childSurchargeSnapshot,
            Integer extraBedCountSnapshot,
            BigDecimal extraBedFeeSnapshot,
            String pricingPolicySummary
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
                boolean reviewed,
                Double accommodationLatitude,
                Double accommodationLongitude,
                Double accommodationEntranceLatitude,
                Double accommodationEntranceLongitude,
                boolean accommodationCoordinateVerified,
                String accommodationAddress,
                Integer nights,
                String customerName,
                String customerPhone,
                String customerEmail,
                String note,
                BigDecimal totalBeforeDiscount,
                String partnerVoucherCode,
                BigDecimal refundAmount,
                BigDecimal cancellationFee,
                String bookingSource,
                Long tripOrderId,
                String tripCode,
                boolean stayIncludedInTourPrice,
                String remainingPaymentStatus,
                String cancellationPolicy,
                boolean canPay,
                boolean canCancel,
                boolean canReview,
                String vnpTxnRef,
                PaymentSummaryDto latestPayment
        ) {
            this(id, bookingCode, accommodationId, accommodationName, accommodationCity, accommodationThumbnailUrl,
                    roomId, roomName, checkIn, checkOut, adults, children, roomQuantity, totalAmount, paidAmount,
                    remainingAmount, discountAmount, voucherCode, paymentOption, bookingStatus, paymentStatus,
                    partnerStatus, expireAt, createdAt, reviewed, accommodationLatitude, accommodationLongitude,
                    accommodationEntranceLatitude, accommodationEntranceLongitude, accommodationCoordinateVerified,
                    accommodationAddress, nights, customerName, customerPhone, customerEmail, note,
                    totalBeforeDiscount, partnerVoucherCode, refundAmount, cancellationFee, bookingSource,
                    tripOrderId, tripCode, stayIncludedInTourPrice, remainingPaymentStatus, cancellationPolicy,
                    canPay, canCancel, canReview, vnpTxnRef, latestPayment,
                    0, List.of(), 0, null, null, 0, BigDecimal.ZERO, 0, 0, BigDecimal.ZERO, 0, BigDecimal.ZERO, null);
        }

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
                    null, null, null, null, false,
                    null, null, null, null, null, null, null, null, null, null,
                    null, null, null, false, null, null, false, false, false, null, null);
        }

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
                boolean reviewed,
                Double accommodationLatitude,
                Double accommodationLongitude,
                Double accommodationEntranceLatitude,
                Double accommodationEntranceLongitude,
                boolean accommodationCoordinateVerified
        ) {
            this(id, bookingCode, accommodationId, accommodationName, accommodationCity,
                    accommodationThumbnailUrl, roomId, roomName, checkIn, checkOut,
                    adults, children, roomQuantity, totalAmount, paidAmount, remainingAmount,
                    discountAmount, voucherCode, paymentOption, bookingStatus, paymentStatus,
                    partnerStatus, expireAt, createdAt, reviewed,
                    accommodationLatitude, accommodationLongitude, accommodationEntranceLatitude,
                    accommodationEntranceLongitude, accommodationCoordinateVerified,
                    null, null, null, null, null, null, null, null, null, null,
                    null, null, null, false, null, null, false, false, false, null, null);
        }

        public static BookingSummaryDto from(Booking b, boolean reviewed) {
            return from(b, reviewed, null);
        }

        public static BookingSummaryDto from(Booking b, boolean reviewed, Payment payment) {
            var acc = b.getAccommodation();
            int nights = (b.getCheckIn() != null && b.getCheckOut() != null)
                    ? (int) Math.max(1L, ChronoUnit.DAYS.between(b.getCheckIn(), b.getCheckOut()))
                    : 1;
            boolean standalone = b.getTripOrder() == null;
            boolean notExpired = b.getExpireAt() == null || b.getExpireAt().isAfter(LocalDateTime.now());
            boolean canPay = standalone
                    && b.getBookingStatus() == BookingStatus.PENDING_PAYMENT
                    && b.getPaymentStatus() == PaymentStatus.PENDING_PAYMENT
                    && notExpired;
            boolean canCancel = standalone
                    && (b.getBookingStatus() == BookingStatus.PENDING_PAYMENT
                    || b.getBookingStatus() == BookingStatus.PENDING_ADMIN_APPROVAL
                    || b.getBookingStatus() == BookingStatus.CONFIRMED);
            boolean canReview = b.getBookingStatus() == BookingStatus.COMPLETED && !reviewed;

            String cancelPolicy = buildCancellationPolicySummary(b, standalone);

            String accName = hasText(b.getAccommodationNameSnapshot())
                    ? b.getAccommodationNameSnapshot()
                    : (acc != null ? acc.getName() : null);
            String accCity = CustomerLocalizationService.translate(hasText(b.getAccommodationCitySnapshot())
                    ? b.getAccommodationCitySnapshot()
                    : (acc != null ? acc.getCity() : null));
            String rmName = CustomerLocalizationService.translate(hasText(b.getRoomNameSnapshot())
                    ? b.getRoomNameSnapshot()
                    : (b.getRoom() != null ? b.getRoom().getRoomName() : null));

            BigDecimal fallbackNightly = b.getUnitPricePerNightSnapshot() != null
                    ? b.getUnitPricePerNightSnapshot()
                    : (b.getRoom() != null ? b.getRoom().getPricePerNight() : null);
            BigDecimal fallbackRoomBase = b.getRoomBaseSubtotalSnapshot() != null
                    ? b.getRoomBaseSubtotalSnapshot()
                    : b.getTotalBeforeDiscount();

            return new BookingSummaryDto(
                    b.getId(),
                    b.getBookingCode(),
                    acc != null ? acc.getId() : null,
                    accName,
                    accCity,
                    acc != null ? acc.getThumbnailUrl() : null,
                    b.getRoom() != null ? b.getRoom().getId() : null,
                    rmName,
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
                    acc != null && acc.hasUsableCoordinates(),
                    acc != null ? acc.getAddress() : null,
                    nights,
                    b.getCustomerName(),
                    b.getCustomerPhone(),
                    b.getCustomerEmail(),
                    b.getNote(),
                    b.getTotalBeforeDiscount(),
                    b.getPartnerVoucherCode(),
                    b.getRefundAmount(),
                    b.getCancellationFee(),
                    b.getBookingSource() != null ? b.getBookingSource().name() : null,
                    b.getTripOrder() != null ? b.getTripOrder().getId() : null,
                    b.getTripOrder() != null ? b.getTripOrder().getTripCode() : null,
                    Boolean.TRUE.equals(b.getStayIncludedInTourPrice()),
                    b.getRemainingPaymentStatus() != null ? b.getRemainingPaymentStatus().name() : null,
                    cancelPolicy,
                    canPay,
                    canCancel,
                    canReview,
                    payment != null ? payment.getVnpTxnRef() : null,
                    PaymentSummaryDto.from(payment),
                    b.getInfants() != null ? b.getInfants() : 0,
                    parseAgesJson(b.getChildrenAgesJson()),
                    b.getRequestedExtraBeds() != null ? b.getRequestedExtraBeds() : 0,
                    fallbackNightly,
                    fallbackRoomBase,
                    b.getExtraAdultCountSnapshot() != null ? b.getExtraAdultCountSnapshot() : 0,
                    b.getExtraAdultFeeSnapshot() != null ? b.getExtraAdultFeeSnapshot() : BigDecimal.ZERO,
                    b.getChargedChildCountSnapshot() != null ? b.getChargedChildCountSnapshot() : 0,
                    b.getFreeChildCountSnapshot() != null ? b.getFreeChildCountSnapshot() : 0,
                    b.getChildSurchargeSnapshot() != null ? b.getChildSurchargeSnapshot() : BigDecimal.ZERO,
                    b.getExtraBedCountSnapshot() != null ? b.getExtraBedCountSnapshot() : 0,
                    b.getExtraBedFeeSnapshot() != null ? b.getExtraBedFeeSnapshot() : BigDecimal.ZERO,
                    b.getPricingPolicySummarySnapshot()
            );
        }

        private static boolean hasText(String s) {
            return s != null && !s.isBlank();
        }

        private static List<Integer> parseAgesJson(String json) {
            if (json == null || json.isBlank()) return List.of();
            String cleaned = json.replace("[", "").replace("]", "").trim();
            if (cleaned.isEmpty()) return List.of();
            java.util.ArrayList<Integer> out = new java.util.ArrayList<>();
            for (String part : cleaned.split(",")) {
                try {
                    out.add(Integer.parseInt(part.trim()));
                } catch (NumberFormatException ignored) {
                }
            }
            return out;
        }

        private static String buildCancellationPolicySummary(Booking b, boolean standalone) {
            boolean en = CustomerLocalizationService.isEnLocale();
            if (!standalone && b.getTripOrder() != null) {
                return en
                        ? "This stay is part of TripOrder " + b.getTripOrder().getTripCode() + ". Cancellation and refund rules follow the parent TripOrder."
                        : "Đơn lưu trú nằm trong đơn tổng hợp " + b.getTripOrder().getTripCode()
                        + ". Chính sách hủy và hoàn tiền áp dụng đồng bộ theo đơn tổng TripOrder.";
            }
            if (b.getBookingStatus() == BookingStatus.PENDING_PAYMENT) {
                return en
                        ? "Pending VNPay payment with temporary room hold. Cancelling prior to payment incurs zero fee."
                        : "Đơn đang chờ thanh toán VNPAY được giữ chỗ tạm theo thời hạn phiên. Hủy trước khi thanh toán không phát sinh phí.";
            }
            if (b.getPaymentOption() != null && "DEPOSIT_30".equals(b.getPaymentOption().name())) {
                return en
                        ? "30% Deposit: Cancelling before check-in or no-show forfeits the 30% deposit; the remaining 70% is payable on arrival."
                        : "Đơn đặt cọc 30%: hủy trước khi check-in hoặc không đến nhận phòng (no-show) sẽ mất toàn bộ khoản cọc 30% theo chính sách; 70% còn lại thanh toán tại cơ sở khi nhận phòng.";
            }
            return en
                    ? "100% Prepaid: Cancelling before check-in refunds 70% of paid total (30% cancellation fee applies), processed by TravelMate."
                    : "Đơn thanh toán 100%: hủy trước khi nhận phòng được hoàn 70% số tiền đã thanh toán (giữ 30% phí hủy phòng) và xử lý đối soát bởi TravelMate.";
        }
    }

    public record CreateBookingResponse(
            BookingSummaryDto booking,
            String vnpayUrl,
            String vnpTxnRef
    ) {
        public CreateBookingResponse(BookingSummaryDto booking, String vnpayUrl) {
            this(booking, vnpayUrl, booking != null ? booking.vnpTxnRef() : null);
        }
    }
}
