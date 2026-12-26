package com.travelmate.service;

import com.travelmate.dto.EcosystemRevenueSummaryDto;
import com.travelmate.dto.PartnerRevenueSummaryDto;
import com.travelmate.dto.RevenueItemDto;
import com.travelmate.dto.SettlementDetailItemDto;
import com.travelmate.entity.*;
import com.travelmate.entity.enums.*;
import com.travelmate.repository.*;
import com.travelmate.security.CustomUserDetails;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Stage 7 — Partner Sync, Revenue Isolation & Multi-Partner Settlement")
class EcosystemRevenueAndSettlementTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private TourRepository tourRepository;
    @Autowired private TourDepartureRepository departureRepository;
    @Autowired private TourStaySegmentRepository segmentRepository;
    @Autowired private AccommodationRepository accommodationRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private TripOrderRepository tripOrderRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private PartnerSettlementRepository settlementRepository;
    @Autowired private PaymentService paymentService;
    @Autowired private RevenueService revenueService;
    @Autowired private SettlementService settlementService;

    @Test
    @DisplayName("Partner API hiển thị booking nguồn TOUR/COMBO, linked-tours và chặn sai vai trò (403)")
    void partnerApi_exposesTourBookingsAndLinkedTours_andEnforcesRoles() throws Exception {
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        User admin = userRepository.findByEmail("admin@travelmate.vn").orElseThrow();

        Tour multiTour = tourRepository.findByTourCodeIgnoreCase("TOUR-DLNT-4N3D").orElseThrow();
        TourDeparture dep = departureRepository.findByTour_IdOrderByDepartureDateAsc(multiTour.getId())
                .stream()
                .filter(d -> d.evaluateAvailability(multiTour, 2, java.time.LocalDateTime.now(TourDeparture.VIETNAM_ZONE)).bookable())
                .findFirst().orElseThrow();
        List<TourStaySegment> segs = segmentRepository.findByTour_IdOrderBySegmentOrderAsc(multiTour.getId());

        Accommodation lata = accommodationRepository.findFirstByNameIgnoreCase("LATA Hotel & Apartments").orElseThrow();
        Room lataRoom = roomRepository.findByAccommodationAndApprovalStatus(lata, ApprovalStatus.APPROVED).get(0);
        Accommodation vinpearl = accommodationRepository.findFirstByNameIgnoreCase("Vinpearl Resort & Spa Nha Trang").orElseThrow();
        Room vinRoom = roomRepository.findByAccommodationAndApprovalStatus(vinpearl, ApprovalStatus.APPROVED).get(0);

        User lataPartner = ensureDistinctPartnerFor(lata, "hotel_stage7@travelmate.vn", PropertyType.HOTEL);
        ensureDistinctPartnerFor(vinpearl, "resort_stage7@travelmate.vn", PropertyType.RESORT);

        TripOrder order = createAndPayMultiStopOrder(
                customer, multiTour, dep, segs, lata, lataRoom, vinpearl, vinRoom, "COMBO15");

        // Partner 1 (LATA) lọc ?source=TOUR -> thấy booking chặng 1 của mình, không thấy chặng của Vinpearl
        mockMvc.perform(get("/api/v1/partner/bookings")
                        .param("source", "TOUR")
                        .with(user(new CustomUserDetails(lataPartner))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].tripCode", hasItem(order.getTripCode())))
                .andExpect(jsonPath("$.data[?(@.tripCode == '" + order.getTripCode() + "')].bookingSource",
                        hasItem("TOUR")))
                .andExpect(jsonPath("$.data[?(@.tripCode == '" + order.getTripCode() + "')].bookingSourceLabel",
                        hasItem("Tour TravelMate")))
                .andExpect(jsonPath("$.data[?(@.tripCode == '" + order.getTripCode() + "')].accommodationName",
                        everyItem(is("LATA Hotel & Apartments"))));

        // Partner 1 xem các tour đang liên kết tới khách sạn của mình
        mockMvc.perform(get("/api/v1/partner/linked-tours")
                        .with(user(new CustomUserDetails(lataPartner))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].tourCode", hasItem("TOUR-DLNT-4N3D")))
                .andExpect(jsonPath("$.data[?(@.tourCode == 'TOUR-DLNT-4N3D')].confirmedStayBookingsCount",
                        hasItem(greaterThanOrEqualTo(1))));

        // Kiểm tra phân quyền chặt chẽ
        mockMvc.perform(get("/api/v1/partner/linked-tours")
                        .with(user(new CustomUserDetails(customer))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/partner/linked-tours")
                        .with(user(new CustomUserDetails(admin))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/tours/revenue-summary")
                        .with(user(new CustomUserDetails(lataPartner))))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Tour 4N3Đ đa đối tác + voucher ADMIN: cô lập doanh thu Partner 1/Partner 2 và quyết toán đúng chặng COMPLETED")
    void multiPartnerTourRevenueAndSettlement_isolatesPerPartnerAndCompletedStays() throws Exception {
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        User admin = userRepository.findByEmail("admin@travelmate.vn").orElseThrow();

        Tour multiTour = tourRepository.findByTourCodeIgnoreCase("TOUR-DLNT-4N3D").orElseThrow();
        TourDeparture dep = departureRepository.findByTour_IdOrderByDepartureDateAsc(multiTour.getId())
                .stream()
                .filter(d -> d.evaluateAvailability(multiTour, 2, java.time.LocalDateTime.now(TourDeparture.VIETNAM_ZONE)).bookable())
                .findFirst().orElseThrow();
        List<TourStaySegment> segs = segmentRepository.findByTour_IdOrderBySegmentOrderAsc(multiTour.getId());

        Accommodation lata = accommodationRepository.findFirstByNameIgnoreCase("LATA Hotel & Apartments").orElseThrow();
        Room lataRoom = roomRepository.findByAccommodationAndApprovalStatus(lata, ApprovalStatus.APPROVED).get(0);
        Accommodation vinpearl = accommodationRepository.findFirstByNameIgnoreCase("Vinpearl Resort & Spa Nha Trang").orElseThrow();
        Room vinRoom = roomRepository.findByAccommodationAndApprovalStatus(vinpearl, ApprovalStatus.APPROVED).get(0);

        User partner1 = createIsolatedPartner("p1_lata_stage7@travelmate.vn", "Partner LATA Stage7", PropertyType.HOTEL);
        User partner2 = createIsolatedPartner("p2_vin_stage7@travelmate.vn", "Partner Vinpearl Stage7", PropertyType.RESORT);
        lata.setOwner(partner1);
        lata.setPropertyType(PropertyType.HOTEL);
        vinpearl.setOwner(partner2);
        vinpearl.setPropertyType(PropertyType.RESORT);
        accommodationRepository.saveAndFlush(lata);
        accommodationRepository.saveAndFlush(vinpearl);

        PartnerRevenueSummaryDto p1Before = revenueService.calculatePartnerRevenueSummary(partner1);
        PartnerRevenueSummaryDto p2Before = revenueService.calculatePartnerRevenueSummary(partner2);

        TripOrder order = createAndPayMultiStopOrder(
                customer, multiTour, dep, segs, lata, lataRoom, vinpearl, vinRoom, "COMBO15");

        List<Booking> stayBookings = bookingRepository.findByTripOrder_IdOrderByCheckInAsc(order.getId());
        assertThat(stayBookings).hasSize(2);
        Booking lataStay = stayBookings.stream()
                .filter(b -> b.getAccommodation().getId().equals(lata.getId()))
                .findFirst().orElseThrow();
        Booking vinStay = stayBookings.stream()
                .filter(b -> b.getAccommodation().getId().equals(vinpearl.getId()))
                .findFirst().orElseThrow();

        // 1. Cô lập doanh thu: Partner 1 CHỈ tăng đúng phần phòng LATA (không dính phí tour, không dính Vinpearl, không bị trừ voucher Admin COMBO15)
        PartnerRevenueSummaryDto p1After = revenueService.calculatePartnerRevenueSummary(partner1);
        assertThat(p1After.getTotalBookings()).isEqualTo(p1Before.getTotalBookings() + 1L);
        assertThat(p1After.getTotalGross().subtract(p1Before.getTotalGross()))
                .isEqualByComparingTo(lataStay.getPaidAmount());
        assertThat(p1After.getTotalCommission().subtract(p1Before.getTotalCommission()))
                .isEqualByComparingTo(lataStay.getCommissionAmountSnapshot());
        assertThat(p1After.getTotalVoucherDeduction().subtract(p1Before.getTotalVoucherDeduction()))
                .isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(p1After.getTotalPayout().subtract(p1Before.getTotalPayout()))
                .isEqualByComparingTo(lataStay.getPartnerPayoutSnapshot());

        List<RevenueItemDto> p1Items = revenueService.getRevenueItemsForPartner(partner1);
        RevenueItemDto lataRevItem = p1Items.stream()
                .filter(it -> lataStay.getBookingCode().equals(it.getBookingCode()))
                .findFirst().orElse(null);
        assertThat(lataRevItem).isNotNull();
        assertThat(lataRevItem.getBookingSource()).isEqualTo("TOUR");
        assertThat(lataRevItem.getTripCode()).isEqualTo(order.getTripCode());
        assertThat(lataRevItem.getGrossAmount()).isEqualByComparingTo(lataStay.getPaidAmount());
        assertThat(lataRevItem.getVoucherDeductionAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(lataRevItem.getPartnerNetAmount()).isEqualByComparingTo(lataStay.getPartnerPayoutSnapshot());
        assertThat(p1Items.stream().noneMatch(it -> vinStay.getBookingCode().equals(it.getBookingCode()))).isTrue();

        // Partner 2 CHỈ tăng đúng phần phòng Vinpearl
        PartnerRevenueSummaryDto p2After = revenueService.calculatePartnerRevenueSummary(partner2);
        assertThat(p2After.getTotalBookings()).isEqualTo(p2Before.getTotalBookings() + 1L);
        assertThat(p2After.getTotalGross().subtract(p2Before.getTotalGross()))
                .isEqualByComparingTo(vinStay.getPaidAmount());
        assertThat(p2After.getTotalPayout().subtract(p2Before.getTotalPayout()))
                .isEqualByComparingTo(vinStay.getPartnerPayoutSnapshot());

        // 2. Cô lập quyết toán tháng trước theo từng chặng:
        YearMonth lastMonth = YearMonth.now().minusMonths(1);
        LocalDate periodStart = lastMonth.atDay(1);
        LocalDate periodEnd = lastMonth.atEndOfMonth();
        LocalDateTime lastMonthPaidAt = lastMonth.atDay(15).atTime(10, 0);

        Payment unifiedPayment = paymentRepository.findByTripOrder_Id(order.getId()).orElseThrow();
        unifiedPayment.setPaidAt(lastMonthPaidAt);
        unifiedPayment.setApprovedAt(lastMonthPaidAt);
        paymentRepository.saveAndFlush(unifiedPayment);

        // Chụp baseline quyết toán kỳ tháng trước (khi cả 2 chặng tour đều chưa COMPLETED)
        clearSettlement(partner1, periodStart, periodEnd);
        clearSettlement(partner2, periodStart, periodEnd);
        settlementService.generateMonthlySettlements();

        PartnerSettlement p1Base = findSettlement(partner1, periodStart, periodEnd);
        PartnerSettlement p2Base = findSettlement(partner2, periodStart, periodEnd);
        BigDecimal p1BaseGross = p1Base != null ? p1Base.getGrossAmount() : BigDecimal.ZERO;
        BigDecimal p1BaseComm = p1Base != null ? p1Base.getCommissionAmount() : BigDecimal.ZERO;
        BigDecimal p1BaseVoucher = p1Base != null ? p1Base.getVoucherDeductionAmount() : BigDecimal.ZERO;
        BigDecimal p1BasePayout = p1Base != null ? p1Base.getPayoutAmount() : BigDecimal.ZERO;
        BigDecimal p2BaseGross = p2Base != null ? p2Base.getGrossAmount() : BigDecimal.ZERO;
        BigDecimal p2BasePayout = p2Base != null ? p2Base.getPayoutAmount() : BigDecimal.ZERO;

        clearSettlement(partner1, periodStart, periodEnd);
        clearSettlement(partner2, periodStart, periodEnd);

        // Chặng 1 (LATA) đã trả phòng COMPLETED; Chặng 2 (Vinpearl) vẫn CONFIRMED chưa trả phòng
        lataStay.setBookingStatus(BookingStatus.COMPLETED);
        bookingRepository.saveAndFlush(lataStay);

        settlementService.generateMonthlySettlements();

        PartnerSettlement p1Settlement = findSettlement(partner1, periodStart, periodEnd);
        PartnerSettlement p2SettlementBeforeCheckout = findSettlement(partner2, periodStart, periodEnd);

        assertThat(p1Settlement).isNotNull();
        assertThat(p1Settlement.getGrossAmount().subtract(p1BaseGross))
                .isEqualByComparingTo(lataStay.getPaidAmount());
        assertThat(p1Settlement.getCommissionAmount().subtract(p1BaseComm))
                .isEqualByComparingTo(lataStay.getCommissionAmountSnapshot());
        assertThat(p1Settlement.getVoucherDeductionAmount().subtract(p1BaseVoucher))
                .isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(p1Settlement.getPayoutAmount().subtract(p1BasePayout))
                .isEqualByComparingTo(lataStay.getPartnerPayoutSnapshot());

        List<SettlementDetailItemDto> p1Breakdown = settlementService.getBreakdownForSettlement(p1Settlement);
        assertThat(p1Breakdown.stream().anyMatch(it -> lataStay.getBookingCode().equals(it.getBookingCode()))).isTrue();
        assertThat(p1Breakdown.stream().noneMatch(it -> vinStay.getBookingCode().equals(it.getBookingCode()))).isTrue();

        // Partner 2 CHƯA được quyết toán phần Vinpearl khi chặng 2 vẫn CONFIRMED
        assertThat(p2SettlementBeforeCheckout != null ? p2SettlementBeforeCheckout.getGrossAmount() : BigDecimal.ZERO)
                .isEqualByComparingTo(p2BaseGross);

        // Chặng 2 (Vinpearl) hoàn tất check-out COMPLETED -> chạy quyết toán cho Partner 2 (không tạo trùng cho Partner 1)
        clearSettlement(partner2, periodStart, periodEnd);
        vinStay.setBookingStatus(BookingStatus.COMPLETED);
        bookingRepository.saveAndFlush(vinStay);

        long p1SettlementCountBefore = settlementRepository.findByPartnerOrderByCreatedAtDesc(partner1).size();
        settlementService.generateMonthlySettlements();
        assertThat(settlementRepository.findByPartnerOrderByCreatedAtDesc(partner1)).hasSize((int) p1SettlementCountBefore);

        PartnerSettlement p2SettlementAfterCheckout = findSettlement(partner2, periodStart, periodEnd);
        assertThat(p2SettlementAfterCheckout).isNotNull();
        assertThat(p2SettlementAfterCheckout.getGrossAmount().subtract(p2BaseGross))
                .isEqualByComparingTo(vinStay.getPaidAmount());
        assertThat(p2SettlementAfterCheckout.getPayoutAmount().subtract(p2BasePayout))
                .isEqualByComparingTo(vinStay.getPartnerPayoutSnapshot());
        List<SettlementDetailItemDto> p2Breakdown = settlementService.getBreakdownForSettlement(p2SettlementAfterCheckout);
        assertThat(p2Breakdown.stream().anyMatch(it -> vinStay.getBookingCode().equals(it.getBookingCode()))).isTrue();

        // 3. Admin API tổng hợp doanh thu hệ sinh thái tách bạch phòng lẻ / phòng tour / vé tour
        mockMvc.perform(get("/api/v1/admin/tours/revenue-summary")
                        .with(user(new CustomUserDetails(admin))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tourStayCount", greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.data.tourOrderCount", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.tourAdminVoucherCost", greaterThanOrEqualTo(500000)));

        EcosystemRevenueSummaryDto eco = revenueService.calculateEcosystemRevenueSummary();
        BigDecimal expectedTourStayGrossAtLeast = lataStay.getPaidAmount().add(vinStay.getPaidAmount());
        assertThat(eco.getTourStayGross()).isGreaterThanOrEqualTo(expectedTourStayGrossAtLeast);
        assertThat(eco.getTourTicketGross()).isGreaterThanOrEqualTo(order.getTourSubtotal());
        assertThat(eco.getTourAdminVoucherCost()).isGreaterThanOrEqualTo(order.getDiscountAmount());
        assertThat(eco.getTourNetRevenue())
                .isEqualByComparingTo(eco.getTourTicketGross().subtract(eco.getTourAdminVoucherCost()));
    }

    private TripOrder createAndPayMultiStopOrder(User customer,
                                                 Tour multiTour,
                                                 TourDeparture dep,
                                                 List<TourStaySegment> segs,
                                                 Accommodation lata,
                                                 Room lataRoom,
                                                 Accommodation vinpearl,
                                                 Room vinRoom,
                                                 String voucherCode) throws Exception {
        String body = """
                {
                  "tourId": %d,
                  "departureId": %d,
                  "adults": 2,
                  "children": 0,
                  "paymentOption": "FULL_PAYMENT",
                  "customerName": "Nguyễn Văn An",
                  "customerPhone": "0912345678",
                  "customerEmail": "user@travelmate.vn",
                  "voucherCode": "%s",
                  "staySelections": [
                    {"segmentId": %d, "accommodationId": %d, "roomId": %d, "roomQuantity": 1},
                    {"segmentId": %d, "accommodationId": %d, "roomId": %d, "roomQuantity": 1}
                  ]
                }
                """.formatted(
                multiTour.getId(), dep.getId(), voucherCode,
                segs.get(0).getId(), lata.getId(), lataRoom.getId(),
                segs.get(1).getId(), vinpearl.getId(), vinRoom.getId()
        );

        mockMvc.perform(post("/api/v1/trip-orders")
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());

        TripOrder created = tripOrderRepository.findByUserOrderByCreatedAtDesc(customer).get(0);
        Payment unifiedPayment = paymentRepository.findByTripOrder_Id(created.getId()).orElseThrow();
        boolean paid = paymentService.markGatewaySuccess(unifiedPayment.getVnpTxnRef(), Map.of(
                "vnp_ResponseCode", "00",
                "vnp_TransactionStatus", "00",
                "vnp_TransactionNo", "VNP_ST7_" + created.getId()
        ));
        assertThat(paid).isTrue();
        return tripOrderRepository.findById(created.getId()).orElseThrow();
    }

    private User ensureDistinctPartnerFor(Accommodation acc, String fallbackEmail, PropertyType type) {
        if (acc.getOwner() != null && acc.getOwner().getPartnerPropertyType() == type) {
            return acc.getOwner();
        }
        User partner = createIsolatedPartner(fallbackEmail, "Partner " + type.name(), type);
        acc.setOwner(partner);
        acc.setPropertyType(type);
        accommodationRepository.saveAndFlush(acc);
        return partner;
    }

    private User createIsolatedPartner(String email, String name, PropertyType type) {
        return userRepository.findByEmail(email).orElseGet(() -> {
            User p = new User();
            p.setEmail(email);
            p.setPassword("$2a$10$dummyHashedPasswordForIntegrationTestOnly0000000000");
            p.setName(name);
            p.setShortName(name);
            p.setRole(User.Role.PARTNER);
            p.setPartnerPropertyType(type);
            p.setStatus("ACTIVE");
            return userRepository.saveAndFlush(p);
        });
    }

    private PartnerSettlement findSettlement(User partner, LocalDate periodStart, LocalDate periodEnd) {
        return settlementRepository.findByPartnerOrderByCreatedAtDesc(partner).stream()
                .filter(s -> periodStart.equals(s.getPeriodStart()) && periodEnd.equals(s.getPeriodEnd()))
                .findFirst().orElse(null);
    }

    private void clearSettlement(User partner, LocalDate periodStart, LocalDate periodEnd) {
        List<PartnerSettlement> matches = settlementRepository.findByPartnerOrderByCreatedAtDesc(partner).stream()
                .filter(s -> periodStart.equals(s.getPeriodStart()) && periodEnd.equals(s.getPeriodEnd()))
                .toList();
        if (!matches.isEmpty()) {
            settlementRepository.deleteAllInBatch(matches);
            settlementRepository.flush();
        }
    }
}
