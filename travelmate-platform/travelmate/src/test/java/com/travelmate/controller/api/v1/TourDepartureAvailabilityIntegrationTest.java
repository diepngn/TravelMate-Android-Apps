package com.travelmate.controller.api.v1;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.travelmate.dto.api.TourDtos.TourDetailDto;
import com.travelmate.entity.*;
import com.travelmate.entity.enums.*;
import com.travelmate.repository.*;
import com.travelmate.security.CustomUserDetails;
import com.travelmate.service.TourService;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Tour Departure Availability, Cutoff Time, Error Messages & Customer/Admin Consistency Tests")
class TourDepartureAvailabilityIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private TourRepository tourRepository;
    @Autowired private TourDepartureRepository departureRepository;
    @Autowired private TourService tourService;
    @Autowired private VoucherRepository voucherRepository;

    @Test
    @DisplayName("Còn 12 suất quá hạn/đóng/hủy/ngừng KD phải báo đúng nguyên nhân và không lẫn vào danh sách đặt Customer")
    void expiredClosedCancelledInactiveDepartures_returnExactReasonAndFilteredFromCustomerDetail() throws Exception {
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        LocalDateTime nowVn = LocalDateTime.now(TourDeparture.VIETNAM_ZONE);
        LocalDate today = nowVn.toLocalDate();

        Tour tour = createSampleDayTour("TOUR-VAL-" + (System.nanoTime() % 100000));
        // 1. Quá hạn nhưng vẫn còn 12 suất & status=OPEN (tái hiện đúng lỗi DEP-DL1D-20261207)
        TourDeparture expiredDep = createDeparture(tour, tour.getTourCode() + "-PAST", today.minusDays(2), 16, 4, TourDepartureStatus.OPEN, null);
        // 2. Hết hạn nhận đặt Tour dù ngày khởi hành ở tương lai
        TourDeparture cutoffDep = createDeparture(tour, tour.getTourCode() + "-CUTOFF", today.plusDays(3), 16, 4, TourDepartureStatus.OPEN, nowVn.minusHours(1));
        // 3. Đã đóng bán dù còn 12 suất
        TourDeparture closedDep = createDeparture(tour, tour.getTourCode() + "-CLOSED", today.plusDays(4), 16, 4, TourDepartureStatus.CLOSED, null);
        // 4. Đã hủy dù còn 12 suất
        TourDeparture cancelledDep = createDeparture(tour, tour.getTourCode() + "-CANCEL", today.plusDays(5), 16, 4, TourDepartureStatus.CANCELLED, null);
        // 5. Đã hết suất (0/12 -> booked=12/12)
        TourDeparture fullDep = createDeparture(tour, tour.getTourCode() + "-FULL", today.plusDays(6), 12, 12, TourDepartureStatus.FULL, null);
        // 6. Hợp lệ mở bán: còn 12 suất trong tương lai
        TourDeparture openDep = createDeparture(tour, tour.getTourCode() + "-OPEN12", today.plusDays(7), 16, 4, TourDepartureStatus.OPEN, null);

        // Customer GET /api/v1/tours/{id} CHỈ thấy lịch hợp lệ (ẩn expired, cutoff, closed, cancelled)
        mockMvc.perform(get("/api/v1/tours/{id}", tour.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.departures[*].departureCode", hasItem(openDep.getDepartureCode())))
                .andExpect(jsonPath("$.data.departures[*].departureCode", not(hasItem(expiredDep.getDepartureCode()))))
                .andExpect(jsonPath("$.data.departures[*].departureCode", not(hasItem(cutoffDep.getDepartureCode()))))
                .andExpect(jsonPath("$.data.departures[*].departureCode", not(hasItem(closedDep.getDepartureCode()))))
                .andExpect(jsonPath("$.data.departures[*].departureCode", not(hasItem(cancelledDep.getDepartureCode()))));

        // Admin getTourDetailForAdmin vẫn giữ đủ toàn bộ 6 lịch sử lịch khởi hành
        TourDetailDto adminView = tourService.getTourDetailForAdmin(tour.getId());
        assertThat(adminView.departures()).hasSize(6);

        // Kiểm tra từng lý do lỗi khi Quote và khi Create
        assertQuoteRejectedWith(customer, tour.getId(), expiredDep.getId(), 1, "đã kết thúc");
        assertCreateRejectedWith(customer, tour.getId(), expiredDep.getId(), 1, 400, "đã kết thúc");

        assertQuoteRejectedWith(customer, tour.getId(), cutoffDep.getId(), 1, "hết thời hạn nhận đặt");
        assertCreateRejectedWith(customer, tour.getId(), cutoffDep.getId(), 1, 400, "hết thời hạn nhận đặt");

        assertQuoteRejectedWith(customer, tour.getId(), closedDep.getId(), 1, "đóng bán");
        assertCreateRejectedWith(customer, tour.getId(), closedDep.getId(), 1, 409, "đóng bán");

        assertQuoteRejectedWith(customer, tour.getId(), cancelledDep.getId(), 1, "đã bị hủy");
        assertCreateRejectedWith(customer, tour.getId(), cancelledDep.getId(), 1, 409, "đã bị hủy");

        assertQuoteRejectedWith(customer, tour.getId(), fullDep.getId(), 1, "hết suất");
        assertCreateRejectedWith(customer, tour.getId(), fullDep.getId(), 1, 409, "hết suất");

        // Đặt 13 khách khi còn 12 suất -> báo không đủ suất
        assertQuoteRejectedWith(customer, tour.getId(), openDep.getId(), 13, "không đủ cho 13 khách");
        assertCreateRejectedWith(customer, tour.getId(), openDep.getId(), 13, 409, "không đủ cho 13 khách");

        // Khi Tour ngừng kinh doanh -> báo Tour đã ngừng kinh doanh
        tour.setStatus(TourStatus.INACTIVE);
        tourRepository.saveAndFlush(tour);
        assertQuoteRejectedWith(customer, tour.getId(), openDep.getId(), 1, "đã ngừng kinh doanh");
        assertCreateRejectedWith(customer, tour.getId(), openDep.getId(), 1, 400, "đã ngừng kinh doanh");
    }

    @Test
    @DisplayName("Còn 12 suất hợp lệ: đặt 1 khách + WELCOME50 (650k->600k), cọc 30% và đặt đủ 12 suất cuối đều thành công; snapshot cũ bị chặn 409")
    void remaining12Slots_allows1GuestWithWelcome50_30Percent_and12Guests_blocksStalePrice() throws Exception {
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        Tour tour = createSampleDayTour("TOUR-OK12-" + (System.nanoTime() % 100000));
        LocalDate depDate = LocalDate.now(TourDeparture.VIETNAM_ZONE).plusDays(8);
        TourDeparture dep = createDeparture(tour, "DEP-OK12-" + depDate, depDate, 16, 4, TourDepartureStatus.OPEN, null);

        // Đảm bảo voucher WELCOME50 sẵn sàng nếu test env chưa seed
        if (voucherRepository.findByCode("WELCOME50").isEmpty()) {
            Voucher v = new Voucher();
            v.setCode("WELCOME50");
            v.setName("Chào mừng 50K");
            v.setDiscountType(DiscountType.FIXED_AMOUNT);
            v.setDiscountValue(new BigDecimal("50000"));
            v.setMinOrderAmount(new BigDecimal("200000"));
            v.setTargetType(VoucherTargetType.ALL);
            v.setVoucherScope(VoucherScope.USER_GLOBAL);
            v.setActive(true);
            v.setStartDate(LocalDate.now().minusDays(5));
            v.setEndDate(LocalDate.now().plusDays(15));
            voucherRepository.saveAndFlush(v);
        }

        // 1. Còn 12 suất, đặt 1 khách + WELCOME50 -> 650k - 50k = 600k, bookable = true
        String quote1 = """
                {
                  "tourId": %d,
                  "departureId": %d,
                  "adults": 1,
                  "children": 0,
                  "paymentOption": "FULL_PAYMENT",
                  "voucherCode": "WELCOME50"
                }
                """.formatted(tour.getId(), dep.getId());
        mockMvc.perform(post("/api/v1/trip-orders/quote")
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(quote1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookable", is(true)))
                .andExpect(jsonPath("$.data.remainingTourSlots", is(12)))
                .andExpect(jsonPath("$.data.tourSubtotal", is(650000)))
                .andExpect(jsonPath("$.data.discountAmount", is(50000)))
                .andExpect(jsonPath("$.data.totalAmount", is(600000)));

        // 2. Giá cũ khác DB -> chặn với thông báo "Dữ liệu vừa thay đổi, vui lòng tải lại"
        String stalePriceCreate = """
                {
                  "tourId": %d,
                  "departureId": %d,
                  "adults": 1,
                  "children": 0,
                  "paymentOption": "FULL_PAYMENT",
                  "customerName": "Nguyễn Văn An",
                  "customerPhone": "0912345678",
                  "customerEmail": "user@travelmate.vn",
                  "expectedRemainingSlots": 12,
                  "expectedAdultPrice": 500000
                }
                """.formatted(tour.getId(), dep.getId());
        mockMvc.perform(post("/api/v1/trip-orders")
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(stalePriceCreate))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("Dữ liệu vừa thay đổi, vui lòng tải lại")));

        // 3. Đặt cọc 30% + WELCOME50 hợp lệ cho 1 khách -> 201 Created, còn lại 11 suất
        String createDeposit1 = """
                {
                  "tourId": %d,
                  "departureId": %d,
                  "adults": 1,
                  "children": 0,
                  "paymentOption": "DEPOSIT_30",
                  "customerName": "Nguyễn Văn An",
                  "customerPhone": "0912345678",
                  "customerEmail": "user@travelmate.vn",
                  "voucherCode": "WELCOME50",
                  "expectedRemainingSlots": 12,
                  "expectedAdultPrice": 650000
                }
                """.formatted(tour.getId(), dep.getId());
        mockMvc.perform(post("/api/v1/trip-orders")
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createDeposit1))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.totalAmount", is(600000)))
                .andExpect(jsonPath("$.data.paymentOption", is("DEPOSIT_30")));

        // 4. Còn 11 suất -> đặt đúng 11 suất cuối -> 201 Created và trạng thái lịch chuyển sang FULL (0 suất)
        String createExactRemaining = """
                {
                  "tourId": %d,
                  "departureId": %d,
                  "adults": 11,
                  "children": 0,
                  "paymentOption": "FULL_PAYMENT",
                  "customerName": "Đoàn Khách 11",
                  "customerPhone": "0912345679",
                  "customerEmail": "user@travelmate.vn"
                }
                """.formatted(tour.getId(), dep.getId());
        mockMvc.perform(post("/api/v1/trip-orders")
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createExactRemaining))
                .andExpect(status().isCreated());

        TourDeparture reloaded = departureRepository.findById(dep.getId()).orElseThrow();
        assertThat(reloaded.getRemainingSlots()).isZero();
        assertThat(reloaded.getStatus()).isEqualTo(TourDepartureStatus.FULL);
    }

    private void assertQuoteRejectedWith(User customer, Long tourId, Long depId, int adults, String expectedSnippet) throws Exception {
        String payload = """
                {
                  "tourId": %d,
                  "departureId": %d,
                  "adults": %d,
                  "children": 0,
                  "paymentOption": "FULL_PAYMENT"
                }
                """.formatted(tourId, depId, adults);
        MvcResult res = mockMvc.perform(post("/api/v1/trip-orders/quote")
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookable", is(false)))
                .andReturn();
        JsonNode data = objectMapper.readTree(res.getResponse().getContentAsString()).path("data");
        assertThat(data.path("availabilityMessage").asText().toLowerCase())
                .contains(expectedSnippet.toLowerCase());
    }

    private void assertCreateRejectedWith(User customer, Long tourId, Long depId, int adults, int expectedStatus, String expectedSnippet) throws Exception {
        String payload = """
                {
                  "tourId": %d,
                  "departureId": %d,
                  "adults": %d,
                  "children": 0,
                  "paymentOption": "FULL_PAYMENT",
                  "customerName": "Nguyễn Văn An",
                  "customerPhone": "0912345678",
                  "customerEmail": "user@travelmate.vn"
                }
                """.formatted(tourId, depId, adults);
        MvcResult res = mockMvc.perform(post("/api/v1/trip-orders")
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().is(expectedStatus))
                .andReturn();
        String msg = objectMapper.readTree(res.getResponse().getContentAsString()).path("message").asText();
        assertThat(msg.toLowerCase()).contains(expectedSnippet.toLowerCase());
    }

    private Tour createSampleDayTour(String code) {
        Tour t = new Tour();
        t.setTourCode(code);
        t.setName("Day Tour Test " + code);
        t.setSlug(code.toLowerCase());
        t.setTourType(TourType.DAY_TOUR);
        t.setDepartureLocation("Đà Lạt");
        t.setDestinationSummary("Đà Lạt");
        t.setDurationLabel("1 ngày");
        t.setDays(1);
        t.setNights(0);
        t.setRequiresAccommodation(false);
        t.setBaseAdultPrice(new BigDecimal("650000"));
        t.setBaseChildPrice(new BigDecimal("420000"));
        t.setDefaultMaxGuests(16);
        t.setStatus(TourStatus.ACTIVE);
        return tourRepository.save(t);
    }

    private TourDeparture createDeparture(Tour tour,
                                          String code,
                                          LocalDate depDate,
                                          int cap,
                                          int booked,
                                          TourDepartureStatus status,
                                          LocalDateTime deadline) {
        TourDeparture dep = new TourDeparture();
        dep.setTour(tour);
        dep.setDepartureCode(code);
        dep.setDepartureDate(depDate);
        dep.setReturnDate(depDate);
        dep.setDepartureTime("07:30");
        dep.setMeetingPoint("Trung tâm Đà Lạt");
        dep.setAdultPrice(new BigDecimal("650000"));
        dep.setChildPrice(new BigDecimal("420000"));
        dep.setMaxCapacity(cap);
        dep.setBookedGuests(booked);
        dep.setStatus(status);
        dep.setBookingDeadline(deadline);
        return departureRepository.save(dep);
    }
}
