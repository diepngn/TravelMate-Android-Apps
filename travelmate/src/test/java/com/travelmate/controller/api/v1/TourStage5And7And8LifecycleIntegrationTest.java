package com.travelmate.controller.api.v1;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.travelmate.config.VnpayConfigProperties;
import com.travelmate.dto.EcosystemRevenueSummaryDto;
import com.travelmate.entity.*;
import com.travelmate.entity.enums.*;
import com.travelmate.repository.*;
import com.travelmate.scheduler.BookingExpiryScheduler;
import com.travelmate.security.CustomUserDetails;
import com.travelmate.service.RevenueService;
import com.travelmate.service.TripBookingService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Stages 5, 7, 8 — TripOrder Idempotency, Multi-Partner Sync, VNPay IPN/Return, Expiry, RBAC & Concurrency")
class TourStage5And7And8LifecycleIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private AccommodationRepository accommodationRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private TourRepository tourRepository;
    @Autowired private TourDepartureRepository departureRepository;
    @Autowired private TourStaySegmentRepository segmentRepository;
    @Autowired private TourAccommodationLinkRepository linkRepository;
    @Autowired private TripOrderRepository tripOrderRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private RevenueService revenueService;
    @Autowired private VnpayConfigProperties vnpayConfig;
    @Autowired private BookingExpiryScheduler bookingExpiryScheduler;

    @Test
    @DisplayName("Stage 5/6/7/8: Multi-Partner Combo -> Idempotency -> Signed VNPay IPN/Return -> Check-in/Check-out -> Auto COMPLETED -> Review -> No Double Revenue -> RBAC")
    void fullMultiPartnerComboLifecycleWithSignedVnpayAndRbacIsolation() throws Exception {
        String tag = String.valueOf(System.nanoTime() % 1000000);
        User admin = userRepository.findByEmail("admin@travelmate.vn").orElseThrow();
        User customerA = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        User partnerA = userRepository.findByEmail("partner@travelmate.vn").orElseThrow();

        User customerB = createTempUser("custb_" + tag + "@travelmate.vn", "Khách B " + tag, User.Role.USER, null);
        User partnerB = createTempUser("partb_" + tag + "@travelmate.vn", "Đối tác B " + tag, User.Role.PARTNER, PropertyType.RESORT);

        Accommodation accA = createAccommodation("KS Đà Lạt A " + tag, "Đà Lạt", PropertyType.HOTEL, partnerA);
        Room roomA = createRoom(accA, "RA" + tag, "Deluxe A", new BigDecimal("800000"), 3);

        Accommodation accB = createAccommodation("Resort Nha Trang B " + tag, "Nha Trang", PropertyType.RESORT, partnerB);
        Room roomB = createRoom(accB, "RB" + tag, "Ocean Suite B", new BigDecimal("1200000"), 2);

        Tour tour = createComboTour("TOUR-LC-" + tag, "Combo Đà Lạt - Nha Trang " + tag,
                new BigDecimal("2000000"), new BigDecimal("1200000"));
        LocalDate depDate = LocalDate.now().plusDays(15);
        TourDeparture dep = createDeparture(tour, "DEP-LC-" + tag, depDate, depDate.plusDays(3),
                new BigDecimal("2000000"), new BigDecimal("1200000"), 12);

        TourStaySegment segA = createSegment(tour, 1, "Đêm Đà Lạt", "Đà Lạt", 0, 1, true, false);
        TourStaySegment segB = createSegment(tour, 2, "Đêm Nha Trang (Bao gồm trong Tour)", "Nha Trang", 1, 2, true, true);
        linkRoom(tour, segA, accA, roomA);
        linkRoom(tour, segB, accB, roomB);

        EcosystemRevenueSummaryDto revBefore = revenueService.calculateEcosystemRevenueSummary();

        String idemKey = "IDEM-" + tag;
        String createPayload = """
                {
                  "tourId": %d,
                  "departureId": %d,
                  "adults": 2,
                  "children": 0,
                  "paymentOption": "FULL_PAYMENT",
                  "customerName": "Nguyễn Văn An",
                  "customerPhone": "0901234567",
                  "customerEmail": "user@travelmate.vn",
                  "idempotencyKey": "%s",
                  "staySelections": [
                    {"segmentId": %d, "accommodationId": %d, "roomId": %d, "roomQuantity": 1},
                    {"segmentId": %d, "accommodationId": %d, "roomId": %d, "roomQuantity": 1}
                  ]
                }
                """.formatted(tour.getId(), dep.getId(), idemKey,
                segA.getId(), accA.getId(), roomA.getId(),
                segB.getId(), accB.getId(), roomB.getId());

        // 1. Tạo TripOrder + Idempotency replay
        MvcResult firstRes = mockMvc.perform(post("/api/v1/trip-orders")
                        .with(user(new CustomUserDetails(customerA)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.orderStatus", is("PENDING_PAYMENT")))
                .andReturn();
        JsonNode orderJson = objectMapper.readTree(firstRes.getResponse().getContentAsString()).path("data");
        long orderId = orderJson.path("id").asLong();
        String tripCode = orderJson.path("tripCode").asText();

        // SegA = 800,000 * 1 night, SegB = stayIncludedInTourPrice -> 0đ; Tour = 2 * 2,000,000 = 4,000,000 => Total = 4,800,000
        assertThat(orderJson.path("tourSubtotal").asLong()).isEqualTo(4_000_000L);
        assertThat(orderJson.path("accommodationSubtotal").asLong()).isEqualTo(800_000L);
        assertThat(orderJson.path("totalAmount").asLong()).isEqualTo(4_800_000L);

        // Replay exact same request + idempotencyKey -> returns SAME order, no double decrement!
        MvcResult replayRes = mockMvc.perform(post("/api/v1/trip-orders")
                        .with(user(new CustomUserDetails(customerA)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andReturn();
        assertThat(objectMapper.readTree(replayRes.getResponse().getContentAsString()).path("data").path("tripCode").asText())
                .isEqualTo(tripCode);
        assertThat(departureRepository.findById(dep.getId()).orElseThrow().getBookedGuests()).isEqualTo(2);
        assertThat(roomRepository.findById(roomA.getId()).orElseThrow().getAvailableQuantity()).isEqualTo(2);
        assertThat(roomRepository.findById(roomB.getId()).orElseThrow().getAvailableQuantity()).isEqualTo(1);

        // 2. RBAC: Customer B cannot view or cancel Customer A's TripOrder
        mockMvc.perform(get("/api/v1/trip-orders/{id}", orderId)
                        .with(user(new CustomUserDetails(customerB))))
                .andExpect(status().is4xxClientError());

        // 3. VNPay Security & IPN/Return Callbacks (simulated signed callbacks)
        Payment payment = paymentRepository.findByTripOrder_Id(orderId).orElseThrow();
        long amountVnd = payment.getAmount().longValue();

        // 3a. Tampered signature -> RspCode = "97"
        mockMvc.perform(get("/payment/vnpay-ipn")
                        .param("vnp_TxnRef", payment.getVnpTxnRef())
                        .param("vnp_Amount", String.valueOf(amountVnd * 100))
                        .param("vnp_ResponseCode", "00")
                        .param("vnp_TransactionStatus", "00")
                        .param("vnp_SecureHash", "invalid-hmac"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.RspCode", is("97")));

        // 3b. Valid signature but tampered amount -> RspCode = "04"
        Map<String, String> wrongAmountParams = signedVnpayParams(payment.getVnpTxnRef(), (amountVnd - 1000L) * 100L, "00");
        var wrongAmtReq = get("/payment/vnpay-ipn");
        for (Map.Entry<String, String> e : wrongAmountParams.entrySet()) wrongAmtReq = wrongAmtReq.param(e.getKey(), e.getValue());
        mockMvc.perform(wrongAmtReq)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.RspCode", is("04")));

        // 3c. Valid HMAC-SHA512 signed IPN -> RspCode = "00" -> Order + Components CONFIRMED
        Map<String, String> validIpn = signedVnpayParams(payment.getVnpTxnRef(), amountVnd * 100L, "00");
        var validIpnReq = get("/payment/vnpay-ipn");
        for (Map.Entry<String, String> e : validIpn.entrySet()) validIpnReq = validIpnReq.param(e.getKey(), e.getValue());
        mockMvc.perform(validIpnReq)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.RspCode", is("00")));

        // 3d. Duplicate IPN callback -> RspCode = "02" (Order Already Confirmed) & idempotent
        var dupIpnReq = get("/payment/vnpay-ipn");
        for (Map.Entry<String, String> e : validIpn.entrySet()) dupIpnReq = dupIpnReq.param(e.getKey(), e.getValue());
        mockMvc.perform(dupIpnReq)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.RspCode", is("02")));

        // 3e. Return URL replay renders success gracefully
        var returnReq = get("/payment/vnpay-return");
        for (Map.Entry<String, String> e : validIpn.entrySet()) returnReq = returnReq.param(e.getKey(), e.getValue());
        mockMvc.perform(returnReq)
                .andExpect(status().isOk())
                .andExpect(view().name("user/payment-result"))
                .andExpect(model().attribute("isSuccess", true));

        List<Booking> stayBookings = bookingRepository.findByTripOrder_IdOrderByCheckInAsc(orderId);
        assertThat(stayBookings).hasSize(2);
        Booking stayA = stayBookings.get(0);
        Booking stayB = stayBookings.get(1);

        // Giả lập đã tới ngày nhận phòng của cả 2 chặng để đối tác có thể thực hiện check-in/check-out
        stayA.setCheckIn(LocalDate.now());
        stayA = bookingRepository.save(stayA);
        stayB.setCheckIn(LocalDate.now());
        stayB = bookingRepository.save(stayB);

        // 4. Partner RBAC isolation & Check-in -> Check-out -> TripOrder COMPLETED
        mockMvc.perform(get("/api/v1/partner/bookings/{id}", stayB.getId())
                        .with(user(new CustomUserDetails(partnerA))))
                .andExpect(status().is4xxClientError());

        mockMvc.perform(post("/api/v1/partner/bookings/{id}/check-in", stayA.getId())
                        .with(user(new CustomUserDetails(partnerA))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookingStatus", is("CHECKED_IN")));

        mockMvc.perform(post("/api/v1/partner/bookings/{id}/check-out", stayA.getId())
                        .with(user(new CustomUserDetails(partnerA))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookingStatus", is("COMPLETED")));

        // Only stayA completed so far -> TripOrder still CONFIRMED
        assertThat(tripOrderRepository.findById(orderId).orElseThrow().getOrderStatus())
                .isEqualTo(TripOrderStatus.CONFIRMED);

        // Partner B check-in + check-out (stayIncludedInTourPrice = true)
        mockMvc.perform(post("/api/v1/partner/bookings/{id}/check-in", stayB.getId())
                        .with(user(new CustomUserDetails(partnerB))))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/partner/bookings/{id}/check-out", stayB.getId())
                        .with(user(new CustomUserDetails(partnerB))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookingStatus", is("COMPLETED")))
                .andExpect(jsonPath("$.data.stayIncludedInTourPrice", is(true)));

        // Both stays completed -> TripOrder auto-transitions to COMPLETED & Customer can review
        TripOrder completedOrder = tripOrderRepository.findById(orderId).orElseThrow();
        assertThat(completedOrder.getOrderStatus()).isEqualTo(TripOrderStatus.COMPLETED);

        mockMvc.perform(post("/api/v1/trip-orders/{id}/review", orderId)
                        .with(user(new CustomUserDetails(customerA)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\": 5, \"comment\": \"Chuyến đi 2 chặng Đà Lạt - Nha Trang tuyệt vời!\"}"))
                .andExpect(status().is2xxSuccessful());

        // 5. Revenue separation check: Total Ecosystem Increase == exactly 4,800,000đ (no double count!)
        EcosystemRevenueSummaryDto revAfter = revenueService.calculateEcosystemRevenueSummary();
        BigDecimal deltaTour = revAfter.getTourTicketGross().subtract(revBefore.getTourTicketGross());
        BigDecimal deltaComboStay = revAfter.getTourStayGross().subtract(revBefore.getTourStayGross());
        BigDecimal deltaStandalone = revAfter.getStandaloneRoomGross().subtract(revBefore.getStandaloneRoomGross());

        assertThat(deltaStandalone).isEqualByComparingTo("0");
        assertThat(deltaComboStay).isEqualByComparingTo("800000");
        assertThat(deltaTour).isEqualByComparingTo("4000000");

        // Admin endpoint check
        mockMvc.perform(get("/api/v1/admin/trip-orders")
                        .with(user(new CustomUserDetails(admin))))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Stage 5/7/8: Late-after-expiry VNPay IPN & BookingExpiryScheduler release slots/rooms cleanly")
    void lateAfterExpiryCallbackAndSchedulerReleaseResourcesOnce() throws Exception {
        String tag = "EXP" + (System.nanoTime() % 100000);
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        User partner = userRepository.findByEmail("partner@travelmate.vn").orElseThrow();

        Accommodation hotel = createAccommodation("KS Expiry " + tag, "Đà Lạt", PropertyType.HOTEL, partner);
        Room room = createRoom(hotel, "RE" + tag, "Standard Exp", new BigDecimal("500000"), 2);
        Tour tour = createComboTour("TOUR-" + tag, "Tour Hết Hạn " + tag,
                new BigDecimal("1000000"), new BigDecimal("600000"));
        LocalDate depDate = LocalDate.now().plusDays(18);
        TourDeparture dep = createDeparture(tour, "DEP-" + tag, depDate, depDate.plusDays(1),
                new BigDecimal("1000000"), new BigDecimal("600000"), 5);
        TourStaySegment seg = createSegment(tour, 1, "Chặng Đà Lạt", "Đà Lạt", 0, 1, true, false);
        linkRoom(tour, seg, hotel, room);

        String reqJson = """
                {
                  "tourId": %d, "departureId": %d, "adults": 2, "children": 0,
                  "paymentOption": "FULL_PAYMENT",
                  "customerName": "Khách Trễ Hạn", "customerPhone": "0909888777", "customerEmail": "user@travelmate.vn",
                  "staySelections": [{"segmentId": %d, "accommodationId": %d, "roomId": %d, "roomQuantity": 1}]
                }
                """.formatted(tour.getId(), dep.getId(), seg.getId(), hotel.getId(), room.getId());

        // Case A: Late IPN BEFORE scheduler tick when expireAt already elapsed
        MvcResult res1 = mockMvc.perform(post("/api/v1/trip-orders")
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON).content(reqJson))
                .andExpect(status().isCreated()).andReturn();
        long order1Id = objectMapper.readTree(res1.getResponse().getContentAsString()).path("data").path("id").asLong();

        TripOrder o1 = tripOrderRepository.findById(order1Id).orElseThrow();
        o1.setExpireAt(LocalDateTime.now().minusMinutes(5));
        tripOrderRepository.save(o1);

        Payment p1 = paymentRepository.findByTripOrder_Id(order1Id).orElseThrow();
        Map<String, String> lateIpn = signedVnpayParams(p1.getVnpTxnRef(), p1.getAmount().longValue() * 100L, "00");
        var lateReq = get("/payment/vnpay-ipn");
        for (Map.Entry<String, String> e : lateIpn.entrySet()) lateReq = lateReq.param(e.getKey(), e.getValue());
        mockMvc.perform(lateReq).andExpect(status().isOk());

        TripOrder o1After = tripOrderRepository.findById(order1Id).orElseThrow();
        assertThat(o1After.getOrderStatus()).isEqualTo(TripOrderStatus.EXPIRED);
        assertThat(o1After.getPaymentStatus()).isEqualTo(PaymentStatus.REFUND_PENDING);
        assertThat(departureRepository.findById(dep.getId()).orElseThrow().getBookedGuests()).isZero();
        assertThat(roomRepository.findById(room.getId()).orElseThrow().getAvailableQuantity()).isEqualTo(2);

        // Return URL on REFUND_PENDING must NOT show success
        var retReq = get("/payment/vnpay-return");
        for (Map.Entry<String, String> e : lateIpn.entrySet()) retReq = retReq.param(e.getKey(), e.getValue());
        mockMvc.perform(retReq)
                .andExpect(status().isOk())
                .andExpect(model().attribute("isSuccess", false));

        // Case B: Scheduler run releases expired hold once and second run is idempotent
        MvcResult res2 = mockMvc.perform(post("/api/v1/trip-orders")
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON).content(reqJson))
                .andExpect(status().isCreated()).andReturn();
        long order2Id = objectMapper.readTree(res2.getResponse().getContentAsString()).path("data").path("id").asLong();

        TripOrder o2 = tripOrderRepository.findById(order2Id).orElseThrow();
        o2.setExpireAt(LocalDateTime.now().minusMinutes(2));
        tripOrderRepository.save(o2);

        bookingExpiryScheduler.cancelExpiredPendingPaymentBookings();
        bookingExpiryScheduler.cancelExpiredPendingPaymentBookings();

        assertThat(tripOrderRepository.findById(order2Id).orElseThrow().getOrderStatus()).isEqualTo(TripOrderStatus.EXPIRED);
        assertThat(departureRepository.findById(dep.getId()).orElseThrow().getBookedGuests()).isZero();
        assertThat(roomRepository.findById(room.getId()).orElseThrow().getAvailableQuantity()).isEqualTo(2);
    }

    @Test
    @DisplayName("Stage 5: Hai khách cùng đặt chỗ Tour cuối cùng -> đúng 1 thành công, 1 bị chặn 409, không vượt capacity")
    void twoCustomersRacingForLastTourSlot_strictlyOneWinsOneRejected() throws Exception {
        String tag = "SLOT" + (System.nanoTime() % 100000);
        User cust1 = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        User cust2 = createTempUser("slotrace_" + tag + "@travelmate.vn", "Khách Đua " + tag, User.Role.USER, null);

        Tour tour = createComboTour("TOUR-" + tag, "Tour Đua Suất Cuối " + tag,
                new BigDecimal("900000"), new BigDecimal("500000"));
        tour.setTourType(TourType.DAY_TOUR);
        tour.setRequiresAccommodation(false);
        tour = tourRepository.save(tour);

        LocalDate depDate = LocalDate.now().plusDays(12);
        TourDeparture dep = createDeparture(tour, "DEP-" + tag, depDate, depDate,
                new BigDecimal("900000"), new BigDecimal("500000"), 2);
        dep.setBookedGuests(1); // Đúng 1 suất cuối cùng!
        dep = departureRepository.save(dep);

        String payload = """
                {
                  "tourId": %d, "departureId": %d, "adults": 1, "children": 0,
                  "paymentOption": "FULL_PAYMENT",
                  "customerName": "Khách Suất Cuối", "customerPhone": "0911222333", "customerEmail": "user@travelmate.vn"
                }
                """.formatted(tour.getId(), dep.getId());

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<MvcResult> f1 = pool.submit(() -> {
                ready.countDown();
                start.await();
                return mockMvc.perform(post("/api/v1/trip-orders")
                                .with(user(new CustomUserDetails(cust1)))
                                .contentType(MediaType.APPLICATION_JSON).content(payload))
                        .andReturn();
            });
            Future<MvcResult> f2 = pool.submit(() -> {
                ready.countDown();
                start.await();
                return mockMvc.perform(post("/api/v1/trip-orders")
                                .with(user(new CustomUserDetails(cust2)))
                                .contentType(MediaType.APPLICATION_JSON).content(payload))
                        .andReturn();
            });

            ready.await();
            start.countDown();

            int s1 = f1.get(15, TimeUnit.SECONDS).getResponse().getStatus();
            int s2 = f2.get(15, TimeUnit.SECONDS).getResponse().getStatus();
            assertThat(List.of(s1, s2)).containsExactlyInAnyOrder(201, 409);

            TourDeparture updated = departureRepository.findById(dep.getId()).orElseThrow();
            assertThat(updated.getBookedGuests()).isEqualTo(2);
            assertThat(updated.getStatus()).isEqualTo(TourDepartureStatus.FULL);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("Stage 8: Admin hủy lịch khởi hành -> hoàn 100% đơn đã thanh toán & trả lại phòng")
    void adminCancelDepartureRefunds100PercentAndRestoresRooms() throws Exception {
        String tag = "ADMCAN" + (System.nanoTime() % 100000);
        User admin = userRepository.findByEmail("admin@travelmate.vn").orElseThrow();
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        User partner = userRepository.findByEmail("partner@travelmate.vn").orElseThrow();

        Accommodation hotel = createAccommodation("KS Hủy Lịch " + tag, "Đà Lạt", PropertyType.HOTEL, partner);
        Room room = createRoom(hotel, "RCAN" + tag, "Room Cancel", new BigDecimal("700000"), 3);
        Tour tour = createComboTour("TOUR-" + tag, "Tour Hủy Lịch " + tag,
                new BigDecimal("1500000"), new BigDecimal("900000"));
        LocalDate depDate = LocalDate.now().plusDays(25);
        TourDeparture dep = createDeparture(tour, "DEP-" + tag, depDate, depDate.plusDays(1),
                new BigDecimal("1500000"), new BigDecimal("900000"), 10);
        TourStaySegment seg = createSegment(tour, 1, "Chặng 1", "Đà Lạt", 0, 1, true, false);
        linkRoom(tour, seg, hotel, room);

        String reqJson = """
                {
                  "tourId": %d, "departureId": %d, "adults": 2, "children": 0,
                  "paymentOption": "FULL_PAYMENT",
                  "customerName": "Khách Hoàn Tiền", "customerPhone": "0905556666", "customerEmail": "user@travelmate.vn",
                  "staySelections": [{"segmentId": %d, "accommodationId": %d, "roomId": %d, "roomQuantity": 1}]
                }
                """.formatted(tour.getId(), dep.getId(), seg.getId(), hotel.getId(), room.getId());

        MvcResult res = mockMvc.perform(post("/api/v1/trip-orders")
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON).content(reqJson))
                .andExpect(status().isCreated()).andReturn();
        long orderId = objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("id").asLong();

        Payment p = paymentRepository.findByTripOrder_Id(orderId).orElseThrow();
        Map<String, String> validIpn = signedVnpayParams(p.getVnpTxnRef(), p.getAmount().longValue() * 100L, "00");
        var req = get("/payment/vnpay-ipn");
        for (Map.Entry<String, String> e : validIpn.entrySet()) req = req.param(e.getKey(), e.getValue());
        mockMvc.perform(req).andExpect(status().isOk()).andExpect(jsonPath("$.RspCode", is("00")));

        // Admin hủy lịch khởi hành
        mockMvc.perform(post("/api/v1/admin/departures/{depId}/cancel", dep.getId())
                        .with(user(new CustomUserDetails(admin)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\": \"Thời tiết xấu, hủy chuyến an toàn\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.cancelledOrders", is(1)));

        TripOrder cancelled = tripOrderRepository.findById(orderId).orElseThrow();
        assertThat(cancelled.getOrderStatus()).isEqualTo(TripOrderStatus.CANCELLED);
        assertThat(cancelled.getPaymentStatus()).isEqualTo(PaymentStatus.REFUND_PENDING);
        assertThat(cancelled.getRefundAmount()).isEqualByComparingTo(cancelled.getPaidAmount());
        assertThat(roomRepository.findById(room.getId()).orElseThrow().getAvailableQuantity()).isEqualTo(3);
        assertThat(departureRepository.findById(dep.getId()).orElseThrow().getStatus()).isEqualTo(TourDepartureStatus.CANCELLED);
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────

    private Map<String, String> signedVnpayParams(String vnpTxnRef, long amountX100, String responseCode) throws Exception {
        Map<String, String> params = new TreeMap<>();
        params.put("vnp_Amount", String.valueOf(amountX100));
        params.put("vnp_BankCode", "NCB");
        params.put("vnp_BankTranNo", "VNP" + System.nanoTime());
        params.put("vnp_CardType", "ATM");
        params.put("vnp_OrderInfo", "Thanh toan TravelMate " + vnpTxnRef);
        params.put("vnp_PayDate", "20261209180000");
        params.put("vnp_ResponseCode", responseCode);
        params.put("vnp_TmnCode", vnpayConfig.getTmnCode());
        params.put("vnp_TransactionNo", String.valueOf(System.nanoTime() % 100000000));
        params.put("vnp_TransactionStatus", responseCode);
        params.put("vnp_TxnRef", vnpTxnRef);

        StringBuilder hashData = new StringBuilder();
        boolean first = true;
        for (Map.Entry<String, String> e : params.entrySet()) {
            if (!first) hashData.append('&');
            hashData.append(e.getKey()).append('=').append(URLEncoder.encode(e.getValue(), StandardCharsets.US_ASCII));
            first = false;
        }
        Mac hmac = Mac.getInstance("HmacSHA512");
        hmac.init(new SecretKeySpec(vnpayConfig.getHashSecret().trim().getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
        byte[] raw = hmac.doFinal(hashData.toString().getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder();
        for (byte b : raw) hex.append(String.format("%02x", b));
        params.put("vnp_SecureHash", hex.toString());
        return params;
    }

    private User createTempUser(String email, String name, User.Role role, PropertyType propType) {
        User u = new User();
        u.setEmail(email);
        u.setPassword("$2a$10$dummyEncodedPasswordHashForTest123456789012");
        u.setName(name);
        u.setShortName(name);
        u.setPhone("090" + Math.abs(email.hashCode() % 10000000));
        u.setRole(role);
        u.setStatus("ACTIVE");
        u.setPartnerPropertyType(propType);
        return userRepository.save(u);
    }

    private Accommodation createAccommodation(String name, String city, PropertyType type, User owner) {
        Accommodation a = new Accommodation();
        a.setName(name);
        a.setAddress("123 Trung tâm " + city);
        a.setCity(city);
        a.setPropertyType(type);
        a.setApprovalStatus(ApprovalStatus.APPROVED);
        a.setOwner(owner);
        return accommodationRepository.save(a);
    }

    private Room createRoom(Accommodation acc, String code, String name, BigDecimal price, int qty) {
        Room r = new Room();
        r.setRoomCode(code);
        r.setRoomName(name);
        r.setBedType("King");
        r.setCapacity(4);
        r.setPricePerNight(price);
        r.setAvailableQuantity(qty);
        r.setAvailableForBooking(true);
        r.setApprovalStatus(ApprovalStatus.APPROVED);
        r.setRoomCategory(RoomCategory.DELUXE);
        r.setAccommodation(acc);
        return roomRepository.save(r);
    }

    private Tour createComboTour(String code, String name, BigDecimal adultPrice, BigDecimal childPrice) {
        Tour t = new Tour();
        t.setTourCode(code);
        t.setName(name);
        t.setSlug(code.toLowerCase(Locale.ROOT));
        t.setTourType(TourType.COMBO_TOUR_STAY);
        t.setDepartureLocation("TP. Hồ Chí Minh");
        t.setDestinationSummary("Đà Lạt - Nha Trang");
        t.setDurationLabel("4 ngày 3 đêm");
        t.setDays(4);
        t.setNights(3);
        t.setRequiresAccommodation(true);
        t.setBaseAdultPrice(adultPrice);
        t.setBaseChildPrice(childPrice);
        t.setDefaultMaxGuests(12);
        t.setFreeCancelHoursBefore(72);
        t.setCancellationPolicy("Miễn phí hủy trước 72 giờ");
        t.setStatus(TourStatus.ACTIVE);
        return tourRepository.save(t);
    }

    private TourDeparture createDeparture(Tour tour, String code, LocalDate depDate, LocalDate retDate,
                                          BigDecimal adultPrice, BigDecimal childPrice, int cap) {
        TourDeparture d = new TourDeparture();
        d.setTour(tour);
        d.setDepartureCode(code);
        d.setDepartureDate(depDate);
        d.setReturnDate(retDate);
        d.setAdultPrice(adultPrice);
        d.setChildPrice(childPrice);
        d.setMaxCapacity(cap);
        d.setBookedGuests(0);
        d.setStatus(TourDepartureStatus.OPEN);
        return departureRepository.save(d);
    }

    private TourStaySegment createSegment(Tour tour, int order, String title, String city,
                                          int offsetDays, int nights, boolean reqStay, boolean included) {
        TourStaySegment s = new TourStaySegment();
        s.setTour(tour);
        s.setSegmentOrder(order);
        s.setTitle(title);
        s.setDestinationCity(city);
        s.setCheckInOffsetDays(offsetDays);
        s.setNights(nights);
        s.setRequiredStay(reqStay);
        s.setStayIncludedInTourPrice(included);
        return segmentRepository.save(s);
    }

    private void linkRoom(Tour tour, TourStaySegment seg, Accommodation acc, Room room) {
        TourAccommodationLink l = new TourAccommodationLink();
        l.setTour(tour);
        l.setSegment(seg);
        l.setAccommodation(acc);
        l.setDefaultRoom(room);
        l.setActive(true);
        linkRepository.save(l);
    }
}
