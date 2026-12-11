package com.travelmate.service;

import com.travelmate.entity.*;
import com.travelmate.entity.enums.*;
import com.travelmate.repository.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
@DisplayName("Stage 9 — AI Chatbot Tour/Combo Grounded DB Integration")
class ChatbotTourIntegrationTest {

    @Autowired private ChatbotService chatbotService;
    @Autowired private TourRepository tourRepository;
    @Autowired private TourDepartureRepository departureRepository;
    @Autowired private AccommodationRepository accommodationRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private TripOrderRepository tripOrderRepository;
    @Autowired private UserRepository userRepository;

    @Test
    @DisplayName("Chatbot gợi ý Tour & Combo thật từ MySQL (kèm khách sạn liên kết & ngân sách) và không tự động đặt chỗ")
    void chatbotTourAndComboIntents_useLiveDbWithoutAutoBooking() {
        long tripOrdersBefore = tripOrderRepository.count();

        // 1. Hỏi tìm tour Đà Lạt
        ChatbotService.ChatbotResponse dalatTours = chatbotService.processMessage("Tìm tour Đà Lạt", null);
        assertThat(dalatTours.intent()).isEqualTo("FIND_TOUR");
        assertThat(dalatTours.reply()).contains("TOUR-DL-1D-01");
        assertThat(dalatTours.reply()).contains("TOUR-DL-3N2D");
        assertThat(dalatTours.reply()).contains("xác nhận");

        // 2. Hỏi combo Phú Quốc -> hiện tour & resort/villa liên kết thật từ DB
        ChatbotService.ChatbotResponse phuQuocCombo = chatbotService.processMessage("Combo tour và khách sạn Phú Quốc", null);
        assertThat(phuQuocCombo.intent()).isEqualTo("FIND_TOUR");
        assertThat(phuQuocCombo.reply()).contains("TOUR-PQ-3N2D-COMBO");
        assertThat(phuQuocCombo.reply()).contains("Lưu trú liên kết");

        // 3. Hỏi ngân sách 5 triệu Đà Lạt -> giữ nguyên intent BUDGET_TRAVEL_PLAN và kèm tour cùng ngân sách
        ChatbotService.ChatbotResponse budget = chatbotService.processMessage("5 triệu đi Đà Lạt gồm tour và phòng", null);
        assertThat(budget.intent()).isEqualTo("BUDGET_TRAVEL_PLAN");
        assertThat(budget.reply()).contains("Tour / Combo cùng ngân sách");
        assertThat(budget.reply()).contains("TOUR-DL-1D-01");

        // Tuyệt đối không tự tạo đơn đặt tour khi khách chưa xác nhận
        assertThat(tripOrderRepository.count()).isEqualTo(tripOrdersBefore);
    }

    @Test
    @DisplayName("Chatbot nhận diện đơn phòng đang có của khách để gợi ý ghép Tour trong ngày và tra cứu Tour của tôi")
    void chatbotDayTourPairingAndMyTourBookings_matchRealUserBookings() {
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        Tour dayTour = tourRepository.findByTourCodeIgnoreCase("TOUR-DL-1D-01").orElseThrow();
        TourDeparture dep = departureRepository.findByTour_IdOrderByDepartureDateAsc(dayTour.getId())
                .stream()
                .filter(d -> d.getStatus() == TourDepartureStatus.OPEN
                        && d.getDepartureDate() != null
                        && !d.getDepartureDate().isBefore(LocalDate.now())
                        && d.getRemainingSlots() >= 2)
                .findFirst().orElseThrow();

        Accommodation lata = accommodationRepository.findFirstByNameIgnoreCase("LATA Hotel & Apartments").orElseThrow();
        Room lataRoom = roomRepository.findByAccommodationAndApprovalStatus(lata, ApprovalStatus.APPROVED).get(0);

        LocalDate depDate = dep.getDepartureDate();
        Booking roomBooking = new Booking();
        roomBooking.setBookingCode("BK-CHATBOT-ST9");
        roomBooking.setUser(customer);
        roomBooking.setAccommodation(lata);
        roomBooking.setRoom(lataRoom);
        roomBooking.setCustomerName("Nguyễn Văn An");
        roomBooking.setCustomerPhone("0912345678");
        roomBooking.setCustomerEmail(customer.getEmail());
        roomBooking.setCheckIn(depDate.minusDays(1));
        roomBooking.setCheckOut(depDate.plusDays(1));
        roomBooking.setAdults(2);
        roomBooking.setChildren(0);
        roomBooking.setRoomQuantity(1);
        roomBooking.setTotalBeforeDiscount(BigDecimal.valueOf(1300000));
        roomBooking.setTotalAmount(BigDecimal.valueOf(1300000));
        roomBooking.setPaidAmount(BigDecimal.valueOf(1300000));
        roomBooking.setRemainingAmount(BigDecimal.ZERO);
        roomBooking.setPaymentOption(PaymentOption.FULL_PAYMENT);
        roomBooking.setBookingStatus(BookingStatus.CONFIRMED);
        roomBooking.setPaymentStatus(PaymentStatus.APPROVED);
        roomBooking.setPartnerStatus(PartnerBookingStatus.PARTNER_CONFIRMED);
        roomBooking.setBookingSource(BookingSource.ONLINE);
        bookingRepository.saveAndFlush(roomBooking);

        ChatbotService.ChatbotResponse pairRes = chatbotService.processMessage(
                "Đã đặt phòng ghép tour trong ngày được không?", customer.getEmail());
        assertThat(pairRes.intent()).isEqualTo("FIND_TOUR");
        assertThat(pairRes.reply()).contains("BK-CHATBOT-ST9");
        assertThat(pairRes.reply()).contains("LATA Hotel");
        assertThat(pairRes.reply()).contains("TOUR-DL-1D-01");

        // Khi chưa đăng nhập hỏi Tour của tôi -> yêu cầu đăng nhập
        ChatbotService.ChatbotResponse anonMyTours = chatbotService.processMessage("Tour của tôi", null);
        assertThat(anonMyTours.intent()).isEqualTo("MY_TOUR_BOOKING");
        assertThat(anonMyTours.reply()).contains("/auth/login");

        // Khi đã đăng nhập hỏi Tour của tôi -> không giả mạo đơn ảo
        ChatbotService.ChatbotResponse userMyTours = chatbotService.processMessage("Tour của tôi", customer.getEmail());
        assertThat(userMyTours.intent()).isEqualTo("MY_TOUR_BOOKING");
    }
}
