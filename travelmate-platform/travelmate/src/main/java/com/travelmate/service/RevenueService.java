package com.travelmate.service;

import com.travelmate.dto.AdminRevenueSummaryDto;
import com.travelmate.dto.EcosystemRevenueSummaryDto;
import com.travelmate.dto.PartnerRevenueSummaryDto;
import com.travelmate.dto.RevenueItemDto;
import com.travelmate.entity.Accommodation;
import com.travelmate.entity.Booking;
import com.travelmate.entity.Payment;
import com.travelmate.entity.Room;
import com.travelmate.entity.TripOrder;
import com.travelmate.entity.User;
import com.travelmate.entity.enums.BookingSource;
import com.travelmate.entity.enums.PaymentOption;
import com.travelmate.entity.enums.PaymentStatus;
import com.travelmate.entity.enums.PropertyType;
import com.travelmate.entity.enums.VoucherCostBearer;
import com.travelmate.repository.BookingRepository;
import com.travelmate.repository.PaymentRepository;
import com.travelmate.repository.TripOrderRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * RevenueService — Tính doanh thu thật từ MySQL.
 *
 * Nguồn dữ liệu: bảng payments, chỉ lấy APPROVED + DEPOSIT_FORFEITED.
 *
 * Công thức:
 *   grossAmount     = payment.amount (tiền thực thu qua hệ thống: cọc 30% hoặc 100%)
 *   commissionBase  = tong don goc truoc voucher
 *   commission      = commissionBase x rate snapshot luc dat phong
 *   voucherDeduct   = booking.discountAmount nếu voucherCostBearer = PARTNER
 *   partnerNet      = grossAmount - commission - voucherDeduct
 */
@Service
@Transactional(readOnly = true)
public class RevenueService {

    private final PaymentRepository paymentRepository;
    private final CommissionService commissionService;
    private final BookingRepository bookingRepository;
    private final TripOrderRepository tripOrderRepository;

    private static final List<PaymentStatus> REVENUE_STATUSES =
            List.of(PaymentStatus.APPROVED, PaymentStatus.DEPOSIT_FORFEITED);

    public RevenueService(PaymentRepository paymentRepository,
                          CommissionService commissionService) {
        this(paymentRepository, commissionService, null, null);
    }

    @Autowired
    public RevenueService(PaymentRepository paymentRepository,
                          CommissionService commissionService,
                          BookingRepository bookingRepository,
                          TripOrderRepository tripOrderRepository) {
        this.paymentRepository = paymentRepository;
        this.commissionService = commissionService;
        this.bookingRepository = bookingRepository;
        this.tripOrderRepository = tripOrderRepository;
    }

    // ─── ADMIN ────────────────────────────────────────────────────────────────

    /**
     * Tổng hợp doanh thu toàn hệ thống cho Admin.
     */
    public AdminRevenueSummaryDto calculateAdminRevenueSummary() {
        List<Payment> payments = findOnlineRevenuePayments();
        AdminRevenueSummaryDto dto = new AdminRevenueSummaryDto();

        for (Payment p : payments) {
            BigDecimal gross = resolveOnlinePaid(p);

            BigDecimal commissionBase = resolveCommissionBase(p);
            BigDecimal commission = resolveCommissionAmount(p);

            // Trừ voucher partner chịu để payout khớp bảng chi tiết
            BigDecimal voucherDeduct = resolvePartnerVoucherAmount(p);
            BigDecimal payout = resolvePartnerPayout(p);

            dto.setTotalGross(dto.getTotalGross().add(gross));
            dto.setTotalOrderAmount(dto.getTotalOrderAmount().add(resolveTotalOrderAmount(p)));
            dto.setTotalOnsiteAmount(dto.getTotalOnsiteAmount().add(resolveOnsiteAmount(p)));
            dto.setTotalCommissionBase(dto.getTotalCommissionBase().add(commissionBase));
            dto.setTotalCommission(dto.getTotalCommission().add(commission));
            dto.setTotalPayout(dto.getTotalPayout().add(payout));

            if (p.getPaymentStatus() == PaymentStatus.APPROVED) {
                dto.setTotalApproved(dto.getTotalApproved() + 1);
            } else {
                dto.setTotalForfeited(dto.getTotalForfeited() + 1);
            }
        }
        return dto;
    }

    /**
     * Danh sách chi tiết từng dòng doanh thu cho Admin.
     */
    public List<RevenueItemDto> getRevenueItemsForAdmin() {
        List<Payment> payments = findOnlineRevenuePayments();
        List<RevenueItemDto> items = new ArrayList<>();

        for (Payment p : payments) {
            items.add(buildRevenueItem(p));
        }
        return items;
    }

    // ─── PARTNER ──────────────────────────────────────────────────────────────

    /**
     * Tổng hợp doanh thu cho 1 partner cụ thể.
     * CHỈ lấy payment thuộc accommodation do partner đó sở hữu.
     */
    public PartnerRevenueSummaryDto calculatePartnerRevenueSummary(User partner) {
        List<Payment> payments = findManagedRevenuePaymentsForPartner(partner);

        PartnerRevenueSummaryDto dto = new PartnerRevenueSummaryDto();
        dto.setPartnerName(partner.getName());

        // Lấy loại lưu trú của partner (1 partner 1 loại) — chỉ để hiển thị tổng quan
        PropertyType type = partner.getPartnerPropertyType();
        if (type != null) {
            dto.setPropertyType(type.name());
            dto.setCommissionRate(commissionService.getCommissionRate(type)
                    .multiply(BigDecimal.valueOf(100)));
        }

        BigDecimal totalCommissionBase = BigDecimal.ZERO;
        for (Payment p : payments) {
            BigDecimal gross = resolveOnlinePaid(p);
            BigDecimal commissionBase = resolveCommissionBase(p);

            BigDecimal commission = resolveCommissionAmount(p);

            // Voucher deduction: chỉ tính nếu partner chịu
            BigDecimal voucherDeduct = resolvePartnerVoucherAmount(p);
            BigDecimal payout = resolvePartnerPayout(p);

            dto.setTotalGross(dto.getTotalGross().add(gross));
            dto.setTotalOrderAmount(dto.getTotalOrderAmount().add(resolveTotalOrderAmount(p)));
            dto.setTotalOnsiteAmount(dto.getTotalOnsiteAmount().add(resolveOnsiteAmount(p)));
            dto.setTotalCommission(dto.getTotalCommission().add(commission));
            dto.setTotalVoucherDeduction(dto.getTotalVoucherDeduction().add(voucherDeduct));
            dto.setTotalPayout(dto.getTotalPayout().add(payout));
            dto.setTotalBookings(dto.getTotalBookings() + 1);
            totalCommissionBase = totalCommissionBase.add(commissionBase);
        }

        if (totalCommissionBase.compareTo(BigDecimal.ZERO) > 0) {
            dto.setCommissionRate(dto.getTotalCommission()
                    .multiply(BigDecimal.valueOf(100))
                    .divide(totalCommissionBase, 1, RoundingMode.HALF_UP));
        }
        return dto;
    }

    /**
     * Danh sách chi tiết từng dòng doanh thu của 1 partner.
     */
    public List<RevenueItemDto> getRevenueItemsForPartner(User partner) {
        List<Payment> payments = findManagedRevenuePaymentsForPartner(partner);

        List<RevenueItemDto> items = new ArrayList<>();
        for (Payment p : payments) {
            items.add(buildRevenueItem(p));
        }
        return items;
    }

    /**
     * Báo cáo tổng hợp tách bạch 3 luồng doanh thu của hệ sinh thái:
     * phòng đặt lẻ (STANDALONE), phòng thuộc Tour/Combo (TOUR/COMBO STAY), và dịch vụ Tour.
     */
    public EcosystemRevenueSummaryDto calculateEcosystemRevenueSummary() {
        List<Payment> allStayPayments = findOnlineRevenuePayments();
        EcosystemRevenueSummaryDto dto = new EcosystemRevenueSummaryDto();
        Map<Long, BigDecimal> stayPaidByTripOrderId = new HashMap<>();
        Map<Long, BigDecimal> bundledStayAllocationByTripOrderId = new HashMap<>();

        for (Payment p : allStayPayments) {
            Booking b = p.getBooking();
            BigDecimal gross = resolveOnlinePaid(p);
            BigDecimal commission = resolveCommissionAmount(p);
            BigDecimal payout = resolvePartnerPayout(p);

            boolean isTourStay = b != null && (b.getTripOrder() != null
                    || b.getBookingSource() == BookingSource.TOUR
                    || b.getBookingSource() == BookingSource.COMBO);

            if (isTourStay) {
                dto.setTourStayGross(dto.getTourStayGross().add(gross));
                dto.setTourStayCommission(dto.getTourStayCommission().add(commission));
                dto.setTourStayPartnerPayout(dto.getTourStayPartnerPayout().add(payout));
                dto.setTourStayCount(dto.getTourStayCount() + 1);
                if (b.getTripOrder() != null && b.getTripOrder().getId() != null) {
                    stayPaidByTripOrderId.merge(b.getTripOrder().getId(), gross, BigDecimal::add);
                    if (Boolean.TRUE.equals(b.getStayIncludedInTourPrice())) {
                        // Lưu trú đã gộp trong giá Tour: phần giá trị hợp đồng (commission + payout) nằm trong
                        // TripOrder.paidAmount -> trừ khỏi tourNetRevenue để bảo toàn tổng thu = Payout + Platform.
                        BigDecimal bundledAllocation = commission.add(payout).max(BigDecimal.ZERO);
                        bundledStayAllocationByTripOrderId.merge(b.getTripOrder().getId(), bundledAllocation, BigDecimal::add);
                    }
                }
            } else {
                dto.setStandaloneRoomGross(dto.getStandaloneRoomGross().add(gross));
                dto.setStandaloneRoomCommission(dto.getStandaloneRoomCommission().add(commission));
                dto.setStandaloneRoomPartnerPayout(dto.getStandaloneRoomPartnerPayout().add(payout));
                dto.setStandaloneRoomCount(dto.getStandaloneRoomCount() + 1);
            }
        }

        if (tripOrderRepository != null) {
            for (TripOrder order : tripOrderRepository.findAll()) {
                if (order.getPaymentStatus() == null || !REVENUE_STATUSES.contains(order.getPaymentStatus())) {
                    continue;
                }
                BigDecimal stayPaid = order.getId() != null
                        ? stayPaidByTripOrderId.getOrDefault(order.getId(), BigDecimal.ZERO)
                        : BigDecimal.ZERO;
                BigDecimal bundledAllocation = order.getId() != null
                        ? bundledStayAllocationByTripOrderId.getOrDefault(order.getId(), BigDecimal.ZERO)
                        : BigDecimal.ZERO;
                BigDecimal orderPaid = zeroIfNull(order.getPaidAmount());
                BigDecimal tourGrossShare = orderPaid.subtract(stayPaid).max(BigDecimal.ZERO);
                BigDecimal tourNet = tourGrossShare;

                BigDecimal tourGross = tourGrossShare;
                BigDecimal adminVoucher = BigDecimal.ZERO;
                BigDecimal discount = zeroIfNull(order.getDiscountAmount());
                if (discount.compareTo(BigDecimal.ZERO) > 0
                        && order.getVoucherCostBearer() != VoucherCostBearer.PARTNER) {
                    BigDecimal tourSub = zeroIfNull(order.getTourSubtotal());
                    BigDecimal expectedTourGross = order.getPaymentOption() == PaymentOption.DEPOSIT_30
                            ? tourSub.multiply(new BigDecimal("0.30")).setScale(0, RoundingMode.HALF_UP)
                            : tourSub;
                    if (expectedTourGross.compareTo(tourGrossShare) >= 0) {
                        tourGross = expectedTourGross;
                        adminVoucher = tourGross.subtract(tourGrossShare).max(BigDecimal.ZERO);
                    }
                }

                dto.setTourTicketGross(dto.getTourTicketGross().add(tourGross));
                dto.setTourAdminVoucherCost(dto.getTourAdminVoucherCost().add(adminVoucher));
                dto.setTourNetRevenue(dto.getTourNetRevenue().add(tourNet));
                dto.setTourOrderCount(dto.getTourOrderCount() + 1);
            }
        }
        return dto;
    }

    // ─── HELPER ───────────────────────────────────────────────────────────────

    private List<Payment> findManagedRevenuePaymentsForPartner(User partner) {
        List<Payment> direct = paymentRepository
                .findByBookingAccommodationOwnerAndPaymentStatusIn(partner, REVENUE_STATUSES)
                .stream()
                .filter(this::isOnlineRevenuePayment)
                .filter(payment -> payment.getBooking() != null
                        && isManagedByPartner(payment.getBooking().getAccommodation(), partner))
                .toList();

        if (bookingRepository == null || partner == null) {
            return direct;
        }

        List<Payment> merged = new ArrayList<>(direct);
        Set<Long> seenBookingIds = new HashSet<>();
        for (Payment p : direct) {
            if (p.getBooking() != null && p.getBooking().getId() != null) {
                seenBookingIds.add(p.getBooking().getId());
            }
        }
        for (Booking b : bookingRepository.findTripOrderComponentBookingsForOwnerAndPaymentStatuses(partner, REVENUE_STATUSES)) {
            if (b.getId() != null && seenBookingIds.contains(b.getId())) {
                continue;
            }
            if ((b.getBookingSource() == null || b.getBookingSource().isPlatformOnline())
                    && isManagedByPartner(b.getAccommodation(), partner)) {
                merged.add(toSyntheticComponentPayment(b));
                if (b.getId() != null) {
                    seenBookingIds.add(b.getId());
                }
            }
        }
        return merged;
    }

    private List<Payment> findOnlineRevenuePayments() {
        List<Payment> direct = paymentRepository.findByPaymentStatusIn(REVENUE_STATUSES).stream()
                .filter(this::isOnlineRevenuePayment)
                .toList();

        if (bookingRepository == null) {
            return direct;
        }

        List<Payment> merged = new ArrayList<>(direct);
        Set<Long> seenBookingIds = new HashSet<>();
        for (Payment p : direct) {
            if (p.getBooking() != null && p.getBooking().getId() != null) {
                seenBookingIds.add(p.getBooking().getId());
            }
        }
        for (Booking b : bookingRepository.findTripOrderComponentBookingsByPaymentStatuses(REVENUE_STATUSES)) {
            if (b.getId() != null && seenBookingIds.contains(b.getId())) {
                continue;
            }
            if (b.getBookingSource() == null || b.getBookingSource().isPlatformOnline()) {
                merged.add(toSyntheticComponentPayment(b));
                if (b.getId() != null) {
                    seenBookingIds.add(b.getId());
                }
            }
        }
        return merged;
    }

    private Payment toSyntheticComponentPayment(Booking b) {
        Payment p = new Payment();
        p.setBooking(b);
        p.setTripOrder(b.getTripOrder());
        p.setPaymentOption(b.getPaymentOption());
        p.setPaymentStatus(b.getPaymentStatus());
        p.setAmount(b.getPaidAmount() != null ? b.getPaidAmount() : zeroIfNull(b.getOnlinePaidAmountSnapshot()));
        p.setPaidAt(b.getCreatedAt());
        p.setApprovedAt(b.getCreatedAt());
        return p;
    }

    private BigDecimal zeroIfNull(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private boolean isOnlineRevenuePayment(Payment payment) {
        if (payment == null || payment.getBooking() == null) {
            return false;
        }
        BookingSource source = payment.getBooking().getBookingSource();
        return source == null || source.isPlatformOnline();
    }

    private boolean isManagedByPartner(Accommodation accommodation, User partner) {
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

    private BigDecimal resolveCommissionBase(Payment p) {
        if (hasFinancialSnapshot(p)
                && p.getBooking().getCommissionBaseAmount() != null
                && p.getBooking().getCommissionBaseAmount().compareTo(BigDecimal.ZERO) > 0) {
            return p.getBooking().getCommissionBaseAmount();
        }
        return resolvePreDiscountTotal(p);
    }

    private BigDecimal resolveCommissionAmount(Payment p) {
        BigDecimal base = resolveCommissionBase(p);
        if (hasFinancialSnapshot(p)) {
            return base.multiply(p.getBooking().getCommissionRateSnapshot())
                    .setScale(0, RoundingMode.HALF_UP);
        }
        return commissionService.calculateCommission(base, p.getBooking().getRoom());
    }

    private BigDecimal resolvePartnerVoucherAmount(Payment p) {
        if (hasFinancialSnapshot(p) && p.getBooking().getPartnerVoucherAmountSnapshot() != null) {
            return p.getBooking().getPartnerVoucherAmountSnapshot();
        }
        return p.getBooking().getVoucherCostBearer() == VoucherCostBearer.PARTNER
                && p.getBooking().getDiscountAmount() != null
                ? p.getBooking().getDiscountAmount() : BigDecimal.ZERO;
    }

    private BigDecimal resolvePartnerPayout(Payment p) {
        if (hasFinancialSnapshot(p)
                && Boolean.TRUE.equals(p.getBooking().getStayIncludedInTourPrice())
                && p.getBooking().getPartnerPayoutSnapshot() != null) {
            return p.getBooking().getPartnerPayoutSnapshot();
        }
        return resolveOnlinePaid(p).subtract(resolveCommissionAmount(p))
                .subtract(resolvePartnerVoucherAmount(p));
    }

    private BigDecimal resolveOnlinePaid(Payment p) {
        return p.getAmount() != null ? p.getAmount() : BigDecimal.ZERO;
    }

    private BigDecimal resolveTotalOrderAmount(Payment p) {
        return resolvePreDiscountTotal(p);
    }

    private BigDecimal resolvePreDiscountTotal(Payment p) {
        BigDecimal commBase = Boolean.TRUE.equals(p.getBooking().getStayIncludedInTourPrice())
                ? safePositive(p.getBooking().getCommissionBaseAmount(), BigDecimal.ZERO)
                : BigDecimal.ZERO;
        if (commBase.compareTo(BigDecimal.ZERO) > 0) {
            return commBase;
        }
        return safePositive(p.getBooking().getTotalBeforeDiscount(),
                safePositive(p.getBooking().getTotalAmount(), resolveOnlinePaid(p)));
    }

    private BigDecimal safePositive(BigDecimal value, BigDecimal fallback) {
        return value != null && value.compareTo(BigDecimal.ZERO) > 0 ? value : fallback;
    }

    private BigDecimal resolveOnsiteAmount(Payment p) {
        if (hasFinancialSnapshot(p) && p.getBooking().getOnsiteAmountSnapshot() != null) {
            return p.getBooking().getOnsiteAmountSnapshot();
        }
        if (p.getPaymentOption() == PaymentOption.DEPOSIT_30
                && p.getPaymentStatus() != PaymentStatus.DEPOSIT_FORFEITED) {
            return p.getBooking().getRemainingAmount() != null
                    ? p.getBooking().getRemainingAmount() : BigDecimal.ZERO;
        }
        return BigDecimal.ZERO;
    }

    private boolean hasFinancialSnapshot(Payment p) {
        return p != null && p.getBooking() != null && p.getBooking().getCommissionRateSnapshot() != null;
    }

    /**
     * Nhãn hiển thị cơ sở tính commission.
     */
    private String resolveCommissionBaseLabel(Payment p) {
        if (p.getPaymentOption() == PaymentOption.DEPOSIT_30) {
            if (p.getPaymentStatus() == PaymentStatus.DEPOSIT_FORFEITED) {
                return "Tổng đơn gốc (cọc bị giữ)";
            }
            return "Tổng đơn gốc (cọc 30%)";
        }
        return "Tổng đơn gốc (thanh toán 100%)";
    }

    /**
     * Chuyển 1 Payment → RevenueItemDto với đầy đủ thông tin tài chính.
     */
    private RevenueItemDto buildRevenueItem(Payment p) {
        RevenueItemDto item = new RevenueItemDto();

        // Booking info
        Booking booking = p.getBooking();
        item.setBookingCode(booking.getBookingCode());
        item.setBookingSource(booking.getBookingSource() != null
                ? booking.getBookingSource().name() : BookingSource.ONLINE.name());
        item.setTripCode(booking.getTripOrder() != null ? booking.getTripOrder().getTripCode() : null);
        item.setAccommodationName(booking.getAccommodation().getName());
        item.setRoomName(p.getBooking().getRoom().getRoomName());

        PropertyType type = p.getBooking().getAccommodation().getPropertyType();
        item.setPropertyType(type != null ? type.name() : "");

        // Room category
        Room room = p.getBooking().getRoom();
        if (room != null && room.getRoomCategory() != null) {
            item.setRoomCategory(room.getRoomCategory().name());
        } else {
            item.setRoomCategory("STANDARD");
        }

        User owner = p.getBooking().getAccommodation().getOwner();
        item.setPartnerName(owner != null ? owner.getName() : "N/A");

        // Payment info
        item.setPaymentOption(p.getPaymentOption() != null ? p.getPaymentOption().name() : "");
        item.setPaymentStatus(p.getPaymentStatus().name());

        // Financial breakdown: dùng số tiền và rate snapshot của booking.
        BigDecimal gross = resolveOnlinePaid(p);
        BigDecimal commissionBase = resolveCommissionBase(p);

        BigDecimal effectiveRate = hasFinancialSnapshot(p)
                ? p.getBooking().getCommissionRateSnapshot()
                : commissionService.getEffectiveCommissionRate(room, type);
        BigDecimal commission = resolveCommissionAmount(p);

        String source = hasFinancialSnapshot(p) ? p.getBooking().getCommissionSourceSnapshot()
                : (commissionService.isRoomOverride(room) ? "ROOM_OVERRIDE" : "PROPERTY_TYPE_DEFAULT");
        item.setCommissionSource(source);

        BigDecimal voucherDeduct = resolvePartnerVoucherAmount(p);
        BigDecimal partnerNet = resolvePartnerPayout(p);

        item.setTotalOrderAmount(resolveTotalOrderAmount(p));
        item.setGrossAmount(gross);
        item.setOnsiteAmount(resolveOnsiteAmount(p));
        item.setCommissionBase(commissionBase);
        item.setCommissionBaseLabel(resolveCommissionBaseLabel(p));
        item.setCommissionRate(effectiveRate);          // thập phân, backward compat
        item.setEffectiveCommissionRate(effectiveRate); // tường minh
        item.setCommissionAmount(commission);
        item.setVoucherDeductionAmount(voucherDeduct);
        item.setPartnerNetAmount(partnerNet);

        // Voucher
        item.setVoucherCode(p.getBooking().getVoucherCode());
        if (p.getBooking().getVoucherCostBearer() != null) {
            item.setVoucherCostBearer(p.getBooking().getVoucherCostBearer().name());
        }

        // Timestamp
        item.setCreatedAt(p.getBooking().getCreatedAt());

        return item;
    }
}
