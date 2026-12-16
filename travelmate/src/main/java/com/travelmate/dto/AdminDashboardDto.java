package com.travelmate.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
public class AdminDashboardDto {

    // Top 4 KPI metrics (zero double-counting)
    private BigDecimal totalOnlineRevenue = BigDecimal.ZERO;
    private BigDecimal platformRevenue = BigDecimal.ZERO;
    private BigDecimal pendingSettlementAmount = BigDecimal.ZERO;
    private long pendingSettlementBatchCount;
    private BigDecimal pendingSettlementBatchAmount = BigDecimal.ZERO;
    private long paidSettlementBatchCount;

    private long totalEcosystemOrders;
    private long standaloneOrderCount;
    private long tripOrderCount;
    private long totalRevenueTransactions;

    // 3-Stream breakdown + financial separation
    private BigDecimal standaloneRoomGross = BigDecimal.ZERO;
    private BigDecimal standaloneRoomCommission = BigDecimal.ZERO;
    private BigDecimal standaloneRoomPayout = BigDecimal.ZERO;
    private long standaloneRoomPaidCount;

    private BigDecimal tourStayGross = BigDecimal.ZERO;
    private BigDecimal tourStayCommission = BigDecimal.ZERO;
    private BigDecimal tourStayPayout = BigDecimal.ZERO;
    private long tourStayPaidCount;

    private BigDecimal tourNetRevenue = BigDecimal.ZERO;
    private BigDecimal tourAdminVoucherCost = BigDecimal.ZERO;
    private long tourPaidOrderCount;

    private double standaloneSharePercent;
    private double tourStaySharePercent;
    private double tourServiceSharePercent;

    // Platform supply context
    private long approvedAccommodationsCount;
    private long activeToursCount;
    private long totalToursCount;
    private long totalCustomersCount;
    private long totalPartnersCount;

    // Actionable Work Queue & Alerts
    private long pendingAdminApprovalBookings;
    private long refundPendingTotal;
    private long refundPendingBookings;
    private long refundPendingTripOrders;
    private long pendingAccommodationsCount;
    private long pendingRoomsCount;
    private long pendingWithdrawalsCount;
    private BigDecimal pendingWithdrawalsAmount = BigDecimal.ZERO;
    private long openSupportTicketsCount;
    private boolean sandboxMode;

    private List<WorkQueueItem> workQueue = new ArrayList<>();
    private List<OperationalAlert> alerts = new ArrayList<>();
    private List<RecentOrderItem> recentOrders = new ArrayList<>();
    private Map<String, ChartPeriodSeries> chartPeriods = new LinkedHashMap<>();

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WorkQueueItem {
        private String id;
        private String title;
        private String subtitle;
        private long count;
        private String badgeText;
        private String tone; // warning | danger | info | neutral | success
        private String url;
        private String icon;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OperationalAlert {
        private String title;
        private String detail;
        private String tone; // warning | danger | info
        private String url;
        private String actionLabel;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecentOrderItem {
        private String code;
        private String serviceTypeLabel; // Phòng lẻ | Tour & Combo
        private String serviceTone;      // info | ocean
        private String title;
        private String customerName;
        private BigDecimal amount;
        private String paymentLabel;
        private String paymentTone;
        private String statusLabel;
        private String statusTone;
        private String detailUrl;
        private LocalDateTime createdAt;
        private String createdAtDisplay;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    public static class ChartPeriodSeries {
        private String key;
        private String label;
        private List<String> labels = new ArrayList<>();
        private List<BigDecimal> grossRevenue = new ArrayList<>();
        private List<BigDecimal> platformRevenue = new ArrayList<>();
        private List<Long> totalOrders = new ArrayList<>();
        private List<Long> standaloneOrders = new ArrayList<>();
        private List<Long> tripOrders = new ArrayList<>();
        private BigDecimal sumGross = BigDecimal.ZERO;
        private BigDecimal sumPlatform = BigDecimal.ZERO;
        private long sumOrders;
        private boolean hasData;
    }
}
