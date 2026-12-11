package com.travelmate.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.travelmate.dto.api.TourDtos;
import com.travelmate.dto.api.TripOrderDtos.*;
import com.travelmate.entity.*;
import com.travelmate.entity.enums.*;
import com.travelmate.repository.*;
import com.travelmate.rmi.*;
import com.travelmate.util.DestinationAliasUtil;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class TripBookingService {

    private static final List<BookingStatus> ACTIVE_OCCUPYING_STATUSES = List.of(
            BookingStatus.PENDING_PAYMENT,
            BookingStatus.PENDING_ADMIN_APPROVAL,
            BookingStatus.CONFIRMED,
            BookingStatus.CHECKED_IN
    );

    private static final BigDecimal DEPOSIT_RATE = new BigDecimal("0.30");
    private static final BigDecimal LATE_CANCEL_FEE_RATE = new BigDecimal("0.30");
    private static final BigDecimal MIN_VNPAY_AMOUNT = new BigDecimal("5000");

    private final TourRepository tourRepository;
    private final TourDepartureRepository departureRepository;
    private final TourStaySegmentRepository segmentRepository;
    private final TourAccommodationLinkRepository linkRepository;
    private final AccommodationRepository accommodationRepository;
    private final RoomRepository roomRepository;
    private final BookingRepository bookingRepository;
    private final TripOrderRepository tripOrderRepository;
    private final TourBookingRepository tourBookingRepository;
    private final TourPassengerRepository tourPassengerRepository;
    private final CommissionService commissionService;
    private final RmiBookingClient rmiBookingClient;
    private final VoucherService voucherService;
    private final PaymentRepository paymentRepository;
    private final VnpayService vnpayService;
    private final NotificationService notificationService;
    private final TourItineraryDayRepository itineraryDayRepository;
    private final TourReviewRepository tourReviewRepository;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate writeTxTemplate;
    private final TransactionTemplate readTxTemplate;

    @Value("${vnpay.expire-minutes:${travelmate.vnpay.expire-minutes:15}}")
    private int paymentExpireMinutes = 15;

    public TripBookingService(TourRepository tourRepository,
                              TourDepartureRepository departureRepository,
                              TourStaySegmentRepository segmentRepository,
                              TourAccommodationLinkRepository linkRepository,
                              AccommodationRepository accommodationRepository,
                              RoomRepository roomRepository,
                              BookingRepository bookingRepository,
                              TripOrderRepository tripOrderRepository,
                              TourBookingRepository tourBookingRepository,
                              TourPassengerRepository tourPassengerRepository,
                              CommissionService commissionService) {
        this(tourRepository, departureRepository, segmentRepository, linkRepository,
                accommodationRepository, roomRepository, bookingRepository, tripOrderRepository,
                tourBookingRepository, tourPassengerRepository, commissionService,
                null, null, null, null, null, null, null, null, null);
    }

    public TripBookingService(TourRepository tourRepository,
                              TourDepartureRepository departureRepository,
                              TourStaySegmentRepository segmentRepository,
                              TourAccommodationLinkRepository linkRepository,
                              AccommodationRepository accommodationRepository,
                              RoomRepository roomRepository,
                              BookingRepository bookingRepository,
                              TripOrderRepository tripOrderRepository,
                              TourBookingRepository tourBookingRepository,
                              TourPassengerRepository tourPassengerRepository,
                              CommissionService commissionService,
                              RmiBookingClient rmiBookingClient,
                              PlatformTransactionManager transactionManager,
                              VoucherService voucherService,
                              PaymentRepository paymentRepository,
                              VnpayService vnpayService,
                              NotificationService notificationService) {
        this(tourRepository, departureRepository, segmentRepository, linkRepository,
                accommodationRepository, roomRepository, bookingRepository, tripOrderRepository,
                tourBookingRepository, tourPassengerRepository, commissionService,
                rmiBookingClient, transactionManager, voucherService, paymentRepository, vnpayService,
                notificationService, null, null, null);
    }

    @Autowired
    public TripBookingService(TourRepository tourRepository,
                              TourDepartureRepository departureRepository,
                              TourStaySegmentRepository segmentRepository,
                              TourAccommodationLinkRepository linkRepository,
                              AccommodationRepository accommodationRepository,
                              RoomRepository roomRepository,
                              BookingRepository bookingRepository,
                              TripOrderRepository tripOrderRepository,
                              TourBookingRepository tourBookingRepository,
                              TourPassengerRepository tourPassengerRepository,
                              CommissionService commissionService,
                              RmiBookingClient rmiBookingClient,
                              PlatformTransactionManager transactionManager,
                              VoucherService voucherService,
                              PaymentRepository paymentRepository,
                              VnpayService vnpayService,
                              NotificationService notificationService,
                              TourItineraryDayRepository itineraryDayRepository,
                              TourReviewRepository tourReviewRepository,
                              ObjectMapper objectMapper) {
        this.tourRepository = tourRepository;
        this.departureRepository = departureRepository;
        this.segmentRepository = segmentRepository;
        this.linkRepository = linkRepository;
        this.accommodationRepository = accommodationRepository;
        this.roomRepository = roomRepository;
        this.bookingRepository = bookingRepository;
        this.tripOrderRepository = tripOrderRepository;
        this.tourBookingRepository = tourBookingRepository;
        this.tourPassengerRepository = tourPassengerRepository;
        this.commissionService = commissionService;
        this.rmiBookingClient = rmiBookingClient;
        this.voucherService = voucherService;
        this.paymentRepository = paymentRepository;
        this.vnpayService = vnpayService;
        this.notificationService = notificationService;
        this.itineraryDayRepository = itineraryDayRepository;
        this.tourReviewRepository = tourReviewRepository;
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
        if (transactionManager != null) {
            this.writeTxTemplate = new TransactionTemplate(transactionManager);
            this.writeTxTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRED);
            this.readTxTemplate = new TransactionTemplate(transactionManager);
            this.readTxTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRED);
            this.readTxTemplate.setReadOnly(true);
        } else {
            this.writeTxTemplate = null;
            this.readTxTemplate = null;
        }
    }

    // ─── Quote / Preview (Read-Only) ────────────────────────────────────────────

    @Transactional(readOnly = true)
    public TripOrderQuoteResponse quoteTripOrder(TripOrderQuoteRequest request, User user) {
        PaymentOption paymentOption = parsePaymentOption(
                request.paymentOption() != null ? request.paymentOption() : "FULL_PAYMENT");

        Tour tour = tourRepository.findById(request.tourId())
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy tour du lịch #" + request.tourId()));

        TourDeparture departure = departureRepository.findById(request.departureId())
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy lịch khởi hành #" + request.departureId()));
        if (departure.getTour() == null || !Objects.equals(departure.getTour().getId(), tour.getId())) {
            throw new IllegalArgumentException("Lịch khởi hành không thuộc về tour đã chọn.");
        }

        int totalGuests = request.adults() + request.children();
        if (request.adults() < 1 || request.children() < 0) {
            throw new IllegalArgumentException("Số lượng hành khách không hợp lệ.");
        }

        Booking linkedExisting = resolveAndValidateLinkedExistingBooking(
                request.linkedExistingBookingId(), user, tour, departure);

        TourDeparture.AvailabilityEvaluation eval = departure.evaluateAvailability(
                tour, totalGuests, LocalDateTime.now(TourDeparture.VIETNAM_ZONE));
        boolean hasStaySelections = request.staySelections() != null && !request.staySelections().isEmpty();
        List<ResolvedSegmentSelection> resolvedStays = (eval.bookable() || hasStaySelections)
                ? resolveStaySelections(tour, departure, totalGuests, request.staySelections(), false)
                : List.of();

        boolean slotsOk = eval.bookable();
        String availabilityMessage = slotsOk ? null : eval.message();
        if (slotsOk) {
            for (ResolvedSegmentSelection stay : resolvedStays) {
                if (stay.availableInRange < stay.roomQuantity) {
                    slotsOk = false;
                    availabilityMessage = "Phòng " + stay.room.getRoomName() + " tại "
                            + stay.accommodation.getName() + " chỉ còn " + stay.availableInRange
                            + " phòng trống từ " + stay.checkIn + " đến " + stay.checkOut + ".";
                    break;
                }
                if (!stay.capacitySufficient) {
                    slotsOk = false;
                    availabilityMessage = "Số phòng đã chọn tại " + stay.accommodation.getName()
                            + " không đủ sức chứa cho " + totalGuests + " khách.";
                    break;
                }
            }
        }

        TripOrderType orderType = resolvedStays.isEmpty() ? TripOrderType.TOUR_ONLY : TripOrderType.COMBO_TOUR_STAY;
        PricingBreakdown pricing = computePricing(
                departure, request.adults(), request.children(),
                resolvedStays, paymentOption, orderType, request.voucherCode());

        List<SegmentStayQuoteDto> stayDtos = resolvedStays.stream()
                .map(s -> new SegmentStayQuoteDto(
                        s.segment != null ? s.segment.getId() : null,
                        s.segment != null ? s.segment.getSegmentOrder() : 1,
                        s.segment != null ? s.segment.getTitle() : "Lưu trú kết hợp cùng tour",
                        s.accommodation.getCity(),
                        s.checkIn,
                        s.checkOut,
                        s.nights,
                        s.accommodation.getId(),
                        s.accommodation.getName(),
                        s.room.getId(),
                        s.room.getRoomName(),
                        s.roomQuantity,
                        s.room.getPricePerNight(),
                        s.comboDiscountPercent,
                        s.effectiveNightlyPrice,
                        s.stayTotal,
                        s.availableInRange,
                        s.capacitySufficient,
                        s.stayIncludedInTourPrice
                ))
                .toList();

        return new TripOrderQuoteResponse(
                tour.getId(),
                tour.getTourCode(),
                tour.getName(),
                tour.getTourType().name(),
                departure.getId(),
                departure.getDepartureCode(),
                departure.getDepartureDate(),
                departure.getReturnDate(),
                request.adults(),
                request.children(),
                totalGuests,
                departure.getRemainingSlots(),
                departure.getAdultPrice(),
                departure.getChildPrice(),
                pricing.tourSubtotal,
                pricing.accommodationSubtotal,
                pricing.totalBeforeDiscount,
                pricing.appliedVoucher != null ? pricing.appliedVoucher.getCode() : null,
                pricing.discountAmount,
                pricing.totalAmount,
                paymentOption.name(),
                pricing.paidAmount,
                pricing.remainingAmount,
                stayDtos,
                slotsOk,
                availabilityMessage != null ? availabilityMessage
                        : (linkedExisting != null ? "Kết hợp với đơn phòng " + linkedExisting.getBookingCode() : "Đủ suất và phòng trống")
        );
    }

    // ─── Create TripOrder (RMI Composite Lock + Pessimistic Lock + Payment) ───

    public TripOrderDetailDto createTripOrder(TripOrderCreateRequest request, User user) {
        return createTripOrder(request, user, "127.0.0.1");
    }

    public TripOrderDetailDto createTripOrder(TripOrderCreateRequest request, User user, String clientIp) {
        if (request.adults() < 1 || request.children() < 0) {
            throw new IllegalArgumentException("Số lượng hành khách không hợp lệ.");
        }
        PaymentOption paymentOption = parsePaymentOption(request.paymentOption());
        int totalGuests = request.adults() + request.children();

        PreCheckSnapshot preCheck = executeRead(() -> preCheckTripOrder(request, user, totalGuests));
        if (preCheck.existingIdempotentOrderId != null) {
            return executeRead(() -> {
                TripOrder existing = tripOrderRepository.findById(preCheck.existingIdempotentOrderId)
                        .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy đơn du lịch."));
                String url = buildTripOrderVnpayUrlIfConfigured(existing, clientIp);
                return toDetailDto(existing, url);
            });
        }

        boolean inOuterTx = TransactionSynchronizationManager.isActualTransactionActive();
        CompositeTripReservationRequest rmiRequest = new CompositeTripReservationRequest(
                preCheck.departureId,
                preCheck.departureCode,
                totalGuests,
                preCheck.tourSlotsHint,
                preCheck.stayHoldItems,
                user.getEmail(),
                preCheck.bookingSourceLabel,
                inOuterTx
        );

        CompositeTripReservationResult rmiResult = rmiBookingClient != null
                ? rmiBookingClient.acquireCompositeReservation(rmiRequest)
                : null;
        if (rmiResult != null && !rmiResult.isAllowedToProceed()) {
            throw new RoomSoldOutException(rmiResult.getMessage());
        }

        boolean committed = false;
        String createdTripCode = null;
        try {
            TripOrderDetailDto created = executeWrite(() -> persistTripOrderInTx(request, user, paymentOption, totalGuests, clientIp));
            committed = true;
            createdTripCode = created.tripCode();
            return created;
        } finally {
            if (rmiResult != null && rmiResult.getCompositeReservationToken() != null && rmiBookingClient != null) {
                List<Long> roomIds = preCheck.stayHoldItems.stream()
                        .map(CompositeStayHoldItem::getRoomId)
                        .distinct()
                        .toList();
                rmiBookingClient.releaseCompositeReservation(new CompositeTripReleaseRequest(
                        rmiResult.getCompositeReservationToken(),
                        preCheck.departureId,
                        roomIds,
                        committed,
                        createdTripCode
                ));
            }
        }
    }

    @Transactional(readOnly = true)
    public String generateVnpayUrlForTripOrder(Long tripOrderId, User user, String clientIp) {
        TripOrder order = tripOrderRepository.findById(tripOrderId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy đơn du lịch #" + tripOrderId));
        if (order.getUser() == null || !Objects.equals(order.getUser().getId(), user.getId())) {
            throw new AccessDeniedException("Bạn không có quyền thanh toán đơn này.");
        }
        if (order.getOrderStatus() != TripOrderStatus.PENDING_PAYMENT) {
            throw new IllegalArgumentException("Đơn du lịch này không ở trạng thái chờ thanh toán.");
        }
        if (order.getExpireAt() != null && LocalDateTime.now().isAfter(order.getExpireAt())) {
            throw new IllegalArgumentException("Phiên giữ chỗ đã hết hạn thanh toán. Vui lòng đặt lại.");
        }
        String url = buildTripOrderVnpayUrlIfConfigured(order, clientIp);
        if (url == null) {
            throw new IllegalStateException("VNPAY Sandbox chưa được cấu hình (thiếu VNPAY_TMN_CODE / VNPAY_HASH_SECRET).");
        }
        return url;
    }

    // ─── Cancel Unified TripOrder & Refund Policy ───────────────────────────────

    @Transactional
    public TripOrderDetailDto cancelTripOrder(Long tripOrderId, User user) {
        TripOrder order = tripOrderRepository.findByIdForUpdate(tripOrderId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy đơn du lịch #" + tripOrderId));
        if (order.getUser() == null || !Objects.equals(order.getUser().getId(), user.getId())) {
            throw new AccessDeniedException("Bạn không có quyền hủy đơn du lịch này.");
        }
        if (order.getOrderStatus() == TripOrderStatus.CANCELLED || order.getOrderStatus() == TripOrderStatus.EXPIRED) {
            throw new IllegalArgumentException("Đơn du lịch này đã ở trạng thái hủy/hết hạn.");
        }
        if (order.getOrderStatus() == TripOrderStatus.COMPLETED) {
            throw new IllegalArgumentException("Đơn du lịch đã hoàn tất, không thể hủy.");
        }

        List<TourBooking> tourBookings = tourBookingRepository.findByTripOrder_Id(order.getId());
        List<Booking> segmentBookings = bookingRepository.findByTripOrder_IdOrderByCheckInAsc(order.getId());
        for (Booking segBooking : segmentBookings) {
            if (segBooking.getBookingStatus() == BookingStatus.CHECKED_IN
                    || segBooking.getBookingStatus() == BookingStatus.COMPLETED) {
                throw new IllegalArgumentException(
                        "Không thể hủy khi khách đã nhận phòng tại "
                                + (segBooking.getAccommodation() != null ? segBooking.getAccommodation().getName() : "cơ sở lưu trú")
                                + ".");
            }
        }

        Payment payment = paymentRepository != null
                ? paymentRepository.findByTripOrder_Id(order.getId()).orElse(null)
                : null;

        boolean wasPaid = order.getOrderStatus() == TripOrderStatus.CONFIRMED
                || order.getPaymentStatus() == PaymentStatus.APPROVED;

        BigDecimal paid = zeroIfNull(order.getPaidAmount());
        BigDecimal total = zeroIfNull(order.getTotalAmount());
        BigDecimal fee = BigDecimal.ZERO;
        BigDecimal refund = BigDecimal.ZERO;
        PaymentStatus nextPaymentStatus;
        String cancelNote;

        if (!wasPaid) {
            nextPaymentStatus = PaymentStatus.CANCELLED;
            cancelNote = "Khách hủy đơn khi đang chờ thanh toán. Suất tour và phòng liên kết đã được mở lại.";
        } else {
            TourBooking primaryTb = tourBookings.isEmpty() ? null : tourBookings.get(0);
            int freeHours = resolveSnapshotFreeCancelHours(order, primaryTb);
            LocalDateTime departureDateTime = resolveDepartureDateTime(primaryTb);
            long hoursRemaining = departureDateTime != null
                    ? ChronoUnit.HOURS.between(LocalDateTime.now(), departureDateTime) : 0L;

            if (hoursRemaining >= freeHours) {
                fee = BigDecimal.ZERO;
                refund = paid;
                nextPaymentStatus = PaymentStatus.REFUND_PENDING;
                cancelNote = "Hủy đúng hạn trước " + freeHours + "h khởi hành — hoàn 100% (" + refund + "đ, chờ xử lý).";
            } else if (order.getPaymentOption() == PaymentOption.DEPOSIT_30) {
                fee = paid;
                refund = BigDecimal.ZERO;
                nextPaymentStatus = PaymentStatus.DEPOSIT_FORFEITED;
                cancelNote = "Hủy sát giờ khởi hành (đơn cọc 30%) — mất khoản cọc " + fee + "đ.";
            } else {
                fee = total.multiply(LATE_CANCEL_FEE_RATE).setScale(0, RoundingMode.HALF_UP).min(paid);
                refund = paid.subtract(fee).max(BigDecimal.ZERO);
                nextPaymentStatus = PaymentStatus.REFUND_PENDING;
                cancelNote = "Hủy sát giờ khởi hành — giữ phí hủy 30% (" + fee + "đ), hoàn lại " + refund + "đ.";
            }
        }

        LocalDateTime now = LocalDateTime.now();
        order.setOrderStatus(TripOrderStatus.CANCELLED);
        order.setPaymentStatus(nextPaymentStatus);
        order.setRefundAmount(refund);
        order.setCancellationFee(fee);
        order.setCancelledAt(now);
        order.setExpireAt(null);
        order.setNote(cancelNote);
        tripOrderRepository.save(order);

        if (payment != null) {
            payment.setPaymentStatus(nextPaymentStatus);
            payment.setExpireAt(null);
            payment.setNote(cancelNote);
            paymentRepository.save(payment);
        }

        // Restore TourDeparture slots cleanly (without touching any linkedExistingBooking standalone room!)
        for (TourBooking tb : tourBookings) {
            tb.setStatus(TripOrderStatus.CANCELLED);
            tb.setCancelledAt(now);
            tb.setExpireAt(null);
            tourBookingRepository.save(tb);

            if (tb.getDeparture() != null) {
                TourDeparture dep = departureRepository.findByIdForUpdate(tb.getDeparture().getId())
                        .orElse(tb.getDeparture());
                int booked = dep.getBookedGuests() != null ? dep.getBookedGuests() : 0;
                dep.setBookedGuests(Math.max(0, booked - tb.getTotalGuests()));
                dep.syncStatusFromCapacity();
                departureRepository.save(dep);
            }
        }

        // Restore ALL component stay bookings & room inventory
        for (Booking b : segmentBookings) {
            if (b.getBookingStatus() == BookingStatus.PENDING_PAYMENT
                    || b.getBookingStatus() == BookingStatus.CONFIRMED) {
                b.setBookingStatus(BookingStatus.CANCELLED);
                b.setPaymentStatus(nextPaymentStatus);
                b.setExpireAt(null);
                if (b.getPartnerStatus() == PartnerBookingStatus.PARTNER_CONFIRMED) {
                    b.setPartnerStatus(PartnerBookingStatus.PARTNER_CANCELLED);
                }
                b.setNote("Hủy đồng bộ từ đơn tổng hợp " + order.getTripCode() + ": " + cancelNote);
                if (nextPaymentStatus == PaymentStatus.DEPOSIT_FORFEITED) {
                    b.setCancellationFee(zeroIfNull(b.getPaidAmount()));
                    b.setRefundAmount(BigDecimal.ZERO);
                    b.setOnsiteAmountSnapshot(BigDecimal.ZERO);
                    if (!Boolean.TRUE.equals(b.getStayIncludedInTourPrice())) {
                        b.setPartnerPayoutSnapshot(
                                zeroIfNull(b.getPaidAmount()).subtract(zeroIfNull(b.getCommissionAmountSnapshot())));
                    }
                } else {
                    b.setRefundAmount(wasPaid ? zeroIfNull(b.getPaidAmount()) : BigDecimal.ZERO);
                    b.setCancellationFee(BigDecimal.ZERO);
                }
                bookingRepository.save(b);

                Room room = b.getRoom();
                if (room != null) {
                    Room lockedRoom = roomRepository.findByIdForUpdate(room.getId()).orElse(room);
                    int qty = b.getRoomQuantity() != null ? b.getRoomQuantity() : 1;
                    lockedRoom.setAvailableQuantity(
                            (lockedRoom.getAvailableQuantity() != null ? lockedRoom.getAvailableQuantity() : 0) + qty);
                    roomRepository.save(lockedRoom);
                }

                if (wasPaid && notificationService != null
                        && b.getAccommodation() != null && b.getAccommodation().getOwner() != null) {
                    notificationService.createPartnerTourStayCancelled(
                            b.getAccommodation().getOwner(),
                            b.getBookingCode(),
                            order.getTripCode(),
                            b.getAccommodation(),
                            cancelNote);
                }
            }
        }

        if (notificationService != null) {
            notificationService.createTripOrderCancelled(order.getUser(), order.getTripCode(), cancelNote);
        }

        return toDetailDto(order, null);
    }

    /**
     * Đánh dấu đơn du lịch đã hoàn thành (sau ngày về) và gửi thông báo nhắc đánh giá tour.
     */
    @Transactional
    public TripOrderDetailDto markTripOrderCompleted(Long tripOrderId) {
        TripOrder order = tripOrderRepository.findByIdForUpdate(tripOrderId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy đơn du lịch #" + tripOrderId));

        if (order.getOrderStatus() == TripOrderStatus.CANCELLED
                || order.getOrderStatus() == TripOrderStatus.EXPIRED) {
            throw new IllegalStateException("Không thể hoàn thành đơn đã hủy hoặc hết hạn.");
        }

        LocalDateTime now = LocalDateTime.now();
        order.setOrderStatus(TripOrderStatus.COMPLETED);
        if (order.getConfirmedAt() == null) {
            order.setConfirmedAt(now);
        }
        order.setCompletedAt(now);
        tripOrderRepository.save(order);

        Tour primaryTour = null;
        for (TourBooking tb : tourBookingRepository.findByTripOrder_Id(order.getId())) {
            tb.setStatus(TripOrderStatus.COMPLETED);
            tb.setCompletedAt(now);
            tb.setExpireAt(null);
            tourBookingRepository.save(tb);
            if (primaryTour == null) {
                primaryTour = tb.getTour();
            }
        }

        if (notificationService != null && primaryTour != null) {
            notificationService.createTourReviewReminder(order.getUser(), primaryTour, order.getId());
        }

        return toDetailDto(order, null);
    }

    @Transactional
    public void syncTripOrderCompletionIfAllStaysDone(Long tripOrderId) {
        if (tripOrderId == null) {
            return;
        }
        TripOrder order = tripOrderRepository.findByIdForUpdate(tripOrderId).orElse(null);
        if (order == null || order.getOrderStatus() != TripOrderStatus.CONFIRMED) {
            return;
        }
        List<Booking> segmentBookings = bookingRepository.findByTripOrder_IdOrderByCheckInAsc(tripOrderId);
        if (segmentBookings.isEmpty()) {
            return;
        }
        boolean allCompleted = segmentBookings.stream()
                .allMatch(b -> b.getBookingStatus() == BookingStatus.COMPLETED);
        if (allCompleted) {
            markTripOrderCompleted(tripOrderId);
        }
    }

    // ─── Internal Persistence ───────────────────────────────────────────────────

    private PreCheckSnapshot preCheckTripOrder(TripOrderCreateRequest request, User user, int totalGuests) {
        if (request.idempotencyKey() != null && !request.idempotencyKey().isBlank()) {
            String key = request.idempotencyKey().trim();
            Optional<TripOrder> existingOpt = tripOrderRepository.findByIdempotencyKeyAndUser_Id(key, user.getId());
            if (existingOpt.isPresent()) {
                return PreCheckSnapshot.existing(existingOpt.get().getId());
            }
        }

        TourDeparture departure = departureRepository.findById(request.departureId())
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy lịch khởi hành #" + request.departureId()));
        Tour tour = departure.getTour();
        if (tour == null || !Objects.equals(tour.getId(), request.tourId())) {
            throw new IllegalArgumentException("Tour hoặc lịch khởi hành không hợp lệ.");
        }
        LocalDateTime now = LocalDateTime.now(TourDeparture.VIETNAM_ZONE);
        validateDepartureAvailabilityAndSnapshot(tour, departure, totalGuests, request, now);

        resolveAndValidateLinkedExistingBooking(request.linkedExistingBookingId(), user, tour, departure);

        List<ResolvedSegmentSelection> resolvedStays = resolveStaySelections(
                tour, departure, totalGuests, request.staySelections(), false);

        for (ResolvedSegmentSelection stay : resolvedStays) {
            if (!stay.capacitySufficient) {
                throw new IllegalArgumentException("Số lượng phòng đã chọn tại " + stay.accommodation.getName()
                        + " không đủ sức chứa cho " + totalGuests + " hành khách.");
            }
        }

        int tourSlotsHint = departure.isBookableAt(1, now) ? departure.getRemainingSlots() : 0;
        List<CompositeStayHoldItem> holdItems = resolvedStays.stream()
                .map(s -> new CompositeStayHoldItem(
                        s.room.getId(),
                        s.room.getRoomName(),
                        s.checkIn,
                        s.checkOut,
                        s.roomQuantity,
                        s.availableInRange))
                .toList();

        String source = tour.getTourType() == TourType.COMBO_TOUR_STAY ? "COMBO" : "TOUR";
        return new PreCheckSnapshot(null, departure.getId(), departure.getDepartureCode(), tourSlotsHint, holdItems, source);
    }

    private TripOrderDetailDto persistTripOrderInTx(TripOrderCreateRequest request,
                                                     User user,
                                                     PaymentOption paymentOption,
                                                     int totalGuests,
                                                     String clientIp) {
        if (request.idempotencyKey() != null && !request.idempotencyKey().isBlank()) {
            String key = request.idempotencyKey().trim();
            Optional<TripOrder> existingOpt = tripOrderRepository.findByIdempotencyKeyAndUser_Id(key, user.getId());
            if (existingOpt.isPresent()) {
                String url = buildTripOrderVnpayUrlIfConfigured(existingOpt.get(), clientIp);
                return toDetailDto(existingOpt.get(), url);
            }
        }

        TourDeparture departure = departureRepository.findByIdForUpdate(request.departureId())
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy lịch khởi hành #" + request.departureId()));
        Tour tour = departure.getTour();
        if (tour == null || !Objects.equals(tour.getId(), request.tourId())) {
            throw new IllegalArgumentException("Tour hoặc lịch khởi hành không hợp lệ.");
        }
        LocalDateTime now = LocalDateTime.now(TourDeparture.VIETNAM_ZONE);
        validateDepartureAvailabilityAndSnapshot(tour, departure, totalGuests, request, now);

        Booking linkedExisting = resolveAndValidateLinkedExistingBooking(
                request.linkedExistingBookingId(), user, tour, departure);

        List<ResolvedSegmentSelection> resolvedStays = resolveStaySelections(
                tour, departure, totalGuests, request.staySelections(), true);

        for (ResolvedSegmentSelection stay : resolvedStays) {
            if (!stay.capacitySufficient) {
                throw new IllegalArgumentException("Số lượng phòng đã chọn tại " + stay.accommodation.getName()
                        + " không đủ sức chứa cho " + totalGuests + " hành khách.");
            }
            if (stay.availableInRange < stay.roomQuantity) {
                throw new RoomSoldOutException("⚠️ Đã hết phòng! Phòng " + stay.room.getRoomName() + " tại "
                        + stay.accommodation.getName() + " chỉ còn " + stay.availableInRange
                        + " phòng trống trong khoảng " + stay.checkIn + " → " + stay.checkOut + ".");
            }
        }

        TripOrderType orderType = resolvedStays.isEmpty() ? TripOrderType.TOUR_ONLY : TripOrderType.COMBO_TOUR_STAY;
        PricingBreakdown pricing = computePricing(
                departure, request.adults(), request.children(),
                resolvedStays, paymentOption, orderType, request.voucherCode());

        LocalDateTime expireAt = LocalDateTime.now().plusMinutes(Math.max(1, paymentExpireMinutes));

        TripOrder tripOrder = new TripOrder();
        tripOrder.setTripCode(generateUniqueCode("TRP-" + shortTourTag(tour.getTourCode())));
        tripOrder.setUser(user);
        tripOrder.setOrderType(orderType);
        tripOrder.setOrderStatus(TripOrderStatus.PENDING_PAYMENT);
        tripOrder.setPaymentStatus(PaymentStatus.PENDING_PAYMENT);
        tripOrder.setPaymentOption(paymentOption);
        tripOrder.setCustomerName(request.customerName().trim());
        tripOrder.setCustomerPhone(request.customerPhone().trim());
        tripOrder.setCustomerEmail(request.customerEmail().trim());
        tripOrder.setTourSubtotal(pricing.tourSubtotal);
        tripOrder.setAccommodationSubtotal(pricing.accommodationSubtotal);
        tripOrder.setTotalBeforeDiscount(pricing.totalBeforeDiscount);
        if (pricing.appliedVoucher != null) {
            tripOrder.setVoucherCode(pricing.appliedVoucher.getCode());
            tripOrder.setVoucherCostBearer(pricing.appliedVoucher.getCostBearer());
        }
        tripOrder.setDiscountAmount(pricing.discountAmount);
        tripOrder.setTotalAmount(pricing.totalAmount);
        tripOrder.setPaidAmount(pricing.paidAmount);
        tripOrder.setRemainingAmount(pricing.remainingAmount);
        tripOrder.setRefundAmount(BigDecimal.ZERO);
        tripOrder.setCancellationFee(BigDecimal.ZERO);
        tripOrder.setNote(trimOrNull(request.note()));
        tripOrder.setCancellationPolicySnapshot(trimOrNull(tour.getCancellationPolicy()));
        tripOrder.setFreeCancelHoursSnapshot(tour.getFreeCancelHoursBefore() != null
                ? tour.getFreeCancelHoursBefore() : 72);
        tripOrder.setExpireAt(expireAt);
        if (request.idempotencyKey() != null && !request.idempotencyKey().isBlank()) {
            tripOrder.setIdempotencyKey(request.idempotencyKey().trim());
        }
        TripOrder savedTrip = tripOrderRepository.save(tripOrder);

        departure.setBookedGuests((departure.getBookedGuests() != null ? departure.getBookedGuests() : 0) + totalGuests);
        departure.syncStatusFromCapacity();
        departureRepository.save(departure);

        TourBooking tb = new TourBooking();
        tb.setTourBookingCode(generateUniqueCode("TBK-" + shortTourTag(tour.getTourCode())));
        tb.setTripOrder(savedTrip);
        tb.setUser(user);
        tb.setTour(tour);
        tb.setDeparture(departure);
        tb.setLinkedExistingBooking(linkedExisting);
        tb.setAdults(request.adults());
        tb.setChildren(request.children());
        tb.setTotalGuests(totalGuests);
        tb.setUnitAdultPrice(departure.getAdultPrice());
        tb.setUnitChildPrice(departure.getChildPrice());
        tb.setTourAmount(pricing.tourSubtotal);
        tb.setDepartureDate(departure.getDepartureDate());
        tb.setReturnDate(departure.getReturnDate());
        tb.setTourCodeSnapshot(tour.getTourCode());
        tb.setTourNameSnapshot(tour.getName());
        tb.setTourTypeSnapshot(tour.getTourType() != null ? tour.getTourType().name() : null);
        tb.setDurationLabelSnapshot(tour.getDurationLabel());
        tb.setDepartureLocationSnapshot(tour.getDepartureLocation());
        tb.setDestinationSummarySnapshot(tour.getDestinationSummary());
        tb.setDepartureCodeSnapshot(departure.getDepartureCode());
        tb.setDepartureTimeSnapshot(departure.getDepartureTime());
        tb.setMeetingPointSnapshot(departure.getMeetingPoint());
        tb.setMeetingLatitudeSnapshot(departure.getMeetingLatitude());
        tb.setMeetingLongitudeSnapshot(departure.getMeetingLongitude());
        tb.setMeetingCoordinateVerifiedSnapshot(departure.hasUsableMeetingCoordinates());
        tb.setCancellationPolicySnapshot(trimOrNull(tour.getCancellationPolicy()));
        tb.setFreeCancelHoursSnapshot(tour.getFreeCancelHoursBefore() != null
                ? tour.getFreeCancelHoursBefore() : 72);
        tb.setItinerarySnapshotJson(serializeItinerarySnapshot(tour.getId()));
        tb.setStatus(TripOrderStatus.PENDING_PAYMENT);
        tb.setSpecialRequest(trimOrNull(request.note()));
        tb.setExpireAt(expireAt);
        TourBooking savedTb = tourBookingRepository.save(tb);

        List<TourPassenger> savedPassengers = savePassengers(savedTb, request, totalGuests);

        BookingSource roomSource = tour.getTourType() == TourType.COMBO_TOUR_STAY
                ? BookingSource.COMBO : BookingSource.TOUR;

        List<Booking> savedRoomBookings = new ArrayList<>();
        for (int i = 0; i < resolvedStays.size(); i++) {
            ResolvedSegmentSelection stay = resolvedStays.get(i);
            BigDecimal segPaid = pricing.segmentPaidAmounts.get(i);
            BigDecimal segRemaining = stay.stayTotal.subtract(segPaid).max(BigDecimal.ZERO);

            Room lockedRoom = stay.room;
            int currentAvail = lockedRoom.getAvailableQuantity() != null ? lockedRoom.getAvailableQuantity() : 0;
            lockedRoom.setAvailableQuantity(currentAvail - stay.roomQuantity);
            roomRepository.save(lockedRoom);

            Booking booking = new Booking();
            booking.setBookingCode(generateUniqueCode("BK-T" + shortTourTag(lockedRoom.getRoomCode())));
            booking.setUser(user);
            booking.setAccommodation(stay.accommodation);
            booking.setRoom(lockedRoom);
            booking.setCustomerName(request.customerName().trim());
            booking.setCustomerPhone(request.customerPhone().trim());
            booking.setCustomerEmail(request.customerEmail().trim());
            booking.setCheckIn(stay.checkIn);
            booking.setCheckOut(stay.checkOut);
            booking.setAdults(request.adults());
            booking.setChildren(request.children());
            booking.setRoomQuantity(stay.roomQuantity);
            booking.setTotalBeforeDiscount(stay.stayTotal);
            booking.setTotalAmount(stay.stayTotal);
            booking.setDiscountAmount(BigDecimal.ZERO);
            booking.setPaidAmount(segPaid);
            booking.setRemainingAmount(segRemaining);
            booking.setPaymentOption(paymentOption);
            booking.setBookingStatus(BookingStatus.PENDING_PAYMENT);
            booking.setPaymentStatus(PaymentStatus.PENDING_PAYMENT);
            booking.setPartnerStatus(PartnerBookingStatus.PENDING_PARTNER_CONFIRMATION);
            booking.setBookingSource(roomSource);
            booking.setTripOrder(savedTrip);
            booking.setTourStaySegment(stay.segment);
            booking.setStaySegmentTitleSnapshot(stay.segment != null ? stay.segment.getTitle() : "Lưu trú kết hợp tour");
            booking.setAccommodationNameSnapshot(stay.accommodation.getName());
            booking.setAccommodationCitySnapshot(stay.accommodation.getCity());
            booking.setRoomNameSnapshot(lockedRoom.getRoomName());
            booking.setStayIncludedInTourPrice(stay.stayIncludedInTourPrice);
            booking.setComboDiscountPercent(stay.comboDiscountPercent);
            booking.setRemainingPaymentStatus(
                    (!stay.stayIncludedInTourPrice && paymentOption == PaymentOption.DEPOSIT_30)
                            ? RemainingPaymentStatus.UNPAID
                            : RemainingPaymentStatus.NOT_REQUIRED);
            booking.setExpireAt(expireAt);
            booking.setNote("Đơn lưu trú thuộc " + savedTrip.getTripCode() + " (" + tour.getName() + ")"
                    + (stay.segment != null ? " — " + stay.segment.getTitle() : "")
                    + (stay.stayIncludedInTourPrice ? " [Đã bao gồm trong giá tour]" : ""));

            captureRoomSegmentFinancialSnapshot(booking, lockedRoom, stay);
            savedRoomBookings.add(bookingRepository.saveAndFlush(booking));
        }

        String vnpayUrl = null;
        if (paymentRepository != null) {
            Payment payment = new Payment();
            payment.setBooking(null);
            payment.setTripOrder(savedTrip);
            payment.setPaymentMethod(PaymentMethod.VNPAY);
            payment.setGateway("VNPAY");
            payment.setPaymentOption(paymentOption);
            payment.setAmount(savedTrip.getPaidAmount());
            payment.setPaymentStatus(PaymentStatus.PENDING_PAYMENT);
            payment.setVnpTxnRef(generateUniqueCode("TMTRP"));
            payment.setExpireAt(expireAt);
            payment.setNote("Thanh toán hợp nhất đơn " + savedTrip.getTripCode());
            Payment savedPayment = paymentRepository.save(payment);
            vnpayUrl = buildVnpayUrlForPayment(savedTrip, savedPayment, clientIp);
        }

        return buildDetailDto(savedTrip, List.of(savedTb), Map.of(savedTb.getId(), savedPassengers), savedRoomBookings, vnpayUrl);
    }

    // ─── Query User's TripOrders ────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<TripOrderSummaryDto> getTripOrdersForUser(User user) {
        return tripOrderRepository.findByUserOrderByCreatedAtDesc(user).stream()
                .map(this::toSummaryDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public TripOrderDetailDto getTripOrderDetail(Long tripOrderId, User user) {
        TripOrder order = tripOrderRepository.findById(tripOrderId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy đơn du lịch #" + tripOrderId));
        if (order.getUser() == null || !Objects.equals(order.getUser().getId(), user.getId())) {
            throw new AccessDeniedException("Bạn không có quyền xem đơn du lịch này.");
        }
        String url = order.getOrderStatus() == TripOrderStatus.PENDING_PAYMENT
                ? buildTripOrderVnpayUrlIfConfigured(order, "127.0.0.1")
                : null;
        return toDetailDto(order, url);
    }

    // ─── Admin Management & Customer Voucher Options ────────────────────────────

    @Transactional(readOnly = true)
    public List<TripOrderSummaryDto> getAllTripOrdersForAdmin(String statusFilter) {
        List<TripOrder> orders;
        if (statusFilter != null && !statusFilter.isBlank() && !"ALL".equalsIgnoreCase(statusFilter.trim())) {
            TripOrderStatus st = TripOrderStatus.valueOf(statusFilter.trim().toUpperCase(Locale.ROOT));
            orders = tripOrderRepository.findByOrderStatusOrderByCreatedAtDesc(st);
        } else {
            orders = tripOrderRepository.findAllByOrderByCreatedAtDesc();
        }
        return orders.stream().map(this::toSummaryDto).toList();
    }

    @Transactional(readOnly = true)
    public TripOrderDetailDto getTripOrderDetailForAdmin(Long tripOrderId) {
        TripOrder order = tripOrderRepository.findById(tripOrderId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy đơn du lịch #" + tripOrderId));
        return toDetailDto(order, null);
    }

    @Transactional
    public TripOrderDetailDto cancelTripOrderByAdmin(Long tripOrderId, String reason, boolean fullRefund) {
        TripOrder order = tripOrderRepository.findByIdForUpdate(tripOrderId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy đơn du lịch #" + tripOrderId));
        if (order.getOrderStatus() == TripOrderStatus.CANCELLED || order.getOrderStatus() == TripOrderStatus.EXPIRED) {
            return toDetailDto(order, null);
        }
        if (order.getOrderStatus() == TripOrderStatus.COMPLETED) {
            throw new IllegalStateException("Đơn đã hoàn tất, không thể hủy.");
        }

        List<TourBooking> tourBookings = tourBookingRepository.findByTripOrder_Id(order.getId());
        List<Booking> segmentBookings = bookingRepository.findByTripOrder_IdOrderByCheckInAsc(order.getId());
        Payment payment = paymentRepository != null
                ? paymentRepository.findByTripOrder_Id(order.getId()).orElse(null)
                : null;

        boolean wasPaid = order.getOrderStatus() == TripOrderStatus.CONFIRMED
                || order.getPaymentStatus() == PaymentStatus.APPROVED;
        BigDecimal paid = zeroIfNull(order.getPaidAmount());
        BigDecimal total = zeroIfNull(order.getTotalAmount());
        BigDecimal fee = BigDecimal.ZERO;
        BigDecimal refund = BigDecimal.ZERO;
        PaymentStatus nextPaymentStatus;
        if (!wasPaid) {
            nextPaymentStatus = PaymentStatus.CANCELLED;
        } else if (fullRefund) {
            refund = paid;
            nextPaymentStatus = refund.compareTo(BigDecimal.ZERO) > 0
                    ? PaymentStatus.REFUND_PENDING : PaymentStatus.CANCELLED;
        } else {
            fee = total.multiply(LATE_CANCEL_FEE_RATE).setScale(0, RoundingMode.HALF_UP).min(paid);
            refund = paid.subtract(fee).max(BigDecimal.ZERO);
            nextPaymentStatus = refund.compareTo(BigDecimal.ZERO) > 0
                    ? PaymentStatus.REFUND_PENDING : PaymentStatus.DEPOSIT_FORFEITED;
        }

        String cancelNote = (reason != null && !reason.isBlank())
                ? reason.trim()
                : (fullRefund ? "Admin hủy đơn & hoàn 100% cho khách." : "Admin hủy đơn theo chính sách.");

        LocalDateTime now = LocalDateTime.now();
        order.setOrderStatus(TripOrderStatus.CANCELLED);
        order.setPaymentStatus(nextPaymentStatus);
        order.setRefundAmount(refund);
        order.setCancellationFee(fee);
        order.setCancelledAt(now);
        order.setExpireAt(null);
        order.setNote(cancelNote);
        tripOrderRepository.save(order);

        if (payment != null) {
            payment.setPaymentStatus(nextPaymentStatus);
            payment.setExpireAt(null);
            payment.setNote(cancelNote);
            paymentRepository.save(payment);
        }

        for (TourBooking tb : tourBookings) {
            tb.setStatus(TripOrderStatus.CANCELLED);
            tb.setCancelledAt(now);
            tb.setExpireAt(null);
            tourBookingRepository.save(tb);

            if (tb.getDeparture() != null) {
                TourDeparture dep = departureRepository.findByIdForUpdate(tb.getDeparture().getId())
                        .orElse(tb.getDeparture());
                int booked = dep.getBookedGuests() != null ? dep.getBookedGuests() : 0;
                dep.setBookedGuests(Math.max(0, booked - tb.getTotalGuests()));
                dep.syncStatusFromCapacity();
                departureRepository.save(dep);
            }
        }

        for (Booking b : segmentBookings) {
            if (b.getBookingStatus() == BookingStatus.PENDING_PAYMENT
                    || b.getBookingStatus() == BookingStatus.CONFIRMED) {
                b.setBookingStatus(BookingStatus.CANCELLED);
                b.setPaymentStatus(nextPaymentStatus);
                b.setExpireAt(null);
                if (b.getPartnerStatus() == PartnerBookingStatus.PARTNER_CONFIRMED) {
                    b.setPartnerStatus(PartnerBookingStatus.PARTNER_CANCELLED);
                }
                b.setRefundAmount(wasPaid && fullRefund ? zeroIfNull(b.getPaidAmount()) : BigDecimal.ZERO);
                b.setCancellationFee(BigDecimal.ZERO);
                b.setNote("Admin hủy đơn tổng " + order.getTripCode() + ": " + cancelNote);
                bookingRepository.save(b);

                Room room = b.getRoom();
                if (room != null) {
                    Room lockedRoom = roomRepository.findByIdForUpdate(room.getId()).orElse(room);
                    int qty = b.getRoomQuantity() != null ? b.getRoomQuantity() : 1;
                    lockedRoom.setAvailableQuantity(
                            (lockedRoom.getAvailableQuantity() != null ? lockedRoom.getAvailableQuantity() : 0) + qty);
                    roomRepository.save(lockedRoom);
                }
                if (wasPaid && notificationService != null
                        && b.getAccommodation() != null && b.getAccommodation().getOwner() != null) {
                    notificationService.createPartnerTourStayCancelled(
                            b.getAccommodation().getOwner(),
                            b.getBookingCode(),
                            order.getTripCode(),
                            b.getAccommodation(),
                            cancelNote);
                }
            }
        }

        if (notificationService != null) {
            notificationService.createTripOrderCancelled(order.getUser(), order.getTripCode(), cancelNote);
        }
        return toDetailDto(order, null);
    }

    @Transactional
    public TripOrderDetailDto markTripOrderRefundedByAdmin(Long tripOrderId, String note) {
        TripOrder order = tripOrderRepository.findByIdForUpdate(tripOrderId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy đơn du lịch #" + tripOrderId));
        if (order.getPaymentStatus() != PaymentStatus.REFUND_PENDING) {
            throw new IllegalStateException("Chỉ xác nhận hoàn tiền cho đơn đang chờ hoàn tiền (REFUND_PENDING).");
        }
        LocalDateTime now = LocalDateTime.now();
        order.setPaymentStatus(PaymentStatus.REFUNDED);
        order.setRefundedAt(now);
        order.setRefundNote(trimOrNull(note));
        tripOrderRepository.save(order);

        if (paymentRepository != null) {
            paymentRepository.findByTripOrder_Id(order.getId()).ifPresent(p -> {
                p.setPaymentStatus(PaymentStatus.REFUNDED);
                if (note != null && !note.isBlank()) {
                    p.setNote(note.trim());
                }
                paymentRepository.save(p);
            });
        }
        for (Booking b : bookingRepository.findByTripOrder_IdOrderByCheckInAsc(order.getId())) {
            if (b.getPaymentStatus() == PaymentStatus.REFUND_PENDING) {
                b.setPaymentStatus(PaymentStatus.REFUNDED);
                bookingRepository.save(b);
            }
        }
        return toDetailDto(order, null);
    }

    @Transactional
    public int cancelDepartureAndAffectedOrdersByAdmin(Long departureId, String reason) {
        TourDeparture departure = departureRepository.findByIdForUpdate(departureId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy lịch khởi hành #" + departureId));
        departure.setStatus(TourDepartureStatus.CANCELLED);
        departureRepository.save(departure);

        String cancelReason = (reason != null && !reason.isBlank())
                ? reason.trim()
                : "Ban điều hành hủy lịch khởi hành " + departure.getDepartureCode() + " (hoàn 100%).";

        List<TourBooking> activeTbs = tourBookingRepository.findByDeparture_IdAndStatusIn(
                departureId, List.of(TripOrderStatus.PENDING_PAYMENT, TripOrderStatus.CONFIRMED));
        Set<Long> handledOrders = new LinkedHashSet<>();
        for (TourBooking tb : activeTbs) {
            if (tb.getTripOrder() != null && tb.getTripOrder().getId() != null
                    && handledOrders.add(tb.getTripOrder().getId())) {
                cancelTripOrderByAdmin(tb.getTripOrder().getId(), cancelReason, true);
            }
        }
        return handledOrders.size();
    }

    @Transactional(readOnly = true)
    public List<TripOrderVoucherOptionDto> getVoucherOptionsForTripOrder(BigDecimal orderAmount, TripOrderType orderType) {
        if (voucherService == null) {
            return List.of();
        }
        BigDecimal safeAmount = orderAmount != null ? orderAmount : BigDecimal.ZERO;
        TripOrderType resolvedType = orderType != null ? orderType : TripOrderType.TOUR_ONLY;
        return voucherService.getPublicVouchers().stream()
                .filter(v -> v.resolveTargetType().supportsTripOrder(resolvedType))
                .map(v -> {
                    BigDecimal minOrder = v.getMinOrderAmount() != null ? v.getMinOrderAmount() : BigDecimal.ZERO;
                    boolean eligible = safeAmount.compareTo(minOrder) >= 0;
                    String reason = eligible ? null
                            : "Đơn tối thiểu " + String.format("%,.0fđ", minOrder);
                    long estDiscount = eligible ? voucherService.calculateDiscount(v, safeAmount).longValue() : 0L;
                    return new TripOrderVoucherOptionDto(
                            v.getId(),
                            v.getCode(),
                            v.getName(),
                            v.getDescription(),
                            v.getDiscountType() != null ? v.getDiscountType().name() : null,
                            v.getDiscountValue(),
                            v.getMaxDiscountAmount(),
                            minOrder,
                            v.resolveTargetType().name(),
                            v.resolveTargetType().getDisplayName(),
                            v.getStartDate(),
                            v.getEndDate(),
                            estDiscount,
                            eligible,
                            reason
                    );
                })
                .sorted(Comparator.comparing(TripOrderVoucherOptionDto::eligible).reversed()
                        .thenComparing(Comparator.comparingLong(TripOrderVoucherOptionDto::estimatedDiscount).reversed()))
                .toList();
    }

    private TripOrderSummaryDto toSummaryDto(TripOrder order) {
        List<TourBooking> tbs = tourBookingRepository.findByTripOrder_Id(order.getId());
        TourBooking primaryTb = tbs.isEmpty() ? null : tbs.get(0);
        List<Booking> rooms = bookingRepository.findByTripOrder_IdOrderByCheckInAsc(order.getId());

        String tourName = primaryTb != null
                ? (primaryTb.getTourNameSnapshot() != null ? primaryTb.getTourNameSnapshot()
                        : (primaryTb.getTour() != null ? primaryTb.getTour().getName() : null))
                : null;
        Long tourId = primaryTb != null && primaryTb.getTour() != null ? primaryTb.getTour().getId() : null;
        String tourCode = primaryTb != null
                ? (primaryTb.getTourCodeSnapshot() != null ? primaryTb.getTourCodeSnapshot()
                        : (primaryTb.getTour() != null ? primaryTb.getTour().getTourCode() : null))
                : null;
        int totalGuests = primaryTb != null && primaryTb.getTotalGuests() != null ? primaryTb.getTotalGuests() : 0;
        boolean reviewed = isTripOrderReviewed(primaryTb);
        boolean canCancel = computeCanCancel(order, rooms);
        boolean canReview = computeCanReview(order, primaryTb, reviewed);

        return new TripOrderSummaryDto(
                order.getId(),
                order.getTripCode(),
                order.getOrderType().name(),
                order.getOrderStatus().name(),
                order.getPaymentStatus().name(),
                order.getPaymentOption().name(),
                order.getTourSubtotal(),
                order.getAccommodationSubtotal(),
                order.getTotalBeforeDiscount(),
                order.getVoucherCode(),
                order.getDiscountAmount(),
                order.getTotalAmount(),
                order.getPaidAmount(),
                order.getRemainingAmount(),
                tourName,
                primaryTb != null ? primaryTb.getDepartureDate() : null,
                primaryTb != null ? primaryTb.getReturnDate() : null,
                rooms.size(),
                order.getExpireAt(),
                order.getCreatedAt(),
                tourId,
                tourCode,
                totalGuests,
                zeroIfNull(order.getRefundAmount()),
                zeroIfNull(order.getCancellationFee()),
                reviewed,
                canCancel,
                canReview
        );
    }

    private boolean isTripOrderReviewed(TourBooking primaryTb) {
        return tourReviewRepository != null
                && primaryTb != null
                && primaryTb.getId() != null
                && tourReviewRepository.existsByTourBooking_Id(primaryTb.getId());
    }

    private boolean computeCanCancel(TripOrder order, List<Booking> rooms) {
        if (order == null || order.getOrderStatus() == null) {
            return false;
        }
        if (order.getOrderStatus() == TripOrderStatus.CANCELLED
                || order.getOrderStatus() == TripOrderStatus.EXPIRED
                || order.getOrderStatus() == TripOrderStatus.COMPLETED) {
            return false;
        }
        for (Booking b : rooms) {
            if (b.getBookingStatus() == BookingStatus.CHECKED_IN
                    || b.getBookingStatus() == BookingStatus.COMPLETED) {
                return false;
            }
        }
        return true;
    }

    private boolean computeCanReview(TripOrder order, TourBooking primaryTb, boolean reviewed) {
        if (reviewed || order == null) {
            return false;
        }
        return order.getOrderStatus() == TripOrderStatus.COMPLETED
                || (primaryTb != null && primaryTb.getStatus() == TripOrderStatus.COMPLETED);
    }

    // ─── Transaction Template & Payment URL Helpers ─────────────────────────────

    private <T> T executeRead(java.util.function.Supplier<T> supplier) {
        if (readTxTemplate == null) {
            return supplier.get();
        }
        return readTxTemplate.execute(status -> supplier.get());
    }

    private <T> T executeWrite(java.util.function.Supplier<T> supplier) {
        if (writeTxTemplate == null) {
            return supplier.get();
        }
        return writeTxTemplate.execute(status -> supplier.get());
    }

    private String buildTripOrderVnpayUrlIfConfigured(TripOrder order, String clientIp) {
        if (paymentRepository == null || vnpayService == null || order == null) {
            return null;
        }
        Payment payment = paymentRepository.findByTripOrder_Id(order.getId()).orElse(null);
        return buildVnpayUrlForPayment(order, payment, clientIp);
    }

    private String buildVnpayUrlForPayment(TripOrder order, Payment payment, String clientIp) {
        if (vnpayService == null || payment == null || payment.getVnpTxnRef() == null) {
            return null;
        }
        try {
            return vnpayService.createPaymentUrl(
                    payment.getVnpTxnRef(),
                    payment.getAmount().longValue(),
                    "TravelMate TripOrder " + order.getTripCode(),
                    (clientIp != null && !clientIp.isBlank()) ? clientIp : "127.0.0.1",
                    order.getExpireAt()
            );
        } catch (IllegalStateException ex) {
            return null;
        }
    }

    // ─── Internal Validation, Resolution & Financial Helpers ────────────────────

    private TripOrderDetailDto toDetailDto(TripOrder order, String vnpayUrl) {
        List<TourBooking> tbs = tourBookingRepository.findByTripOrder_Id(order.getId());
        Map<Long, List<TourPassenger>> passengersMap = new HashMap<>();
        for (TourBooking tb : tbs) {
            passengersMap.put(tb.getId(), tourPassengerRepository.findByTourBooking_IdOrderByIdAsc(tb.getId()));
        }
        List<Booking> rooms = bookingRepository.findByTripOrder_IdOrderByCheckInAsc(order.getId());
        return buildDetailDto(order, tbs, passengersMap, rooms, vnpayUrl);
    }

    private TripOrderDetailDto buildDetailDto(TripOrder order,
                                              List<TourBooking> tbs,
                                              Map<Long, List<TourPassenger>> passengersMap,
                                              List<Booking> rooms,
                                              String vnpayUrl) {
        List<TourBookingSummaryDto> tbDtos = tbs.stream()
                .map(tb -> TourBookingSummaryDto.from(
                        tb,
                        passengersMap.getOrDefault(tb.getId(), List.of()),
                        deserializeItinerarySnapshot(tb)))
                .toList();
        List<SegmentStayBookingDto> roomDtos = rooms.stream()
                .map(SegmentStayBookingDto::from)
                .toList();

        TourBooking primaryTb = tbs.isEmpty() ? null : tbs.get(0);
        boolean reviewed = isTripOrderReviewed(primaryTb);
        boolean canCancel = computeCanCancel(order, rooms);
        boolean canReview = computeCanReview(order, primaryTb, reviewed);
        String cancelPolicy = order.getCancellationPolicySnapshot() != null
                ? order.getCancellationPolicySnapshot()
                : (primaryTb != null ? primaryTb.getCancellationPolicySnapshot() : null);
        Integer freeHours = order.getFreeCancelHoursSnapshot() != null
                ? order.getFreeCancelHoursSnapshot()
                : (primaryTb != null ? primaryTb.getFreeCancelHoursSnapshot() : 72);

        return new TripOrderDetailDto(
                order.getId(),
                order.getTripCode(),
                order.getOrderType().name(),
                order.getOrderStatus().name(),
                order.getPaymentStatus().name(),
                order.getPaymentOption().name(),
                order.getCustomerName(),
                order.getCustomerPhone(),
                order.getCustomerEmail(),
                order.getTourSubtotal(),
                order.getAccommodationSubtotal(),
                order.getTotalBeforeDiscount(),
                order.getVoucherCode(),
                order.getDiscountAmount(),
                order.getTotalAmount(),
                order.getPaidAmount(),
                order.getRemainingAmount(),
                order.getRefundAmount(),
                order.getCancellationFee(),
                order.getNote(),
                order.getExpireAt(),
                order.getCreatedAt(),
                tbDtos,
                roomDtos,
                vnpayUrl,
                cancelPolicy,
                freeHours,
                order.getConfirmedAt(),
                order.getCompletedAt(),
                order.getCancelledAt(),
                order.getRefundedAt(),
                order.getRefundNote(),
                reviewed,
                canCancel,
                canReview
        );
    }

    private Booking resolveAndValidateLinkedExistingBooking(Long linkedBookingId,
                                                            User user,
                                                            Tour tour,
                                                            TourDeparture departure) {
        if (linkedBookingId == null) {
            return null;
        }
        if (tour.getTourType() != TourType.DAY_TOUR) {
            throw new IllegalArgumentException(
                    "Chỉ hỗ trợ ghép vào đơn đặt phòng sẵn có đối với Tour trong ngày (DAY_TOUR).");
        }
        Booking booking = bookingRepository.findById(linkedBookingId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy đơn đặt phòng #" + linkedBookingId));
        if (booking.getUser() == null || !Objects.equals(booking.getUser().getId(), user.getId())) {
            throw new AccessDeniedException("Đơn đặt phòng liên kết không thuộc tài khoản của bạn.");
        }
        if (booking.getBookingStatus() != BookingStatus.CONFIRMED
                && booking.getBookingStatus() != BookingStatus.CHECKED_IN) {
            throw new IllegalArgumentException(
                    "Đơn đặt phòng phải ở trạng thái CONFIRMED hoặc CHECKED_IN mới có thể ghép tour trong ngày.");
        }
        Accommodation acc = booking.getAccommodation();
        String hotelCity = acc != null ? acc.getCity() : "";
        boolean sameCity = matchesCity(hotelCity, tour.getDestinationSummary())
                || matchesCity(hotelCity, tour.getDestinationsText())
                || matchesCity(hotelCity, tour.getDepartureLocation());
        if (!sameCity) {
            throw new IllegalArgumentException("Khách sạn của đơn phòng (" + hotelCity
                    + ") không cùng điểm đến với tour trong ngày.");
        }
        LocalDate depDate = departure.getDepartureDate();
        if (depDate.isBefore(booking.getCheckIn()) || depDate.isAfter(booking.getCheckOut())) {
            throw new IllegalArgumentException("Ngày khởi hành tour (" + depDate
                    + ") nằm ngoài thời gian lưu trú (" + booking.getCheckIn() + " - " + booking.getCheckOut() + ").");
        }
        return booking;
    }

    private List<ResolvedSegmentSelection> resolveStaySelections(Tour tour,
                                                                 TourDeparture departure,
                                                                 int totalGuests,
                                                                 List<StaySelectionRequest> rawSelections,
                                                                 boolean lockRooms) {
        List<TourStaySegment> tourSegments = segmentRepository.findByTour_IdOrderBySegmentOrderAsc(tour.getId());
        List<StaySelectionRequest> safeSelections = rawSelections != null ? rawSelections : List.of();
        List<TourAccommodationLink> activeLinks = linkRepository
                .findByTour_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(tour.getId());

        if (tour.getTourType() == TourType.DAY_TOUR) {
            if (safeSelections.isEmpty()) {
                return List.of();
            }
        } else {
            List<TourStaySegment> requiredSegments = tourSegments.stream()
                    .filter(s -> Boolean.TRUE.equals(s.getRequiredStay()))
                    .toList();

            if (!requiredSegments.isEmpty()) {
                Set<Long> providedSegmentIds = safeSelections.stream()
                        .map(StaySelectionRequest::segmentId)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet());
                for (TourStaySegment reqSeg : requiredSegments) {
                    boolean matched = providedSegmentIds.contains(reqSeg.getId())
                            || (requiredSegments.size() == 1 && safeSelections.size() == 1 && safeSelections.get(0).segmentId() == null);
                    if (!matched) {
                        throw new IllegalArgumentException(
                                "Thiếu lựa chọn phòng cho chặng lưu trú bắt buộc: " + reqSeg.getTitle());
                    }
                }
            } else if (Boolean.TRUE.equals(tour.getRequiresAccommodation()) && safeSelections.isEmpty()) {
                throw new IllegalArgumentException("Tour có lưu trú bắt buộc phải chọn khách sạn và phòng nghỉ.");
            }
        }

        Map<Long, TourStaySegment> segmentMap = tourSegments.stream()
                .collect(Collectors.toMap(TourStaySegment::getId, s -> s));
        Set<Long> seenSegments = new HashSet<>();

        Map<Long, Room> loadedRooms = new LinkedHashMap<>();
        List<Long> sortedRoomIds = safeSelections.stream()
                .map(StaySelectionRequest::roomId)
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .toList();
        for (Long rid : sortedRoomIds) {
            Room room = lockRooms
                    ? roomRepository.findByIdForUpdate(rid)
                        .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy phòng #" + rid))
                    : roomRepository.findById(rid)
                        .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy phòng #" + rid));
            loadedRooms.put(rid, room);
        }

        Map<Long, Integer> allocatedInRequest = new HashMap<>();

        List<ResolvedSegmentSelection> resolved = new ArrayList<>();
        for (StaySelectionRequest sel : safeSelections) {
            TourStaySegment segment = null;
            if (sel.segmentId() != null) {
                segment = segmentMap.get(sel.segmentId());
                if (segment == null) {
                    throw new IllegalArgumentException("Chặng lưu trú #" + sel.segmentId() + " không thuộc về tour này.");
                }
                if (!seenSegments.add(segment.getId())) {
                    throw new IllegalArgumentException("Mỗi chặng lưu trú chỉ được chọn một hạng phòng chính.");
                }
            } else if (tourSegments.size() == 1 && safeSelections.size() == 1) {
                segment = tourSegments.get(0);
                seenSegments.add(segment.getId());
            }

            Accommodation acc = accommodationRepository.findById(sel.accommodationId())
                    .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy cơ sở lưu trú #" + sel.accommodationId()));
            if (acc.getApprovalStatus() != ApprovalStatus.APPROVED
                    || (acc.getOwner() != null && !"ACTIVE".equalsIgnoreCase(acc.getOwner().getStatus()))) {
                throw new IllegalArgumentException("Cơ sở lưu trú '" + acc.getName() + "' hiện không khả dụng.");
            }

            Room room = loadedRooms.get(sel.roomId());
            if (room == null || room.getAccommodation() == null
                    || !Objects.equals(room.getAccommodation().getId(), acc.getId())) {
                throw new IllegalArgumentException("Phòng #" + sel.roomId() + " không thuộc cơ sở " + acc.getName());
            }
            if (room.getApprovalStatus() != ApprovalStatus.APPROVED
                    || !Boolean.TRUE.equals(room.getAvailableForBooking())) {
                throw new IllegalArgumentException("Phòng '" + room.getRoomName() + "' hiện không mở bán.");
            }

            BigDecimal comboDiscountPct = resolveComboDiscountAndCheckLink(tour, segment, acc, activeLinks);

            LocalDate checkIn = segment != null ? segment.resolveCheckIn(departure.getDepartureDate()) : departure.getDepartureDate();
            LocalDate checkOut = segment != null ? segment.resolveCheckOut(departure.getDepartureDate())
                    : departure.getDepartureDate().plusDays(Math.max(1, tour.getNights() != null && tour.getNights() > 0 ? tour.getNights() : 1));
            int nights = (int) ChronoUnit.DAYS.between(checkIn, checkOut);
            if (nights < 1) {
                throw new IllegalArgumentException("Ngày trả phòng phải sau ngày nhận phòng ít nhất 1 đêm.");
            }

            int totalRooms = room.getAvailableQuantity() + bookingRepository.sumActiveQtyForRoom(room.getId(), ACTIVE_OCCUPYING_STATUSES);
            int occupied = bookingRepository.sumOverlappingQtyForRoom(room.getId(), checkIn, checkOut, ACTIVE_OCCUPYING_STATUSES);
            int alreadyAllocated = allocatedInRequest.getOrDefault(room.getId(), 0);
            int availInRange = Math.max(0, totalRooms - occupied - alreadyAllocated);
            allocatedInRequest.put(room.getId(), alreadyAllocated + sel.roomQuantity());

            int roomCap = room.getCapacity() != null ? room.getCapacity() : 0;
            if (roomCap < 1) {
                throw new IllegalArgumentException("Phòng '" + room.getRoomName() + "' chưa có sức chứa hợp lệ.");
            }
            if (room.getPricePerNight() == null || room.getPricePerNight().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Phòng '" + room.getRoomName() + "' chưa có giá phòng hợp lệ.");
            }
            boolean capacitySufficient = roomCap * sel.roomQuantity() >= totalGuests;

            BigDecimal effectiveNightly = TourLinkService.applyComboDiscount(room.getPricePerNight(), comboDiscountPct);
            boolean includedInTourPrice = segment != null && Boolean.TRUE.equals(segment.getStayIncludedInTourPrice());
            BigDecimal contractRoomValue = effectiveNightly
                    .multiply(BigDecimal.valueOf(nights))
                    .multiply(BigDecimal.valueOf(sel.roomQuantity()));
            BigDecimal stayTotal = includedInTourPrice ? BigDecimal.ZERO : contractRoomValue;

            resolved.add(new ResolvedSegmentSelection(
                    segment, acc, room, sel.roomQuantity(), checkIn, checkOut, nights,
                    comboDiscountPct, effectiveNightly, contractRoomValue, stayTotal,
                    availInRange, capacitySufficient, includedInTourPrice
            ));
        }
        return resolved;
    }

    private BigDecimal resolveComboDiscountAndCheckLink(Tour tour,
                                                        TourStaySegment segment,
                                                        Accommodation acc,
                                                        List<TourAccommodationLink> activeLinks) {
        if (segment != null) {
            if (!matchesCity(acc.getCity(), segment.getDestinationCity())) {
                throw new IllegalArgumentException(
                        "Khách sạn '" + acc.getName() + "' (" + acc.getCity()
                                + ") không phù hợp thành phố chặng '" + segment.getDestinationCity() + "'.");
            }
            List<TourAccommodationLink> segLinks = activeLinks.stream()
                    .filter(l -> (l.getSegment() != null && Objects.equals(l.getSegment().getId(), segment.getId()))
                            || l.getSegment() == null)
                    .toList();
            Optional<TourAccommodationLink> exact = segLinks.stream()
                    .filter(l -> l.getAccommodation() != null && Objects.equals(l.getAccommodation().getId(), acc.getId()))
                    .findFirst();
            if (!segLinks.isEmpty() && exact.isEmpty()) {
                throw new IllegalArgumentException(
                        "Cơ sở '" + acc.getName() + "' chưa được liên kết cho chặng '" + segment.getTitle() + "'.");
            }
            return exact.map(l -> l.getComboDiscountPercent() != null ? l.getComboDiscountPercent() : BigDecimal.ZERO)
                    .orElse(BigDecimal.ZERO);
        }

        List<TourAccommodationLink> tourLinks = activeLinks.stream()
                .filter(l -> l.getAccommodation() != null && Objects.equals(l.getAccommodation().getId(), acc.getId()))
                .toList();
        return tourLinks.isEmpty() ? BigDecimal.ZERO
                : (tourLinks.get(0).getComboDiscountPercent() != null
                        ? tourLinks.get(0).getComboDiscountPercent() : BigDecimal.ZERO);
    }

    private PricingBreakdown computePricing(TourDeparture departure,
                                            int adults,
                                            int children,
                                            List<ResolvedSegmentSelection> stays,
                                            PaymentOption option,
                                            TripOrderType orderType,
                                            String voucherCode) {
        BigDecimal adultSub = departure.getAdultPrice().multiply(BigDecimal.valueOf(adults));
        BigDecimal childSub = departure.getChildPrice().multiply(BigDecimal.valueOf(children));
        BigDecimal tourSubtotal = adultSub.add(childSub);

        BigDecimal accommodationSubtotal = stays.stream()
                .map(s -> s.stayTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalBeforeDiscount = tourSubtotal.add(accommodationSubtotal);

        Voucher appliedVoucher = null;
        BigDecimal discountAmount = BigDecimal.ZERO;
        if (voucherCode != null && !voucherCode.isBlank() && voucherService != null) {
            appliedVoucher = voucherService.validateVoucherForTripOrder(voucherCode, totalBeforeDiscount, orderType);
            discountAmount = voucherService.calculateDiscount(appliedVoucher, totalBeforeDiscount);
        }

        BigDecimal totalAmount = totalBeforeDiscount.subtract(discountAmount).max(BigDecimal.ZERO);
        if (totalBeforeDiscount.compareTo(MIN_VNPAY_AMOUNT) >= 0 && totalAmount.compareTo(MIN_VNPAY_AMOUNT) < 0) {
            totalAmount = MIN_VNPAY_AMOUNT;
            discountAmount = totalBeforeDiscount.subtract(totalAmount);
        }

        List<BigDecimal> segPaidList = new ArrayList<>();
        BigDecimal paidSum;
        if (option == PaymentOption.FULL_PAYMENT) {
            for (ResolvedSegmentSelection stay : stays) {
                segPaidList.add(stay.stayTotal);
            }
            paidSum = totalAmount;
        } else {
            BigDecimal baseDeposit = totalBeforeDiscount.multiply(DEPOSIT_RATE).setScale(0, RoundingMode.HALF_UP);
            paidSum = baseDeposit.min(totalAmount);
            if (paidSum.compareTo(MIN_VNPAY_AMOUNT) < 0 && totalAmount.compareTo(MIN_VNPAY_AMOUNT) >= 0) {
                paidSum = MIN_VNPAY_AMOUNT;
            }
            for (ResolvedSegmentSelection stay : stays) {
                BigDecimal segPaid = stay.stayTotal.multiply(DEPOSIT_RATE).setScale(0, RoundingMode.HALF_UP);
                segPaidList.add(segPaid);
            }
        }

        BigDecimal remainingAmount = totalAmount.subtract(paidSum).max(BigDecimal.ZERO);
        return new PricingBreakdown(tourSubtotal, accommodationSubtotal, totalBeforeDiscount,
                appliedVoucher, discountAmount, totalAmount, paidSum, remainingAmount, segPaidList);
    }

    private void captureRoomSegmentFinancialSnapshot(Booking booking, Room room, ResolvedSegmentSelection stay) {
        BigDecimal rate = commissionService.getEffectiveCommissionRate(room);
        String source = commissionService.isRoomOverride(room) ? "ROOM_OVERRIDE" : "PROPERTY_TYPE_DEFAULT";
        if (stay.stayIncludedInTourPrice) {
            // Khách không bị tính thêm tiền phòng (paidAmount=0, onlinePaid=0),
            // nhưng vẫn lưu giá trị phòng hợp đồng & khoản đối soát Partner để Partner được quyết toán đúng.
            BigDecimal contractBase = zeroIfNull(stay.contractRoomValue);
            BigDecimal commission = contractBase.multiply(rate).setScale(0, RoundingMode.HALF_UP);
            BigDecimal payout = contractBase.subtract(commission).max(BigDecimal.ZERO);
            booking.setCommissionRateSnapshot(rate);
            booking.setCommissionSourceSnapshot(source);
            booking.setCommissionBaseAmount(contractBase);
            booking.setCommissionAmountSnapshot(commission);
            booking.setPartnerVoucherAmountSnapshot(BigDecimal.ZERO);
            booking.setAdminVoucherAmountSnapshot(BigDecimal.ZERO);
            booking.setPartnerPayoutSnapshot(payout);
            booking.setOnlinePaidAmountSnapshot(BigDecimal.ZERO);
            booking.setOnsiteAmountSnapshot(BigDecimal.ZERO);
            return;
        }

        BigDecimal total = booking.getTotalAmount();
        BigDecimal onlinePaid = booking.getPaidAmount();
        BigDecimal onsite = booking.getPaymentOption() == PaymentOption.DEPOSIT_30
                ? booking.getRemainingAmount() : BigDecimal.ZERO;
        BigDecimal commission = total.multiply(rate).setScale(0, RoundingMode.HALF_UP);
        BigDecimal payout = onlinePaid.subtract(commission);

        if (booking.getPaymentOption() == PaymentOption.DEPOSIT_30 && payout.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(
                    "Khoản cọc 30% của phòng '" + room.getRoomName() + "' không đủ đối soát hoa hồng.");
        }

        booking.setCommissionRateSnapshot(rate);
        booking.setCommissionSourceSnapshot(source);
        booking.setCommissionBaseAmount(total);
        booking.setCommissionAmountSnapshot(commission);
        booking.setPartnerVoucherAmountSnapshot(BigDecimal.ZERO);
        booking.setAdminVoucherAmountSnapshot(BigDecimal.ZERO);
        booking.setPartnerPayoutSnapshot(payout);
        booking.setOnlinePaidAmountSnapshot(onlinePaid);
        booking.setOnsiteAmountSnapshot(onsite);
    }

    private List<TourPassenger> savePassengers(TourBooking tb, TripOrderCreateRequest req, int totalGuests) {
        List<TourPassenger> result = new ArrayList<>();
        if (req.passengers() != null && !req.passengers().isEmpty()) {
            for (PassengerInput input : req.passengers()) {
                TourPassenger p = new TourPassenger();
                p.setTourBooking(tb);
                p.setFullName(input.fullName().trim());
                p.setPassengerType("CHILD".equalsIgnoreCase(input.passengerType()) ? "CHILD" : "ADULT");
                p.setGender(trimOrNull(input.gender()));
                p.setDateOfBirth(input.dateOfBirth());
                p.setIdentityNumber(trimOrNull(input.identityNumber()));
                p.setPhone(trimOrNull(input.phone()));
                p.setNote(trimOrNull(input.note()));
                result.add(tourPassengerRepository.save(p));
            }
            return result;
        }
        TourPassenger primary = new TourPassenger();
        primary.setTourBooking(tb);
        primary.setFullName(req.customerName().trim());
        primary.setPassengerType("ADULT");
        primary.setPhone(req.customerPhone().trim());
        primary.setNote("Người đại diện đoàn (" + totalGuests + " khách)");
        result.add(tourPassengerRepository.save(primary));
        return result;
    }

    private LocalDateTime resolveDepartureDateTime(TourBooking tb) {
        if (tb == null || tb.getDepartureDate() == null) {
            return null;
        }
        LocalTime depTime = LocalTime.of(7, 30);
        if (tb.getDeparture() != null && tb.getDeparture().getDepartureTime() != null) {
            try {
                depTime = LocalTime.parse(tb.getDeparture().getDepartureTime().trim());
            } catch (Exception ignored) {
            }
        }
        return LocalDateTime.of(tb.getDepartureDate(), depTime);
    }

    private void validateDepartureAvailabilityAndSnapshot(Tour tour,
                                                          TourDeparture departure,
                                                          int totalGuests,
                                                          TripOrderCreateRequest request,
                                                          LocalDateTime now) {
        TourDeparture.AvailabilityEvaluation eval = departure.evaluateAvailability(tour, totalGuests, now);
        if (!eval.bookable()) {
            boolean wasSupposedAvailable = request.expectedRemainingSlots() != null
                    && request.expectedRemainingSlots() >= totalGuests;
            String msg = wasSupposedAvailable && (eval.code() == TourDeparture.AvailabilityCode.INSUFFICIENT_SLOTS
                    || eval.code() == TourDeparture.AvailabilityCode.SOLD_OUT
                    || eval.code() == TourDeparture.AvailabilityCode.CLOSED
                    || eval.code() == TourDeparture.AvailabilityCode.CANCELLED)
                    ? "Dữ liệu vừa thay đổi, vui lòng tải lại. " + eval.message()
                    : eval.message();
            switch (eval.code()) {
                case TOUR_INACTIVE, TOUR_NOT_PUBLISHED, ENDED, BOOKING_DEADLINE_PASSED -> {
                    throw new IllegalArgumentException(msg);
                }
                default -> throw new RoomSoldOutException(msg);
            }
        }

        boolean adultPriceChanged = request.expectedAdultPrice() != null
                && departure.getAdultPrice() != null
                && departure.getAdultPrice().compareTo(request.expectedAdultPrice()) != 0;
        boolean childPriceChanged = request.expectedChildPrice() != null
                && departure.getChildPrice() != null
                && departure.getChildPrice().compareTo(request.expectedChildPrice()) != 0;
        if (adultPriceChanged || childPriceChanged) {
            throw new RoomSoldOutException(
                    "Giá lịch khởi hành " + departure.getDepartureCode()
                            + " vừa cập nhật. Dữ liệu vừa thay đổi, vui lòng tải lại.");
        }
    }

    private PaymentOption parsePaymentOption(String raw) {
        if (raw == null || raw.isBlank()) {
            return PaymentOption.FULL_PAYMENT;
        }
        try {
            return PaymentOption.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Phương thức thanh toán không hợp lệ: " + raw);
        }
    }

    private BigDecimal zeroIfNull(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private boolean matchesCity(String c1, String c2) {
        if (c1 == null || c1.isBlank() || c2 == null || c2.isBlank()) {
            return false;
        }
        String n1 = DestinationAliasUtil.normalizeText(c1);
        String n2 = DestinationAliasUtil.normalizeText(c2);
        return n1.contains(n2) || n2.contains(n1)
                || DestinationAliasUtil.normalizeSlug(c1).equals(DestinationAliasUtil.normalizeSlug(c2));
    }

    private String generateUniqueCode(String prefix) {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase(Locale.ROOT);
        return prefix + "-" + suffix;
    }

    private String shortTourTag(String raw) {
        if (raw == null || raw.isBlank()) {
            return "TM";
        }
        String clean = raw.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
        return clean.length() <= 6 ? clean : clean.substring(clean.length() - 6);
    }

    private int resolveSnapshotFreeCancelHours(TripOrder order, TourBooking primaryTb) {
        if (order != null && order.getFreeCancelHoursSnapshot() != null) {
            return order.getFreeCancelHoursSnapshot();
        }
        if (primaryTb != null && primaryTb.getFreeCancelHoursSnapshot() != null) {
            return primaryTb.getFreeCancelHoursSnapshot();
        }
        if (primaryTb != null && primaryTb.getTour() != null
                && primaryTb.getTour().getFreeCancelHoursBefore() != null) {
            return primaryTb.getTour().getFreeCancelHoursBefore();
        }
        return 72;
    }

    private String serializeItinerarySnapshot(Long tourId) {
        if (itineraryDayRepository == null || tourId == null || objectMapper == null) {
            return null;
        }
        try {
            List<TourDtos.TourItineraryDayDto> days = itineraryDayRepository
                    .findByTour_IdOrderByDayNumberAsc(tourId)
                    .stream()
                    .map(TourDtos.TourItineraryDayDto::from)
                    .toList();
            return objectMapper.writeValueAsString(days);
        } catch (Exception ex) {
            return null;
        }
    }

    private List<TourDtos.TourItineraryDayDto> deserializeItinerarySnapshot(TourBooking tb) {
        if (tb == null) {
            return List.of();
        }
        if (tb.getItinerarySnapshotJson() != null && !tb.getItinerarySnapshotJson().isBlank() && objectMapper != null) {
            try {
                return objectMapper.readValue(
                        tb.getItinerarySnapshotJson(),
                        new TypeReference<List<TourDtos.TourItineraryDayDto>>() {});
            } catch (Exception ignored) {
            }
        }
        if (itineraryDayRepository != null && tb.getTour() != null && tb.getTour().getId() != null) {
            return itineraryDayRepository.findByTour_IdOrderByDayNumberAsc(tb.getTour().getId())
                    .stream()
                    .map(TourDtos.TourItineraryDayDto::from)
                    .toList();
        }
        return List.of();
    }

    private String trimOrNull(String raw) {
        return (raw == null || raw.isBlank()) ? null : raw.trim();
    }

    private record PreCheckSnapshot(
            Long existingIdempotentOrderId,
            Long departureId,
            String departureCode,
            int tourSlotsHint,
            List<CompositeStayHoldItem> stayHoldItems,
            String bookingSourceLabel
    ) {
        static PreCheckSnapshot existing(Long orderId) {
            return new PreCheckSnapshot(orderId, null, null, 0, List.of(), null);
        }
    }

    private record ResolvedSegmentSelection(
            TourStaySegment segment,
            Accommodation accommodation,
            Room room,
            int roomQuantity,
            LocalDate checkIn,
            LocalDate checkOut,
            int nights,
            BigDecimal comboDiscountPercent,
            BigDecimal effectiveNightlyPrice,
            BigDecimal contractRoomValue,
            BigDecimal stayTotal,
            int availableInRange,
            boolean capacitySufficient,
            boolean stayIncludedInTourPrice
    ) {
    }

    private record PricingBreakdown(
            BigDecimal tourSubtotal,
            BigDecimal accommodationSubtotal,
            BigDecimal totalBeforeDiscount,
            Voucher appliedVoucher,
            BigDecimal discountAmount,
            BigDecimal totalAmount,
            BigDecimal paidAmount,
            BigDecimal remainingAmount,
            List<BigDecimal> segmentPaidAmounts
    ) {
    }
}
