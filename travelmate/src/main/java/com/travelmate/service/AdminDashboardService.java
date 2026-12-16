package com.travelmate.service;

import com.travelmate.dto.AdminDashboardDto;
import com.travelmate.dto.AdminDashboardDto.ChartPeriodSeries;
import com.travelmate.dto.AdminDashboardDto.OperationalAlert;
import com.travelmate.dto.AdminDashboardDto.RecentOrderItem;
import com.travelmate.dto.AdminDashboardDto.WorkQueueItem;
import com.travelmate.dto.EcosystemRevenueSummaryDto;
import com.travelmate.entity.Booking;
import com.travelmate.entity.PartnerSettlement;
import com.travelmate.entity.PartnerWithdrawalRequest;
import com.travelmate.entity.Payment;
import com.travelmate.entity.TripOrder;
import com.travelmate.entity.User;
import com.travelmate.entity.enums.ApprovalStatus;
import com.travelmate.entity.enums.BookingSource;
import com.travelmate.entity.enums.BookingStatus;
import com.travelmate.entity.enums.PartnerWithdrawalStatus;
import com.travelmate.entity.enums.PaymentStatus;
import com.travelmate.entity.enums.SettlementStatus;
import com.travelmate.entity.enums.TourStatus;
import com.travelmate.entity.enums.TripOrderStatus;
import com.travelmate.repository.AccommodationRepository;
import com.travelmate.repository.BookingRepository;
import com.travelmate.repository.PartnerSettlementRepository;
import com.travelmate.repository.PartnerWithdrawalRequestRepository;
import com.travelmate.repository.PaymentRepository;
import com.travelmate.repository.RoomRepository;
import com.travelmate.repository.SupportTicketRepository;
import com.travelmate.repository.TourRepository;
import com.travelmate.repository.TripOrderRepository;
import com.travelmate.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Tổng hợp số liệu Dashboard Admin từ dữ liệu thực MySQL.
 * Đảm bảo không tính trùng doanh thu hoặc đếm trùng booking phòng thuộc TripOrder.
 */
@Service
@Transactional(readOnly = true)
public class AdminDashboardService {

    private static final List<PaymentStatus> REVENUE_STATUSES =
            List.of(PaymentStatus.APPROVED, PaymentStatus.DEPOSIT_FORFEITED);
    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter MONTH_FMT = DateTimeFormatter.ofPattern("MM/yyyy");
    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final RevenueService revenueService;
    private final CommissionService commissionService;
    private final BookingRepository bookingRepository;
    private final TripOrderRepository tripOrderRepository;
    private final PaymentRepository paymentRepository;
    private final AccommodationRepository accommodationRepository;
    private final RoomRepository roomRepository;
    private final PartnerSettlementRepository settlementRepository;
    private final PartnerWithdrawalRequestRepository withdrawalRepository;
    private final SupportTicketRepository supportTicketRepository;
    private final TourRepository tourRepository;
    private final UserRepository userRepository;

    @Value("${vnpay.pay-url:}")
    private String vnpayPayUrl;

    @Value("${travelmate.demo-mode:true}")
    private boolean demoMode;

    public AdminDashboardService(RevenueService revenueService,
                                 CommissionService commissionService,
                                 BookingRepository bookingRepository,
                                 TripOrderRepository tripOrderRepository,
                                 PaymentRepository paymentRepository,
                                 AccommodationRepository accommodationRepository,
                                 RoomRepository roomRepository,
                                 PartnerSettlementRepository settlementRepository,
                                 PartnerWithdrawalRequestRepository withdrawalRepository,
                                 SupportTicketRepository supportTicketRepository,
                                 TourRepository tourRepository,
                                 UserRepository userRepository) {
        this.revenueService = revenueService;
        this.commissionService = commissionService;
        this.bookingRepository = bookingRepository;
        this.tripOrderRepository = tripOrderRepository;
        this.paymentRepository = paymentRepository;
        this.accommodationRepository = accommodationRepository;
        this.roomRepository = roomRepository;
        this.settlementRepository = settlementRepository;
        this.withdrawalRepository = withdrawalRepository;
        this.supportTicketRepository = supportTicketRepository;
        this.tourRepository = tourRepository;
        this.userRepository = userRepository;
    }

    public AdminDashboardDto buildDashboard() {
        AdminDashboardDto dto = new AdminDashboardDto();

        EcosystemRevenueSummaryDto eco = revenueService.calculateEcosystemRevenueSummary();
        BigDecimal standaloneGross = safe(eco.getStandaloneRoomGross());
        BigDecimal tourStayGross = safe(eco.getTourStayGross());
        BigDecimal tourNet = safe(eco.getTourNetRevenue());
        BigDecimal totalOnlineCollected = standaloneGross.add(tourStayGross).add(tourNet);

        dto.setTotalOnlineRevenue(totalOnlineCollected);
        dto.setPlatformRevenue(safe(eco.getTotalPlatformRevenue()));

        dto.setStandaloneRoomGross(standaloneGross);
        dto.setStandaloneRoomCommission(safe(eco.getStandaloneRoomCommission()));
        dto.setStandaloneRoomPayout(safe(eco.getStandaloneRoomPartnerPayout()));
        dto.setStandaloneRoomPaidCount(eco.getStandaloneRoomCount());

        dto.setTourStayGross(tourStayGross);
        dto.setTourStayCommission(safe(eco.getTourStayCommission()));
        dto.setTourStayPayout(safe(eco.getTourStayPartnerPayout()));
        dto.setTourStayPaidCount(eco.getTourStayCount());

        dto.setTourNetRevenue(tourNet);
        dto.setTourAdminVoucherCost(safe(eco.getTourAdminVoucherCost()));
        dto.setTourPaidOrderCount(eco.getTourOrderCount());
        dto.setTotalRevenueTransactions(eco.getStandaloneRoomCount() + eco.getTourOrderCount());

        if (totalOnlineCollected.compareTo(BigDecimal.ZERO) > 0) {
            double totalD = totalOnlineCollected.doubleValue();
            double sPct = round1(standaloneGross.doubleValue() * 100.0 / totalD);
            double tsPct = round1(tourStayGross.doubleValue() * 100.0 / totalD);
            double tPct = Math.max(0.0, round1(100.0 - sPct - tsPct));
            dto.setStandaloneSharePercent(sPct);
            dto.setTourStaySharePercent(tsPct);
            dto.setTourServiceSharePercent(tPct);
        }

        // Settlement figures: compute unpaid partner payout accurately
        List<PartnerSettlement> allSettlements = settlementRepository.findAllByOrderByCreatedAtDesc();
        BigDecimal paidSettlementTotal = allSettlements.stream()
                .filter(s -> s.getSettlementStatus() == SettlementStatus.PAID)
                .map(s -> safe(s.getPayoutAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        List<PartnerSettlement> pendingSettlements = allSettlements.stream()
                .filter(s -> s.getSettlementStatus() == SettlementStatus.PENDING)
                .toList();
        BigDecimal pendingBatchTotal = pendingSettlements.stream()
                .map(s -> safe(s.getPayoutAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long paidBatchCount = allSettlements.stream()
                .filter(s -> s.getSettlementStatus() == SettlementStatus.PAID)
                .count();

        BigDecimal totalPartnerPayoutEarned = safe(eco.getTotalPartnerPayout());
        BigDecimal unpaidPartnerPayout = totalPartnerPayoutEarned.subtract(paidSettlementTotal).max(BigDecimal.ZERO);
        if (pendingBatchTotal.compareTo(unpaidPartnerPayout) > 0) {
            unpaidPartnerPayout = pendingBatchTotal;
        }
        dto.setPendingSettlementAmount(unpaidPartnerPayout);
        dto.setPendingSettlementBatchCount(pendingSettlements.size());
        dto.setPendingSettlementBatchAmount(pendingBatchTotal);
        dto.setPaidSettlementBatchCount(paidBatchCount);

        // Bookings & TripOrders (strictly avoid counting TripOrder child room bookings as standalone orders)
        List<Booking> allBookings = bookingRepository.findAllForAdminPage();
        List<Booking> standaloneBookings = allBookings.stream()
                .filter(b -> b.getTripOrder() == null)
                .filter(b -> b.getBookingSource() == null || b.getBookingSource().isPlatformOnline())
                .toList();
        List<TripOrder> allTripOrders = tripOrderRepository.findAllByOrderByCreatedAtDesc();

        dto.setStandaloneOrderCount(standaloneBookings.size());
        dto.setTripOrderCount(allTripOrders.size());
        dto.setTotalEcosystemOrders(standaloneBookings.size() + allTripOrders.size());

        // Supply & accounts context
        dto.setApprovedAccommodationsCount(accommodationRepository.countByApprovalStatus(ApprovalStatus.APPROVED));
        var allTours = tourRepository.findAllByOrderByFeaturedDescCreatedAtDesc();
        dto.setTotalToursCount(allTours.size());
        dto.setActiveToursCount(allTours.stream().filter(t -> t.getStatus() == TourStatus.ACTIVE).count());
        List<User> allUsers = userRepository.findAll();
        dto.setTotalCustomersCount(allUsers.stream().filter(u -> u.getRole() == User.Role.USER).count());
        dto.setTotalPartnersCount(allUsers.stream().filter(u -> u.getRole() == User.Role.PARTNER).count());

        // Pending work counts
        long pendingApprovalBookings = allBookings.stream()
                .filter(b -> b.getBookingStatus() == BookingStatus.PENDING_ADMIN_APPROVAL)
                .count();
        long refundBookings = allBookings.stream()
                .filter(b -> b.getPaymentStatus() == PaymentStatus.REFUND_PENDING)
                .count();
        long refundTripOrders = allTripOrders.stream()
                .filter(o -> o.getPaymentStatus() == PaymentStatus.REFUND_PENDING)
                .count();
        long pendingAccom = accommodationRepository.countByApprovalStatus(ApprovalStatus.PENDING);
        long pendingRooms = roomRepository.countByApprovalStatus(ApprovalStatus.PENDING);

        List<PartnerWithdrawalRequest> withdrawals = withdrawalRepository.findAllByOrderByRequestedAtDesc();
        List<PartnerWithdrawalRequest> pendingWithdrawals = withdrawals.stream()
                .filter(w -> w.getWithdrawalStatus() == PartnerWithdrawalStatus.PENDING)
                .toList();
        BigDecimal pendingWithdrawalSum = pendingWithdrawals.stream()
                .map(w -> safe(w.getAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long openTickets = supportTicketRepository.countByStatus("OPEN");

        dto.setPendingAdminApprovalBookings(pendingApprovalBookings);
        dto.setRefundPendingBookings(refundBookings);
        dto.setRefundPendingTripOrders(refundTripOrders);
        dto.setRefundPendingTotal(refundBookings + refundTripOrders);
        dto.setPendingAccommodationsCount(pendingAccom);
        dto.setPendingRoomsCount(pendingRooms);
        dto.setPendingWithdrawalsCount(pendingWithdrawals.size());
        dto.setPendingWithdrawalsAmount(pendingWithdrawalSum);
        dto.setOpenSupportTicketsCount(openTickets);
        dto.setSandboxMode(demoMode || (vnpayPayUrl != null && vnpayPayUrl.toLowerCase(Locale.ROOT).contains("sandbox")));

        dto.setWorkQueue(buildWorkQueue(dto));
        dto.setAlerts(buildOperationalAlerts(dto));
        dto.setRecentOrders(buildRecentOrders(standaloneBookings, allTripOrders));
        dto.setChartPeriods(buildChartPeriods(allBookings, standaloneBookings, allTripOrders));

        return dto;
    }

    private List<WorkQueueItem> buildWorkQueue(AdminDashboardDto dto) {
        List<WorkQueueItem> queue = new ArrayList<>();
        queue.add(new WorkQueueItem(
                "pending-bookings",
                "Đơn phòng cần đối soát",
                dto.getPendingAdminApprovalBookings() > 0 ? "Cần xác nhận thanh toán" : "Không có đơn tồn đọng",
                dto.getPendingAdminApprovalBookings(),
                dto.getPendingAdminApprovalBookings() + " đơn",
                dto.getPendingAdminApprovalBookings() > 0 ? "warning" : "neutral",
                "/admin/bookings?status=PENDING_ADMIN_APPROVAL",
                "clipboard"
        ));
        queue.add(new WorkQueueItem(
                "pending-refunds",
                "Yêu cầu hoàn tiền chờ xử lý",
                dto.getRefundPendingTotal() > 0
                        ? dto.getRefundPendingBookings() + " phòng · " + dto.getRefundPendingTripOrders() + " Tour"
                        : "Đã xử lý toàn bộ hoàn tiền",
                dto.getRefundPendingTotal(),
                dto.getRefundPendingTotal() + " đơn",
                dto.getRefundPendingTotal() > 0 ? "danger" : "neutral",
                dto.getRefundPendingTripOrders() > 0 && dto.getRefundPendingBookings() == 0
                        ? "/admin/trip-orders?status=CANCELLED"
                        : "/admin/bookings?status=REFUND_PENDING",
                "refresh"
        ));
        queue.add(new WorkQueueItem(
                "pending-accommodations",
                "Cơ sở lưu trú chờ duyệt",
                dto.getPendingAccommodationsCount() > 0 ? "Kiểm tra hồ sơ & tọa độ AR" : "Không có hồ sơ mới",
                dto.getPendingAccommodationsCount(),
                dto.getPendingAccommodationsCount() + " cơ sở",
                dto.getPendingAccommodationsCount() > 0 ? "warning" : "neutral",
                "/admin/accommodations?status=PENDING",
                "building"
        ));
        queue.add(new WorkQueueItem(
                "pending-rooms",
                "Phòng chờ duyệt mở bán",
                dto.getPendingRoomsCount() > 0 ? "Kiểm tra ảnh, giá & sức chứa" : "Không có phòng chờ duyệt",
                dto.getPendingRoomsCount(),
                dto.getPendingRoomsCount() + " phòng",
                dto.getPendingRoomsCount() > 0 ? "warning" : "neutral",
                "/admin/rooms?status=PENDING",
                "bed"
        ));
        queue.add(new WorkQueueItem(
                "pending-withdrawals",
                "Yêu cầu rút tiền đối tác",
                dto.getPendingWithdrawalsCount() > 0
                        ? "Tổng chi dự kiến " + formatVnd(dto.getPendingWithdrawalsAmount())
                        : "Không có yêu cầu rút tiền",
                dto.getPendingWithdrawalsCount(),
                dto.getPendingWithdrawalsCount() + " yêu cầu",
                dto.getPendingWithdrawalsCount() > 0 ? "info" : "neutral",
                "/admin/withdrawals",
                "wallet"
        ));
        queue.add(new WorkQueueItem(
                "open-support",
                "Phiếu hỗ trợ chưa phản hồi",
                dto.getOpenSupportTicketsCount() > 0 ? "Từ khách hàng & đối tác" : "Đã phản hồi tất cả",
                dto.getOpenSupportTicketsCount(),
                dto.getOpenSupportTicketsCount() + " phiếu",
                dto.getOpenSupportTicketsCount() > 0 ? "warning" : "neutral",
                "/admin/support?tab=open",
                "support"
        ));
        return queue;
    }

    private List<OperationalAlert> buildOperationalAlerts(AdminDashboardDto dto) {
        List<OperationalAlert> alerts = new ArrayList<>();
        if (dto.getRefundPendingTotal() > 0) {
            alerts.add(new OperationalAlert(
                    "Có " + dto.getRefundPendingTotal() + " đơn đang chờ xác nhận hoàn tiền",
                    "Gồm " + dto.getRefundPendingBookings() + " đơn phòng và " + dto.getRefundPendingTripOrders() + " đơn Tour & Combo đã hủy.",
                    "danger",
                    dto.getRefundPendingBookings() > 0 ? "/admin/bookings?status=REFUND_PENDING" : "/admin/trip-orders",
                    "Xử lý ngay"
            ));
            return alerts;
        }
        if (dto.getPendingWithdrawalsCount() > 0) {
            alerts.add(new OperationalAlert(
                    dto.getPendingWithdrawalsCount() + " yêu cầu rút tiền đối tác đang chờ chi trả",
                    "Tổng giá trị yêu cầu: " + formatVnd(dto.getPendingWithdrawalsAmount()) + ".",
                    "warning",
                    "/admin/withdrawals",
                    "Xem rút tiền"
            ));
        }
        return alerts;
    }

    private List<RecentOrderItem> buildRecentOrders(List<Booking> standaloneBookings, List<TripOrder> tripOrders) {
        List<RecentOrderItem> items = new ArrayList<>();

        for (Booking b : standaloneBookings) {
            if (items.size() >= 16) break;
            String hotelName = b.getAccommodation() != null ? b.getAccommodation().getName() : "Lưu trú";
            String roomName = b.getRoom() != null ? b.getRoom().getRoomName() : "";
            String title = roomName.isBlank() ? hotelName : hotelName + " · " + roomName;
            items.add(new RecentOrderItem(
                    b.getBookingCode(),
                    "Phòng lẻ",
                    "info",
                    title,
                    b.getCustomerName() != null ? b.getCustomerName() : "Khách hàng",
                    safe(b.getPaidAmount()).compareTo(BigDecimal.ZERO) > 0 ? safe(b.getPaidAmount()) : safe(b.getTotalAmount()),
                    paymentLabel(b.getPaymentStatus()),
                    paymentTone(b.getPaymentStatus()),
                    bookingStatusLabel(b.getBookingStatus()),
                    bookingStatusTone(b.getBookingStatus()),
                    "/admin/bookings/" + b.getId(),
                    b.getCreatedAt(),
                    b.getCreatedAt() != null ? b.getCreatedAt().format(DATE_TIME_FMT) : "—"
            ));
        }

        for (TripOrder o : tripOrders) {
            if (items.size() >= 24) break;
            String tourTitle = "Đơn Tour & Combo";
            if (o.getTourBookings() != null && !o.getTourBookings().isEmpty()) {
                String name = o.getTourBookings().get(0).getTourNameSnapshot();
                if (name != null && !name.isBlank()) {
                    tourTitle = name;
                }
            }
            items.add(new RecentOrderItem(
                    o.getTripCode(),
                    "Tour & Combo",
                    "ocean",
                    tourTitle,
                    o.getCustomerName() != null ? o.getCustomerName() : "Khách hàng",
                    safe(o.getPaidAmount()).compareTo(BigDecimal.ZERO) > 0 ? safe(o.getPaidAmount()) : safe(o.getTotalAmount()),
                    paymentLabel(o.getPaymentStatus()),
                    paymentTone(o.getPaymentStatus()),
                    tripStatusLabel(o.getOrderStatus()),
                    tripStatusTone(o.getOrderStatus()),
                    "/admin/trip-orders/" + o.getId(),
                    o.getCreatedAt(),
                    o.getCreatedAt() != null ? o.getCreatedAt().format(DATE_TIME_FMT) : "—"
            ));
        }

        items.sort(Comparator.comparing(RecentOrderItem::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())));
        return items.size() > 8 ? items.subList(0, 8) : items;
    }

    private Map<String, ChartPeriodSeries> buildChartPeriods(List<Booking> allBookings,
                                                              List<Booking> standaloneBookings,
                                                              List<TripOrder> allTripOrders) {
        List<Payment> stayPayments = paymentRepository.findByPaymentStatusIn(REVENUE_STATUSES).stream()
                .filter(p -> p.getBooking() != null && p.getBooking().getTripOrder() == null)
                .filter(p -> p.getBooking().getBookingSource() == null || p.getBooking().getBookingSource().isPlatformOnline())
                .toList();

        Map<Long, List<Booking>> stayBookingsByTripId = new HashMap<>();
        for (Booking b : allBookings) {
            if (b.getTripOrder() != null && b.getTripOrder().getId() != null) {
                stayBookingsByTripId.computeIfAbsent(b.getTripOrder().getId(), k -> new ArrayList<>()).add(b);
            }
        }

        List<TripOrder> revenueTripOrders = allTripOrders.stream()
                .filter(o -> o.getPaymentStatus() != null && REVENUE_STATUSES.contains(o.getPaymentStatus()))
                .toList();

        Map<String, ChartPeriodSeries> map = new LinkedHashMap<>();
        map.put("14d", buildDailySeries("14d", "14 ngày qua", 14, stayPayments, revenueTripOrders, stayBookingsByTripId, standaloneBookings, allTripOrders));
        map.put("30d", buildDailySeries("30d", "30 ngày qua", 30, stayPayments, revenueTripOrders, stayBookingsByTripId, standaloneBookings, allTripOrders));
        map.put("6m", buildMonthlySeries("6m", "6 tháng gần đây", 6, stayPayments, revenueTripOrders, stayBookingsByTripId, standaloneBookings, allTripOrders));
        return map;
    }

    private ChartPeriodSeries buildDailySeries(String key, String label, int days,
                                               List<Payment> stayPayments,
                                               List<TripOrder> revenueTripOrders,
                                               Map<Long, List<Booking>> stayBookingsByTripId,
                                               List<Booking> standaloneBookings,
                                               List<TripOrder> allTripOrders) {
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(days - 1L);

        Map<LocalDate, BigDecimal> grossMap = new LinkedHashMap<>();
        Map<LocalDate, BigDecimal> platMap = new LinkedHashMap<>();
        Map<LocalDate, Long> standaloneOrderMap = new LinkedHashMap<>();
        Map<LocalDate, Long> tripOrderMap = new LinkedHashMap<>();
        for (int i = 0; i < days; i++) {
            LocalDate d = start.plusDays(i);
            grossMap.put(d, BigDecimal.ZERO);
            platMap.put(d, BigDecimal.ZERO);
            standaloneOrderMap.put(d, 0L);
            tripOrderMap.put(d, 0L);
        }

        for (Payment p : stayPayments) {
            LocalDate d = resolvePaymentDate(p);
            if (d != null && !d.isBefore(start) && !d.isAfter(today)) {
                grossMap.merge(d, safe(p.getAmount()), BigDecimal::add);
                platMap.merge(d, resolveStandaloneCommission(p), BigDecimal::add);
            }
        }

        for (TripOrder order : revenueTripOrders) {
            LocalDate d = resolveTripOrderDate(order);
            if (d != null && !d.isBefore(start) && !d.isAfter(today)) {
                BigDecimal orderPaid = safe(order.getPaidAmount());
                BigDecimal stayPaid = BigDecimal.ZERO;
                BigDecimal stayCommission = BigDecimal.ZERO;
                for (Booking b : stayBookingsByTripId.getOrDefault(order.getId(), List.of())) {
                    if (b.getPaymentStatus() != null && REVENUE_STATUSES.contains(b.getPaymentStatus())) {
                        stayPaid = stayPaid.add(safe(b.getPaidAmount()));
                        stayCommission = stayCommission.add(resolveBookingCommission(b));
                    }
                }
                BigDecimal tourNet = orderPaid.subtract(stayPaid).max(BigDecimal.ZERO);
                grossMap.merge(d, orderPaid, BigDecimal::add);
                platMap.merge(d, stayCommission.add(tourNet), BigDecimal::add);
            }
        }

        for (Booking b : standaloneBookings) {
            if (b.getCreatedAt() != null) {
                LocalDate d = b.getCreatedAt().toLocalDate();
                if (!d.isBefore(start) && !d.isAfter(today)) {
                    standaloneOrderMap.merge(d, 1L, Long::sum);
                }
            }
        }
        for (TripOrder o : allTripOrders) {
            if (o.getCreatedAt() != null) {
                LocalDate d = o.getCreatedAt().toLocalDate();
                if (!d.isBefore(start) && !d.isAfter(today)) {
                    tripOrderMap.merge(d, 1L, Long::sum);
                }
            }
        }

        ChartPeriodSeries series = new ChartPeriodSeries();
        series.setKey(key);
        series.setLabel(label);
        BigDecimal sumGross = BigDecimal.ZERO;
        BigDecimal sumPlatform = BigDecimal.ZERO;
        long sumOrders = 0;

        for (int i = 0; i < days; i++) {
            LocalDate d = start.plusDays(i);
            BigDecimal g = grossMap.get(d);
            BigDecimal pl = platMap.get(d);
            long so = standaloneOrderMap.get(d);
            long to = tripOrderMap.get(d);
            long tot = so + to;

            series.getLabels().add(d.format(DAY_FMT));
            series.getGrossRevenue().add(g);
            series.getPlatformRevenue().add(pl);
            series.getStandaloneOrders().add(so);
            series.getTripOrders().add(to);
            series.getTotalOrders().add(tot);

            sumGross = sumGross.add(g);
            sumPlatform = sumPlatform.add(pl);
            sumOrders += tot;
        }
        series.setSumGross(sumGross);
        series.setSumPlatform(sumPlatform);
        series.setSumOrders(sumOrders);
        series.setHasData(sumGross.compareTo(BigDecimal.ZERO) > 0 || sumOrders > 0);
        return series;
    }

    private ChartPeriodSeries buildMonthlySeries(String key, String label, int months,
                                                 List<Payment> stayPayments,
                                                 List<TripOrder> revenueTripOrders,
                                                 Map<Long, List<Booking>> stayBookingsByTripId,
                                                 List<Booking> standaloneBookings,
                                                 List<TripOrder> allTripOrders) {
        YearMonth current = YearMonth.now();
        YearMonth start = current.minusMonths(months - 1L);

        Map<YearMonth, BigDecimal> grossMap = new LinkedHashMap<>();
        Map<YearMonth, BigDecimal> platMap = new LinkedHashMap<>();
        Map<YearMonth, Long> standaloneOrderMap = new LinkedHashMap<>();
        Map<YearMonth, Long> tripOrderMap = new LinkedHashMap<>();
        for (int i = 0; i < months; i++) {
            YearMonth ym = start.plusMonths(i);
            grossMap.put(ym, BigDecimal.ZERO);
            platMap.put(ym, BigDecimal.ZERO);
            standaloneOrderMap.put(ym, 0L);
            tripOrderMap.put(ym, 0L);
        }

        for (Payment p : stayPayments) {
            LocalDate d = resolvePaymentDate(p);
            if (d != null) {
                YearMonth ym = YearMonth.from(d);
                if (!ym.isBefore(start) && !ym.isAfter(current)) {
                    grossMap.merge(ym, safe(p.getAmount()), BigDecimal::add);
                    platMap.merge(ym, resolveStandaloneCommission(p), BigDecimal::add);
                }
            }
        }

        for (TripOrder order : revenueTripOrders) {
            LocalDate d = resolveTripOrderDate(order);
            if (d != null) {
                YearMonth ym = YearMonth.from(d);
                if (!ym.isBefore(start) && !ym.isAfter(current)) {
                    BigDecimal orderPaid = safe(order.getPaidAmount());
                    BigDecimal stayPaid = BigDecimal.ZERO;
                    BigDecimal stayCommission = BigDecimal.ZERO;
                    for (Booking b : stayBookingsByTripId.getOrDefault(order.getId(), List.of())) {
                        if (b.getPaymentStatus() != null && REVENUE_STATUSES.contains(b.getPaymentStatus())) {
                            stayPaid = stayPaid.add(safe(b.getPaidAmount()));
                            stayCommission = stayCommission.add(resolveBookingCommission(b));
                        }
                    }
                    BigDecimal tourNet = orderPaid.subtract(stayPaid).max(BigDecimal.ZERO);
                    grossMap.merge(ym, orderPaid, BigDecimal::add);
                    platMap.merge(ym, stayCommission.add(tourNet), BigDecimal::add);
                }
            }
        }

        for (Booking b : standaloneBookings) {
            if (b.getCreatedAt() != null) {
                YearMonth ym = YearMonth.from(b.getCreatedAt());
                if (!ym.isBefore(start) && !ym.isAfter(current)) {
                    standaloneOrderMap.merge(ym, 1L, Long::sum);
                }
            }
        }
        for (TripOrder o : allTripOrders) {
            if (o.getCreatedAt() != null) {
                YearMonth ym = YearMonth.from(o.getCreatedAt());
                if (!ym.isBefore(start) && !ym.isAfter(current)) {
                    tripOrderMap.merge(ym, 1L, Long::sum);
                }
            }
        }

        ChartPeriodSeries series = new ChartPeriodSeries();
        series.setKey(key);
        series.setLabel(label);
        BigDecimal sumGross = BigDecimal.ZERO;
        BigDecimal sumPlatform = BigDecimal.ZERO;
        long sumOrders = 0;

        for (int i = 0; i < months; i++) {
            YearMonth ym = start.plusMonths(i);
            BigDecimal g = grossMap.get(ym);
            BigDecimal pl = platMap.get(ym);
            long so = standaloneOrderMap.get(ym);
            long to = tripOrderMap.get(ym);
            long tot = so + to;

            series.getLabels().add("Th" + ym.format(MONTH_FMT));
            series.getGrossRevenue().add(g);
            series.getPlatformRevenue().add(pl);
            series.getStandaloneOrders().add(so);
            series.getTripOrders().add(to);
            series.getTotalOrders().add(tot);

            sumGross = sumGross.add(g);
            sumPlatform = sumPlatform.add(pl);
            sumOrders += tot;
        }
        series.setSumGross(sumGross);
        series.setSumPlatform(sumPlatform);
        series.setSumOrders(sumOrders);
        series.setHasData(sumGross.compareTo(BigDecimal.ZERO) > 0 || sumOrders > 0);
        return series;
    }

    private LocalDate resolvePaymentDate(Payment p) {
        LocalDateTime dt = p.getApprovedAt() != null ? p.getApprovedAt()
                : (p.getPaidAt() != null ? p.getPaidAt()
                : (p.getBooking() != null ? p.getBooking().getCreatedAt() : null));
        return dt != null ? dt.toLocalDate() : null;
    }

    private LocalDate resolveTripOrderDate(TripOrder order) {
        LocalDateTime dt = order.getConfirmedAt() != null ? order.getConfirmedAt() : order.getCreatedAt();
        return dt != null ? dt.toLocalDate() : null;
    }

    private BigDecimal resolveStandaloneCommission(Payment p) {
        if (p == null || p.getBooking() == null) return BigDecimal.ZERO;
        return resolveBookingCommission(p.getBooking());
    }

    private BigDecimal resolveBookingCommission(Booking b) {
        if (b == null) return BigDecimal.ZERO;
        if (b.getCommissionAmountSnapshot() != null && b.getCommissionAmountSnapshot().compareTo(BigDecimal.ZERO) > 0) {
            return b.getCommissionAmountSnapshot();
        }
        BigDecimal base = b.getCommissionBaseAmount() != null && b.getCommissionBaseAmount().compareTo(BigDecimal.ZERO) > 0
                ? b.getCommissionBaseAmount()
                : (b.getTotalBeforeDiscount() != null && b.getTotalBeforeDiscount().compareTo(BigDecimal.ZERO) > 0
                ? b.getTotalBeforeDiscount() : safe(b.getTotalAmount()));
        if (b.getCommissionRateSnapshot() != null) {
            return base.multiply(b.getCommissionRateSnapshot()).setScale(0, RoundingMode.HALF_UP);
        }
        return commissionService.calculateCommission(base, b.getRoom());
    }

    private String paymentLabel(PaymentStatus s) {
        if (s == null) return "Chưa rõ";
        return switch (s) {
            case PENDING_PAYMENT -> "Chờ thanh toán";
            case PENDING_ADMIN_APPROVAL, SUBMITTED -> "Chờ đối soát";
            case APPROVED -> "Đã thanh toán";
            case DEPOSIT_FORFEITED -> "Giữ cọc";
            case REFUND_PENDING -> "Chờ hoàn tiền";
            case REFUNDED -> "Đã hoàn tiền";
            case FAILED -> "Thanh toán lỗi";
            case EXPIRED -> "Quá hạn";
            case CANCELLED, REJECTED -> "Đã hủy";
            case NOT_REQUIRED -> "Tại cơ sở";
        };
    }

    private String paymentTone(PaymentStatus s) {
        if (s == null) return "neutral";
        return switch (s) {
            case APPROVED -> "success";
            case PENDING_PAYMENT, PENDING_ADMIN_APPROVAL, SUBMITTED -> "warning";
            case DEPOSIT_FORFEITED, REFUND_PENDING -> "warning";
            case FAILED, EXPIRED, CANCELLED, REJECTED -> "danger";
            case REFUNDED, NOT_REQUIRED -> "info";
        };
    }

    private String bookingStatusLabel(BookingStatus s) {
        if (s == null) return "Chưa rõ";
        return switch (s) {
            case PENDING_PAYMENT -> "Chờ thanh toán";
            case PENDING_ADMIN_APPROVAL -> "Cần đối soát";
            case CONFIRMED -> "Đã xác nhận";
            case CHECKED_IN -> "Đang lưu trú";
            case COMPLETED -> "Hoàn tất";
            case NO_SHOW -> "Không đến";
            case CANCELLED -> "Đã hủy";
        };
    }

    private String bookingStatusTone(BookingStatus s) {
        if (s == null) return "neutral";
        return switch (s) {
            case COMPLETED -> "success";
            case CONFIRMED, CHECKED_IN -> "info";
            case PENDING_PAYMENT, PENDING_ADMIN_APPROVAL -> "warning";
            case NO_SHOW, CANCELLED -> "danger";
        };
    }

    private String tripStatusLabel(TripOrderStatus s) {
        if (s == null) return "Chưa rõ";
        return switch (s) {
            case PENDING_PAYMENT -> "Chờ thanh toán";
            case CONFIRMED -> "Đã xác nhận";
            case COMPLETED -> "Hoàn tất";
            case CANCELLED -> "Đã hủy";
            case EXPIRED -> "Hết hạn giữ chỗ";
        };
    }

    private String tripStatusTone(TripOrderStatus s) {
        if (s == null) return "neutral";
        return switch (s) {
            case COMPLETED -> "success";
            case CONFIRMED -> "info";
            case PENDING_PAYMENT -> "warning";
            case CANCELLED, EXPIRED -> "danger";
        };
    }

    private BigDecimal safe(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private double round1(double val) {
        return Math.round(val * 10.0) / 10.0;
    }

    private String formatVnd(BigDecimal amount) {
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.of("vi", "VN"));
        nf.setMaximumFractionDigits(0);
        return nf.format(safe(amount)) + "đ";
    }
}
