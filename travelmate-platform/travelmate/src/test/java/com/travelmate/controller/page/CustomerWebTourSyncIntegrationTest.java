package com.travelmate.controller.page;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.travelmate.dto.api.TourDtos.TourDepartureUpsertRequest;
import com.travelmate.dto.api.TourDtos.TourDetailDto;
import com.travelmate.dto.api.TourDtos.TourItineraryDayInput;
import com.travelmate.dto.api.TourDtos.TourUpsertRequest;
import com.travelmate.entity.Accommodation;
import com.travelmate.entity.Room;
import com.travelmate.entity.Tour;
import com.travelmate.entity.TourDeparture;
import com.travelmate.entity.TourStaySegment;
import com.travelmate.entity.User;
import com.travelmate.entity.enums.ApprovalStatus;
import com.travelmate.entity.enums.TourDepartureStatus;
import com.travelmate.entity.enums.TourStatus;
import com.travelmate.entity.enums.TourType;
import com.travelmate.repository.AccommodationRepository;
import com.travelmate.repository.RoomRepository;
import com.travelmate.repository.TourDepartureRepository;
import com.travelmate.repository.TourRepository;
import com.travelmate.repository.TourStaySegmentRepository;
import com.travelmate.repository.UserRepository;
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
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Customer Web Tour Catalog, 3-Step Booking, RBAC & Cross-Platform Sync Tests")
class CustomerWebTourSyncIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TourService tourService;
    @Autowired private TourRepository tourRepository;
    @Autowired private TourDepartureRepository departureRepository;
    @Autowired private TourStaySegmentRepository segmentRepository;
    @Autowired private AccommodationRepository accommodationRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private UserRepository userRepository;

    @Test
    @DisplayName("Home, /tours và /tours/{id} hiển thị Tour mở bán, ẩn Tour 0 lịch khởi hành và Tour INACTIVE")
    void homeAndCatalogAndDetail_enforceVisibilityAndFilters() throws Exception {
        String dl1dHtml = tourRepository.findByTourCodeIgnoreCase("TOUR-DL-1D-01").orElseThrow().getName().replace("&", "&amp;");

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Tour du lịch")))
                .andExpect(content().string(containsString("Đơn đặt của tôi")))
                .andExpect(content().string(containsString("featuredToursSection")))
                .andExpect(content().string(containsString(dl1dHtml)));

        mockMvc.perform(get("/tours").param("tourType", "DAY_TOUR"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(dl1dHtml)))
                .andExpect(content().string(not(containsString("TOUR-SLOT"))))
                .andExpect(content().string(not(containsString("TOUR-EXP"))));

        // Admin creates an ACTIVE tour with 0 departures -> must remain hidden from Customer catalog & API
        TourDetailDto zeroDepTour = tourService.createTour(new TourUpsertRequest(
                "TOUR-WEB-NODAT", "Tour Chưa Có Lịch (Ẩn)", null, TourType.DAY_TOUR,
                "Đà Lạt", "Đà Lạt", null, "Đà Lạt",
                "Mô tả ngắn", "Mô tả", null, List.of(), "1 ngày", 1, 0, false,
                null, "Xe du lịch", "TravelMate", null, null,
                new BigDecimal("550000"), new BigDecimal("350000"), 15,
                null, 24, TourStatus.ACTIVE, false,
                List.of(new TourItineraryDayInput(1, "Ngày 1", "Đà Lạt", "Hồ Xuân Hương", "Trưa", null, "Khám phá")),
                List.of()
        ));

        mockMvc.perform(get("/tours").param("keyword", "TOUR-WEB-NODAT"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Tour Chưa Có Lịch (Ẩn)"))));

        // Admin adds future OPEN departure -> immediately visible on Customer Web & API!
        tourService.createDeparture(zeroDepTour.id(), new TourDepartureUpsertRequest(
                "DEP-WEBNODAT-01", LocalDate.now().plusDays(15), "08:00", "Chợ Đà Lạt",
                new BigDecimal("550000"), new BigDecimal("350000"), 12, TourDepartureStatus.OPEN, null
        ));

        mockMvc.perform(get("/tours").param("keyword", "TOUR-WEB-NODAT"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Tour Chưa Có Lịch (Ẩn)")));

        mockMvc.perform(get("/tours/{id}", zeroDepTour.id()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("DEP-WEBNODAT-01")));

        // Admin deactivates Tour -> /tours/{id} returns 404 graceful unavailable state
        tourService.updateTourStatus(zeroDepTour.id(), TourStatus.INACTIVE);
        mockMvc.perform(get("/tours/{id}", zeroDepTour.id()))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("Tour hiện không khả dụng")));
    }

    @Test
    @DisplayName("Luồng /tour-booking -> Quote Parity -> TripOrder -> /my-bookings & Partner Sync + Chống IDOR")
    void tourBookingAndUnifiedOrdersAndPartnerSync_enforceParityAndSecurity() throws Exception {
        User customerA = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        User admin = userRepository.findByEmail("admin@travelmate.vn").orElseThrow();
        Accommodation lata = accommodationRepository.findFirstByNameIgnoreCase("LATA Hotel & Apartments").orElseThrow();
        User lataPartner = lata.getOwner();

        Tour multiTour = tourRepository.findByTourCodeIgnoreCase("TOUR-DLNT-4N3D").orElseThrow();
        TourDeparture dep = departureRepository.findByTour_IdOrderByDepartureDateAsc(multiTour.getId()).stream()
                .filter(d -> d.evaluateAvailability(multiTour, 2, LocalDateTime.now(TourDeparture.VIETNAM_ZONE)).bookable())
                .findFirst().orElseThrow();

        // Guest redirected to login
        mockMvc.perform(get("/tour-booking").param("tourId", String.valueOf(multiTour.getId())))
                .andExpect(status().is3xxRedirection());

        // Admin denied from customer booking page
        mockMvc.perform(get("/tour-booking")
                        .with(user(new CustomUserDetails(admin)))
                        .param("tourId", String.valueOf(multiTour.getId())))
                .andExpect(status().isForbidden());

        // Customer A loads /tour-booking SSR page
        mockMvc.perform(get("/tour-booking")
                        .with(user(new CustomUserDetails(customerA)))
                        .param("tourId", String.valueOf(multiTour.getId()))
                        .param("departureId", String.valueOf(dep.getId())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("TOUR_BOOKING_CONFIG")))
                .andExpect(content().string(containsString("LATA Hotel")));

        List<TourStaySegment> segs = segmentRepository.findByTour_IdOrderBySegmentOrderAsc(multiTour.getId());
        TourStaySegment segDalat = segs.get(0);
        TourStaySegment segNhaTrang = segs.get(1);
        Room lataRoom = roomRepository.findByAccommodationAndApprovalStatus(lata, ApprovalStatus.APPROVED)
                .stream().filter(r -> Boolean.TRUE.equals(r.getAvailableForBooking())).findFirst().orElseThrow();
        Accommodation vin = accommodationRepository.findFirstByNameIgnoreCase("Vinpearl Resort & Spa Nha Trang").orElseThrow();
        Room vinRoom = roomRepository.findByAccommodationAndApprovalStatus(vin, ApprovalStatus.APPROVED)
                .stream().filter(r -> Boolean.TRUE.equals(r.getAvailableForBooking())).findFirst().orElseThrow();

        // Server-calculated Quote Parity
        String quoteReq = """
                {
                  "tourId": %d,
                  "departureId": %d,
                  "adults": 2,
                  "children": 0,
                  "paymentOption": "FULL_PAYMENT",
                  "staySelections": [
                    {"segmentId": %d, "accommodationId": %d, "roomId": %d, "roomQuantity": 1},
                    {"segmentId": %d, "accommodationId": %d, "roomId": %d, "roomQuantity": 1}
                  ]
                }
                """.formatted(
                multiTour.getId(), dep.getId(),
                segDalat.getId(), lata.getId(), lataRoom.getId(),
                segNhaTrang.getId(), vin.getId(), vinRoom.getId()
        );

        MvcResult quoteRes = mockMvc.perform(post("/api/v1/trip-orders/quote")
                        .with(user(new CustomUserDetails(customerA)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(quoteReq))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookable", is(true)))
                .andReturn();
        BigDecimal quotedTotal = objectMapper.readTree(quoteRes.getResponse().getContentAsString())
                .path("data").path("totalAmount").decimalValue();

        String createReq = """
                {
                  "tourId": %d,
                  "departureId": %d,
                  "adults": 2,
                  "children": 0,
                  "paymentOption": "FULL_PAYMENT",
                  "customerName": "Nguyễn Văn An",
                  "customerPhone": "0912345678",
                  "customerEmail": "user@travelmate.vn",
                  "idempotencyKey": "web-sync-e2e-001",
                  "staySelections": [
                    {"segmentId": %d, "accommodationId": %d, "roomId": %d, "roomQuantity": 1},
                    {"segmentId": %d, "accommodationId": %d, "roomId": %d, "roomQuantity": 1}
                  ]
                }
                """.formatted(
                multiTour.getId(), dep.getId(),
                segDalat.getId(), lata.getId(), lataRoom.getId(),
                segNhaTrang.getId(), vin.getId(), vinRoom.getId()
        );

        MvcResult createdRes = mockMvc.perform(post("/api/v1/trip-orders")
                        .with(user(new CustomUserDetails(customerA)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createReq))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode createdData = objectMapper.readTree(createdRes.getResponse().getContentAsString()).path("data");
        long orderId = createdData.path("id").asLong();
        String tripCode = createdData.path("tripCode").asText();
        assertThat(createdData.path("totalAmount").decimalValue()).isEqualByComparingTo(quotedTotal);

        // /my-bookings displays TripOrder in Tour & Combo tab cleanly without leaking child stays into standalone bookings
        mockMvc.perform(get("/my-bookings").param("tab", "tours")
                        .with(user(new CustomUserDetails(customerA))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("toursOrdersPane")))
                .andExpect(content().string(containsString(tripCode)));

        // Owner sees /trip-orders/{id}
        mockMvc.perform(get("/trip-orders/{id}", orderId)
                        .with(user(new CustomUserDetails(customerA))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(tripCode)))
                .andExpect(content().string(containsString("LATA Hotel &amp; Apartments")));

        // Cross-user IDOR prevented on both Web and API (using partner as another USER role account vs different customer)
        User customerB = new User();
        customerB.setEmail("other-web-user@travelmate.vn");
        customerB.setPassword("secret123");
        customerB.setName("Other Customer");
        customerB.setShortName("Other");
        customerB.setRole(User.Role.USER);
        customerB.setStatus("ACTIVE");
        customerB = userRepository.save(customerB);

        mockMvc.perform(get("/trip-orders/{id}", orderId)
                        .with(user(new CustomUserDetails(customerB))))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/my-bookings?tab=tours"));

        mockMvc.perform(get("/api/v1/trip-orders/{id}", orderId)
                        .with(user(new CustomUserDetails(customerB))))
                .andExpect(status().isForbidden());

        // Partner sees synchronized Tour stay booking
        mockMvc.perform(get("/api/v1/partner/bookings")
                        .with(user(new CustomUserDetails(lataPartner))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("LATA Hotel")));
    }

    @Test
    @DisplayName("Hotel detail & Travel Guide hiển thị Tour gợi ý và toàn bộ template mới không dùng th:utext")
    void ecosystemLinksAndXssSafety_verified() throws Exception {
        Accommodation lata = accommodationRepository.findFirstByNameIgnoreCase("LATA Hotel & Apartments").orElseThrow();
        String dl3n2dHtml = tourRepository.findByTourCodeIgnoreCase("TOUR-DL-3N2D").orElseThrow().getName().replace("&", "&amp;");
        String dl1dHtml = tourRepository.findByTourCodeIgnoreCase("TOUR-DL-1D-01").orElseThrow().getName().replace("&", "&amp;");

        mockMvc.perform(get("/accommodations/{id}", lata.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("recommended-tours")))
                .andExpect(content().string(containsString(dl3n2dHtml)));

        mockMvc.perform(get("/travel").param("destination", "Đà Lạt"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Tour khám phá Đà Lạt")))
                .andExpect(content().string(containsString(dl1dHtml)));

        for (String rel : List.of(
                "src/main/resources/templates/user/tours.html",
                "src/main/resources/templates/user/tour-detail.html",
                "src/main/resources/templates/user/tour-booking.html",
                "src/main/resources/templates/user/trip-order-detail.html",
                "src/main/resources/templates/user/mybooking.html",
                "src/main/resources/templates/user/travel.html",
                "src/main/resources/templates/user/hotel-detail.html"
        )) {
            String html = Files.readString(Path.of(rel));
            assertThat(html).doesNotContain("th:utext");
        }
    }
}
