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
    private VnpayService vnpayService;

    @Autowired(required = false)
    public void setVnpayService(VnpayService vnpayService) {
        this.vnpayService = vnpayService;
    }

    public record PaymentVerificationResult(
            String vnpTxnRef,
            String orderType,
            Long bookingId,
            Long tripOrderId,
            String orderCode,
            String orderStatus,
            String paymentStatus,
            String paymentOption,
            java.math.BigDecimal amount,
            String vnpTransactionNo,
            String vnpBankCode,
            String vnpPayDate,
            boolean gatewayConfigured,
            boolean verifiedByGateway,
            String verificationSource,
            String message,
            String errorCode,
            boolean canRetryPayment,
            String nextPayUrlEndpoint
    ) {
    }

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
            // Bảo vệ thanh toán muộn sau khi phiên hết hạn/hủy: đánh dấu REFUND_PENDING để đối soát hoàn tiền, KHÔNG giữ lại chỗ
            if ((payment.getPaymentStatus() == PaymentStatus.EXPIRED || payment.getPaymentStatus() == PaymentStatus.CANCELLED)
                    && "00".equals(vnpParams.get("vnp_ResponseCode"))) {
                markLatePaymentRefundPending(payment, vnpParams,
                        "Giao dịch VNPAY về muộn sau khi đơn đã " + payment.getPaymentStatus().name()
                                + " — giữ để đối soát hoàn tiền, không mở lại chỗ.");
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

        Booking booking = payment.getBooking();
        LocalDateTime now = LocalDateTime.now();
        if (booking != null && booking.getBookingStatus() != BookingStatus.PENDING_PAYMENT) {
            markLatePaymentRefundPending(payment, vnpParams,
                    "Thanh toán VNPAY thành công nhưng đơn " + booking.getBookingCode()
                            + " đã ở trạng thái " + booking.getBookingStatus().name() + " — chuyển đối soát hoàn tiền.");
            return false;
        }
        if (booking != null && booking.getExpireAt() != null && booking.getExpireAt().isBefore(now)) {
            markLatePaymentRefundPending(payment, vnpParams,
                    "Thanh toán VNPAY về sau khi quá hạn giữ chỗ đơn " + booking.getBookingCode()
                            + " — giải phóng phòng và chuyển đối soát hoàn tiền.");
            return false;
        }

        payment.setPaymentStatus(PaymentStatus.APPROVED);
        payment.setPaidAt(now);
        payment.setApprovedAt(now);
        payment.setExpireAt(null);
        payment.setNote("VNPAY ghi nhận thành công; TravelMate tự động ghi nhận thanh toán.");
        paymentRepository.save(payment);

        // Cập nhật booking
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
                        int releaseSlots = tb.getSlotsConsumed() != null ? tb.getSlotsConsumed() : tb.getTotalGuests();
                        dep.setBookedGuests(Math.max(0, booked - releaseSlots));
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

    // ===== RETRY LAUNCH, QUERYDR RECONCILIATION & VERIFICATION =====

    private void markLatePaymentRefundPending(Payment payment, Map<String, String> vnpParams, String reason) {
        LocalDateTime now = LocalDateTime.now();
        payment.setVnpTransactionNo(vnpParams.get("vnp_TransactionNo"));
        payment.setVnpBankCode(vnpParams.get("vnp_BankCode"));
        payment.setVnpBankTranNo(vnpParams.get("vnp_BankTranNo"));
        payment.setVnpCardType(vnpParams.get("vnp_CardType"));
        payment.setVnpResponseCode(vnpParams.get("vnp_ResponseCode"));
        payment.setVnpTransactionStatus(vnpParams.get("vnp_TransactionStatus"));
        payment.setVnpPayDate(vnpParams.get("vnp_PayDate"));
        payment.setConfirmedFromGatewayAt(now);
        payment.setRawReturnPayload(buildPayload(vnpParams));
        payment.setPaymentStatus(PaymentStatus.REFUND_PENDING);
        payment.setExpireAt(null);
        payment.setRefundRequestedAt(now);
        payment.setNote(reason);
        paymentRepository.save(payment);

        Booking booking = payment.getBooking();
        if (booking != null) {
            if (booking.getBookingStatus() == BookingStatus.PENDING_PAYMENT && booking.getRoom() != null) {
                Room room = roomRepository.findById(booking.getRoom().getId()).orElse(booking.getRoom());
                int avail = room.getAvailableQuantity() != null ? room.getAvailableQuantity() : 0;
                int qty = booking.getRoomQuantity() != null ? booking.getRoomQuantity() : 1;
                room.setAvailableQuantity(avail + qty);
                roomRepository.save(room);
            }
            booking.setBookingStatus(BookingStatus.CANCELLED);
            booking.setPaymentStatus(PaymentStatus.REFUND_PENDING);
            booking.setExpireAt(null);
            booking.setRefundAmount(payment.getAmount());
            booking.setCancellationFee(java.math.BigDecimal.ZERO);
            String existingNote = booking.getNote();
            booking.setNote((existingNote == null || existingNote.isBlank()) ? reason : existingNote + "\n" + reason);
            bookingRepository.save(booking);
        }
    }

    /**
     * Chuẩn bị trước khi mở cổng thanh toán VNPAY:
     * - Kiểm tra nếu giao dịch trước đã có phản hồi APPROVED qua QueryDR -> xác nhận ngay và chặn thanh toán trùng.
     * - Xoay vòng vnpTxnRef nếu đã từng mở cổng trước đó để tránh trùng mã giao dịch trên VNPAY.
     */
    @Transactional
    public Payment preparePaymentForLaunch(Payment payment, String clientIp) {
        if (payment == null) {
            throw new IllegalArgumentException("Không tìm thấy giao dịch thanh toán.");
        }
        if (payment.getPaymentStatus() == PaymentStatus.APPROVED) {
            throw new IllegalStateException("Giao dịch này đã được thanh toán thành công.");
        }
        if (payment.getPaymentStatus() != PaymentStatus.PENDING_PAYMENT) {
            throw new IllegalArgumentException("Giao dịch không còn ở trạng thái chờ thanh toán.");
        }
        if (payment.getVnpayLaunchedAt() != null) {
            reconcilePendingPaymentViaQueryDr(payment, clientIp, true);
            Payment refreshed = paymentRepository.findById(payment.getId()).orElse(payment);
            if (refreshed.getPaymentStatus() == PaymentStatus.APPROVED) {
                throw new IllegalStateException(
                        "Giao dịch trước đó đã được VNPAY xác nhận thành công. Hệ thống đã cập nhật đơn của bạn.");
            }
            if (refreshed.getPaymentStatus() != PaymentStatus.PENDING_PAYMENT) {
                throw new IllegalArgumentException(
                        "Phiên thanh toán trước đã kết thúc (" + refreshed.getPaymentStatus().name() + "). Vui lòng đặt đơn mới.");
            }
            String prefix = refreshed.getTripOrder() != null && refreshed.getBooking() == null
                    ? "TMTRP" + refreshed.getTripOrder().getId()
                    : "TM" + (refreshed.getBooking() != null ? refreshed.getBooking().getId() : refreshed.getId());
            String nextRef = prefix + "R" + Long.toString(System.currentTimeMillis(), 36).toUpperCase();
            if (nextRef.length() > 36) {
                nextRef = nextRef.substring(0, 36);
            }
            String oldRef = refreshed.getVnpTxnRef();
            refreshed.setVnpTxnRef(nextRef);
            refreshed.setLastQueriedAt(null);
            refreshed.setNote("Tạo phiên VNPAY mới (ref trước: " + oldRef + ")");
            payment = refreshed;
        }
        payment.setVnpayLaunchedAt(LocalDateTime.now());
        return paymentRepository.save(payment);
    }

    /**
     * Chủ động kiểm tra và đồng bộ trạng thái một giao dịch theo vnpTxnRef (cho Customer App / polling).
     */
    @Transactional
    public PaymentVerificationResult verifyAndSyncStatusForUser(String vnpTxnRef,
                                                                 User user,
                                                                 String clientIp,
                                                                 boolean triggerQueryDr) {
        Payment payment = paymentRepository.findByVnpTxnRef(vnpTxnRef)
                .orElseThrow(() -> new jakarta.persistence.EntityNotFoundException(
                        "Không tìm thấy giao dịch với mã " + vnpTxnRef));
        verifyPaymentOwnership(payment, user);

        String source = "LOCAL_DB";
        String queryMessage = null;
        if (payment.getPaymentStatus() == PaymentStatus.PENDING_PAYMENT && triggerQueryDr) {
            VnpayService.QueryDrResult qr = reconcilePendingPaymentViaQueryDr(payment, clientIp, false);
            payment = paymentRepository.findById(payment.getId()).orElse(payment);
            if (qr != null && qr.reachable()) {
                source = "QUERYDR";
                queryMessage = qr.message();
            }
        }
        return buildVerificationResult(payment, source, queryMessage, null);
    }

    /**
     * Xác minh callback query params (từ Deep Link / Chrome Custom Tabs) cho Customer App.
     */
    @Transactional
    public PaymentVerificationResult verifySignedReturnForUser(Map<String, String> params,
                                                               User user,
                                                               String clientIp) {
        if (params == null || params.isEmpty()) {
            throw new IllegalArgumentException("Thiếu tham số trả về từ VNPAY.");
        }
        String vnpTxnRef = params.get("vnp_TxnRef");
        if (vnpTxnRef == null || vnpTxnRef.isBlank()) {
            throw new IllegalArgumentException("Thiếu mã tham chiếu giao dịch vnp_TxnRef.");
        }
        Payment payment = paymentRepository.findByVnpTxnRef(vnpTxnRef.trim())
                .orElseThrow(() -> new jakarta.persistence.EntityNotFoundException(
                        "Không tìm thấy giao dịch với mã " + vnpTxnRef));
        verifyPaymentOwnership(payment, user);

        if (vnpayService == null || !vnpayService.isGatewayConfigured()) {
            throw new IllegalStateException("Cổng VNPAY chưa được cấu hình trên máy chủ.");
        }
        if (!vnpayService.verifySignature(params)) {
            return buildVerificationResult(payment, "INVALID_SIGNATURE",
                    "Chữ ký VNPAY không hợp lệ, giao dịch không được xác nhận.", "97");
        }
        String amountStr = params.get("vnp_Amount");
        if (!vnpayService.validateAmount(amountStr, payment.getAmount().longValue())) {
            return buildVerificationResult(payment, "AMOUNT_MISMATCH",
                    "Số tiền từ VNPAY không khớp với giá trị đơn hàng.", "04");
        }

        String responseCode = params.get("vnp_ResponseCode");
        String txStatus = params.get("vnp_TransactionStatus");
        if ("00".equals(responseCode) && "00".equals(txStatus)) {
            markGatewaySuccess(payment.getVnpTxnRef(), params);
        } else {
            markGatewayFailed(payment.getVnpTxnRef(), responseCode, params);
        }
        Payment refreshed = paymentRepository.findById(payment.getId()).orElse(payment);
        return buildVerificationResult(refreshed, "SIGNED_RETURN", null, responseCode);
    }

    private VnpayService.QueryDrResult reconcilePendingPaymentViaQueryDr(Payment payment,
                                                                        String clientIp,
                                                                        boolean forceBypassCooldown) {
        if (vnpayService == null || !vnpayService.isGatewayConfigured()
                || payment.getPaymentStatus() != PaymentStatus.PENDING_PAYMENT) {
            return null;
        }
        LocalDateTime now = LocalDateTime.now();
        if (!forceBypassCooldown && payment.getLastQueriedAt() != null
                && payment.getLastQueriedAt().plusSeconds(4).isAfter(now)) {
            return null;
        }

        payment.setLastQueriedAt(now);
        int count = payment.getGatewayQueryCount() != null ? payment.getGatewayQueryCount() : 0;
        payment.setGatewayQueryCount(count + 1);
        paymentRepository.save(payment);

        LocalDateTime txTime = payment.getVnpayLaunchedAt() != null ? payment.getVnpayLaunchedAt() : now;
        String orderInfo = payment.getTripOrder() != null
                ? "QueryDR TripOrder " + payment.getTripOrder().getTripCode()
                : (payment.getBooking() != null ? "QueryDR Booking " + payment.getBooking().getBookingCode() : "QueryDR " + payment.getVnpTxnRef());

        VnpayService.QueryDrResult qr = vnpayService.queryTransaction(payment.getVnpTxnRef(), txTime, orderInfo, clientIp);
        if (!qr.reachable() || !qr.signatureValid()) {
            return qr;
        }
        if (qr.amountVnd() != null && payment.getAmount() != null
                && qr.amountVnd().longValue() != payment.getAmount().longValue()) {
            log.warn("VNPAY QueryDR amount mismatch: txnRef={}, expected={}, got={}",
                    payment.getVnpTxnRef(), payment.getAmount(), qr.amountVnd());
            return qr;
        }

        Map<String, String> synth = new java.util.LinkedHashMap<>();
        synth.put("vnp_TxnRef", payment.getVnpTxnRef());
        if (qr.responseCode() != null) synth.put("vnp_ResponseCode", qr.responseCode());
        if (qr.transactionStatus() != null) synth.put("vnp_TransactionStatus", qr.transactionStatus());
        if (qr.transactionNo() != null) synth.put("vnp_TransactionNo", qr.transactionNo());
        if (qr.bankCode() != null) synth.put("vnp_BankCode", qr.bankCode());
        if (qr.payDate() != null) synth.put("vnp_PayDate", qr.payDate());
        if (qr.amountVnd() != null) synth.put("vnp_Amount", String.valueOf(qr.amountVnd() * 100L));

        if (qr.gatewayTransactionApproved()) {
            markGatewaySuccess(payment.getVnpTxnRef(), synth);
        } else if (qr.gatewayTransactionFailed()) {
            String mappedFailCode = switch (qr.transactionStatus()) {
                case "11" -> "11";
                case "02", "07" -> "24";
                default -> "99";
            };
            markGatewayFailed(payment.getVnpTxnRef(), mappedFailCode, synth);
        }
        return qr;
    }

    private void verifyPaymentOwnership(Payment payment, User user) {
        Long ownerId = null;
        if (payment.getBooking() != null && payment.getBooking().getUser() != null) {
            ownerId = payment.getBooking().getUser().getId();
        } else if (payment.getTripOrder() != null && payment.getTripOrder().getUser() != null) {
            ownerId = payment.getTripOrder().getUser().getId();
        }
        if (user == null || ownerId == null || !ownerId.equals(user.getId())) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Bạn không có quyền xem hoặc xác minh giao dịch này.");
        }
    }

    private PaymentVerificationResult buildVerificationResult(Payment payment,
                                                            String source,
                                                            String overrideMessage,
                                                            String errorCode) {
        Booking booking = payment.getBooking();
        TripOrder tripOrder = payment.getTripOrder();
        boolean isTripOrder = tripOrder != null && booking == null;
        String orderType = isTripOrder ? "TRIP_ORDER" : "BOOKING";
        Long bookingId = booking != null ? booking.getId() : null;
        Long tripOrderId = tripOrder != null ? tripOrder.getId() : null;
        String orderCode = isTripOrder
                ? tripOrder.getTripCode()
                : (booking != null ? booking.getBookingCode() : payment.getVnpTxnRef());
        String orderStatus = isTripOrder
                ? tripOrder.getOrderStatus().name()
                : (booking != null ? booking.getBookingStatus().name() : payment.getPaymentStatus().name());

        boolean notExpired = isTripOrder
                ? (tripOrder.getExpireAt() == null || tripOrder.getExpireAt().isAfter(LocalDateTime.now()))
                : (booking == null || booking.getExpireAt() == null || booking.getExpireAt().isAfter(LocalDateTime.now()));
        boolean canRetry = payment.getPaymentStatus() == PaymentStatus.PENDING_PAYMENT && notExpired;
        String retryEndpoint = isTripOrder && tripOrderId != null
                ? "api/v1/trip-orders/" + tripOrderId + "/vnpay-url"
                : (bookingId != null ? "api/v1/payments/vnpay-url/" + bookingId : null);

        String message = overrideMessage != null ? overrideMessage : switch (payment.getPaymentStatus()) {
            case APPROVED -> payment.getPaymentOption() == PaymentOption.DEPOSIT_30
                    ? "Đã xác nhận cọc 30% qua VNPAY. TravelMate đã giữ chỗ thành công."
                    : "Thanh toán 100% thành công qua VNPAY. Đơn đặt của bạn đã được xác nhận.";
            case PENDING_PAYMENT -> "Giao dịch đang chờ VNPAY xác nhận. Vui lòng hoàn tất trên cổng thanh toán hoặc kiểm tra lại.";
            case CANCELLED -> "Giao dịch đã bị hủy. Chỗ giữ tạm đã được mở lại.";
            case EXPIRED -> "Phiên thanh toán đã hết hạn giữ chỗ.";
            case REFUND_PENDING -> "Giao dịch đến sau khi đơn đã hủy/hết hạn — đang chờ đối soát hoàn tiền.";
            case REFUNDED -> "Khoản thanh toán đã được hoàn tiền.";
            default -> "Thanh toán không thành công (trạng thái: " + payment.getPaymentStatus().name() + ").";
        };

        boolean gwConfigured = vnpayService != null && vnpayService.isGatewayConfigured();
        boolean verifiedByGateway = payment.getPaymentStatus() == PaymentStatus.APPROVED;

        return new PaymentVerificationResult(
                payment.getVnpTxnRef(),
                orderType,
                bookingId,
                tripOrderId,
                orderCode,
                orderStatus,
                payment.getPaymentStatus().name(),
                payment.getPaymentOption() != null ? payment.getPaymentOption().name() : null,
                payment.getAmount(),
                payment.getVnpTransactionNo(),
                payment.getVnpBankCode(),
                payment.getVnpPayDate(),
                gwConfigured,
                verifiedByGateway,
                source,
                message,
                errorCode != null ? errorCode : payment.getVnpResponseCode(),
                canRetry,
                retryEndpoint
        );
    }

    // ===== PRIVATE HELPERS =====

    private String buildPayload(Map<String, String> params) {
        StringBuilder sb = new StringBuilder();
        params.forEach((k, v) -> sb.append(k).append("=").append(v).append("&"));
        return sb.toString();
    }
}
