package com.travelmate.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Báo cáo doanh thu tách bạch hệ sinh thái TravelMate (Admin):
 * - Lưu trú đặt lẻ (STANDALONE ROOM)
 * - Phần phòng lưu trú phát sinh từ Tour/Combo (TOUR/COMBO STAY - quyết toán Partner)
 * - Phần dịch vụ Tour du lịch (TOUR FEE - không chi cho Partner khách sạn)
 */
@Getter
@Setter
@NoArgsConstructor
public class EcosystemRevenueSummaryDto {

    private BigDecimal standaloneRoomGross = BigDecimal.ZERO;
    private BigDecimal standaloneRoomCommission = BigDecimal.ZERO;
    private BigDecimal standaloneRoomPartnerPayout = BigDecimal.ZERO;
    private long standaloneRoomCount = 0;

    private BigDecimal tourStayGross = BigDecimal.ZERO;
    private BigDecimal tourStayCommission = BigDecimal.ZERO;
    private BigDecimal tourStayPartnerPayout = BigDecimal.ZERO;
    private long tourStayCount = 0;

    private BigDecimal tourTicketGross = BigDecimal.ZERO;
    private BigDecimal tourAdminVoucherCost = BigDecimal.ZERO;
    private BigDecimal tourNetRevenue = BigDecimal.ZERO;
    private long tourOrderCount = 0;

    public BigDecimal getTotalStayGross() {
        return standaloneRoomGross.add(tourStayGross);
    }

    public BigDecimal getTotalPartnerPayout() {
        return standaloneRoomPartnerPayout.add(tourStayPartnerPayout);
    }

    public BigDecimal getTotalEcosystemGross() {
        return standaloneRoomGross.add(tourStayGross).add(tourTicketGross);
    }

    public BigDecimal getTotalPlatformRevenue() {
        return standaloneRoomCommission.add(tourStayCommission).add(tourNetRevenue);
    }
}
