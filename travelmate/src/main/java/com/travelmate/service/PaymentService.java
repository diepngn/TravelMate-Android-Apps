package com.travelmate.service;

import com.travelmate.entity.*;
import com.travelmate.entity.enums.*;
import com.travelmate.repository.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * PaymentService — Xử lý kết quả thanh toán từ cổng VNPAY cho cả đặt phòng lẻ và đơn tổng hợp TripOrder.
 */
@Service
@Slf4j
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final BookingRepository bookingRepository;
    private final RoomRepository roomRepository;
    private final NotificationService notificationService;
    private final EmailService emailService;
    private final TripOrderRepository tripOrderRepository;
    private final TourBookingRepository tourBookingRepository;
    private final TourDepartureRepository departureRepository;

    public PaymentService(PaymentRepository paymentRepository,
                          BookingRepository bookingRepository,
                          RoomRepository roomRepository,
                          NotificationService notificationService,
                          EmailService emailService) {
        this(paymentRepository, bookingRepository, roomRepository, notificationService, emailService,
                null, null, null);
    }

    @Autowired
    public PaymentService(PaymentRepository paymentRepository,
                          BookingRepository bookingRepository,
                          RoomRepository roomRepository,
                          NotificationService notificationService,
                          EmailService emailService,
                          TripOrderRepository tripOrderRepository,
                          TourBookingRepository tourBookingRepository,
                          TourDepartureRepository departureRepository) {
        this.paymentRepository = paymentRepository;
        this.bookingRepository = bookingRepository;
        this.roomRepository = roomRepository;
        this.notificationService = notificationService;
        this.emailService = emailService;
        this.tripOrderRepository = tripOrderRepository;
        this.tourBookingRepository = tourBookingRepository;
        this.departureRepository = departureRepository;
    }

    /**
     * Xử lý khi VNPAY báo thanh toán THÀNH CÔNG.
     *
     * Chỉ xử lý nếu payment đang ở PENDING_PAYMENT (idempotent).
     * Sau khi xử lý:
     *   - paymentStatus = APPROVED vì kết quả VNPAY đã được xác minh chữ ký và số tiền
     *   - bookingStatus = CONFIRMED
     *   - partnerStatus = PARTNER_CONFIRMED (TravelMate tự giữ phòng sau khi cổng thanh toán xác nhận)
     *
     * @param vnpTxnRef  Mã giao dịch (vnp_TxnRef)
     * @param vnpParams  Toàn bộ params từ VNPAY (để lưu audit)
     * @return true nếu xử lý thành công hoặc đã xử lý trước đó
     */
    @Transactional
    public boolean markGatewaySuccess(String vnpTxnRef, Map<String, String> vnpParams) {
        Optional<Payment> optPayment = paymentRepository.findByVnpTxnRef(vnpTxnRef);
        if (optPayment.isEmpty()) {
            log.warn("PaymentService.markGatewaySuccess: Không tìm thấy payment với vnpTxnRef={}", vnpTxnRef);
            return false;
        }

        Payment payment = optPayment.get();

        // Idempotency: đã xử lý rồi → không xử lý lại
        if (payment.getPaymentStatus() != PaymentStatus.PENDING_PAYMENT) {
            // Bảo vệ thanh toán muộn sau khi phiên hết hạn/hủy: đánh dấu đối soát hoàn tiền, KHÔNG giữ lại chỗ
            if ((payment.getPaymentStatus() == PaymentStatus.EXPIRED || payment.getPaymentStatus() == PaymentStatus.CANCELLED)
                    && "00".equals(vnpParams.get("vnp_ResponseCode"))) {
                payment.setNote("Giao dịch VNPAY về muộn sau khi đơn đã "
                        + payment.getPaymentStatus().name() + " — giữ để đối soát hoàn tiền, không mở lại chỗ.");
                paymentRepository.save(payment);
                return false;
            }
            log.info("PaymentService.markGatewaySuccess: Payment {} đã ở trạng thái {} — bỏ qua",
                     vnpTxnRef, payment.getPaymentStatus());
            return payment.getPaymentStatus() == PaymentStatus.APPROVED;
        }

        // Cập nhật thông tin giao dịch từ VNPAY
        payment.setVnpTransactionNo(vnpParams.get("vnp_TransactionNo"));
        payment.setVnpBankCode(vnpParams.get("vnp_BankCode"));
        payment.setVnpBankTranNo(vnpParams.get("vnp_BankTranNo"));
        payment.setVnpCardType(vnpParams.get("vnp_CardType"));
        payment.setVnpResponseCode(vnpParams.get("vnp_ResponseCode"));
        payment.setVnpTransactionStatus(vnpParams.get("vnp_TransactionStatus"));
        payment.setVnpPayDate(vnpParams.get("vnp_PayDate"));
        payment.setConfirmedFromGatewayAt(LocalDateTime.now());
        payment.setRawReturnPayload(buildPayload(vnpParams));

        if (payment.getTripOrder() != null && payment.getBooking() == null) {
            return confirmUnifiedTripOrderPayment(payment);
        }

        payment.setPaymentStatus(PaymentStatus.APPROVED);
        payment.setPaidAt(LocalDateTime.now());
        payment.setApprovedAt(LocalDateTime.now());
        payment.setNote("VNPAY ghi nhận thành công; TravelMate tự động ghi nhận thanh toán.");
        paymentRepository.save(payment);

        // Cập nhật booking
        Booking booking = payment.getBooking();
        booking.setBookingStatus(BookingStatus.CONFIRMED);
        booking.setPaymentStatus(PaymentStatus.APPROVED);
        booking.setPartnerStatus(PartnerBookingStatus.PARTNER_CONFIRMED);
        booking.setExpireAt(null); // Đã thanh toán xong, không cần expireAt nữa
        bookingRepository.save(booking);

        // Thanh toán đã được hệ thống xác nhận; partner có thể tiếp tục bước check-in khi tới ngày nhận phòng/căn.
        try {
            String optionLabel = (payment.getPaymentOption() != null
                    && payment.getPaymentOption().name().equals("DEPOSIT_30"))
                    ? "khoản cọc 30%"
                    : "thanh toán 100%";
            notificationService.createPaymentReceived(
                    booking.getUser(),
                    booking.getBookingCode(),
                    booking.getAccommodation(),
                    optionLabel);
        } catch (Exception e) {
            log.warn("Không gửi được notification cho booking {}: {}", booking.getId(), e.getMessage());
        }

        try {
            emailService.sendBookingConfirmationEmail(booking);
        } catch (Exception e) {
            log.warn("Không gửi được email xác nhận cho booking {}: {}", booking.getId(), e.getMessage());
        }

        log.info("PaymentService.markGatewaySuccess: vnpTxnRef={} → CONFIRMED / APPROVED / PARTNER_CONFIRMED", vnpTxnRef);
        return true;
    }

    /**
     * Xử lý khi VNPAY báo thanh toán THẤT BẠI / HỦY / HẾT HẠN.
     *
     * Chỉ xử lý nếu payment đang ở PENDING_PAYMENT (idempotent).
     * Sau khi xử lý:
     *   - paymentStatus = FAILED / CANCELLED / EXPIRED
     *   - bookingStatus = CANCELLED
     *   - Trả lại quota phòng cho room
     *
     * Mã VNPAY phổ biến:
     *   24 → User hủy giao dịch → CANCELLED
     *   11 → Giao dịch hết hạn  → EXPIRED
     *   Khác → Lỗi hệ thống     → FAILED
     *
     * @param vnpTxnRef    Mã giao dịch
     * @param responseCode Mã phản hồi từ VNPAY (vnp_ResponseCode)
     * @param vnpParams    Toàn bộ params (để lưu audit)
     */
    @Transactional
    public void markGatewayFailed(String vnpTxnRef, String responseCode,
                                  Map<String, String> vnpParams) {
        Optional<Payment> optPayment = paymentRepository.findByVnpTxnRef(vnpTxnRef);
        if (optPayment.isEmpty()) {
            log.warn("PaymentService.markGatewayFailed: Không tìm thấy payment với vnpTxnRef={}", vnpTxnRef);
            return;
        }

        Payment payment = optPayment.get();

        // Idempotency
        if (payment.getPaymentStatus() != PaymentStatus.PENDING_PAYMENT) {
            log.info("PaymentService.markGatewayFailed: Payment {} đã ở trạng thái {} — bỏ qua",
                     vnpTxnRef, payment.getPaymentStatus());
            return;
        }

        // Xác định trạng thái lỗi
        PaymentStatus failedStatus = switch (responseCode) {
            case "24" -> PaymentStatus.CANCELLED;
            case "11" -> PaymentStatus.EXPIRED;
            default   -> PaymentStatus.FAILED;
        };

        payment.setVnpResponseCode(responseCode);
        payment.setPaymentStatus(failedStatus);
        payment.setRawReturnPayload(buildPayload(vnpParams));
        paymentRepository.save(payment);

        if (payment.getTripOrder() != null && payment.getBooking() == null) {
            failUnifiedTripOrderPayment(payment, failedStatus, "Thanh toán VNPAY không thành công (mã: " + responseCode + ").");
            return;
        }

        // Hủy booking
        Booking booking = payment.getBooking();
        booking.setBookingStatus(BookingStatus.CANCELLED);
        booking.setPaymentStatus(failedStatus);
        booking.setExpireAt(null);
        bookingRepository.save(booking);

        // Trả lại quota phòng (phòng đã được giữ tạm khi tạo PENDING_PAYMENT)
        Room room = booking.getRoom();
        room.setAvailableQuantity(room.getAvailableQuantity() + booking.getRoomQuantity());
        roomRepository.save(room);

        log.info("PaymentService.markGatewayFailed: vnpTxnRef={} → {} (code={})",
                 vnpTxnRef, failedStatus, responseCode);
    }

    /**
     * Hủy booking PENDING_PAYMENT đã hết hạn (gọi từ Scheduler).
     * Trả lại quota phòng và set trạng thái EXPIRED.
     */
    @Transactional
    public void expirePayment(Payment payment) {
        if (payment.getPaymentStatus() != PaymentStatus.PENDING_PAYMENT) return;

        payment.setPaymentStatus(PaymentStatus.EXPIRED);
        payment.setExpireAt(null);
        paymentRepository.save(payment);

        if (payment.getTripOrder() != null && payment.getBooking() == null) {
            failUnifiedTripOrderPayment(payment, PaymentStatus.EXPIRED,
                    "Tự động hủy: quá thời gian thanh toán VNPAY.");
            return;
        }

        Booking booking = payment.getBooking();
        booking.setBookingStatus(BookingStatus.CANCELLED);
        booking.setPaymentStatus(PaymentStatus.EXPIRED);
        booking.setNote("Tự động hủy: quá 3 phút chưa hoàn tất thanh toán VNPAY.");
        booking.setExpireAt(null);
        bookingRepository.save(booking);

        // Trả lại quota
        Room room = booking.getRoom();
        room.setAvailableQuantity(room.getAvailableQuantity() + booking.getRoomQuantity());
        roomRepository.save(room);

        log.info("Booking {} hết hạn thanh toán → CANCELLED (EXPIRED)", booking.getBookingCode());
    }

    @Transactional
    public void expireTripOrder(Long tripOrderId) {
        if (tripOrderRepository == null || tripOrderId == null) {
            return;
        }
        TripOrder order = tripOrderRepository.findByIdForUpdate(tripOrderId).orElse(null);
        if (order == null || order.getOrderStatus() != TripOrderStatus.PENDING_PAYMENT) {
            return;
        }
        Payment payment = paymentRepository.findByTripOrder_Id(order.getId()).orElse(null);
        if (payment != null && payment.getPaymentStatus() == PaymentStatus.PENDING_PAYMENT) {
            payment.setPaymentStatus(PaymentStatus.EXPIRED);
            payment.setExpireAt(null);
            paymentRepository.save(payment);
        }
        releaseTripOrderComponents(order, TripOrderStatus.EXPIRED, PaymentStatus.EXPIRED,
                "Hết thời gian giữ chỗ thanh toán VNPAY. Suất tour và các phòng liên kết đã được mở lại.");
    }

    private boolean confirmUnifiedTripOrderPayment(Payment payment) {
        Long tripOrderId = payment.getTripOrder().getId();
        TripOrder order = (tripOrderRepository != null)
                ? tripOrderRepository.findByIdForUpdate(tripOrderId).orElse(payment.getTripOrder())
                : payment.getTripOrder();

        if (order.getOrderStatus() != TripOrderStatus.PENDING_PAYMENT) {
            payment.setPaymentStatus(PaymentStatus.REFUND_PENDING);
            payment.setNote("Thanh toán VNPAY thành công nhưng đơn " + order.getTripCode() + " đã ở trạng thái "
                    + order.getOrderStatus().name() + " — chuyển đối soát hoàn tiền.");
            paymentRepository.save(payment);
            if (tripOrderRepository != null) {
                order.setPaymentStatus(PaymentStatus.REFUND_PENDING);
                tripOrderRepository.save(order);
            }
            return false;
        }

        LocalDateTime now = LocalDateTime.now();
        if (order.getExpireAt() != null && order.getExpireAt().isBefore(now)) {
            payment.setPaymentStatus(PaymentStatus.REFUND_PENDING);
            payment.setExpireAt(null);
            payment.setNote("Thanh toán VNPAY về sau khi hết hạn giữ chỗ đơn " + order.getTripCode()
                    + " — tự động mở lại chỗ và chuyển đối soát hoàn tiền.");
            paymentRepository.save(payment);
            releaseTripOrderComponents(order, TripOrderStatus.EXPIRED, PaymentStatus.REFUND_PENDING,
                    "Quá thời hạn giữ chỗ khi giao dịch VNPAY về — đã giải phóng suất Tour và phòng.");
            return false;
        }
        payment.setPaymentStatus(PaymentStatus.APPROVED);
        payment.setPaidAt(now);
        payment.setApprovedAt(now);
        payment.setExpireAt(null);
        payment.setNote("VNPAY ghi nhận thành công đơn tổng hợp " + order.getTripCode());
        paymentRepository.save(payment);

        order.setOrderStatus(TripOrderStatus.CONFIRMED);
        order.setPaymentStatus(PaymentStatus.APPROVED);
        order.setConfirmedAt(now);
        order.setExpireAt(null);
        if (tripOrderRepository != null) {
            tripOrderRepository.save(order);
        }

        String primaryTourName = "Tour du lịch TravelMate";
        java.time.LocalDate primaryDepartureDate = null;
        if (tourBookingRepository != null) {
            for (TourBooking tb : tourBookingRepository.findByTripOrder_Id(order.getId())) {
                tb.setStatus(TripOrderStatus.CONFIRMED);
                tb.setExpireAt(null);
                tourBookingRepository.save(tb);
                if (tb.getTour() != null && tb.getTour().getName() != null) {
                    primaryTourName = tb.getTour().getName();
                }
                if (primaryDepartureDate == null && tb.getDepartureDate() != null) {
                    primaryDepartureDate = tb.getDepartureDate();
                }
            }
        }

        for (Booking b : bookingRepository.findByTripOrder_IdOrderByCheckInAsc(order.getId())) {
            b.setBookingStatus(BookingStatus.CONFIRMED);
            b.setPaymentStatus(PaymentStatus.APPROVED);
            b.setPartnerStatus(PartnerBookingStatus.PARTNER_CONFIRMED);
            b.setExpireAt(null);
            bookingRepository.save(b);
            if (b.getAccommodation() != null && b.getAccommodation().getOwner() != null) {
                notificationService.createPartnerTourStayConfirmed(
                        b.getAccommodation().getOwner(),
                        b.getBookingCode(),
                        order.getTripCode(),
                        b.getAccommodation());
            }
        }

        String optionLabel = payment.getPaymentOption() == PaymentOption.DEPOSIT_30
                ? "khoản cọc 30%" : "thanh toán 100%";
        notificationService.createTripOrderPaymentReceived(
                order.getUser(), order.getTripCode(), primaryTourName, optionLabel);
        notificationService.createTourDepartureReminder(
                order.getUser(), order.getTripCode(), primaryTourName, primaryDepartureDate);
        return true;
    }

    private void failUnifiedTripOrderPayment(Payment payment, PaymentStatus failedStatus, String reason) {
        Long tripOrderId = payment.getTripOrder().getId();
        TripOrder order = (tripOrderRepository != null)
                ? tripOrderRepository.findByIdForUpdate(tripOrderId).orElse(payment.getTripOrder())
                : payment.getTripOrder();
        if (order == null || order.getOrderStatus() != TripOrderStatus.PENDING_PAYMENT) {
            return;
        }
        TripOrderStatus nextOrderStatus = failedStatus == PaymentStatus.EXPIRED
                ? TripOrderStatus.EXPIRED : TripOrderStatus.CANCELLED;
        releaseTripOrderComponents(order, nextOrderStatus, failedStatus, reason);
    }

    private void releaseTripOrderComponents(TripOrder order,
                                            TripOrderStatus nextOrderStatus,
                                            PaymentStatus nextPaymentStatus,
                                            String note) {
        LocalDateTime now = LocalDateTime.now();
        order.setOrderStatus(nextOrderStatus);
        order.setPaymentStatus(nextPaymentStatus);
        order.setExpireAt(null);
        if (nextOrderStatus == TripOrderStatus.CANCELLED) {
            order.setCancelledAt(now);
        }
        if (note != null) {
            order.setNote(note);
        }
        if (tripOrderRepository != null) {
            tripOrderRepository.save(order);
        }

        if (tourBookingRepository != null) {
            for (TourBooking tb : tourBookingRepository.findByTripOrder_Id(order.getId())) {
                if (tb.getStatus() == TripOrderStatus.PENDING_PAYMENT || tb.getStatus() == TripOrderStatus.CONFIRMED) {
                    tb.setStatus(nextOrderStatus);
                    tb.setExpireAt(null);
                    if (nextOrderStatus == TripOrderStatus.CANCELLED) {
                        tb.setCancelledAt(now);
                    }
                    tourBookingRepository.save(tb);

                    if (departureRepository != null && tb.getDeparture() != null) {
                        TourDeparture dep = departureRepository.findByIdForUpdate(tb.getDeparture().getId())
                                .orElse(tb.getDeparture());
                        int booked = dep.getBookedGuests() != null ? dep.getBookedGuests() : 0;
                        dep.setBookedGuests(Math.max(0, booked - tb.getTotalGuests()));
                        dep.syncStatusFromCapacity();
                        departureRepository.save(dep);
                    }
                }
            }
        }

        for (Booking b : bookingRepository.findByTripOrder_IdOrderByCheckInAsc(order.getId())) {
            if (b.getBookingStatus() == BookingStatus.PENDING_PAYMENT
                    || b.getBookingStatus() == BookingStatus.CONFIRMED) {
                b.setBookingStatus(BookingStatus.CANCELLED);
                b.setPaymentStatus(nextPaymentStatus);
                b.setExpireAt(null);
                if (b.getPartnerStatus() == PartnerBookingStatus.PARTNER_CONFIRMED) {
                    b.setPartnerStatus(PartnerBookingStatus.PARTNER_CANCELLED);
                }
                if (note != null) {
                    b.setNote(note);
                }
                bookingRepository.save(b);

                Room room = b.getRoom();
                if (room != null) {
                    Room locked = roomRepository.findByIdForUpdate(room.getId()).orElse(room);
                    int qty = b.getRoomQuantity() != null ? b.getRoomQuantity() : 1;
                    locked.setAvailableQuantity(
                            (locked.getAvailableQuantity() != null ? locked.getAvailableQuantity() : 0) + qty);
                    roomRepository.save(locked);
                }
            }
        }
    }

    // ===== PRIVATE HELPERS =====

    private String buildPayload(Map<String, String> params) {
        StringBuilder sb = new StringBuilder();
        params.forEach((k, v) -> sb.append(k).append("=").append(v).append("&"));
        return sb.toString();
    }
}
