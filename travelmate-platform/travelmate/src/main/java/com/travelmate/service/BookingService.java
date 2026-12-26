package com.travelmate.service;

import com.travelmate.config.VnpayConfigProperties;
import com.travelmate.dto.api.BookingDtos.BookingQuoteRequest;
import com.travelmate.dto.api.BookingDtos.BookingQuoteResponse;
import com.travelmate.entity.*;
import com.travelmate.entity.enums.*;
import com.travelmate.entity.enums.BookingSource;
import com.travelmate.entity.enums.PartnerBookingStatus;
import com.travelmate.entity.enums.RemainingPaymentStatus;
import com.travelmate.repository.AccommodationRepository;
import com.travelmate.repository.BookingRepository;
import com.travelmate.repository.PaymentRepository;
import com.travelmate.repository.RoomRepository;
import com.travelmate.rmi.RmiBookingClient;
import com.travelmate.rmi.RoomReservationOutcome;
import com.travelmate.rmi.RoomReservationReleaseRequest;
import com.travelmate.rmi.RoomReservationRequest;
import com.travelmate.rmi.RoomReservationResult;
import com.travelmate.rmi.RoomSoldOutException;
import com.travelmate.service.pricing.AccommodationPricingService;
import com.travelmate.service.pricing.AccommodationPricingService.AccommodationPriceResult;
import com.travelmate.service.pricing.GuestAgeClassifier;
import com.travelmate.service.pricing.PricingDtos;
import com.travelmate.service.pricing.PricingDtos.RoomAllocationInput;
import com.travelmate.service.pricing.PricingDtos.RoomChildPolicyDto;
import com.travelmate.service.pricing.PricingPolicyValidator;
import org.hibernate.Hibernate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * BookingService — Xử lý nghiệp vụ đặt phòng.
 *
 * Chức năng:
 *   1. Tính tiền booking (số đêm × giá × số phòng)
 *   2. Tạo booking + payment VNPAY
 *   3. Sinh booking code: BK-<roomCode>-<sequence>
 *   4. Lấy danh sách booking của user
 */
@SuppressWarnings("null")
@Service
public class BookingService {

    private static final BigDecimal DEPOSIT_RATE = new BigDecimal("0.30");
    private static final BigDecimal DEPOSIT_PARTNER_VOUCHER_LIMIT = new BigDecimal("0.10");
    private static final DateTimeFormatter USER_DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public record RebookDraft(Long roomId, LocalDate checkIn, LocalDate checkOut,
                              int adults, int children, int rooms, String notice) {
    }

    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final RoomRepository roomRepository;
    private final AccommodationRepository accommodationRepository;
    private final VoucherService voucherService;
    private final NotificationService notificationService;
    private final CommissionService commissionService;
    private final VnpayConfigProperties vnpayConfig;
    private final RmiBookingClient rmiBookingClient;
    private final TransactionTemplate transactionTemplate;
    private TripBookingService tripBookingService;
    private AccommodationPricingService accommodationPricingService;

    @Autowired(required = false)
    public void setTripBookingService(@org.springframework.context.annotation.Lazy TripBookingService tripBookingService) {
        this.tripBookingService = tripBookingService;
    }

    @Autowired(required = false)
    public void setAccommodationPricingService(AccommodationPricingService accommodationPricingService) {
        this.accommodationPricingService = accommodationPricingService;
    }

    private AccommodationPricingService pricingService() {
        if (accommodationPricingService == null) {
            accommodationPricingService = new AccommodationPricingService(new GuestAgeClassifier());
        }
        return accommodationPricingService;
    }

    public BookingService(BookingRepository bookingRepository,
                          PaymentRepository paymentRepository,
                          RoomRepository roomRepository,
                          AccommodationRepository accommodationRepository,
                          VoucherService voucherService,
                          NotificationService notificationService,
                          CommissionService commissionService,
                          VnpayConfigProperties vnpayConfig) {
        this(bookingRepository, paymentRepository, roomRepository, accommodationRepository,
                voucherService, notificationService, commissionService, vnpayConfig, null, null);
    }

    @Autowired
    public BookingService(BookingRepository bookingRepository,
                          PaymentRepository paymentRepository,
                          RoomRepository roomRepository,
                          AccommodationRepository accommodationRepository,
                          VoucherService voucherService,
                          NotificationService notificationService,
                          CommissionService commissionService,
                          VnpayConfigProperties vnpayConfig,
                          RmiBookingClient rmiBookingClient,
                          PlatformTransactionManager transactionManager) {
        this.bookingRepository = bookingRepository;
        this.paymentRepository = paymentRepository;
        this.roomRepository = roomRepository;
        this.accommodationRepository = accommodationRepository;
        this.voucherService = voucherService;
        this.notificationService = notificationService;
        this.commissionService = commissionService;
        this.vnpayConfig = vnpayConfig;
        this.rmiBookingClient = rmiBookingClient;
        this.transactionTemplate = transactionManager != null ? new TransactionTemplate(transactionManager) : null;
    }

    /**
     * Tính số đêm giữa ngày check-in và check-out.
     * Tối thiểu 1 đêm.
     */
    public long calculateNights(LocalDate checkIn, LocalDate checkOut) {
        long nights = ChronoUnit.DAYS.between(checkIn, checkOut);
        return Math.max(nights, 1); // ít nhất 1 đêm
    }

    /**
     * Tính tổng tiền booking.
     * Công thức: pricePerNight × numberOfNights × roomQuantity
     */
    public BigDecimal calculateTotalAmount(Room room, long numberOfNights, int roomQuantity) {
        return room.getPricePerNight()
                .multiply(BigDecimal.valueOf(numberOfNights))
                .multiply(BigDecimal.valueOf(roomQuantity));
    }

    /**
     * Tính số tiền cần thanh toán dựa trên paymentOption.
     *
     * - FULL_PAYMENT: trả 100%
     * - DEPOSIT_30:   trả 30%
     */
    public BigDecimal calculatePaidAmount(BigDecimal totalAmount, PaymentOption paymentOption) {
        if (paymentOption == PaymentOption.DEPOSIT_30) {
            // 30% tổng tiền, làm tròn xuống
            return totalAmount.multiply(DEPOSIT_RATE)
                    .setScale(0, RoundingMode.FLOOR);
        }
        // FULL_PAYMENT → trả hết
        return totalAmount;
    }

    public boolean isPartnerVoucherAllowedForDeposit(BigDecimal discountAmount, BigDecimal totalBeforeDiscount) {
        BigDecimal discount = zeroIfNull(discountAmount);
        BigDecimal base = zeroIfNull(totalBeforeDiscount);
        if (discount.compareTo(BigDecimal.ZERO) <= 0 || base.compareTo(BigDecimal.ZERO) <= 0) {
            return true;
        }
        return discount.compareTo(base.multiply(DEPOSIT_PARTNER_VOUCHER_LIMIT)) <= 0;
    }

    public void validateDepositPartnerVoucher(PaymentOption paymentOption,
                                              VoucherCostBearer costBearer,
                                              BigDecimal discountAmount,
                                              BigDecimal totalBeforeDiscount) {
        if (paymentOption == PaymentOption.DEPOSIT_30
                && costBearer == VoucherCostBearer.PARTNER
                && !isPartnerVoucherAllowedForDeposit(discountAmount, totalBeforeDiscount)) {
            throw new RuntimeException(
                    "Voucher này vượt quá giới hạn áp dụng cho hình thức đặt cọc 30%. "
                    + "Vui lòng chọn voucher có giá trị tối đa 10% tổng đơn hoặc chọn thanh toán 100%.");
        }
    }

    public BigDecimal calculateDepositPartnerPayoutFromTravelMate(Room room,
                                                                  VoucherCostBearer costBearer,
                                                                  BigDecimal discountAmount,
                                                                  BigDecimal totalBeforeDiscount) {
        return calculatePartnerPayoutFromTravelMate(
                PaymentOption.DEPOSIT_30, room, costBearer, discountAmount, totalBeforeDiscount);
    }

    public boolean isDepositPartnerPayoutNonNegative(Room room,
                                                     VoucherCostBearer costBearer,
                                                     BigDecimal discountAmount,
                                                     BigDecimal totalBeforeDiscount) {
        return calculateDepositPartnerPayoutFromTravelMate(
                room, costBearer, discountAmount, totalBeforeDiscount)
                .compareTo(BigDecimal.ZERO) >= 0;
    }

    public void validateDepositPartnerPayout(PaymentOption paymentOption,
                                             Room room,
                                             VoucherCostBearer costBearer,
                                             BigDecimal discountAmount,
                                             BigDecimal totalBeforeDiscount) {
        if (paymentOption == PaymentOption.DEPOSIT_30
                && !isDepositPartnerPayoutNonNegative(room, costBearer, discountAmount, totalBeforeDiscount)) {
            throw new RuntimeException(
                    "Khoản cọc 30% không đủ để đối soát hoa hồng và voucher này. "
                    + "Vui lòng chọn thanh toán 100% hoặc chọn voucher nhỏ hơn.");
        }
    }

    public BigDecimal calculatePartnerPayoutFromTravelMate(PaymentOption paymentOption,
                                                           Room room,
                                                           VoucherCostBearer costBearer,
                                                           BigDecimal discountAmount,
                                                           BigDecimal totalBeforeDiscount) {
        BigDecimal base = zeroIfNull(totalBeforeDiscount);
        BigDecimal discount = zeroIfNull(discountAmount);
        BigDecimal onlinePaid = paymentOption == PaymentOption.DEPOSIT_30
                ? calculatePaidAmount(base, PaymentOption.DEPOSIT_30)
                : base.subtract(discount).max(BigDecimal.ZERO);
        BigDecimal commissionBase = base;
        BigDecimal commission = commissionService.calculateCommission(commissionBase, room);
        BigDecimal partnerVoucher = costBearer == VoucherCostBearer.PARTNER
                ? discount : BigDecimal.ZERO;
        return onlinePaid.subtract(commission).subtract(partnerVoucher);
    }

    public void validatePartnerPayout(PaymentOption paymentOption,
                                      Room room,
                                      VoucherCostBearer costBearer,
                                      BigDecimal discountAmount,
                                      BigDecimal totalBeforeDiscount) {
        BigDecimal payout = calculatePartnerPayoutFromTravelMate(
                paymentOption, room, costBearer, discountAmount, totalBeforeDiscount);
        if (payout.compareTo(BigDecimal.ZERO) < 0) {
            throw new RuntimeException(
                    "Voucher này làm tiền quyết toán đối tác bị âm. "
                    + "Vui lòng chọn voucher nhỏ hơn hoặc liên hệ TravelMate hỗ trợ.");
        }
    }

    public boolean isStackedPayoutNonNegative(PaymentOption paymentOption,
                                              Room room,
                                              BigDecimal partnerCostBearerDiscount,
                                              BigDecimal totalDiscountAmount,
                                              BigDecimal totalBeforeDiscount) {
        BigDecimal base = zeroIfNull(totalBeforeDiscount);
        BigDecimal totalDisc = zeroIfNull(totalDiscountAmount);
        BigDecimal partnerVoucher = zeroIfNull(partnerCostBearerDiscount);
        BigDecimal netTotal = base.subtract(totalDisc).max(BigDecimal.ZERO);
        BigDecimal onlinePaid = paymentOption == PaymentOption.DEPOSIT_30
                ? calculatePaidAmount(base, PaymentOption.DEPOSIT_30).min(netTotal)
                : netTotal;
        BigDecimal commission = commissionService.calculateCommission(base, room);
        return onlinePaid.subtract(commission).subtract(partnerVoucher).compareTo(BigDecimal.ZERO) >= 0;
    }

    public void validateStackedPartnerPayout(PaymentOption paymentOption,
                                             Room room,
                                             BigDecimal partnerCostBearerDiscount,
                                             BigDecimal totalDiscountAmount,
                                             BigDecimal totalBeforeDiscount) {
        if (!isStackedPayoutNonNegative(paymentOption, room, partnerCostBearerDiscount, totalDiscountAmount, totalBeforeDiscount)) {
            if (paymentOption == PaymentOption.DEPOSIT_30) {
                throw new RuntimeException(
                        "Khoản cọc 30% không đủ để đối soát hoa hồng và voucher này. "
                        + "Vui lòng chọn thanh toán 100% hoặc chọn voucher nhỏ hơn.");
            }
            throw new RuntimeException(
                    "Voucher này làm tiền quyết toán đối tác bị âm. "
                    + "Vui lòng chọn voucher nhỏ hơn hoặc liên hệ TravelMate hỗ trợ.");
        }
    }

    /**
     * Sinh mã booking theo format: BK-<roomCode>-<sequence>.
     *
     * Sequence = số booking hiện có của room đó + 1, pad 4 số.
     * VD: BK-R101-0001, BK-R101-0002
     *
     * ⚠️ Đơn giản hóa cho đồ án. Production cần cơ chế
     * chống trùng phức tạp hơn (lock DB, UUID, v.v.)
     */
    public String generateBookingCode(Room room) {
        long count = bookingRepository.countByRoom(room);
        String sequence = String.format("%04d", count + 1);
        return "BK-" + room.getRoomCode() + "-" + sequence;
    }

    /**
     * Tạo booking + payment VNPAY.
     *
     * Luồng:
     *   1. Validate dữ liệu đặt phòng cơ bản
     *   2. Điều phối tranh chấp phòng qua Java RMI Server + Serialization
     *   3. Nếu giữ được phòng (PROCEED_TO_PAYMENT): tạo Booking + Payment (PENDING_PAYMENT), trừ quota & commit DB
     *   4. Nếu hết phòng / thua tranh chấp (SOLD_OUT): ném RoomSoldOutException trả về đã hết phòng
     *
     * @return Booking vừa tạo
     * @throws RoomSoldOutException nếu hết phòng hoặc thua tranh chấp phòng cuối
     * @throws RuntimeException nếu dữ liệu không hợp lệ
     */
    public Booking createBooking(User user, Room room, Accommodation accommodation,
                                  String customerName, String customerPhone, String customerEmail,
                                  LocalDate checkIn, LocalDate checkOut,
                                  int adults, int children, int roomQuantity,
                                  PaymentOption paymentOption) {
        return createBooking(user, room, accommodation, customerName, customerPhone, customerEmail,
                checkIn, checkOut, adults, children, roomQuantity, paymentOption, null);
    }

    public Booking createBooking(User user, Room room, Accommodation accommodation,
                                  String customerName, String customerPhone, String customerEmail,
                                  LocalDate checkIn, LocalDate checkOut,
                                  int adults, int children, int roomQuantity,
                                  PaymentOption paymentOption, String voucherCode) {
        return createBooking(user, room, accommodation, customerName, customerPhone, customerEmail,
                checkIn, checkOut, adults, children, roomQuantity, paymentOption, voucherCode, null);
    }

    private record BookingVoucherResult(
            BigDecimal partnerCostBearerDiscount,
            BigDecimal adminCostBearerDiscount,
            BigDecimal discountAmount,
            String appliedVoucherCode,
            String appliedSystemCode,
            String appliedPartnerCode,
            VoucherCostBearer costBearer
    ) {
    }

    @Transactional(readOnly = true)
    public BookingQuoteResponse quoteBooking(BookingQuoteRequest request, User user) {
        if (request == null || request.roomId() == null) {
            throw new IllegalArgumentException("Thiếu mã phòng cần báo giá.");
        }
        Room room = roomRepository.findById(request.roomId())
                .orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("Không tìm thấy phòng #" + request.roomId()));
        Accommodation accommodation = room.getAccommodation();
        String unitLabel = unitLabelFor(room);

        if (request.checkIn() == null || request.checkOut() == null || !request.checkOut().isAfter(request.checkIn())) {
            throw new IllegalArgumentException("Ngày trả " + unitLabel + " phải sau ngày nhận " + unitLabel + "!");
        }
        if (request.checkIn().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Ngày nhận " + unitLabel + " không được nhỏ hơn ngày hiện tại!");
        }
        if (request.roomQuantity() < 1 || request.roomQuantity() > 20) {
            throw new IllegalArgumentException("Số lượng " + unitLabel + " phải từ 1 đến 20.");
        }
        PricingPolicyValidator.validatePassengerCounts(
                request.adults(),
                request.children(),
                request.childrenAges(),
                Boolean.TRUE.equals(request.requireExplicitAges())
        );

        int extraBeds = request.extraBedCount() != null ? Math.max(0, request.extraBedCount()) : 0;
        AccommodationPriceResult priceResult = pricingService().evaluateStay(
                room,
                request.checkIn(),
                request.checkOut(),
                request.adults(),
                request.children(),
                request.childrenAges(),
                request.roomQuantity(),
                extraBeds,
                request.roomAllocations(),
                BigDecimal.ZERO,
                false
        );

        boolean bookable = priceResult.bookable();
        String rejectionReason = priceResult.rejectionReason();

        if (bookable && (accommodation == null || accommodation.getApprovalStatus() != ApprovalStatus.APPROVED
                || room.getApprovalStatus() != ApprovalStatus.APPROVED
                || !Boolean.TRUE.equals(room.getAvailableForBooking()))) {
            bookable = false;
            rejectionReason = "Phòng hoặc cơ sở lưu trú hiện chưa mở bán trực tuyến.";
        }
        if (bookable && bookingRepository != null) {
            List<BookingStatus> occupyStatuses = List.of(
                    BookingStatus.PENDING_PAYMENT,
                    BookingStatus.PENDING_ADMIN_APPROVAL,
                    BookingStatus.CONFIRMED,
                    BookingStatus.CHECKED_IN
            );
            int sumAllActive = bookingRepository.sumActiveQtyForRoom(room.getId(), occupyStatuses);
            int totalRooms = (room.getAvailableQuantity() != null ? room.getAvailableQuantity() : 0) + sumAllActive;
            int occupiedInRange = bookingRepository.sumOverlappingQtyForRoom(
                    room.getId(), request.checkIn(), request.checkOut(), occupyStatuses);
            int availableForRange = Math.max(0, totalRooms - occupiedInRange);
            if (availableForRange < request.roomQuantity()) {
                bookable = false;
                rejectionReason = availableForRange <= 0
                        ? "Đã hết phòng trong khoảng ngày đã chọn."
                        : "Chỉ còn " + availableForRange + " " + unitLabel + " trống cho khoảng ngày đã chọn.";
            }
        }

        BigDecimal totalBeforeDiscount = priceResult.customerSubtotalBeforeDiscount();
        BookingVoucherResult vouchers = bookable
                ? resolveVouchersForBooking(room, totalBeforeDiscount, request.voucherCode(), request.partnerVoucherCode())
                : new BookingVoucherResult(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, null, null, null, null);
        BigDecimal totalAmount = totalBeforeDiscount.subtract(vouchers.discountAmount()).max(BigDecimal.ZERO);

        PaymentOption option;
        try {
            option = request.paymentOption() != null && !request.paymentOption().isBlank()
                    ? PaymentOption.valueOf(request.paymentOption().trim().toUpperCase())
                    : PaymentOption.FULL_PAYMENT;
        } catch (IllegalArgumentException ex) {
            option = PaymentOption.FULL_PAYMENT;
        }

        boolean depositAllowed = true;
        String depositRejectedReason = null;
        if (totalBeforeDiscount.compareTo(BigDecimal.ZERO) > 0) {
            try {
                VoucherCostBearer partnerCheckBearer = vouchers.partnerCostBearerDiscount().compareTo(BigDecimal.ZERO) > 0
                        ? VoucherCostBearer.PARTNER : VoucherCostBearer.ADMIN;
                validateDepositPartnerVoucher(PaymentOption.DEPOSIT_30, partnerCheckBearer,
                        vouchers.partnerCostBearerDiscount(), totalBeforeDiscount);
                validateStackedPartnerPayout(PaymentOption.DEPOSIT_30, room,
                        vouchers.partnerCostBearerDiscount(), vouchers.discountAmount(), totalBeforeDiscount);
            } catch (RuntimeException ex) {
                depositAllowed = false;
                depositRejectedReason = ex.getMessage();
            }
        }

        BigDecimal depositAmount = pricingService().computeDepositAmount(
                totalBeforeDiscount, totalAmount, PaymentOption.DEPOSIT_30);
        BigDecimal paidAmount = option == PaymentOption.DEPOSIT_30
                ? depositAmount
                : totalAmount;
        BigDecimal remainingAmount = totalAmount.subtract(paidAmount).max(BigDecimal.ZERO);
        List<RoomChildAgeRule> rules = pricingService().loadRules(room);

        return new BookingQuoteResponse(
                room.getId(),
                accommodation != null ? accommodation.getId() : null,
                accommodation != null ? accommodation.getName() : null,
                room.getRoomName(),
                request.checkIn(),
                request.checkOut(),
                priceResult.nights(),
                request.roomQuantity(),
                request.adults(),
                request.children(),
                request.childrenAges() != null ? request.childrenAges() : List.of(),
                priceResult.effectiveAdults(),
                priceResult.freeChildrenCount(),
                priceResult.chargedChildrenCount(),
                priceResult.promotedFromChildrenCount(),
                priceResult.extraAdultCount(),
                priceResult.extraBedCount(),
                priceResult.effectiveNightlyPrice(),
                priceResult.roomBaseSubtotal(),
                priceResult.extraAdultFeeSubtotal(),
                priceResult.childSurchargeSubtotal(),
                priceResult.extraBedFeeSubtotal(),
                totalBeforeDiscount,
                vouchers.partnerCostBearerDiscount(),
                vouchers.adminCostBearerDiscount(),
                vouchers.discountAmount(),
                totalAmount,
                option.name(),
                depositAmount,
                paidAmount,
                remainingAmount,
                depositAllowed,
                depositRejectedReason,
                bookable,
                rejectionReason,
                priceResult.policyNeedsSetup(),
                priceResult.policySummary(),
                RoomChildPolicyDto.from(room, rules),
                priceResult.childBreakdowns(),
                priceResult.lineItems(),
                priceResult.policyVersion(),
                priceResult.quoteSignature()
        );
    }

    /**
     * Tạo booking + payment VNPAY (hỗ trợ áp dụng đồng thời Voucher Nơi lưu trú + TravelMate Voucher).
     */
    public Booking createBooking(User user, Room room, Accommodation accommodation,
                                  String customerName, String customerPhone, String customerEmail,
                                  LocalDate checkIn, LocalDate checkOut,
                                  int adults, int children, int roomQuantity,
                                  PaymentOption paymentOption, String voucherCode, String partnerVoucherCode) {
        return createBooking(user, room, accommodation, customerName, customerPhone, customerEmail,
                checkIn, checkOut, adults, children, roomQuantity, paymentOption, voucherCode, partnerVoucherCode,
                null, 0, null, null, null, false);
    }

    public Booking createBooking(User user, Room room, Accommodation accommodation,
                                  String customerName, String customerPhone, String customerEmail,
                                  LocalDate checkIn, LocalDate checkOut,
                                  int adults, int children, int roomQuantity,
                                  PaymentOption paymentOption, String voucherCode, String partnerVoucherCode,
                                  List<Integer> childrenAges, Integer extraBedCount,
                                  List<RoomAllocationInput> roomAllocations,
                                  BigDecimal expectedTotalAmount, String quoteSignature,
                                  Boolean requireExplicitAges) {

        String unitLabel = unitLabelFor(room);
        String unitLabelCap = unitLabelCapFor(room);

        // === 0. Validate ngày nhận/trả phòng ===
        if (checkIn == null || checkOut == null) {
            throw new RuntimeException("Vui lòng chọn ngày nhận và trả " + unitLabel + "!");
        }
        if (!checkOut.isAfter(checkIn)) {
            throw new RuntimeException("Ngày trả " + unitLabel + " phải sau ngày nhận " + unitLabel + "!");
        }
        if (checkIn.isBefore(LocalDate.now())) {
            throw new RuntimeException("Ngày nhận " + unitLabel + " không được nhỏ hơn ngày hiện tại!");
        }

        // === 0.0a. Validate số phòng ===
        if (roomQuantity < 1) {
            throw new RuntimeException("Số " + unitLabel + " đặt phải ít nhất là 1!");
        }
        if (roomQuantity > 20) {
            throw new RuntimeException("Số " + unitLabel + " đặt không vượt quá 20 " + unitLabel + " mỗi lần!");
        }

        // === 0.0b. Validate số người & tuổi trẻ em ===
        if (adults < 1) {
            throw new RuntimeException("Cần ít nhất 1 người lớn khi đặt " + unitLabel + "!");
        }
        if (children < 0) {
            throw new RuntimeException("Số trẻ em không được âm!");
        }
        PricingPolicyValidator.validatePassengerCounts(adults, children, childrenAges, Boolean.TRUE.equals(requireExplicitAges));

        // === 0.0c. Validate thông tin khách hàng ===
        if (customerName == null || customerName.isBlank()) {
            throw new RuntimeException("Tên khách hàng không được để trống!");
        }
        if (customerPhone == null || customerPhone.isBlank()) {
            throw new RuntimeException("Số điện thoại không được để trống!");
        }
        String cleanPhone = customerPhone.replaceAll("[\\s\\-\\.]", "");
        if (!cleanPhone.matches("^(0|\\+84)[0-9]{8,10}$")) {
            throw new RuntimeException("Số điện thoại không đúng định dạng (VD: 0901234567 hoặc +84901234567)!");
        }
        if (customerEmail == null || customerEmail.isBlank()) {
            throw new RuntimeException("Email không được để trống!");
        }
        if (!customerEmail.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
            throw new RuntimeException("Email không đúng định dạng!");
        }

        if (accommodation == null || room == null || room.getId() == null) {
            throw new RuntimeException(unitLabelCap + " không tồn tại!");
        }

        // === 0.1. Validate trạng thái duyệt & sở hữu cơ bản ===
        if (accommodation.getApprovalStatus() != ApprovalStatus.APPROVED) {
            throw new RuntimeException("Nơi lưu trú này chưa được duyệt để đặt!");
        }
        if (room.getApprovalStatus() != ApprovalStatus.APPROVED) {
            throw new RuntimeException(unitLabelCap + " này chưa được Admin duyệt. Vui lòng chọn " + unitLabel + " khác!");
        }
        validateOwnerAndOwnershipIfInitialized(accommodation, room, unitLabelCap);

        // === 0.2. Validate sức chứa & chính sách trẻ em (chưa khoá DB) ===
        int safeExtraBeds = extraBedCount != null ? Math.max(0, extraBedCount) : 0;
        AccommodationPriceResult prePrice = pricingService().evaluateStay(
                room, checkIn, checkOut, adults, children, childrenAges, roomQuantity,
                safeExtraBeds, roomAllocations, BigDecimal.ZERO, false);
        if (!prePrice.bookable()) {
            throw new IllegalArgumentException(prePrice.rejectionReason());
        }

        return executeWithRmiReservation(
                room,
                unitLabel,
                checkIn,
                checkOut,
                roomQuantity,
                customerEmail,
                "ONLINE",
                () -> persistOnlineBookingInTx(
                        user, room.getId(), accommodation.getId(),
                        customerName, customerPhone, customerEmail,
                        checkIn, checkOut, adults, children, roomQuantity,
                        paymentOption, voucherCode, partnerVoucherCode,
                        childrenAges, safeExtraBeds, roomAllocations,
                        expectedTotalAmount, quoteSignature)
        );
    }

    private void validateOwnerAndOwnershipIfInitialized(Accommodation accommodation, Room room, String unitLabelCap) {
        if (Hibernate.isInitialized(accommodation) && Hibernate.isInitialized(accommodation.getOwner())) {
            User owner = accommodation.getOwner();
            if (owner != null && !"ACTIVE".equals(owner.getStatus())) {
                throw new RuntimeException("Nơi lưu trú này hiện tạm ngưng hoạt động. Vui lòng thử lại sau hoặc chọn cơ sở khác!");
            }
        }
        if (Hibernate.isInitialized(room) && Hibernate.isInitialized(room.getAccommodation())) {
            if (room.getAccommodation() == null ||
                    !java.util.Objects.equals(room.getAccommodation().getId(), accommodation.getId())) {
                throw new RuntimeException(unitLabelCap + " này không thuộc nơi lưu trú đã chọn. Vui lòng đặt lại!");
            }
        }
    }

    private Booking persistOnlineBookingInTx(User user, Long roomId, Long accommodationId,
                                             String customerName, String customerPhone, String customerEmail,
                                             LocalDate checkIn, LocalDate checkOut,
                                             int adults, int children, int roomQuantity,
                                             PaymentOption paymentOption, String voucherCode, String partnerVoucherCode,
                                             List<Integer> childrenAges, int extraBedCount,
                                             List<RoomAllocationInput> roomAllocations,
                                             BigDecimal expectedTotalAmount, String quoteSignature) {
        // === 1. Validate phòng còn đủ theo khoảng ngày yêu cầu (anti-overbooking) ===
        Room room = roomRepository.findByIdForUpdate(roomId)
                .orElseThrow(() -> new RuntimeException("Phòng không tồn tại!"));
        Accommodation accommodation = room.getAccommodation() != null
                ? room.getAccommodation()
                : accommodationRepository.findById(accommodationId)
                        .orElseThrow(() -> new RuntimeException("Nơi lưu trú không tồn tại!"));

        String unitLabel = unitLabelFor(room);
        String unitLabelCap = unitLabelCapFor(room);

        if (accommodation.getOwner() != null && !"ACTIVE".equals(accommodation.getOwner().getStatus())) {
            throw new RuntimeException("Nơi lưu trú này hiện tạm ngưng hoạt động. Vui lòng thử lại sau hoặc chọn cơ sở khác!");
        }
        if (!java.util.Objects.equals(accommodation.getId(), accommodationId)) {
            throw new RuntimeException(unitLabelCap + " này không thuộc nơi lưu trú đã chọn. Vui lòng đặt lại!");
        }

        List<BookingStatus> occupyStatuses = List.of(
                BookingStatus.PENDING_PAYMENT,
                BookingStatus.PENDING_ADMIN_APPROVAL,
                BookingStatus.CONFIRMED,
                BookingStatus.CHECKED_IN
        );
        int sumAllActive = bookingRepository.sumActiveQtyForRoom(room.getId(), occupyStatuses);
        int totalRooms   = room.getAvailableQuantity() + sumAllActive;
        int occupiedInRange = bookingRepository.sumOverlappingQtyForRoom(
                room.getId(), checkIn, checkOut, occupyStatuses);
        int availableForRange = Math.max(0, totalRooms - occupiedInRange);

        if (availableForRange < roomQuantity) {
            java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");
            String ciStr = checkIn.format(fmt);
            String coStr = checkOut.format(fmt);
            if (availableForRange <= 0) {
                throw new RoomSoldOutException(
                    "⚠️ Đã hết phòng! Rất tiếc, " + unitLabelCap + " \"" + room.getRoomName() + "\" vừa hết chỗ cho khoảng ngày "
                    + ciStr + " → " + coStr
                    + ". Vui lòng chọn ngày khác hoặc chọn " + unitLabel + " khác!");
            } else {
                throw new RoomSoldOutException(
                    "⚠️ Đã hết phòng theo số lượng yêu cầu! " + unitLabelCap + " \"" + room.getRoomName() + "\" chỉ còn " + availableForRange
                    + " " + unitLabel + " trống cho khoảng ngày " + ciStr + " → " + coStr
                    + ". Bạn đang yêu cầu " + roomQuantity + " " + unitLabel + " — vui lòng giảm số lượng hoặc chọn ngày khác!");
            }
        }

        // === 2. Tính tiền theo Pricing Engine chính thức (phòng + người lớn vượt chuẩn + trẻ em theo tuổi + giường phụ) ===
        AccommodationPriceResult priceResult = pricingService().evaluateStay(
                room, checkIn, checkOut, adults, children, childrenAges, roomQuantity,
                extraBedCount, roomAllocations, BigDecimal.ZERO, false);
        if (!priceResult.bookable()) {
            throw new IllegalArgumentException(priceResult.rejectionReason());
        }
        if (quoteSignature != null && !quoteSignature.isBlank()
                && !quoteSignature.equals(priceResult.quoteSignature())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Giá phòng hoặc chính sách trẻ em vừa thay đổi. Dữ liệu vừa thay đổi, vui lòng báo giá lại trước khi thanh toán.");
        }

        BigDecimal totalBeforeDiscount = priceResult.customerSubtotalBeforeDiscount();

        // === 2.1. Apply voucher ===
        BigDecimal minVnpay = new BigDecimal("5000");
        BookingVoucherResult vouchers = resolveVouchersForBooking(room, totalBeforeDiscount, voucherCode, partnerVoucherCode);
        BigDecimal partnerCostBearerDiscount = vouchers.partnerCostBearerDiscount();
        BigDecimal adminCostBearerDiscount = vouchers.adminCostBearerDiscount();
        BigDecimal discountAmount = vouchers.discountAmount();
        String appliedVoucherCode = vouchers.appliedVoucherCode();
        String appliedPartnerCode = vouchers.appliedPartnerCode();
        VoucherCostBearer costBearer = vouchers.costBearer();

        VoucherCostBearer partnerCheckBearer = partnerCostBearerDiscount.compareTo(BigDecimal.ZERO) > 0
                ? VoucherCostBearer.PARTNER : VoucherCostBearer.ADMIN;
        validateDepositPartnerVoucher(paymentOption, partnerCheckBearer, partnerCostBearerDiscount, totalBeforeDiscount);
        validateStackedPartnerPayout(paymentOption, room, partnerCostBearerDiscount, discountAmount, totalBeforeDiscount);

        BigDecimal totalAmount = totalBeforeDiscount.subtract(discountAmount);
        if (totalAmount.compareTo(BigDecimal.ZERO) < 0) totalAmount = BigDecimal.ZERO;
        if (expectedTotalAmount != null && expectedTotalAmount.compareTo(totalAmount) != 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Tổng thanh toán đã thay đổi từ " + PricingDtos.fmtVnd(expectedTotalAmount)
                            + " thành " + PricingDtos.fmtVnd(totalAmount) + ". Vui lòng báo giá lại trước khi xác nhận.");
        }

        BigDecimal paidAmount = paymentOption == PaymentOption.DEPOSIT_30
                ? calculatePaidAmount(totalBeforeDiscount, paymentOption).min(totalAmount)
                : calculatePaidAmount(totalAmount, paymentOption);
        BigDecimal remainingAmount = totalAmount.subtract(paidAmount).max(BigDecimal.ZERO);

        if (paidAmount.compareTo(minVnpay) < 0) {
            throw new RuntimeException(
                "Số tiền thanh toán qua VNPAY phải tối thiểu 5.000₫. " +
                "Mã giảm giá đã áp dụng vượt quá giới hạn cho phép.");
        }

        // === 3. Sinh booking code — placeholder ===
        String bookingCode = "BK-PENDING";

        // === 4. Tạo Booking + snapshot bất biến ===
        Booking booking = new Booking();
        booking.setBookingCode(bookingCode);
        booking.setUser(user);
        booking.setAccommodation(accommodation);
        booking.setRoom(room);
        booking.setAccommodationNameSnapshot(accommodation.getName());
        booking.setAccommodationCitySnapshot(accommodation.getCity());
        booking.setRoomNameSnapshot(room.getRoomName());
        booking.setCustomerName(customerName);
        booking.setCustomerPhone(customerPhone);
        booking.setCustomerEmail(customerEmail);
        booking.setCheckIn(checkIn);
        booking.setCheckOut(checkOut);
        booking.setAdults(adults);
        booking.setChildren(children);
        booking.setInfants(0);
        booking.setChildrenAgesJson(PricingDtos.toAgesJson(childrenAges));
        booking.setRequestedExtraBeds(priceResult.extraBedCount());
        booking.setRoomQuantity(roomQuantity);
        booking.setUnitPricePerNightSnapshot(priceResult.effectiveNightlyPrice());
        booking.setRoomBaseSubtotalSnapshot(priceResult.roomBaseSubtotal());
        booking.setExtraAdultCountSnapshot(priceResult.extraAdultCount());
        booking.setExtraAdultFeeSnapshot(priceResult.extraAdultFeeSubtotal());
        booking.setChargedChildCountSnapshot(priceResult.chargedChildrenCount());
        booking.setFreeChildCountSnapshot(priceResult.freeChildrenCount());
        booking.setChildSurchargeSnapshot(priceResult.childSurchargeSubtotal());
        booking.setExtraBedCountSnapshot(priceResult.extraBedCount());
        booking.setExtraBedFeeSnapshot(priceResult.extraBedFeeSubtotal());
        booking.setChildPolicyVersionSnapshot(priceResult.policyVersion());
        booking.setPricingPolicySummarySnapshot(priceResult.policySummary());
        booking.setTotalAmount(totalAmount);
        booking.setPaymentOption(paymentOption);
        booking.setPaidAmount(paidAmount);
        booking.setRemainingAmount(remainingAmount);
        booking.setTotalBeforeDiscount(totalBeforeDiscount);
        booking.setDiscountAmount(discountAmount);
        booking.setVoucherCode(appliedVoucherCode);
        booking.setPartnerVoucherCode(appliedPartnerCode);
        booking.setVoucherCostBearer(costBearer);
        booking.setPartnerVoucherAmountSnapshot(partnerCostBearerDiscount);
        booking.setAdminVoucherAmountSnapshot(adminCostBearerDiscount);
        booking.setBookingStatus(BookingStatus.PENDING_PAYMENT);
        booking.setPaymentStatus(PaymentStatus.PENDING_PAYMENT);
        booking.setBookingSource(BookingSource.ONLINE);
        captureFinancialSnapshot(booking, false);
        int holdMinutes = Math.max(1, vnpayConfig.getExpireMinutes());
        booking.setExpireAt(LocalDateTime.now().plusMinutes(holdMinutes));
        booking.setRemainingPaymentStatus(
            paymentOption == PaymentOption.DEPOSIT_30
                ? RemainingPaymentStatus.UNPAID
                : RemainingPaymentStatus.NOT_REQUIRED
        );

        booking = bookingRepository.save(booking);

        String finalCode = "BK-" + room.getRoomCode() + "-" + String.format("%06d", booking.getId());
        booking.setBookingCode(finalCode);
        booking = bookingRepository.save(booking);

        Payment payment = new Payment();
        payment.setBooking(booking);
        payment.setPaymentMethod(PaymentMethod.VNPAY);
        payment.setPaymentOption(paymentOption);
        payment.setAmount(paidAmount);
        payment.setGateway("VNPAY");
        payment.setVnpTxnRef("TM" + booking.getId() + System.currentTimeMillis());
        payment.setTransactionCode("TXN-" + String.format("%08d", booking.getId()));
        payment.setPaymentStatus(PaymentStatus.PENDING_PAYMENT);
        payment.setExpireAt(booking.getExpireAt());
        payment.setNote(paymentOption == PaymentOption.DEPOSIT_30
                ? "Cọc 30% qua VNPAY — đang chờ VNPAY ghi nhận giao dịch"
                : "Thanh toán 100% qua VNPAY — đang chờ VNPAY ghi nhận giao dịch");
        paymentRepository.save(payment);

        room.setAvailableQuantity(room.getAvailableQuantity() - roomQuantity);
        roomRepository.save(room);

        if (booking.getAccommodation() != null) {
            booking.getAccommodation().getName();
            booking.getAccommodation().getCity();
            booking.getAccommodation().getThumbnailUrl();
        }
        if (booking.getRoom() != null) {
            booking.getRoom().getRoomName();
        }

        return booking;
    }

    private BookingVoucherResult resolveVouchersForBooking(Room room,
                                                           BigDecimal totalBeforeDiscount,
                                                           String voucherCode,
                                                           String partnerVoucherCode) {
        BigDecimal partnerCostBearerDiscount = BigDecimal.ZERO;
        BigDecimal adminCostBearerDiscount = BigDecimal.ZERO;
        String appliedSystemCode = null;
        String appliedPartnerCode = null;
        VoucherCostBearer costBearer = null;

        String cleanSystemCode = voucherCode != null ? voucherCode.trim().toUpperCase() : "";
        String cleanPartnerCode = partnerVoucherCode != null ? partnerVoucherCode.trim().toUpperCase() : "";
        if (!cleanSystemCode.isEmpty() && cleanSystemCode.equals(cleanPartnerCode)) {
            throw new IllegalArgumentException("Không thể áp dụng cùng một mã voucher hai lần.");
        }

        BigDecimal minVnpay = new BigDecimal("5000");
        BigDecimal maxDiscountAllowed = totalBeforeDiscount.subtract(minVnpay).max(BigDecimal.ZERO);
        BigDecimal remainingDiscountCap = maxDiscountAllowed;

        if (!cleanPartnerCode.isEmpty()) {
            Voucher partnerVoucher = voucherService.validateVoucher(cleanPartnerCode, totalBeforeDiscount, room);
            if (partnerVoucher != null) {
                if (partnerVoucher.getVoucherScope() == VoucherScope.USER_GLOBAL) {
                    throw new IllegalArgumentException("Mã '" + cleanPartnerCode + "' là TravelMate Voucher toàn hệ thống, vui lòng chọn ở mục TravelMate Voucher.");
                }
                BigDecimal pDiscount = voucherService.calculateDiscount(partnerVoucher, totalBeforeDiscount)
                        .min(remainingDiscountCap);
                remainingDiscountCap = remainingDiscountCap.subtract(pDiscount).max(BigDecimal.ZERO);
                appliedPartnerCode = partnerVoucher.getCode();
                if (partnerVoucher.getCostBearer() == VoucherCostBearer.PARTNER) {
                    partnerCostBearerDiscount = partnerCostBearerDiscount.add(pDiscount);
                } else {
                    adminCostBearerDiscount = adminCostBearerDiscount.add(pDiscount);
                }
                costBearer = partnerVoucher.getCostBearer();
            }
        }

        if (!cleanSystemCode.isEmpty()) {
            Voucher systemVoucher = voucherService.validateVoucher(cleanSystemCode, totalBeforeDiscount, room);
            if (systemVoucher != null) {
                if (appliedPartnerCode != null && systemVoucher.getVoucherScope() != VoucherScope.USER_GLOBAL) {
                    throw new IllegalArgumentException("Chỉ được áp dụng tối đa 1 voucher của nơi lưu trú cho mỗi lần đặt phòng.");
                }
                BigDecimal sDiscount = voucherService.calculateDiscount(systemVoucher, totalBeforeDiscount)
                        .min(remainingDiscountCap);
                appliedSystemCode = systemVoucher.getCode();
                if (systemVoucher.getCostBearer() == VoucherCostBearer.PARTNER) {
                    partnerCostBearerDiscount = partnerCostBearerDiscount.add(sDiscount);
                } else {
                    adminCostBearerDiscount = adminCostBearerDiscount.add(sDiscount);
                }
                if (costBearer == null) {
                    costBearer = systemVoucher.getCostBearer();
                } else if (partnerCostBearerDiscount.compareTo(BigDecimal.ZERO) > 0) {
                    costBearer = VoucherCostBearer.PARTNER;
                }
            }
        }

        BigDecimal discountAmount = partnerCostBearerDiscount.add(adminCostBearerDiscount);
        String appliedVoucherCode;
        if (appliedSystemCode != null && appliedPartnerCode != null) {
            String combined = appliedSystemCode + " + " + appliedPartnerCode;
            appliedVoucherCode = combined.length() > 50 ? combined.substring(0, 50) : combined;
        } else {
            appliedVoucherCode = appliedSystemCode != null ? appliedSystemCode : appliedPartnerCode;
        }
        return new BookingVoucherResult(partnerCostBearerDiscount, adminCostBearerDiscount,
                discountAmount, appliedVoucherCode, appliedSystemCode, appliedPartnerCode, costBearer);
    }

    private Booking executeWithRmiReservation(Room room,
                                              String unitLabel,
                                              LocalDate checkIn,
                                              LocalDate checkOut,
                                              int roomQuantity,
                                              String requesterKey,
                                              String bookingSource,
                                              java.util.function.Supplier<Booking> txWork) {
        if (rmiBookingClient == null || !rmiBookingClient.isEnabled() || transactionTemplate == null) {
            return txWork.get();
        }

        boolean outerTxActive = TransactionSynchronizationManager.isActualTransactionActive();
        Integer fallbackHint = outerTxActive ? computeAvailableInCurrentTx(room.getId(), checkIn, checkOut) : null;

        RoomReservationRequest rmiRequest = new RoomReservationRequest(
                room.getId(),
                room.getRoomName(),
                unitLabel,
                checkIn,
                checkOut,
                roomQuantity,
                requesterKey,
                bookingSource,
                fallbackHint,
                outerTxActive
        );

        RoomReservationResult rmiResult = rmiBookingClient.acquireReservation(rmiRequest);
        if (rmiResult.getOutcome() == RoomReservationOutcome.SOLD_OUT || !rmiResult.isAllowedToProceed()) {
            throw new RoomSoldOutException(rmiResult.getMessage());
        }

        boolean committed = false;
        String bookingCode = null;
        try {
            Booking created = transactionTemplate.execute(status -> txWork.get());
            committed = created != null;
            bookingCode = created != null ? created.getBookingCode() : null;
            return created;
        } finally {
            rmiBookingClient.releaseReservation(
                    new RoomReservationReleaseRequest(
                            rmiResult.getReservationToken(),
                            room.getId(),
                            committed,
                            bookingCode
                    )
            );
        }
    }

    private int computeAvailableInCurrentTx(Long roomId, LocalDate checkIn, LocalDate checkOut) {
        Room currentRoom = roomRepository.findById(roomId).orElse(null);
        if (currentRoom == null) {
            return 0;
        }
        List<BookingStatus> occupyStatuses = List.of(
                BookingStatus.PENDING_PAYMENT,
                BookingStatus.PENDING_ADMIN_APPROVAL,
                BookingStatus.CONFIRMED,
                BookingStatus.CHECKED_IN
        );
        int sumAllActive = bookingRepository.sumActiveQtyForRoom(roomId, occupyStatuses);
        int currentAvail = currentRoom.getAvailableQuantity() != null ? currentRoom.getAvailableQuantity() : 0;
        int totalRooms = currentAvail + sumAllActive;
        int occupiedInRange = bookingRepository.sumOverlappingQtyForRoom(roomId, checkIn, checkOut, occupyStatuses);
        return Math.max(0, totalRooms - occupiedInRange);
    }

    /**
     * Lấy danh sách booking của user, sắp xếp mới nhất trước.
     */
    public List<Booking> getBookingsByUser(User user) {
        return bookingRepository.findByUserOrderByCreatedAtDesc(user);
    }

    /**
     * Chuẩn bị dữ liệu đặt lại cho đơn đã hủy/no-show.
     * Luồng này không tạo booking mới ngay, chỉ đưa user về form đặt phòng với dữ liệu đã prefill.
     */
    @Transactional(readOnly = true)
    public RebookDraft prepareRebook(Long bookingId, User user) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn đặt phòng!"));

        if (booking.getUser() == null || booking.getUser().getId() == null
                || user == null || user.getId() == null
                || !booking.getUser().getId().equals(user.getId())) {
            throw new RuntimeException("Bạn không có quyền đặt lại đơn này!");
        }

        if (booking.getBookingStatus() != BookingStatus.CANCELLED
                && booking.getBookingStatus() != BookingStatus.NO_SHOW) {
            throw new RuntimeException("Chỉ có thể đặt lại từ đơn đã hủy hoặc no-show.");
        }

        Room room = booking.getRoom();
        Accommodation accommodation = booking.getAccommodation();
        if (room == null || accommodation == null) {
            throw new RuntimeException("Phòng/căn của đơn cũ không còn đủ thông tin để đặt lại.");
        }
        if (room.getAccommodation() == null
                || room.getAccommodation().getId() == null
                || accommodation.getId() == null
                || !room.getAccommodation().getId().equals(accommodation.getId())) {
            throw new RuntimeException("Phòng/căn của đơn cũ không còn khớp với nơi lưu trú.");
        }
        if (accommodation.getApprovalStatus() != ApprovalStatus.APPROVED) {
            throw new RuntimeException("Nơi lưu trú này hiện chưa mở bán trở lại.");
        }
        if (room.getApprovalStatus() != ApprovalStatus.APPROVED
                || !Boolean.TRUE.equals(room.getAvailableForBooking())) {
            throw new RuntimeException("Phòng/căn này hiện tạm ngừng mở bán. Vui lòng chọn phòng/căn khác.");
        }

        LocalDate checkIn = booking.getCheckIn();
        LocalDate checkOut = booking.getCheckOut();
        LocalDate today = LocalDate.now();
        if (checkIn == null || checkOut == null
                || checkIn.isBefore(today)
                || !checkOut.isAfter(checkIn)) {
            checkIn = today.plusDays(1);
            checkOut = today.plusDays(2);
        }

        int adults = clamp(booking.getAdults(), 1, 99, 1);
        int children = clamp(booking.getChildren(), 0, 99, 0);
        int rooms = clamp(booking.getRoomQuantity(), 1, 20, 1);

        return new RebookDraft(room.getId(), checkIn, checkOut, adults, children, rooms,
                buildRebookNotice(booking));
    }

    private int clamp(Integer value, int min, int max, int fallback) {
        int safe = value != null ? value : fallback;
        return Math.max(min, Math.min(max, safe));
    }

    private String buildRebookNotice(Booking booking) {
        String common = "Đây là đơn đặt mới độc lập; thanh toán và voucher của đơn cũ không được chuyển sang đơn mới.";
        if (booking.getBookingStatus() == BookingStatus.NO_SHOW) {
            return "Đang đặt lại từ đơn no-show. Khoản cọc của đơn cũ đã bị giữ theo chính sách và không chuyển sang đơn mới.";
        }
        if (booking.getPaymentStatus() == PaymentStatus.REFUND_PENDING) {
            return "Đang tạo đơn mới từ đơn đã hủy. Yêu cầu hoàn tiền của đơn cũ vẫn được xử lý riêng, không ảnh hưởng đơn mới.";
        }
        if (booking.getPaymentStatus() == PaymentStatus.DEPOSIT_FORFEITED
                || booking.getPaymentOption() == PaymentOption.DEPOSIT_30) {
            return "Đang tạo đơn mới từ đơn đã hủy. Khoản cọc của đơn cũ không được chuyển sang đơn mới.";
        }
        return common;
    }

    /**
     * Hủy đặt phòng — chỉ user sở hữu booking mới được hủy.
     *
     * Rule:
     *   - FULL_PAYMENT da thanh toan: cho hoan 70%, giu 30% phi huy.
     *   - DEPOSIT_30 da thanh toan: mat toan bo tien coc, khong hoan.
     *   - Don chua thanh toan: huy truc tiep, khong phat sinh hoan tien.
     *   - Moi truong hop huy truoc check-in deu mo lai quota.
     */
    @Transactional
    public Booking cancelBooking(Long bookingId, User user) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn đặt phòng!"));

        if (!booking.getUser().getId().equals(user.getId())) {
            throw new RuntimeException("Bạn không có quyền hủy đơn này!");
        }
        if (booking.getTripOrder() != null) {
            throw new IllegalArgumentException(
                    "Phòng này nằm trong đơn tổng hợp " + booking.getTripOrder().getTripCode()
                            + ". Vui lòng thực hiện hủy toàn bộ đơn Tour/Combo để đảm bảo đồng bộ.");
        }
        // Chặn hủy booking sau khi đã check-in (khách đang lưu trú)
        if (booking.getBookingStatus() == BookingStatus.CHECKED_IN) {
            throw new RuntimeException("Không thể hủy đơn khi khách đã check-in và đang lưu trú! Vui lòng liên hệ cơ sở lưu trú.");
        }
        if (booking.getBookingStatus() == BookingStatus.COMPLETED) {
            throw new RuntimeException("Đơn đã hoàn tất, không thể hủy!");
        }
        if (booking.getBookingStatus() != BookingStatus.PENDING_ADMIN_APPROVAL
                && booking.getBookingStatus() != BookingStatus.PENDING_PAYMENT
                && booking.getBookingStatus() != BookingStatus.CONFIRMED) {
            throw new RuntimeException("Chỉ có thể hủy đơn đang chờ thanh toán, cần đối soát, hoặc đã thanh toán (chưa check-in)!");
        }

        Payment payment = paymentRepository.findByBooking(booking).orElse(null);
        boolean exceptionalReview = booking.getPaymentStatus() == PaymentStatus.PENDING_ADMIN_APPROVAL;
        boolean alreadyPaid = booking.getPaymentStatus() == PaymentStatus.APPROVED
                || exceptionalReview
                || booking.getPaymentStatus() == PaymentStatus.DEPOSIT_FORFEITED
                || booking.getBookingStatus() == BookingStatus.CONFIRMED
                || (payment != null && (payment.getPaymentStatus() == PaymentStatus.APPROVED
                        || payment.getPaymentStatus() == PaymentStatus.PENDING_ADMIN_APPROVAL
                        || payment.getPaymentStatus() == PaymentStatus.DEPOSIT_FORFEITED));

        // A1: Trả lại số phòng trống
        Room room = booking.getRoom();
        room.setAvailableQuantity(room.getAvailableQuantity() + booking.getRoomQuantity());
        roomRepository.save(room);

        booking.setBookingStatus(BookingStatus.CANCELLED);

        if (alreadyPaid && booking.getPaymentOption() == PaymentOption.DEPOSIT_30
                && !exceptionalReview) {
            booking.setPaymentStatus(PaymentStatus.DEPOSIT_FORFEITED);
            booking.setRefundAmount(BigDecimal.ZERO);
            booking.setCancellationFee(zeroIfNull(booking.getPaidAmount()));
            captureFinancialSnapshot(booking, true);
            appendNote(booking, "Khach huy sau khi da coc; toan bo tien coc bi giu theo chinh sach.");
            if (payment != null) {
                payment.setPaymentStatus(PaymentStatus.DEPOSIT_FORFEITED);
                payment.setNote("Khach huy sau khi da coc 30%; khong hoan tien coc theo chinh sach.");
                payment.setApprovedAt(LocalDateTime.now());
                paymentRepository.save(payment);
            }
        } else if (alreadyPaid) {
            booking.setPaymentStatus(PaymentStatus.REFUND_PENDING);
            if (booking.getPaymentOption() == PaymentOption.FULL_PAYMENT && !exceptionalReview) {
                BigDecimal paid = zeroIfNull(booking.getPaidAmount());
                booking.setRefundAmount(paid.multiply(new BigDecimal("0.70")).setScale(0, RoundingMode.HALF_UP));
                booking.setCancellationFee(paid.subtract(booking.getRefundAmount()));
                appendNote(booking, "Khach huy don thanh toan 100%; ghi nhan yeu cau hoan 70% va giu 30% phi huy.");
            } else {
                booking.setRefundAmount(zeroIfNull(booking.getPaidAmount()));
                booking.setCancellationFee(BigDecimal.ZERO);
            }
            if (payment != null) {
                payment.setPaymentStatus(PaymentStatus.REFUND_PENDING);
                payment.setNote("User huy sau khi da thanh toan qua VNPAY - TravelMate can xu ly hoan tien theo chinh sach.");
                paymentRepository.save(payment);
            }
        } else {
            // Chưa thanh toán qua VNPAY (PENDING_PAYMENT) → hủy thẳng
            booking.setPaymentStatus(PaymentStatus.CANCELLED);
            booking.setRefundAmount(BigDecimal.ZERO);
            booking.setCancellationFee(BigDecimal.ZERO);
            if (payment != null) {
                payment.setPaymentStatus(PaymentStatus.CANCELLED);
                payment.setNote("User hủy khi chưa hoàn tất thanh toán VNPAY.");
                paymentRepository.save(payment);
            }
        }

        return bookingRepository.save(booking);
    }

    // ─── Admin methods ──────────────────────────────────────────────────────

    /** Lấy tất cả booking (dùng cho admin), mới nhất trước — dùng JOIN FETCH để tránh NPE và N+1. */
    public List<Booking> getAllBookingsForAdmin() {
        return bookingRepository.findAllForAdminPage();
    }

    /**
     * Admin duyệt booking.
     * BookingStatus → CONFIRMED, PaymentStatus → APPROVED.
     */
    @Transactional
    public Booking approveBookingByAdmin(Long bookingId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn đặt phòng!"));
        if (booking.getBookingStatus() != BookingStatus.PENDING_ADMIN_APPROVAL) {
            throw new RuntimeException("Chỉ có thể duyệt đơn đang chờ duyệt!");
        }

        booking.setBookingStatus(BookingStatus.CONFIRMED);
        booking.setPaymentStatus(PaymentStatus.APPROVED);

        // TravelMate đã ghi nhận thanh toán, hệ thống tự giữ phòng/căn cho khách.
        if (booking.getAccommodation() != null && booking.getAccommodation().getOwner() != null) {
            booking.setPartnerStatus(PartnerBookingStatus.PARTNER_CONFIRMED);
        }

        bookingRepository.save(booking);

        paymentRepository.findByBooking(booking).ifPresent(payment -> {
            payment.setPaymentStatus(PaymentStatus.APPROVED);
            payment.setApprovedAt(LocalDateTime.now()); // ghi lại thời điểm TravelMate ghi nhận
            paymentRepository.save(payment);
        });

        // Gửi notification xác nhận cho user sau khi TravelMate ghi nhận
        notificationService.createBookingConfirmed(
                booking.getUser(),
                booking.getBookingCode(),
                booking.getAccommodation());

        return booking;
    }

    /**
     * Admin từ chối booking (có lý do).
     * BookingStatus → CANCELLED, PaymentStatus → REJECTED.
     * Trả lại availableQuantity cho room.
     */
    @Transactional
    public Booking rejectBookingByAdmin(Long bookingId) {
        return rejectBookingByAdmin(bookingId, null);
    }

    @Transactional
    public Booking rejectBookingByAdmin(Long bookingId, String rejectReason) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn đặt phòng!"));
        if (booking.getBookingStatus() != BookingStatus.PENDING_ADMIN_APPROVAL) {
            throw new RuntimeException("Chỉ có thể từ chối đơn đang chờ duyệt!");
        }

        // Booking ở PENDING_ADMIN_APPROVAL nghĩa là user đã thanh toán/cọc qua VNPAY thành công.
        // Admin từ chối → cần hoàn tiền, không phải REJECTED "không thu phí".
        booking.setBookingStatus(BookingStatus.CANCELLED);
        booking.setPaymentStatus(PaymentStatus.REFUND_PENDING);
        String baseNote = (rejectReason != null && !rejectReason.isBlank())
                ? "Admin từ chối: " + rejectReason.trim()
                : "Admin từ chối xác nhận đơn đặt phòng.";
        booking.setNote(baseNote + " — Đã ghi nhận yêu cầu hoàn tiền, chờ Admin xử lý ngoài hệ thống.");
        bookingRepository.save(booking);

        paymentRepository.findByBooking(booking).ifPresent(payment -> {
            payment.setPaymentStatus(PaymentStatus.REFUND_PENDING);
            payment.setNote("Admin từ chối xác nhận thanh toán — chờ xử lý hoàn tiền ngoài hệ thống.");
            paymentRepository.save(payment);
        });

        // Trả lại số phòng trống
        Room room = booking.getRoom();
        room.setAvailableQuantity(room.getAvailableQuantity() + booking.getRoomQuantity());
        roomRepository.save(room);

        return booking;
    }

    /** Tìm booking theo ID (dùng cho admin detail page) */
    public Booking findById(Long id) {
        return bookingRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn đặt phòng #" + id));
    }

    /**
     * Admin hủy booking đang giữ phòng tạm vì khách chưa hoàn tất thanh toán VNPAY.
     * Dùng khi cần xử lý thủ công phiên thanh toán hết hạn.
     */
    @Transactional
    public Booking expirePendingPaymentByAdmin(Long bookingId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn đặt phòng!"));

        if (booking.getBookingStatus() != BookingStatus.PENDING_PAYMENT) {
            throw new RuntimeException("Chỉ có thể hủy giữ phòng với đơn đang chờ khách thanh toán VNPAY!");
        }

        booking.setBookingStatus(BookingStatus.CANCELLED);
        booking.setPaymentStatus(PaymentStatus.EXPIRED);
        booking.setExpireAt(null);
        booking.setNote("Admin hủy giữ phòng tạm: khách chưa hoàn tất thanh toán VNPAY trong thời gian cho phép.");

        paymentRepository.findByBooking(booking).ifPresent(payment -> {
            if (payment.getPaymentStatus() == PaymentStatus.PENDING_PAYMENT) {
                payment.setPaymentStatus(PaymentStatus.EXPIRED);
                payment.setExpireAt(null);
                payment.setNote("Admin hủy giữ phòng tạm do phiên thanh toán VNPAY hết hạn.");
                paymentRepository.save(payment);
            }
        });

        Room room = booking.getRoom();
        if (room != null) {
            int currentAvailable = room.getAvailableQuantity() != null ? room.getAvailableQuantity() : 0;
            int quantityToRestore = booking.getRoomQuantity() != null ? booking.getRoomQuantity() : 1;
            room.setAvailableQuantity(currentAvailable + quantityToRestore);
            roomRepository.save(room);
        }

        return bookingRepository.save(booking);
    }

    /**
     * [ADMIN OVERRIDE] Admin ghi đè check-in — dùng khi Partner không thao tác được hoặc can thiệp khẩn.
     *
     * Thao tác check-in bình thường nên do PARTNER thực hiện (checkInByPartner).
     * Admin override chỉ dùng khi có sự cố hoặc tranh chấp.
     *
     * Chỉ áp dụng với booking đang CONFIRMED và paymentStatus = APPROVED.
     */
    @Transactional
    public Booking checkInBookingByAdmin(Long bookingId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn đặt phòng!"));

        if (booking.getBookingStatus() != BookingStatus.CONFIRMED) {
            throw new RuntimeException(
                "Chỉ có thể check-in đơn đang CONFIRMED! " +
                "Hiện tại: " + booking.getBookingStatus().name()
            );
        }
        if (booking.getPaymentStatus() != PaymentStatus.APPROVED
                && booking.getPaymentStatus() != PaymentStatus.NOT_REQUIRED) {
            throw new RuntimeException("Chỉ check-in được khi thanh toán đã được xác nhận!");
        }
        if (booking.getPartnerStatus() == PartnerBookingStatus.PARTNER_CANCELLED) {
            throw new RuntimeException(
                "❌ Đối tác đã báo không thể tiếp nhận khách! Vui lòng xử lý hủy đơn trước khi check-in.");
        }

        booking.setBookingStatus(BookingStatus.CHECKED_IN);
        appendNote(booking, "[Admin Override] Check-in được ghi đè bởi Admin.");
        return bookingRepository.save(booking);
    }

    /**
     * Admin đánh dấu booking hoàn tất sau khi khách checkout.
     * Áp dụng với booking đang CONFIRMED hoặc CHECKED_IN.
     *
     * Khi hoàn tất:
     *   - BookingStatus → COMPLETED
     *   - room.availableQuantity += booking.roomQuantity  (mở lại phòng cho khách khác)
     *   - Tránh cộng phòng nhiều lần: guard check status trước khi xử lý
     */
    @Transactional
    public Booking completeBookingByAdmin(Long bookingId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn đặt phòng!"));

        if (booking.getBookingStatus() != BookingStatus.CHECKED_IN) {
            throw new RuntimeException(
                "Chỉ có thể hoàn tất đơn đang CHECKED_IN! " +
                "Hiện tại: " + booking.getBookingStatus().name()
            );
        }

        // Mở lại phòng khi khách đã checkout — tránh cộng 2 lần nhờ guard status ở trên
        Room room = booking.getRoom();
        room.setAvailableQuantity(room.getAvailableQuantity() + booking.getRoomQuantity());
        roomRepository.save(room);

        booking.setBookingStatus(BookingStatus.COMPLETED);
        appendNote(booking, "[Admin Override] Khách đã checkout. Đơn đặt phòng hoàn tất. Phòng đã được mở lại.");
        Booking saved = bookingRepository.save(booking);

        // Chỉ tạo review reminder cho booking ONLINE/TOUR/COMBO của USER thực sự
        if ((saved.getBookingSource() == null || saved.getBookingSource().isPlatformOnline())
                && saved.getUser() != null
                && saved.getUser().getRole() == User.Role.USER) {
            notificationService.createReviewReminder(saved.getUser(), saved.getAccommodation(), saved.getId());
        }
        return saved;
    }

    // ─── FIX 6: Admin mô phỏng no-show / quá hạn check-in ──────────────────

    /**
     * Admin đánh dấu khách không đến (mô phỏng no-show/quá hạn check-in).
     *
     * Chỉ áp dụng với booking đang CONFIRMED (đã được ghi nhận).
     *
     * Nghiệp vụ theo paymentOption:
     *
     * --- DEPOSIT_30 (cọc 30%) ---
     *   Khách không đến → mất toàn bộ cọc.
     *   BookingStatus  → NO_SHOW
     *   PaymentStatus  → DEPOSIT_FORFEITED
     *   Note: "Khách không đến check-in, cọc 30% bị giữ lại."
     *   Phòng được mở lại (trả availableQuantity).
     *
     * --- FULL_PAYMENT (100%) ---
     *   Không xử lý no-show tự động trong demo.
     *   Đây là case chính sách/refund phức tạp, Admin phải xử lý riêng thay vì
     *   chuyển sang CHECKED_IN giả.
     */
    @Transactional
    public Booking markNoShow(Long bookingId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn đặt phòng!"));

        // Chỉ cho phép no-show với booking đã được ghi nhận (CONFIRMED)
        if (booking.getBookingStatus() != BookingStatus.CONFIRMED) {
            throw new RuntimeException(
                "Chỉ có thể đánh dấu no-show với đơn đã được duyệt (CONFIRMED)! " +
                "Đơn hiện tại: " + booking.getBookingStatus().name()
            );
        }

        if (booking.getPaymentOption() != PaymentOption.DEPOSIT_30) {
            throw new RuntimeException(
                "No-show tự động chỉ áp dụng cho đơn cọc 30%. " +
                "Đơn thanh toán 100% cần Admin xử lý theo chính sách hoàn tiền/giữ phí riêng, " +
                "không chuyển thành check-in giả."
            );
        }
        ensureCheckInDateReached(booking, "đánh dấu no-show");

        // === Case: Cọc 30% — khách mất cọc ===
        booking.setBookingStatus(BookingStatus.NO_SHOW);
        booking.setPaymentStatus(PaymentStatus.DEPOSIT_FORFEITED);
        booking.setNote("Khách không đến check-in. Cọc 30% bị giữ lại theo chính sách.");
        booking.setRefundAmount(BigDecimal.ZERO);
        booking.setCancellationFee(zeroIfNull(booking.getPaidAmount()));
        captureFinancialSnapshot(booking, true);

        // Cập nhật payment entity → DEPOSIT_FORFEITED
        paymentRepository.findByBooking(booking).ifPresent(payment -> {
            payment.setPaymentStatus(PaymentStatus.DEPOSIT_FORFEITED);
            payment.setNote("Cọc 30% bị giữ lại do khách không đến check-in.");
            payment.setApprovedAt(java.time.LocalDateTime.now());
            paymentRepository.save(payment);
        });

        // Mở lại phòng cho khách khác đặt
        Room room = booking.getRoom();
        room.setAvailableQuantity(room.getAvailableQuantity() + booking.getRoomQuantity());
        roomRepository.save(room);

        return bookingRepository.save(booking);
    }

    // ─── Partner methods ─────────────────────────────────────────────────────

    /**
     * Lấy booking thuộc accommodation do partner sở hữu.
     *
     * Business rule:
     *   - Ownership: chỉ booking của accommodation có owner = partner
     *   - Status filter: KHÔNG hiển thị PENDING_ADMIN_APPROVAL
     *   - Đối tác chỉ thấy booking SAU KHI hệ thống ghi nhận thanh toán hoặc Admin xử lý ngoại lệ
     *
     * Trạng thái partner được thấy:
     *   - CONFIRMED:  VNPAY đã xác nhận hoặc Admin đã xử lý ngoại lệ
     *   - CHECKED_IN:  khách đã check-in
     *   - COMPLETED:   đã hoàn tất
     *   - NO_SHOW:     khách không đến (mất cọc)
     */
    public List<Booking> getBookingsForPartner(User partner) {
        List<BookingStatus> visibleStatuses = List.of(
                BookingStatus.CONFIRMED,
                BookingStatus.CHECKED_IN,
                BookingStatus.COMPLETED,
                BookingStatus.NO_SHOW
        );
        return bookingRepository
                .findByAccommodationOwnerAndBookingStatusInOrderByCreatedAtDesc(partner, visibleStatuses)
                .stream()
                .filter(booking -> isPartnerManagedAccommodation(booking.getAccommodation(), partner))
                .toList();
    }

    // ─── Admin Dashboard methods ─────────────────────────────────────────────

    /** Đếm booking theo trạng thái */
    public long countByStatus(BookingStatus status) {
        return bookingRepository.countByBookingStatus(status);
    }

    /** Đếm tổng accommodation đã duyệt */
    public long countApprovedAccommodations() {
        return accommodationRepository.countByApprovalStatus(ApprovalStatus.APPROVED);
    }

    /** Tính tổng phòng trống (đơn giản: sum availableQuantity) */
    public int countTotalAvailableRooms() {
        return roomRepository.findAll().stream()
                .mapToInt(Room::getAvailableQuantity)
                .sum();
    }

    /**
     * Tính tổng doanh thu từ payment đã xác nhận.
     *
     * Tính cả:
     *   - APPROVED: thanh toán đã được ghi nhận
     *   - DEPOSIT_FORFEITED: tiền cọc bị giữ lại do no-show
     *
     * Không tính: PENDING_ADMIN_APPROVAL, REJECTED, CANCELLED, SUBMITTED
     */
    public BigDecimal calculateApprovedRevenue() {
        List<PaymentStatus> revenueStatuses = List.of(
                PaymentStatus.APPROVED,
                PaymentStatus.DEPOSIT_FORFEITED
        );
        return paymentRepository.findByPaymentStatusIn(revenueStatuses).stream()
                .filter(payment -> payment.getBooking() != null
                        && (payment.getBooking().getBookingSource() == null
                        || payment.getBooking().getBookingSource().isPlatformOnline()))
                .map(Payment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // ─── Legacy hold recovery ────────────────────────────────────────────────

    /**
     * Luồng dự phòng cho dữ liệu cũ/ngoại lệ còn ở trạng thái cần kiểm tra giữ phòng.
     * Luồng chính sau thanh toán VNPAY hiện tự chuyển thẳng sang PARTNER_CONFIRMED.
     *
     * Rule:
     *   1. Booking phải tồn tại
     *   2. Booking phải thuộc accommodation owner = partner
     *   3. BookingStatus phải là CONFIRMED
     *   4. partnerStatus phải là PENDING_PARTNER_CONFIRMATION hoặc null
     *   5. Không cho đối tác xác nhận booking của đối tác khác
     *   6. Không cho xác nhận booking PENDING_ADMIN_APPROVAL/CANCELLED/NO_SHOW/COMPLETED
     */
    @Transactional
    public Booking confirmBookingHoldByPartner(Long bookingId, User partner) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn đặt phòng!"));

        validatePartnerOwnership(booking, partner);

        // Rule 3: BookingStatus phải là CONFIRMED
        if (booking.getBookingStatus() != BookingStatus.CONFIRMED) {
            throw new RuntimeException(
                    "Chỉ xác nhận được đơn đã TravelMate/VNPAY ghi nhận (CONFIRMED)! " +
                    "Hiện tại: " + booking.getBookingStatus().name());
        }

        // Rule 3b: PaymentStatus phải là APPROVED — đảm bảo khoản thanh toán đã được ghi nhận
        if (booking.getPaymentStatus() != PaymentStatus.APPROVED) {
            throw new RuntimeException("Chỉ giữ phòng/căn khi thanh toán đã được TravelMate/VNPAY ghi nhận (APPROVED)!");
        }

        // Rule 4: partnerStatus phải là trạng thái legacy cần kiểm tra hoặc null
        if (booking.getPartnerStatus() != null &&
                booking.getPartnerStatus() != PartnerBookingStatus.PENDING_PARTNER_CONFIRMATION) {
            throw new RuntimeException("Đơn này đã được giữ phòng hoặc không ở trạng thái cần kiểm tra!");
        }

        // Giữ phòng/căn cho trạng thái legacy/ngoại lệ
        booking.setPartnerStatus(PartnerBookingStatus.PARTNER_CONFIRMED);

        // Ghi note
        String currentNote = booking.getNote();
        String partnerNote = "TravelMate đã giữ phòng/căn cho khách.";
        booking.setNote(currentNote != null && !currentNote.isEmpty()
                ? currentNote + " | " + partnerNote
                : partnerNote);

        return bookingRepository.save(booking);
    }

    /**
     * Partner check-in khi khách đến nhận phòng.
     *
     * Rule:
     *   - Booking phải thuộc accommodation.owner = partner
     *   - BookingStatus phải là CONFIRMED
     *   - PaymentStatus phải là APPROVED
     *   - partnerStatus phải là PARTNER_CONFIRMED
     */
    @Transactional
    public Booking checkInByPartner(Long bookingId, User partner) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn đặt phòng!"));

        validatePartnerOwnership(booking, partner);

        if (booking.getBookingStatus() != BookingStatus.CONFIRMED) {
            throw new RuntimeException(
                    "Chỉ có thể check-in đơn đang CONFIRMED! Hiện tại: " + booking.getBookingStatus().name());
        }
        // Cho phép APPROVED (online booking) và NOT_REQUIRED (direct booking — thu tại cơ sở)
        if (booking.getPaymentStatus() != PaymentStatus.APPROVED
                && booking.getPaymentStatus() != PaymentStatus.NOT_REQUIRED) {
            throw new RuntimeException("Chỉ check-in được khi thanh toán đã được xác nhận!");
        }
        if (booking.getPartnerStatus() != PartnerBookingStatus.PARTNER_CONFIRMED) {
            throw new RuntimeException("Cần giữ phòng/căn trước khi thực hiện check-in!");
        }
        ensureCheckInDateReached(booking, "check-in cho khách");
        if (requiresRemainingPaymentConfirmation(booking)
                && booking.getRemainingPaymentStatus() != RemainingPaymentStatus.PAID_AT_PROPERTY) {
            throw new RuntimeException(
                    "Đơn cọc 30% phải xác nhận đã thu đủ 70% còn lại tại cơ sở trước khi check-in!");
        }

        booking.setBookingStatus(BookingStatus.CHECKED_IN);
        String checkinNote = "[Đối tác] Khách đã đến check-in. Thời gian "
                + java.time.LocalDateTime.now().format(
                    java.time.format.DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy"));
        appendNote(booking, checkinNote);
        return bookingRepository.save(booking);
    }

    /**
     * Partner check-in kèm xác nhận thu 70% cùng lúc (cho DEPOSIT_30).
     */
    @Transactional
    public Booking checkInWithRemainingConfirmByPartner(Long bookingId, User partner,
                                                         boolean remainingConfirmed, String remainingNote) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn đặt phòng!"));
        validatePartnerOwnership(booking, partner);

        boolean remainingCollectionRequired = requiresRemainingPaymentConfirmation(booking)
                && booking.getRemainingPaymentStatus() != RemainingPaymentStatus.PAID_AT_PROPERTY;
        if (remainingCollectionRequired && !remainingConfirmed) {
            throw new RuntimeException(
                    "Đơn cọc 30%: Vui lòng xác nhận đã thu đủ 70% còn lại tại cơ sở trước khi check-in cho khách.");
        }
        if (remainingCollectionRequired && remainingConfirmed) {
            booking.setRemainingPaymentStatus(RemainingPaymentStatus.PAID_AT_PROPERTY);
            booking.setRemainingPaidAt(LocalDateTime.now());
            booking.setRemainingPaymentNote(remainingNote);
            String noteText = "[Đối tác] Đã thu đủ khoản còn lại tại cơ sở lúc check-in.";
            if (remainingNote != null && !remainingNote.isBlank()) noteText += " (" + remainingNote.trim() + ")";
            appendNote(booking, noteText);
            bookingRepository.save(booking);
        }
        return checkInByPartner(bookingId, partner);
    }

    /**
     * Partner báo no-show khi khách không đến.
     *
     * Rule:
     *   - Booking phải thuộc accommodation.owner = partner
     *   - BookingStatus phải là CONFIRMED
     *   - partnerStatus phải là PARTNER_CONFIRMED
     *
     * Nghiệp vụ DEPOSIT_30: khách mất cọc, mở lại phòng.
     * Nghiệp vụ FULL_PAYMENT: xử lý check-in theo chính sách.
     */
    @Transactional
    public Booking markNoShowByPartner(Long bookingId, User partner) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn đặt phòng!"));

        validatePartnerOwnership(booking, partner);

        if (booking.getBookingStatus() != BookingStatus.CONFIRMED) {
            throw new RuntimeException(
                    "Chỉ báo no-show được khi booking đang CONFIRMED! Hiện tại: " + booking.getBookingStatus().name());
        }
        if (booking.getPartnerStatus() != PartnerBookingStatus.PARTNER_CONFIRMED) {
            throw new RuntimeException("Cần giữ phòng/căn trước khi báo no-show!");
        }
        // Guard: chỉ báo no-show cho booking ONLINE (có thanh toán qua TravelMate)
        if (booking.getBookingSource() == BookingSource.DIRECT
                || booking.getBookingSource() == BookingSource.MANUAL_BLOCK) {
            throw new RuntimeException("⚠️ Không thể báo no-show cho booking trực tiếp (DIRECT) hoặc lịch chặn bán nội bộ (MANUAL_BLOCK)! Chức năng này chỉ dành cho booking online qua TravelMate.");
        }

        if (booking.getPaymentOption() != PaymentOption.DEPOSIT_30) {
            throw new RuntimeException(
                "⚠️ No-show & mở lại quota chỉ áp dụng cho đơn cọc 30% (DEPOSIT_30). " +
                "Với đơn đã thanh toán 100%, TravelMate xử lý theo chính sách hoàn trả.");
        }
        ensureCheckInDateReached(booking, "báo no-show");

        booking.setBookingStatus(BookingStatus.NO_SHOW);
        booking.setPaymentStatus(PaymentStatus.DEPOSIT_FORFEITED);
        booking.setRefundAmount(BigDecimal.ZERO);
        booking.setCancellationFee(zeroIfNull(booking.getPaidAmount()));
        captureFinancialSnapshot(booking, true);
        appendNote(booking, "[Đối tác] Khách không đến check-in. Cọc 30% bị giữ lại theo chính sách.");

        paymentRepository.findByBooking(booking).ifPresent(payment -> {
            payment.setPaymentStatus(PaymentStatus.DEPOSIT_FORFEITED);
            payment.setNote("Cọc 30% bị giữ lại do khách không đến check-in (đối tác xác nhận no-show).");
            payment.setApprovedAt(java.time.LocalDateTime.now());
            paymentRepository.save(payment);
        });

        Room room = booking.getRoom();
        room.setAvailableQuantity(room.getAvailableQuantity() + booking.getRoomQuantity());
        roomRepository.save(room);

        return bookingRepository.save(booking);
    }

    /**
     * Partner check-out / hoàn tất khi khách trả phòng.
     *
     * Rule:
     *   - Booking phải thuộc accommodation.owner = partner
     *   - BookingStatus phải là CHECKED_IN
     *   - partnerStatus phải là PARTNER_CONFIRMED
     *   - Mở lại phòng (restore availableQuantity) sau checkout
     */
    @Transactional
    public Booking markCompletedByPartner(Long bookingId, User partner) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn đặt phòng!"));

        validatePartnerOwnership(booking, partner);

        if (booking.getBookingStatus() != BookingStatus.CHECKED_IN) {
            throw new RuntimeException(
                    "Chỉ check-out được đơn đang CHECKED_IN! Hiện tại: " + booking.getBookingStatus().name());
        }
        if (booking.getPartnerStatus() != PartnerBookingStatus.PARTNER_CONFIRMED) {
            throw new RuntimeException("Đơn chưa được giữ phòng/căn!");
        }

        // Chặn check-out nếu đơn cọc 30% chưa xác nhận thu phần còn lại tại cơ sở (trừ phòng đã bao gồm trong giá Tour)
        if (!Boolean.TRUE.equals(booking.getStayIncludedInTourPrice())
                && (booking.getBookingSource() == null || booking.getBookingSource().isPlatformOnline())
                && booking.getPaymentOption() == PaymentOption.DEPOSIT_30
                && booking.getRemainingPaymentStatus() != RemainingPaymentStatus.PAID_AT_PROPERTY) {
            throw new RuntimeException(
                "⚠️ Đơn cọc 30% — vui lòng xác nhận đã thu đủ 70% còn lại tại cơ sở trước khi check-out!"
                + " Nhấn 'Xác nhận thu phần còn lại' để tiếp tục.");
        }

        // Mở lại phòng sau khi khách trả phòng
        Room room = booking.getRoom();
        room.setAvailableQuantity(room.getAvailableQuantity() + booking.getRoomQuantity());
        roomRepository.save(room);

        booking.setBookingStatus(BookingStatus.COMPLETED);
        booking.setPartnerStatus(PartnerBookingStatus.PARTNER_COMPLETED);
        appendNote(booking, "[Đối tác] Khách đã check-out. Hoàn tất lúc "
                + java.time.LocalDateTime.now().format(
                    java.time.format.DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy")));

        Booking saved = bookingRepository.save(booking);
        if (saved != null && saved.getTripOrder() != null && saved.getTripOrder().getId() != null && tripBookingService != null) {
            tripBookingService.syncTripOrderCompletionIfAllStaysDone(saved.getTripOrder().getId());
        }
        // Chỉ tạo review reminder cho booking ONLINE/TOUR/COMBO của USER thực sự
        if ((saved.getBookingSource() == null || saved.getBookingSource().isPlatformOnline())
                && saved.getUser() != null
                && saved.getUser().getRole() == User.Role.USER) {
            notificationService.createReviewReminder(saved.getUser(), saved.getAccommodation(), saved.getId());
        }
        return saved;
    }

    /**
     * Partner hủy booking phía partner.
     *
     * Rule:
     *   - Booking phải thuộc accommodation.owner = partner
     *   - BookingStatus phải là CONFIRMED (chưa check-in)
     *   - Không cho hủy nếu đã CHECKED_IN/COMPLETED/NO_SHOW
     *
     * Lưu ý: hủy phía partner KHÔNG thay đổi bookingStatus (admin quản lý).
     * Chỉ set partnerStatus = PARTNER_CANCELLED để admin biết đối tác từ chối.
     */
    @Transactional
    public Booking cancelByPartner(Long bookingId, User partner) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn đặt phòng!"));

        // Ownership check
        validatePartnerOwnership(booking, partner);

        // Chỉ cho hủy khi booking đang CONFIRMED
        if (booking.getBookingStatus() != BookingStatus.CONFIRMED) {
            throw new RuntimeException(
                    "Chỉ hủy được đơn đang CONFIRMED! " +
                    "Hiện tại: " + booking.getBookingStatus().name());
        }

        booking.setPartnerStatus(PartnerBookingStatus.PARTNER_CANCELLED);
        if (booking.getTripOrder() != null) {
            appendNote(booking, "[Đối tác] Hủy xác nhận chặng lưu trú thuộc đơn tổng "
                    + booking.getTripOrder().getTripCode()
                    + ". Admin cần điều phối lại phòng hoặc xử lý đơn tổng.");
            return bookingRepository.save(booking);
        }
        appendNote(booking, "⚠️ Đối tác đã hủy xác nhận. Admin cần xem xét.");

        return bookingRepository.save(booking);
    }

    // ─── Direct Booking & Block Room (Partner) ───────────────────────────────

    /**
     * Partner tạo booking trực tiếp cho khách đến tại cơ sở (có điều phối tranh chấp RMI).
     *
     * Nghiệp vụ:
     *   - Booking source = DIRECT
     *   - Không tạo payment (tiền thu trực tiếp tại cơ sở)
     *   - Không tính commission, không đưa vào settlement
     *   - Ảnh hưởng availability quota TravelMate (giảm phòng trống)
     *   - Trạng thái: CONFIRMED ngay lập tức (partner đã xác nhận)
     */
    public Booking createDirectBooking(User partner, Room room, Accommodation accommodation,
                                       String customerName, String customerPhone, String customerEmail,
                                       LocalDate checkIn, LocalDate checkOut,
                                       int adults, int children, int roomQuantity,
                                       String note) {
        return createDirectBooking(partner, room, accommodation, customerName, customerPhone, customerEmail,
                checkIn, checkOut, adults, children, roomQuantity, note, null, 0);
    }

    public Booking createDirectBooking(User partner, Room room, Accommodation accommodation,
                                       String customerName, String customerPhone, String customerEmail,
                                       LocalDate checkIn, LocalDate checkOut,
                                       int adults, int children, int roomQuantity,
                                       String note, List<Integer> childrenAges, Integer extraBedCount) {
        validatePartnerCanManageAccommodation(accommodation, partner);
        if (room == null || room.getId() == null) {
            throw new RuntimeException("Phòng/căn không tồn tại!");
        }
        if (Hibernate.isInitialized(room) && Hibernate.isInitialized(room.getAccommodation())) {
            if (room.getAccommodation() == null || !room.getAccommodation().getId().equals(accommodation.getId())) {
                throw new RuntimeException("Phòng/căn này không thuộc cơ sở đã chọn!");
            }
        }
        if (accommodation.getApprovalStatus() != ApprovalStatus.APPROVED) {
            throw new RuntimeException("Cơ sở chưa được Admin duyệt!");
        }
        if (room.getApprovalStatus() != ApprovalStatus.APPROVED) {
            throw new RuntimeException("Phòng/căn chưa được Admin duyệt!");
        }
        if (checkIn == null || checkOut == null || !checkOut.isAfter(checkIn)) {
            throw new RuntimeException("Ngày trả phải sau ngày nhận!");
        }
        if (roomQuantity < 1) {
            throw new RuntimeException("Số lượng đặt phải ít nhất là 1!");
        }
        if (adults < 1) {
            throw new RuntimeException("Số người lớn phải ít nhất là 1!");
        }
        if (children < 0) {
            throw new RuntimeException("Số trẻ em không được âm!");
        }
        PricingPolicyValidator.validatePassengerCounts(adults, children, childrenAges, false);
        int safeExtraBeds = extraBedCount != null ? Math.max(0, extraBedCount) : 0;
        AccommodationPriceResult prePrice = pricingService().evaluateStay(
                room, checkIn, checkOut, adults, children, childrenAges, roomQuantity,
                safeExtraBeds, null, BigDecimal.ZERO, false);
        if (!prePrice.bookable()) {
            throw new RuntimeException("⚠️ " + prePrice.rejectionReason());
        }

        String requesterKey = partner != null && partner.getEmail() != null ? partner.getEmail() : "partner";
        return executeWithRmiReservation(
                room,
                unitLabelFor(room),
                checkIn,
                checkOut,
                roomQuantity,
                requesterKey,
                "DIRECT",
                () -> persistDirectBookingInTx(
                        partner, room.getId(), accommodation.getId(),
                        customerName, customerPhone, customerEmail,
                        checkIn, checkOut, adults, children, roomQuantity,
                        note, childrenAges, safeExtraBeds)
        );
    }

    private Booking persistDirectBookingInTx(User partner, Long roomId, Long accommodationId,
                                             String customerName, String customerPhone, String customerEmail,
                                             LocalDate checkIn, LocalDate checkOut,
                                             int adults, int children, int roomQuantity,
                                             String note, List<Integer> childrenAges, int extraBedCount) {
        Room room = roomRepository.findByIdForUpdate(roomId)
                .orElseThrow(() -> new RuntimeException("Phòng/căn không tồn tại!"));
        Accommodation accommodation = room.getAccommodation() != null
                ? room.getAccommodation()
                : accommodationRepository.findById(accommodationId)
                        .orElseThrow(() -> new RuntimeException("Cơ sở không tồn tại!"));
        if (!java.util.Objects.equals(accommodation.getId(), accommodationId)) {
            throw new RuntimeException("Phòng/căn này không thuộc cơ sở đã chọn!");
        }

        List<BookingStatus> occupyStatuses = List.of(
                BookingStatus.PENDING_PAYMENT,
                BookingStatus.PENDING_ADMIN_APPROVAL,
                BookingStatus.CONFIRMED,
                BookingStatus.CHECKED_IN
        );
        int sumAllActive = bookingRepository.sumActiveQtyForRoom(room.getId(), occupyStatuses);
        int totalRooms = room.getAvailableQuantity() + sumAllActive;
        int occupiedInRange = bookingRepository.sumOverlappingQtyForRoom(
                room.getId(), checkIn, checkOut, occupyStatuses);
        int availableForRange = Math.max(0, totalRooms - occupiedInRange);

        if (availableForRange < roomQuantity) {
            throw new RoomSoldOutException(
                "⚠️ Đã hết phòng trong khoảng ngày này! Còn trống: " + availableForRange
                + ", bạn cần " + roomQuantity + ".");
        }

        AccommodationPriceResult priceResult = pricingService().evaluateStay(
                room, checkIn, checkOut, adults, children, childrenAges, roomQuantity,
                extraBedCount, null, BigDecimal.ZERO, false);
        if (!priceResult.bookable()) {
            throw new RuntimeException("⚠️ " + priceResult.rejectionReason());
        }

        Booking booking = new Booking();
        booking.setBookingCode("BK-PENDING");
        booking.setUser(partner);
        booking.setAccommodation(accommodation);
        booking.setRoom(room);
        booking.setAccommodationNameSnapshot(accommodation.getName());
        booking.setAccommodationCitySnapshot(accommodation.getCity());
        booking.setRoomNameSnapshot(room.getRoomName());
        booking.setCustomerName(customerName != null && !customerName.isBlank() ? customerName : "Khách trực tiếp");
        booking.setCustomerPhone(customerPhone != null ? customerPhone : "");
        booking.setCustomerEmail(customerEmail != null ? customerEmail : "");
        booking.setCheckIn(checkIn);
        booking.setCheckOut(checkOut);
        booking.setAdults(adults > 0 ? adults : 1);
        booking.setChildren(children >= 0 ? children : 0);
        booking.setInfants(0);
        booking.setChildrenAgesJson(PricingDtos.toAgesJson(childrenAges));
        booking.setRequestedExtraBeds(priceResult.extraBedCount());
        booking.setRoomQuantity(roomQuantity);
        booking.setUnitPricePerNightSnapshot(priceResult.effectiveNightlyPrice());
        booking.setRoomBaseSubtotalSnapshot(priceResult.roomBaseSubtotal());
        booking.setExtraAdultCountSnapshot(priceResult.extraAdultCount());
        booking.setExtraAdultFeeSnapshot(priceResult.extraAdultFeeSubtotal());
        booking.setChargedChildCountSnapshot(priceResult.chargedChildrenCount());
        booking.setFreeChildCountSnapshot(priceResult.freeChildrenCount());
        booking.setChildSurchargeSnapshot(priceResult.childSurchargeSubtotal());
        booking.setExtraBedCountSnapshot(priceResult.extraBedCount());
        booking.setExtraBedFeeSnapshot(priceResult.extraBedFeeSubtotal());
        booking.setChildPolicyVersionSnapshot(priceResult.policyVersion());
        booking.setPricingPolicySummarySnapshot(priceResult.policySummary());

        BigDecimal total = priceResult.customerSubtotalBeforeDiscount();
        booking.setTotalAmount(total);
        booking.setTotalBeforeDiscount(total);
        booking.setDiscountAmount(BigDecimal.ZERO);
        booking.setPaidAmount(total);
        booking.setRemainingAmount(BigDecimal.ZERO);
        booking.setPaymentOption(PaymentOption.FULL_PAYMENT);

        booking.setBookingStatus(BookingStatus.CONFIRMED);
        booking.setPaymentStatus(PaymentStatus.NOT_REQUIRED);
        booking.setPartnerStatus(PartnerBookingStatus.PARTNER_CONFIRMED);
        booking.setBookingSource(BookingSource.DIRECT);
        booking.setRemainingPaymentStatus(RemainingPaymentStatus.NOT_REQUIRED);
        booking.setNote(note != null && !note.isBlank()
                ? "[Direct] " + note.trim()
                : "[Direct] Booking trực tiếp tại cơ sở — partner tạo thủ công.");

        booking = bookingRepository.save(booking);
        String code = "BK-" + room.getRoomCode() + "-D" + String.format("%06d", booking.getId());
        booking.setBookingCode(code);
        booking = bookingRepository.save(booking);

        room.setAvailableQuantity(room.getAvailableQuantity() - roomQuantity);
        roomRepository.save(room);

        if (booking.getAccommodation() != null) {
            booking.getAccommodation().getName();
        }
        if (booking.getRoom() != null) {
            booking.getRoom().getRoomName();
        }
        return booking;
    }

    /**
     * Partner chặn phòng/căn (bảo trì, giữ nội bộ) có điều phối tranh chấp RMI.
     *
     * Nghiệp vụ:
     *   - Booking source = MANUAL_BLOCK
     *   - Không tạo payment
     *   - Không tính commission, không settlement
     *   - Ảnh hưởng availability (giảm quota TravelMate)
     */
    public Booking blockRoom(User partner, Room room, Accommodation accommodation,
                              LocalDate checkIn, LocalDate checkOut,
                              int roomQuantity, String blockReason) {
        validatePartnerCanManageAccommodation(accommodation, partner);
        if (room == null || room.getId() == null) {
            throw new RuntimeException("Phòng/căn không tồn tại!");
        }
        if (Hibernate.isInitialized(room) && Hibernate.isInitialized(room.getAccommodation())) {
            if (room.getAccommodation() == null || !room.getAccommodation().getId().equals(accommodation.getId())) {
                throw new RuntimeException("Phòng/căn này không thuộc cơ sở đã chọn!");
            }
        }
        if (accommodation.getApprovalStatus() != ApprovalStatus.APPROVED) {
            throw new RuntimeException("⚠️ Cơ sở chưa được Admin duyệt! Chỉ cơ sở APPROVED mới có thể chặn bán nội bộ.");
        }
        if (room.getApprovalStatus() != ApprovalStatus.APPROVED) {
            throw new RuntimeException("⚠️ Phòng/căn chưa được Admin duyệt! Chỉ phòng/căn APPROVED mới có thể chặn bán.");
        }
        if (checkIn == null || checkOut == null || !checkOut.isAfter(checkIn)) {
            throw new RuntimeException("Ngày kết thúc phải sau ngày bắt đầu!");
        }
        if (roomQuantity < 1) {
            throw new RuntimeException("Số lượng chặn phải ít nhất là 1!");
        }

        String requesterKey = partner != null && partner.getEmail() != null ? partner.getEmail() : "partner";
        return executeWithRmiReservation(
                room,
                unitLabelFor(room),
                checkIn,
                checkOut,
                roomQuantity,
                requesterKey,
                "MANUAL_BLOCK",
                () -> persistBlockRoomInTx(
                        partner, room.getId(), accommodation.getId(),
                        checkIn, checkOut, roomQuantity, blockReason)
        );
    }

    private Booking persistBlockRoomInTx(User partner, Long roomId, Long accommodationId,
                                         LocalDate checkIn, LocalDate checkOut,
                                         int roomQuantity, String blockReason) {
        Room room = roomRepository.findByIdForUpdate(roomId)
                .orElseThrow(() -> new RuntimeException("Phòng/căn không tồn tại!"));
        Accommodation accommodation = room.getAccommodation() != null
                ? room.getAccommodation()
                : accommodationRepository.findById(accommodationId)
                        .orElseThrow(() -> new RuntimeException("Cơ sở không tồn tại!"));
        if (!java.util.Objects.equals(accommodation.getId(), accommodationId)) {
            throw new RuntimeException("Phòng/căn này không thuộc cơ sở đã chọn!");
        }

        List<BookingStatus> occupyStatuses = List.of(
                BookingStatus.PENDING_PAYMENT,
                BookingStatus.PENDING_ADMIN_APPROVAL,
                BookingStatus.CONFIRMED,
                BookingStatus.CHECKED_IN
        );
        int sumAllActive = bookingRepository.sumActiveQtyForRoom(room.getId(), occupyStatuses);
        int totalRooms = room.getAvailableQuantity() + sumAllActive;
        int occupiedInRange = bookingRepository.sumOverlappingQtyForRoom(
                room.getId(), checkIn, checkOut, occupyStatuses);
        int availableForRange = Math.max(0, totalRooms - occupiedInRange);

        if (availableForRange < roomQuantity) {
            throw new RoomSoldOutException(
                "⚠️ Đã hết phòng để chặn trong khoảng ngày này! Còn có thể chặn: "
                + availableForRange + ".");
        }

        Booking block = new Booking();
        block.setBookingCode("BK-PENDING");
        block.setUser(partner);
        block.setAccommodation(accommodation);
        block.setRoom(room);
        block.setCustomerName("CHẶN BÁN NỘI BỘ");
        block.setCustomerPhone("");
        block.setCustomerEmail("");
        block.setCheckIn(checkIn);
        block.setCheckOut(checkOut);
        block.setAdults(0);
        block.setChildren(0);
        block.setRoomQuantity(roomQuantity);
        block.setTotalAmount(BigDecimal.ZERO);
        block.setTotalBeforeDiscount(BigDecimal.ZERO);
        block.setDiscountAmount(BigDecimal.ZERO);
        block.setPaidAmount(BigDecimal.ZERO);
        block.setRemainingAmount(BigDecimal.ZERO);
        block.setPaymentOption(PaymentOption.FULL_PAYMENT);
        block.setBookingStatus(BookingStatus.CONFIRMED);
        block.setPaymentStatus(PaymentStatus.NOT_REQUIRED);
        block.setPartnerStatus(PartnerBookingStatus.PARTNER_CONFIRMED);
        block.setBookingSource(BookingSource.MANUAL_BLOCK);
        block.setRemainingPaymentStatus(RemainingPaymentStatus.NOT_REQUIRED);
        block.setBlockReason(blockReason != null ? blockReason.trim() : "Chặn bán nội bộ");
        block.setNote("[Chặn bán nội bộ] " + (blockReason != null ? blockReason.trim() : "Chặn bán nội bộ"));

        block = bookingRepository.save(block);
        String code = "BK-" + room.getRoomCode() + "-B" + String.format("%06d", block.getId());
        block.setBookingCode(code);
        block = bookingRepository.save(block);

        room.setAvailableQuantity(room.getAvailableQuantity() - roomQuantity);
        roomRepository.save(room);

        if (block.getAccommodation() != null) {
            block.getAccommodation().getName();
        }
        if (block.getRoom() != null) {
            block.getRoom().getRoomName();
        }
        return block;
    }

    /**
     * Đối tác xác nhận đã thu 70% còn lại tại cơ sở (cho booking DEPOSIT_30 đang CHECKED_IN).
     *
     * Nghiệp vụ:
     *   - Chỉ áp dụng khi booking DEPOSIT_30 + CHECKED_IN
     *   - remainingPaymentStatus → PAID_AT_PROPERTY
     *   - remainingPaidAt = now()
     */
    @Transactional
    public Booking confirmRemainingPaymentByPartner(Long bookingId, User partner, String paymentNote) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn đặt phòng!"));

        validatePartnerOwnership(booking, partner);

        if (booking.getPaymentOption() != PaymentOption.DEPOSIT_30) {
            throw new RuntimeException("Chỉ xác nhận thu tiền còn lại cho đơn cọc 30%!");
        }
        if (booking.getBookingStatus() != BookingStatus.CHECKED_IN) {
            throw new RuntimeException("Chỉ xác nhận thu tiền khi khách đang ở (CHECKED_IN)!");
        }
        if (booking.getRemainingPaymentStatus() == RemainingPaymentStatus.PAID_AT_PROPERTY) {
            throw new RuntimeException("Đơn này đã được xác nhận thu tiền rồi!");
        }

        booking.setRemainingPaymentStatus(RemainingPaymentStatus.PAID_AT_PROPERTY);
        booking.setRemainingPaidAt(LocalDateTime.now());
        String noteText = "[Đối tác] Đã thu đủ " +
                (booking.getRemainingAmount() != null
                        ? String.format("%,.0f₫", booking.getRemainingAmount().doubleValue())
                        : "khoản còn lại")
                + " tại cơ sở.";
        if (paymentNote != null && !paymentNote.isBlank()) {
            noteText += " Ghi chú: " + paymentNote.trim();
        }
        booking.setRemainingPaymentNote(paymentNote);
        appendNote(booking, noteText);

        return bookingRepository.save(booking);
    }

    /**
     * Hủy chặn phòng (MANUAL_BLOCK) — chỉ partner sở hữu mới được hủy.
     */
    @Transactional
    public Booking cancelBlock(Long blockId, User partner) {
        Booking block = bookingRepository.findById(blockId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy lịch chặn bán!"));

        validatePartnerOwnership(block, partner);

        if (block.getBookingSource() != BookingSource.MANUAL_BLOCK) {
            throw new RuntimeException("Chỉ có thể hủy lịch chặn bán nội bộ!");
        }
        if (block.getBookingStatus() == BookingStatus.CANCELLED) {
            throw new RuntimeException("Lịch chặn bán này đã được hủy rồi!");
        }

        // Hoàn lại số phòng
        Room room = block.getRoom();
        room.setAvailableQuantity(room.getAvailableQuantity() + block.getRoomQuantity());
        roomRepository.save(room);

        block.setBookingStatus(BookingStatus.CANCELLED);
        block.setPaymentStatus(PaymentStatus.CANCELLED);
        appendNote(block, "[Đối tác] Đã hủy chặn bán nội bộ.");

        return bookingRepository.save(block);
    }

    /**
     * Hủy booking trực tiếp (DIRECT) — chỉ partner sở hữu mới được hủy.
     */
    @Transactional
    public Booking cancelDirectBooking(Long bookingId, User partner) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy booking trực tiếp!"));

        validatePartnerOwnership(booking, partner);

        if (booking.getBookingSource() != BookingSource.DIRECT) {
            throw new RuntimeException("Chỉ có thể hủy booking trực tiếp qua chức năng này!");
        }
        if (booking.getBookingStatus() == BookingStatus.CANCELLED
                || booking.getBookingStatus() == BookingStatus.COMPLETED) {
            throw new RuntimeException("Không thể hủy booking đã hoàn tất hoặc đã hủy!");
        }
        if (booking.getBookingStatus() == BookingStatus.CHECKED_IN) {
            throw new RuntimeException("Không thể hủy booking khi khách đã check-in. Vui lòng thực hiện check-out trước!");
        }

        Room room = booking.getRoom();
        room.setAvailableQuantity(room.getAvailableQuantity() + booking.getRoomQuantity());
        roomRepository.save(room);

        booking.setBookingStatus(BookingStatus.CANCELLED);
        booking.setPaymentStatus(PaymentStatus.CANCELLED);
        appendNote(booking, "[Đối tác] Đã hủy booking trực tiếp.");

        return bookingRepository.save(booking);
    }

    /**
     * Lấy booking được phép hiển thị trên portal Partner.
     *
     * ONLINE chỉ hiện sau khi khoản thanh toán được xác minh. DIRECT và MANUAL_BLOCK
     * do Partner tự tạo nên hiện ngay để quản lý quota vận hành.
     */
    public List<Booking> getAllBookingsForPartner(User partner) {
        return bookingRepository.findAllByAccommodationOwnerOrderByCreatedAtDesc(partner)
                .stream()
                .filter(booking -> isPartnerManagedAccommodation(booking.getAccommodation(), partner))
                .filter(this::isVisibleToPartner)
                .toList();
    }

    /** Lấy chi tiết booking theo cùng quy tắc hiển thị của danh sách Partner. */
    public Booking getVisibleBookingForPartner(Long bookingId, User partner) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn đặt phòng!"));
        validatePartnerOwnership(booking, partner);
        if (!isVisibleToPartner(booking)) {
            throw new RuntimeException(
                    "Đơn online chỉ hiển thị cho đối tác sau khi VNPAY ghi nhận thanh toán.");
        }
        return booking;
    }

    /**
     * Partner ghi chú thêm cho booking (check-in thực tế, lưu ý, v.v.).
     */
    @Transactional
    public Booking addPartnerNote(Long bookingId, User partner, String note) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn đặt phòng!"));

        // Ownership check
        validatePartnerOwnership(booking, partner);

        if (note == null || note.trim().isEmpty()) {
            throw new RuntimeException("Ghi chú không được để trống!");
        }

        appendNote(booking, "[Đối tác] " + note.trim());
        return bookingRepository.save(booking);
    }

    /**
     * Admin xử lý khi đối tác báo không thể tiếp nhận khách (partnerStatus = PARTNER_CANCELLED).
     * Hành động: hủy booking, hoàn lại phòng.
     */
    @Transactional
    public Booking handlePartnerCancelledByAdmin(Long bookingId, String reason) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn đặt phòng!"));

        if (booking.getPartnerStatus() != PartnerBookingStatus.PARTNER_CANCELLED) {
            throw new RuntimeException("Booking này chưa bị đối tác hủy!");
        }
        if (booking.getBookingStatus() == BookingStatus.CANCELLED) {
            throw new RuntimeException("Booking này đã được hủy rồi!");
        }

        // Hủy booking — payment chuyển sang REFUND_PENDING (chờ Admin xử lý hoàn tiền ngoài hệ thống)
        booking.setBookingStatus(BookingStatus.CANCELLED);
        booking.setPaymentStatus(PaymentStatus.REFUND_PENDING);
        String note = "Admin hủy đơn do đối tác báo không thể tiếp nhận khách. Đã ghi nhận yêu cầu hoàn tiền ngoài hệ thống";
        if (reason != null && !reason.isBlank()) note += ": " + reason.trim();
        appendNote(booking, note);
        bookingRepository.save(booking);

        // Cập nhật payment → REFUND_PENDING (hoàn tiền đang chờ xử lý ngoài hệ thống)
        paymentRepository.findByBooking(booking).ifPresent(payment -> {
            payment.setPaymentStatus(PaymentStatus.REFUND_PENDING);
            payment.setNote("Chờ xử lý hoàn tiền ngoài hệ thống — đối tác báo không thể tiếp nhận khách, Admin đã xác nhận hủy đơn.");
            paymentRepository.save(payment);
        });

        // Trả lại phòng
        Room room = booking.getRoom();
        room.setAvailableQuantity(room.getAvailableQuantity() + booking.getRoomQuantity());
        roomRepository.save(room);

        return booking;
    }

    // ─── Mark Refunded ────────────────────────────────────────────────────────

    /**
     * Admin ghi nhận đã xử lý hoàn tiền cho khách ngoài hệ thống.
     * Chuyển paymentStatus: REFUND_PENDING → REFUNDED.
     */
    @Transactional
    public Booking markRefundedByAdmin(Long bookingId, String note) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn đặt phòng!"));

        if (booking.getPaymentStatus() != PaymentStatus.REFUND_PENDING) {
            throw new RuntimeException("Đơn không ở trạng thái chờ hoàn tiền (REFUND_PENDING)!");
        }

        booking.setPaymentStatus(PaymentStatus.REFUNDED);
        String logNote = "Admin ghi nhận đã xử lý hoàn tiền cho khách";
        if (note != null && !note.isBlank()) logNote += ": " + note.trim();
        appendNote(booking, logNote);
        bookingRepository.save(booking);

        paymentRepository.findByBooking(booking).ifPresent(payment -> {
            payment.setPaymentStatus(PaymentStatus.REFUNDED);
            payment.setRefundedAt(LocalDateTime.now());
            payment.setRefundNote(note != null && !note.isBlank() ? note.trim() : null);
            if (payment.getNote() == null) {
                payment.setNote("Đã ghi nhận hoàn tiền — Admin xác nhận.");
            } else {
                payment.setNote(payment.getNote() + " | Đã ghi nhận hoàn tiền — Admin xác nhận.");
            }
            paymentRepository.save(payment);
        });

        return booking;
    }

    // ─── Private helper ──────────────────────────────────────────────────────

    /** Validate: booking phải thuộc accommodation do partner sở hữu */
    private void validatePartnerOwnership(Booking booking, User partner) {
        if (booking == null) {
            throw new RuntimeException("Bạn không có quyền thao tác đơn này! Đơn không thuộc cơ sở của bạn.");
        }
        validatePartnerCanManageAccommodation(booking.getAccommodation(), partner);
    }

    private void validatePartnerCanManageAccommodation(Accommodation accommodation, User partner) {
        if (accommodation == null || accommodation.getOwner() == null
                || partner == null || partner.getId() == null
                || !accommodation.getOwner().getId().equals(partner.getId())) {
            throw new RuntimeException("Cơ sở này không thuộc quyền quản lý của bạn!");
        }
        if (partner.getPartnerPropertyType() == null) {
            throw new RuntimeException("Tài khoản partner chưa đăng ký loại lưu trú. Liên hệ Admin.");
        }
        if (accommodation.getPropertyType() != partner.getPartnerPropertyType()) {
            throw new RuntimeException("Tài khoản " + partner.getPartnerPropertyType().name()
                    + " chỉ được thao tác với loại lưu trú đã đăng ký. Cơ sở này đang là "
                    + (accommodation.getPropertyType() != null ? accommodation.getPropertyType().name() : "N/A") + ".");
        }
    }

    private boolean isPartnerManagedAccommodation(Accommodation accommodation, User partner) {
        if (accommodation == null || partner == null || partner.getId() == null) {
            return false;
        }
        if (partner.getPartnerPropertyType() == null || accommodation.getPropertyType() == null) {
            return false;
        }
        return accommodation.getOwner() != null
                && accommodation.getOwner().getId() != null
                && accommodation.getOwner().getId().equals(partner.getId())
                && accommodation.getPropertyType() == partner.getPartnerPropertyType();
    }

    private boolean isVisibleToPartner(Booking booking) {
        if (booking == null) {
            return false;
        }
        if (booking.getBookingSource() == null || booking.getBookingSource().isPlatformOnline()) {
            return booking.getBookingStatus() != BookingStatus.PENDING_PAYMENT
                    && booking.getBookingStatus() != BookingStatus.PENDING_ADMIN_APPROVAL;
        }
        return true;
    }

    private boolean requiresRemainingPaymentConfirmation(Booking booking) {
        return booking != null
                && (booking.getBookingSource() == null || booking.getBookingSource().isPlatformOnline())
                && booking.getPaymentOption() == PaymentOption.DEPOSIT_30;
    }

    /**
     * Luu so lieu tai chinh bat bien theo rate luc dat phong.
     * Hoa hong tinh tren tong gia tri booking goc truoc voucher de khop quy tac
     * doi soat moi; tien online va tien tai co so van duoc tach rieng de hien thi.
     */
    private void captureFinancialSnapshot(Booking booking, boolean depositForfeited) {
        if (booking == null || (booking.getBookingSource() != null
                && !booking.getBookingSource().isPlatformOnline())) {
            return;
        }
        BigDecimal onlinePaid = zeroIfNull(booking.getPaidAmount());
        BigDecimal onsite = booking.getPaymentOption() == PaymentOption.DEPOSIT_30 && !depositForfeited
                ? zeroIfNull(booking.getRemainingAmount()) : BigDecimal.ZERO;
        BigDecimal rate = booking.getCommissionRateSnapshot() != null
                ? booking.getCommissionRateSnapshot()
                : commissionService.getEffectiveCommissionRate(booking.getRoom());
        String source = booking.getCommissionSourceSnapshot() != null
                ? booking.getCommissionSourceSnapshot()
                : (commissionService.isRoomOverride(booking.getRoom())
                        ? "ROOM_OVERRIDE" : "PROPERTY_TYPE_DEFAULT");
        BigDecimal base = resolveCommissionBase(booking, onlinePaid);
        BigDecimal commission = base.multiply(rate).setScale(0, RoundingMode.HALF_UP);
        BigDecimal discount = zeroIfNull(booking.getDiscountAmount());
        boolean hasSplitPartnerVoucher = booking.getPartnerVoucherCode() != null
                && !booking.getPartnerVoucherCode().isBlank();
        BigDecimal partnerVoucher = hasSplitPartnerVoucher
                ? zeroIfNull(booking.getPartnerVoucherAmountSnapshot())
                : (booking.getVoucherCostBearer() == VoucherCostBearer.PARTNER
                        ? discount : BigDecimal.ZERO);
        BigDecimal adminVoucher = hasSplitPartnerVoucher
                ? zeroIfNull(booking.getAdminVoucherAmountSnapshot())
                : (booking.getVoucherCostBearer() == VoucherCostBearer.ADMIN
                        ? discount : BigDecimal.ZERO);
        BigDecimal payout = onlinePaid.subtract(commission).subtract(partnerVoucher);

        booking.setCommissionRateSnapshot(rate);
        booking.setCommissionSourceSnapshot(source);
        booking.setCommissionBaseAmount(base);
        booking.setCommissionAmountSnapshot(commission);
        booking.setPartnerVoucherAmountSnapshot(partnerVoucher);
        booking.setAdminVoucherAmountSnapshot(adminVoucher);
        booking.setPartnerPayoutSnapshot(payout);
        booking.setOnlinePaidAmountSnapshot(onlinePaid);
        booking.setOnsiteAmountSnapshot(onsite);
    }

    private BigDecimal zeroIfNull(BigDecimal amount) {
        return amount != null ? amount : BigDecimal.ZERO;
    }

    private BigDecimal resolveCommissionBase(Booking booking, BigDecimal onlinePaid) {
        BigDecimal totalBeforeDiscount = zeroIfNull(booking.getTotalBeforeDiscount());
        if (totalBeforeDiscount.compareTo(BigDecimal.ZERO) > 0) {
            return totalBeforeDiscount;
        }
        BigDecimal totalAmount = zeroIfNull(booking.getTotalAmount());
        if (totalAmount.compareTo(BigDecimal.ZERO) > 0) {
            return totalAmount;
        }
        return zeroIfNull(onlinePaid);
    }

    private String unitLabelFor(Room room) {
        Accommodation accommodation = room != null ? room.getAccommodation() : null;
        return accommodation != null && accommodation.getPropertyType() == PropertyType.VILLA ? "căn" : "phòng";
    }

    private String unitLabelCapFor(Room room) {
        return "căn".equals(unitLabelFor(room)) ? "Căn" : "Phòng";
    }

    private void ensureCheckInDateReached(Booking booking, String actionLabel) {
        LocalDate checkIn = booking.getCheckIn();
        if (checkIn != null && checkIn.isAfter(LocalDate.now())) {
            String unitLabel = unitLabelFor(booking.getRoom());
            throw new RuntimeException("Chưa tới ngày nhận " + unitLabel + " ("
                    + checkIn.format(USER_DATE_FORMAT)
                    + "), nên chưa thể " + actionLabel + ". Vui lòng thực hiện từ ngày check-in.");
        }
    }

    /** Nối ghi chú vào note hiện tại (pipe-separated) */
    private void appendNote(Booking booking, String newNote) {
        String current = booking.getNote();
        booking.setNote(current != null && !current.isEmpty()
                ? current + " | " + newNote
                : newNote);
    }
}
