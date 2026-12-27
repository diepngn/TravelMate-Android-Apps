package com.travelmate.ui;

import com.travelmate.entity.Accommodation;
import com.travelmate.entity.Room;
import com.travelmate.entity.Tour;
import com.travelmate.entity.User;
import com.travelmate.repository.AccommodationRepository;
import com.travelmate.repository.RoomRepository;
import com.travelmate.repository.TourRepository;
import com.travelmate.repository.UserRepository;
import com.travelmate.security.CustomUserDetails;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Customer Web Full VN/EN Internationalization Integration Tests")
class InternationalizationWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private AccommodationRepository accommodationRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private TourRepository tourRepository;

    @Test
    @DisplayName("Trang chủ và các trang public chuyển đổi VN <-> EN đầy đủ, không thiếu message key")
    void publicPagesSwitchBetweenVietnameseAndEnglishCleanly() throws Exception {
        mockMvc.perform(get("/").param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("lang=\"en\"")))
                .andExpect(content().string(containsString("Book a stay")))
                .andExpect(content().string(containsString("Tours")))
                .andExpect(content().string(containsString("FIND HOTELS")))
                .andExpect(content().string(containsString("Active Promo Vouchers")))
                .andExpect(content().string(containsString("Save ")))
                .andExpect(content().string(containsString("Open menu")))
                .andExpect(content().string(containsString("Online now")))
                .andExpect(content().string(containsString("Northern Vietnam")))
                .andExpect(content().string(containsString("Featured Tours &amp; Combos")))
                .andExpect(content().string(not(containsString("Giảm 15%"))))
                .andExpect(content().string(not(containsString("_en??"))));

        mockMvc.perform(get("/").param("lang", "vi"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("lang=\"vi\"")))
                .andExpect(content().string(containsString("TRANG CHỦ")))
                .andExpect(content().string(containsString("TÌM KHÁCH SẠN")))
                .andExpect(content().string(containsString("Miền Bắc")));

        mockMvc.perform(get("/vouchers").param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("PROMO VOUCHERS")))
                .andExpect(content().string(containsString("Browse eligible stays")))
                .andExpect(content().string(not(containsString("_en??"))));

        mockMvc.perform(get("/travel").param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("EXPLORE DESTINATIONS")))
                .andExpect(content().string(containsString("Travel Guides")))
                .andExpect(content().string(not(containsString("_en??"))));

        mockMvc.perform(get("/news").param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("VIETNAM UPDATES")))
                .andExpect(content().string(not(containsString(">Cần thiết<"))))
                .andExpect(content().string(not(containsString(">Địa điểm tham quan<"))))
                .andExpect(content().string(not(containsString("_en??"))));

        mockMvc.perform(get("/contact").param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Submit Support Inquiry")))
                .andExpect(content().string(containsString("Frequently Asked Questions")))
                .andExpect(content().string(not(containsString("_en??"))));
    }

    @Test
    @DisplayName("Lưu trú & Chi tiết phòng hiển thị đầy đủ tiếng Anh từ tên phòng, giường đến tiện nghi và chính sách")
    void accommodationsAndRoomDetailRenderTranslatedInEnglish() throws Exception {
        mockMvc.perform(get("/accommodations").param("type", "HOTEL").param("keyword", "Đà Lạt").param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Property Type")))
                .andExpect(content().string(containsString("Destination Guide")))
                .andExpect(content().string(containsString("24,000,000")))
                .andExpect(content().string(containsString("Guest Rating")))
                .andExpect(content().string(containsString("Choose room")))
                .andExpect(content().string(not(containsString("_en??"))));

        Accommodation hotel = accommodationRepository.findAll().stream()
                .filter(a -> a.getApprovalStatus() != null && "APPROVED".equals(a.getApprovalStatus().name()))
                .findFirst()
                .orElseThrow();

        mockMvc.perform(get("/accommodations/" + hotel.getId()).param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("lang=\"en\"")))
                .andExpect(content().string(containsString("Room options")))
                .andExpect(content().string(containsString("Check-in from 14:00.")))
                .andExpect(content().string(containsString("Full Payment:")))
                .andExpect(content().string(not(containsString(">x-"))))
                .andExpect(content().string(not(containsString("_en??"))));
    }

    @Test
    @DisplayName("Tour Catalog, Tour Detail và Checkout đồng bộ tiếng Anh theo locale")
    void tourCatalogDetailAndBookingRenderInEnglish() throws Exception {
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();

        mockMvc.perform(get("/tours").param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Tours &amp; Stay Combos")))
                .andExpect(content().string(containsString("All Tour types")))
                .andExpect(content().string(containsString("Adult price from")))
                .andExpect(content().string(not(containsString("_en??"))));

        Tour activeTour = tourRepository.findAll().stream()
                .filter(Tour::isActive)
                .filter(t -> t.getDepartures() != null && !t.getDepartures().isEmpty())
                .findFirst()
                .orElseThrow();

        mockMvc.perform(get("/tours/" + activeTour.getId()).param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Select Departure &amp; Book Tour")))
                .andExpect(content().string(containsString("Services &amp; Cancellation Policy")))
                .andExpect(content().string(not(containsString("Day 1: Day 1:"))))
                .andExpect(content().string(not(containsString(">0 đ<"))))
                .andExpect(content().string(containsString(">0 VND<")))
                .andExpect(content().string(not(containsString("_en??"))));

        Long firstDepId = activeTour.getDepartures().get(0).getId();
        mockMvc.perform(post("/api/v1/trip-orders/quote")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "tourId": %d,
                                  "departureId": %d,
                                  "adults": 2,
                                  "children": 0,
                                  "paymentOption": "FULL_PAYMENT",
                                  "staySelections": [],
                                  "ticketOnly": true
                                }
                                """.formatted(activeTour.getId(), firstDepId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/tour-booking")
                        .param("tourId", String.valueOf(activeTour.getId()))
                        .param("lang", "en")
                        .with(user(new CustomUserDetails(customer))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Departure &amp; Travelers")))
                .andExpect(content().string(containsString("Stay Segments")))
                .andExpect(content().string(containsString("Price &amp; Order Summary")))
                .andExpect(content().string(not(containsString("_en??"))));
    }

    @Test
    @DisplayName("Booking phòng, Đơn đặt của tôi và Hồ sơ render tiếng Anh hợp lệ")
    void authenticatedBookingMyBookingsAndProfileRenderInEnglish() throws Exception {
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        Room room = roomRepository.findAll().stream()
                .filter(r -> r.getApprovalStatus() != null
                        && "APPROVED".equals(r.getApprovalStatus().name())
                        && r.getAccommodation() != null
                        && r.getAccommodation().getApprovalStatus() != null
                        && "APPROVED".equals(r.getAccommodation().getApprovalStatus().name()))
                .findFirst()
                .orElseThrow();

        String checkIn = LocalDate.now().plusDays(10).toString();
        String checkOut = LocalDate.now().plusDays(12).toString();

        mockMvc.perform(get("/booking")
                        .param("roomId", String.valueOf(room.getId()))
                        .param("checkIn", checkIn)
                        .param("checkOut", checkOut)
                        .param("adults", "2")
                        .param("children", "1")
                        .param("rooms", "1")
                        .param("lang", "en")
                        .with(user(new CustomUserDetails(customer))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Price Breakdown")))
                .andExpect(content().string(containsString("Full Payment (100%)")))
                .andExpect(content().string(containsString("Cancellation Policy")))
                .andExpect(content().string(not(containsString("_en??"))));

        mockMvc.perform(get("/my-bookings").param("lang", "en")
                        .with(user(new CustomUserDetails(customer))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("My Orders")))
                .andExpect(content().string(containsString("Tours &amp; Combos")))
                .andExpect(content().string(containsString("mb-stay-card")))
                .andExpect(content().string(containsString("staysActiveList")))
                .andExpect(content().string(containsString("staysHistoryDrawer")))
                .andExpect(content().string(containsString("Past &amp; Cancelled Stays")))
                .andExpect(content().string(not(containsString("_en??"))));

        mockMvc.perform(get("/profile").param("lang", "en")
                        .with(user(new CustomUserDetails(customer))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("My Profile")))
                .andExpect(content().string(containsString("Save changes")))
                .andExpect(content().string(not(containsString("_en??"))));
    }
}
