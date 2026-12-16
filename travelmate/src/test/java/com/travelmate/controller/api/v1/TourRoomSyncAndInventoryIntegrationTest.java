package com.travelmate.controller.api.v1;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.travelmate.dto.EcosystemRevenueSummaryDto;
import com.travelmate.dto.SettlementDetailItemDto;
import com.travelmate.dto.api.TourDtos.*;
import com.travelmate.dto.api.TourLinkDtos.*;
import com.travelmate.entity.*;
import com.travelmate.entity.enums.*;
import com.travelmate.repository.*;
import com.travelmate.security.CustomUserDetails;
import com.travelmate.service.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Tour <-> Room Sync, Pricing & Settlement Integrity Integration Tests")
class TourRoomSyncAndInventoryIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private AccommodationRepository accommodationRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private TravelDestinationRepository destinationRepository;
    @Autowired private TourCategoryRepository tourCategoryRepository;
    @Autowired private TourRepository tourRepository;
    @Autowired private TourDepartureRepository departureRepository;
    @Autowired private TourStaySegmentRepository segmentRepository;
    @Autowired private TourAccommodationLinkRepository linkRepository;
    @Autowired private TripOrderRepository tripOrderRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private PartnerSettlementRepository settlementRepository;
    @Autowired private TourService tourService;
    @Autowired private TourLinkService tourLinkService;
    @Autowired private PaymentService paymentService;
    @Autowired private SettlementService settlementService;
    @Autowired private RevenueService revenueService;

    @Test
    @DisplayName("Đồng bộ giá & tồn phòng LATA qua Customer Lưu trú, Customer Tour, Partner Availability & Quote")
    void lataHotel_customerStay_tourStay_andPartnerAvailability_matchIdentically() throws Exception {
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        User partner = userRepository.findByEmail("partner@travelmate.vn").orElseThrow();
        Accommodation lata = accommodationRepository.findFirstByNameIgnoreCase("LATA Hotel & Apartments").orElseThrow();
        Tour dlTour = tourRepository.findByTourCodeIgnoreCase("TOUR-DL-3N2D").orElseThrow();
        TourDeparture dep = departureRepository.findByTour_IdOrderByDepartureDateAsc(dlTour.getId())
                .stream()
                .filter(d -> d.evaluateAvailability(dlTour, 2, LocalDateTime.now(TourDeparture.VIETNAM_ZONE)).bookable())
                .findFirst().orElseThrow();

        TourStaySegment seg = segmentRepository.findByTour_IdOrderBySegmentOrderAsc(dlTour.getId()).get(0);
        LocalDate checkIn = seg.resolveCheckIn(dep.getDepartureDate());
        LocalDate checkOut = seg.resolveCheckOut(dep.getDepartureDate());

        // 1. Customer App Lưu trú (/api/v1/accommodations/{id}) phải trả về đủ 4 phòng LATA kể cả khi available_quantity DB < 0
        MvcResult accRes = mockMvc.perform(get("/api/v1/accommodations/{id}", lata.getId())
                        .param("checkIn", checkIn.toString())
                        .param("checkOut", checkOut.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rooms", hasSize(4)))
                .andReturn();
        JsonNode accRooms = objectMapper.readTree(accRes.getResponse().getContentAsString()).path("data").path("rooms");

        // 2. Customer App Đặt Tour (/api/v1/tours/{id}/linked-accommodations)
        MvcResult tourStayRes = mockMvc.perform(get("/api/v1/tours/{id}/linked-accommodations", dlTour.getId())
                        .param("departureId", dep.getId().toString()))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode tourAccs = objectMapper.readTree(tourStayRes.getResponse().getContentAsString())
                .path("data").path("segments").get(0).path("accommodations");
        JsonNode tourLataRooms = null;
        for (JsonNode a : tourAccs) {
            if (a.path("accommodationId").asLong() == lata.getId()) {
                tourLataRooms = a.path("availableRooms");
                break;
            }
        }
        assertThat(tourLataRooms).isNotNull();
        assertThat(tourLataRooms.size()).isEqualTo(4);

        // 3. Partner Availability (/api/v1/partner/availability)
        MvcResult partAvailRes = mockMvc.perform(get("/api/v1/partner/availability")
                        .with(user(new CustomUserDetails(partner)))
                        .param("checkIn", checkIn.toString())
                        .param("checkOut", checkOut.toString()))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode partAvailList = objectMapper.readTree(partAvailRes.getResponse().getContentAsString()).path("data");

        // Đối chiếu từng phòng LATA giữa 3 API: Customer Lưu trú == Customer Tour == Partner Availability
        for (JsonNode cRoom : accRooms) {
            long roomId = cRoom.path("id").asLong();
            long price = cRoom.path("pricePerNight").asLong();
            int availInRange = cRoom.path("availableInRange").asInt();

            JsonNode tRoom = findByLong(tourLataRooms, "roomId", roomId);
            JsonNode pRoom = findByLong(partAvailList, "roomId", roomId);

            assertThat(tRoom).isNotNull();
            assertThat(pRoom).isNotNull();
            assertThat(tRoom.path("pricePerNight").asLong()).isEqualTo(price);
            assertThat(pRoom.path("pricePerNight").asLong()).isEqualTo(price);
            assertThat(tRoom.path("availableQuantity").asInt()).isEqualTo(availInRange);
            assertThat(pRoom.path("availableQuantity").asInt()).isEqualTo(availInRange);
            assertThat(tRoom.path("effectiveNightlyPrice").asLong()).isGreaterThan(0L);
            assertThat(availInRange).isGreaterThan(0);
        }

        // 4. Báo giá TripOrder khớp từng chặng
        JsonNode firstTourRoom = tourLataRooms.get(0);
        String quoteBody = """
                {
                  "tourId": %d,
                  "departureId": %d,
                  "adults": 2,
                  "children": 0,
                  "paymentOption": "FULL_PAYMENT",
                  "staySelections": [{"segmentId": %d, "accommodationId": %d, "roomId": %d, "roomQuantity": 1}]
                }
                """.formatted(dlTour.getId(), dep.getId(), seg.getId(), lata.getId(), firstTourRoom.path("roomId").asLong());
        long expectedStaySub = firstTourRoom.path("effectiveNightlyPrice").asLong() * seg.getNights();
        mockMvc.perform(post("/api/v1/trip-orders/quote")
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(quoteBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookable", is(true)))
                .andExpect(jsonPath("$.data.accommodationSubtotal", is((int) expectedStaySub)))
                .andExpect(jsonPath("$.data.staySegments[0].availableRoomsInRange",
                        is(firstTourRoom.path("availableQuantity").asInt())));
    }

    @Test
    @DisplayName("stayIncludedInTourPrice=true: Khách trả 0đ thêm nhưng Partner vẫn giữ đúng giá trị phòng & payout đối soát")
    void includedStaySegment_zeroCustomerExtraCharge_preservesNonZeroPartnerSettlement() throws Exception {
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        User admin = userRepository.findByEmail("admin@travelmate.vn").orElseThrow();
        Accommodation lata = accommodationRepository.findFirstByNameIgnoreCase("LATA Hotel & Apartments").orElseThrow();
        User lataPartner = lata.getOwner();
        Room lataRoom = roomRepository.findByAccommodationAndApprovalStatus(lata, ApprovalStatus.APPROVED).get(0);
        TravelDestination dalat = destinationRepository.findBySlug("da-lat").orElseThrow();
        TourCategory cat = tourCategoryRepository.findByCodeIgnoreCase("RESORT_COMBO").orElseThrow();

        LocalDate depDate = LocalDate.now().plusDays(14);
        TourDetailDto tourDto = tourService.createTour(new TourUpsertRequest(
                "TOUR-INC-FIN-" + (System.nanoTime() % 100000),
                "Tour Trọn Gồm Phòng 3N2Đ",
                null,
                TourType.COMBO_TOUR_STAY,
                "TP.HCM", "Đà Lạt", dalat.getId(), "Đà Lạt",
                "Bao gồm phòng khách sạn", "Chi tiết", null, List.of(), "3N2Đ", 3, 2, true,
                "Bao gồm phòng", "Xe", "TravelMate", "Phòng", "Cá nhân",
                new BigDecimal("4000000"), new BigDecimal("2500000"), 12,
                "Miễn phí trước 72h", 72, TourStatus.ACTIVE, false,
                List.of(new TourItineraryDayInput(1, "N1", "Đà Lạt", "A", "S", "Đà Lạt", "N1")),
                List.of(new TourDepartureUpsertRequest(
                        "DEP-INCFIN-" + (System.nanoTime() % 100000), depDate, "07:00", "Q1",
                        new BigDecimal("4000000"), new BigDecimal("2500000"), 12,
                        TourDepartureStatus.OPEN, null, 10.77, 106.70, true)),
                cat.getId(), List.of(dalat.getId())
        ));
        var segs = tourLinkService.replaceStaySegments(tourDto.id(), List.of(
                new StaySegmentUpsertRequest(1, "Đà Lạt 2 đêm (Included)", "Đà Lạt", dalat.getId(), 0, 2, true, "Bao gồm", true)
        ));
        tourLinkService.linkAccommodation(tourDto.id(), new LinkAccommodationRequest(
                segs.get(0).id(), lata.getId(), lataRoom.getId(), TourAccommodationRole.STANDARD,
                new BigDecimal("5.00"), 1, true, true, "Combo"
        ));

        EcosystemRevenueSummaryDto revBefore = revenueService.calculateEcosystemRevenueSummary();

        String createJson = """
                {
                  "tourId": %d, "departureId": %d, "adults": 2, "children": 0,
                  "paymentOption": "FULL_PAYMENT",
                  "customerName": "Khách Bao Gồm", "customerPhone": "0908887766", "customerEmail": "user@travelmate.vn",
                  "staySelections": [{"segmentId": %d, "accommodationId": %d, "roomId": %d, "roomQuantity": 1}]
                }
                """.formatted(tourDto.id(), tourDto.departures().get(0).id(), segs.get(0).id(), lata.getId(), lataRoom.getId());

        MvcResult res = mockMvc.perform(post("/api/v1/trip-orders")
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.tourSubtotal", is(8000000)))
                .andExpect(jsonPath("$.data.accommodationSubtotal", is(0)))
                .andExpect(jsonPath("$.data.totalAmount", is(8000000)))
                .andExpect(jsonPath("$.data.roomBookings[0].stayIncludedInTourPrice", is(true)))
                .andExpect(jsonPath("$.data.roomBookings[0].totalAmount", is(0)))
                .andReturn();

        long tripOrderId = objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("id").asLong();
        Booking stayBooking = bookingRepository.findByTripOrder_IdOrderByCheckInAsc(tripOrderId).get(0);

        // Giá trị phòng hợp đồng = effectiveNightly * 2 đêm * 1 phòng; Partner payout & commission KHÔNG bị ghi đè về 0
        BigDecimal expectedContract = TourLinkService.applyComboDiscount(lataRoom.getPricePerNight(), new BigDecimal("5.00"))
                .multiply(BigDecimal.valueOf(2));
        assertThat(stayBooking.getCommissionBaseAmount()).isEqualByComparingTo(expectedContract);
        assertThat(stayBooking.getCommissionAmountSnapshot()).isGreaterThan(BigDecimal.ZERO);
        assertThat(stayBooking.getPartnerPayoutSnapshot()).isEqualByComparingTo(
                expectedContract.subtract(stayBooking.getCommissionAmountSnapshot()));

        // Thanh toán & hoàn tất -> kiểm tra Revenue Isolation (tổng thu hệ thống đúng 8.000.000) & Settlement Partner > 0
        Payment unified = paymentRepository.findByTripOrder_Id(tripOrderId).orElseThrow();
        paymentService.markGatewaySuccess(unified.getVnpTxnRef(), java.util.Map.of(
                "vnp_ResponseCode", "00", "vnp_TransactionStatus", "00", "vnp_TransactionNo", "VNP-INC-1"));
        EcosystemRevenueSummaryDto revAfter = revenueService.calculateEcosystemRevenueSummary();
        BigDecimal totalRevIncrease = revAfter.getTourTicketGross().subtract(revBefore.getTourTicketGross())
                .add(revAfter.getTourStayGross().subtract(revBefore.getTourStayGross()));
        assertThat(totalRevIncrease).isEqualByComparingTo("8000000");

        YearMonth lastMonth = YearMonth.now().minusMonths(1);
        unified.setPaidAt(lastMonth.atDay(10).atTime(10, 0));
        unified.setApprovedAt(lastMonth.atDay(10).atTime(10, 0));
        paymentRepository.saveAndFlush(unified);

        stayBooking.setCheckIn(LocalDate.now());
        stayBooking.setBookingStatus(BookingStatus.COMPLETED);
        bookingRepository.saveAndFlush(stayBooking);

        settlementRepository.findByPartnerOrderByCreatedAtDesc(lataPartner).stream()
                .filter(s -> lastMonth.atDay(1).equals(s.getPeriodStart()) && lastMonth.atEndOfMonth().equals(s.getPeriodEnd()))
                .forEach(settlementRepository::delete);
        settlementService.generateMonthlySettlements();
        PartnerSettlement settlement = settlementRepository.findByPartnerOrderByCreatedAtDesc(lataPartner).stream()
                .filter(s -> lastMonth.atDay(1).equals(s.getPeriodStart()) && lastMonth.atEndOfMonth().equals(s.getPeriodEnd()))
                .findFirst().orElseThrow();
        List<SettlementDetailItemDto> breakdown = settlementService.getBreakdownForSettlement(settlement);
        SettlementDetailItemDto row = breakdown.stream()
                .filter(it -> stayBooking.getBookingCode().equals(it.getBookingCode()))
                .findFirst().orElseThrow();
        assertThat(row.getPartnerPayout()).isEqualByComparingTo(stayBooking.getPartnerPayoutSnapshot());
    }

    @Test
    @DisplayName("Partner cập nhật tồn kho & giá phòng đồng bộ ngay sang Lưu trú và Đặt Tour; rollback toàn bộ khi chặng 2 hết phòng")
    void partnerUpdateRoomStockAndPrice_syncsEverywhere_andSecondSegmentSoldOutRollsBackAll() throws Exception {
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        User partner = userRepository.findByEmail("partner@travelmate.vn").orElseThrow();
        Accommodation lata = accommodationRepository.findFirstByNameIgnoreCase("LATA Hotel & Apartments").orElseThrow();
        Room lataStd = roomRepository.findByAccommodationAndApprovalStatus(lata, ApprovalStatus.APPROVED).get(0);
        Tour dlTour = tourRepository.findByTourCodeIgnoreCase("TOUR-DL-3N2D").orElseThrow();
        TourDeparture dep = departureRepository.findByTour_IdOrderByDepartureDateAsc(dlTour.getId())
                .stream()
                .filter(d -> d.evaluateAvailability(dlTour, 2, LocalDateTime.now(TourDeparture.VIETNAM_ZONE)).bookable())
                .findFirst().orElseThrow();
        TourStaySegment seg = segmentRepository.findByTour_IdOrderBySegmentOrderAsc(dlTour.getId()).get(0);
        LocalDate checkIn = seg.resolveCheckIn(dep.getDepartureDate());
        LocalDate checkOut = seg.resolveCheckOut(dep.getDepartureDate());

        // 1. Partner cập nhật tồn kho thực tế LATA-STD = 3, giá = 700,000
        String updateJson = """
                {
                  "roomName": "%s",
                  "bedType": "%s",
                  "capacity": %d,
                  "pricePerNight": 700000,
                  "availableQuantity": 3,
                  "roomCategory": "STANDARD",
                  "description": "Updated for sync test"
                }
                """.formatted(lataStd.getRoomName(), lataStd.getBedType(), lataStd.getCapacity());
        mockMvc.perform(put("/api/v1/partner/rooms/{roomId}", lataStd.getId())
                        .with(user(new CustomUserDetails(partner)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalQuantity", is(3)))
                .andExpect(jsonPath("$.data.pricePerNight", is(700000)));

        // Customer Lưu trú & Customer Tour đều thấy ngay còn 3 phòng & giá mới 700,000 (-5% = 665,000)
        mockMvc.perform(get("/api/v1/accommodations/{id}", lata.getId())
                        .param("checkIn", checkIn.toString())
                        .param("checkOut", checkOut.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rooms[?(@.id == " + lataStd.getId() + ")].availableInRange", hasItem(3)))
                .andExpect(jsonPath("$.data.rooms[?(@.id == " + lataStd.getId() + ")].pricePerNight", hasItem(700000)));

        mockMvc.perform(get("/api/v1/tours/{id}/linked-accommodations", dlTour.getId())
                        .param("departureId", dep.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.segments[0].accommodations[?(@.accommodationId == " + lata.getId() + ")].availableRooms[?(@.roomId == " + lataStd.getId() + ")].availableQuantity", hasItem(3)))
                .andExpect(jsonPath("$.data.segments[0].accommodations[?(@.accommodationId == " + lata.getId() + ")].availableRooms[?(@.roomId == " + lataStd.getId() + ")].effectiveNightlyPrice", hasItem(665000)));

        // 2. Tour 2 chặng: chặng 1 còn 2 phòng, chặng 2 còn 0 phòng -> tạo TripOrder phải rollback hoàn toàn
        Accommodation ntEmptyAcc = new Accommodation();
        ntEmptyAcc.setName("KS Nha Trang Hết Phòng");
        ntEmptyAcc.setCity("Nha Trang");
        ntEmptyAcc.setPropertyType(PropertyType.HOTEL);
        ntEmptyAcc.setApprovalStatus(ApprovalStatus.APPROVED);
        ntEmptyAcc.setOwner(partner);
        ntEmptyAcc = accommodationRepository.save(ntEmptyAcc);

        Room ntZeroRoom = new Room();
        ntZeroRoom.setRoomCode("NTZERO" + (System.nanoTime() % 10000));
        ntZeroRoom.setRoomName("Zero Stock Room");
        ntZeroRoom.setCapacity(2);
        ntZeroRoom.setPricePerNight(new BigDecimal("900000"));
        ntZeroRoom.setAvailableQuantity(0);
        ntZeroRoom.setAvailableForBooking(true);
        ntZeroRoom.setApprovalStatus(ApprovalStatus.APPROVED);
        ntZeroRoom.setAccommodation(ntEmptyAcc);
        ntZeroRoom = roomRepository.save(ntZeroRoom);

        TravelDestination dalat = destinationRepository.findBySlug("da-lat").orElseThrow();
        TravelDestination nhaTrang = destinationRepository.findBySlug("nha-trang").orElseThrow();
        TourCategory cat = tourCategoryRepository.findAll().get(0);
        LocalDate depDate = LocalDate.now().plusDays(20);
        TourDetailDto rbTour = tourService.createTour(new TourUpsertRequest(
                "TOUR-RB-" + (System.nanoTime() % 100000),
                "Tour Rollback Multi-Segment",
                null, TourType.MULTI_DAY_STAY,
                "TP.HCM", "Đà Lạt - Nha Trang", dalat.getId(), "Đà Lạt - Nha Trang",
                "Test rollback", "Desc", null, List.of(), "3N2Đ", 3, 2, true,
                "H", "Xe", "TravelMate", "I", "E",
                new BigDecimal("2000000"), new BigDecimal("1200000"), 10,
                "72h", 72, TourStatus.ACTIVE, false,
                List.of(new TourItineraryDayInput(1, "N1", "Đà Lạt", "A", "S", "Đà Lạt", "D")),
                List.of(new TourDepartureUpsertRequest(
                        "DEP-RB-" + (System.nanoTime() % 100000), depDate, "07:00", "Q1",
                        new BigDecimal("2000000"), new BigDecimal("1200000"), 10,
                        TourDepartureStatus.OPEN, null, 10.77, 106.70, true)),
                cat.getId(), List.of(dalat.getId(), nhaTrang.getId())
        ));
        var rbSegs = tourLinkService.replaceStaySegments(rbTour.id(), List.of(
                new StaySegmentUpsertRequest(1, "Đà Lạt", "Đà Lạt", dalat.getId(), 0, 1, true, null, false),
                new StaySegmentUpsertRequest(2, "Nha Trang", "Nha Trang", nhaTrang.getId(), 1, 1, true, null, false)
        ));
        tourLinkService.linkAccommodation(rbTour.id(), new LinkAccommodationRequest(
                rbSegs.get(0).id(), lata.getId(), lataStd.getId(), TourAccommodationRole.STANDARD,
                BigDecimal.ZERO, 1, true, true, null));
        tourLinkService.linkAccommodation(rbTour.id(), new LinkAccommodationRequest(
                rbSegs.get(1).id(), ntEmptyAcc.getId(), ntZeroRoom.getId(), TourAccommodationRole.STANDARD,
                BigDecimal.ZERO, 1, true, true, null));

        Long rbDepId = rbTour.departures().get(0).id();
        int bookedBefore = departureRepository.findById(rbDepId).orElseThrow().getBookedGuests();
        int lataAvailDbBefore = roomRepository.findById(lataStd.getId()).orElseThrow().getAvailableQuantity();
        long ordersBefore = tripOrderRepository.count();

        String badComboJson = """
                {
                  "tourId": %d, "departureId": %d, "adults": 2, "children": 0,
                  "paymentOption": "FULL_PAYMENT",
                  "customerName": "Rollback User", "customerPhone": "0912345678", "customerEmail": "user@travelmate.vn",
                  "staySelections": [
                    {"segmentId": %d, "accommodationId": %d, "roomId": %d, "roomQuantity": 1},
                    {"segmentId": %d, "accommodationId": %d, "roomId": %d, "roomQuantity": 1}
                  ]
                }
                """.formatted(
                rbTour.id(), rbDepId,
                rbSegs.get(0).id(), lata.getId(), lataStd.getId(),
                rbSegs.get(1).id(), ntEmptyAcc.getId(), ntZeroRoom.getId());

        mockMvc.perform(post("/api/v1/trip-orders")
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badComboJson))
                .andExpect(status().is4xxClientError());

        assertThat(tripOrderRepository.count()).isEqualTo(ordersBefore);
        assertThat(departureRepository.findById(rbDepId).orElseThrow().getBookedGuests()).isEqualTo(bookedBefore);
        assertThat(roomRepository.findById(lataStd.getId()).orElseThrow().getAvailableQuantity()).isEqualTo(lataAvailDbBefore);
    }

    private JsonNode findByLong(JsonNode arrayNode, String fieldName, long target) {
        if (arrayNode == null || !arrayNode.isArray()) return null;
        for (JsonNode n : arrayNode) {
            if (n.path(fieldName).asLong(-1L) == target) {
                return n;
            }
        }
        return null;
    }
}
