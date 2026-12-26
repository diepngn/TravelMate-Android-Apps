package com.travelmate.service;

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
@DisplayName("Stage 9 — TourReview, Tour Rating Aggregation & Notifications")
class TourReviewServiceTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private TourRepository tourRepository;
    @Autowired private TourDepartureRepository departureRepository;
    @Autowired private TourStaySegmentRepository segmentRepository;
    @Autowired private AccommodationRepository accommodationRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private TripOrderRepository tripOrderRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private PaymentService paymentService;

    @Test
    @DisplayName("Xác nhận thanh toán gửi thông báo cho khách + partner; chỉ cho phép đánh giá 1 lần sau khi COMPLETED và cập nhật điểm Tour")
    void tourReviewAndNotificationsLifecycle_enforcesCompletionOwnershipAndUniqueness() throws Exception {
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        User admin = userRepository.findByEmail("admin@travelmate.vn").orElseThrow();

        Tour comboTour = tourRepository.findByTourCodeIgnoreCase("TOUR-DL-3N2D").orElseThrow();
        TourDeparture dep = departureRepository.findByTour_IdOrderByDepartureDateAsc(comboTour.getId())
                .stream()
                .filter(d -> d.evaluateAvailability(comboTour, 2, java.time.LocalDateTime.now(TourDeparture.VIETNAM_ZONE)).bookable())
                .findFirst().orElseThrow();
        List<TourStaySegment> segs = segmentRepository.findByTour_IdOrderBySegmentOrderAsc(comboTour.getId());
        Accommodation lata = accommodationRepository.findFirstByNameIgnoreCase("LATA Hotel & Apartments").orElseThrow();
        Room lataRoom = roomRepository.findByAccommodationAndApprovalStatus(lata, ApprovalStatus.APPROVED).get(0);
        User lataOwner = lata.getOwner();

        int notifCustomerBefore = notificationRepository.findByUserOrderByCreatedAtDesc(customer).size();
        int notifPartnerBefore = lataOwner != null
                ? notificationRepository.findByUserOrderByCreatedAtDesc(lataOwner).size() : 0;

        String createJson = """
                {
                  "tourId": %d,
                  "departureId": %d,
                  "adults": 2,
                  "children": 0,
                  "paymentOption": "FULL_PAYMENT",
                  "customerName": "Nguyễn Văn An",
                  "customerPhone": "0912345678",
                  "customerEmail": "user@travelmate.vn",
                  "staySelections": [
                    {"segmentId": %d, "accommodationId": %d, "roomId": %d, "roomQuantity": 1}
                  ]
                }
                """.formatted(comboTour.getId(), dep.getId(), segs.get(0).getId(), lata.getId(), lataRoom.getId());

        mockMvc.perform(post("/api/v1/trip-orders")
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson))
                .andExpect(status().isCreated());

        TripOrder order = tripOrderRepository.findByUserOrderByCreatedAtDesc(customer).get(0);
        Payment payment = paymentRepository.findByTripOrder_Id(order.getId()).orElseThrow();

        assertThat(paymentService.markGatewaySuccess(payment.getVnpTxnRef(), Map.of(
                "vnp_ResponseCode", "00",
                "vnp_TransactionStatus", "00",
                "vnp_TransactionNo", "VNP_REV_" + order.getId()
        ))).isTrue();

        // Khách nhận thông báo thanh toán + nhắc lịch khởi hành; Partner nhận thông báo chặng lưu trú
        List<Notification> custNotifsAfterPay = notificationRepository.findByUserOrderByCreatedAtDesc(customer);
        assertThat(custNotifsAfterPay.size()).isGreaterThanOrEqualTo(notifCustomerBefore + 2);
        assertThat(custNotifsAfterPay.stream().anyMatch(n -> n.getTitle().contains("Nhắc lịch khởi hành"))).isTrue();
        if (lataOwner != null) {
            List<Notification> partnerNotifs = notificationRepository.findByUserOrderByCreatedAtDesc(lataOwner);
            assertThat(partnerNotifs.size()).isGreaterThan(notifPartnerBefore);
            assertThat(partnerNotifs.stream().anyMatch(n -> n.getMessage().contains(order.getTripCode()))).isTrue();
        }

        // Chưa COMPLETED -> chặn đánh giá (400)
        String reviewBody = """
                {"rating": 4, "comment": "Lịch trình Đà Lạt rất hợp lý, khách sạn LATA sạch sẽ."}
                """;
        mockMvc.perform(post("/api/v1/trip-orders/{id}/review", order.getId())
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewBody))
                .andExpect(status().isBadRequest());

        // Người dùng khác không phải chủ đơn -> 403 Forbidden
        User otherUser = userRepository.findByEmail("user_st9_other@travelmate.vn").orElseGet(() -> {
            User u = new User();
            u.setEmail("user_st9_other@travelmate.vn");
            u.setPassword("$2a$10$dummyHashedPasswordForIntegrationTestOnly0000000000");
            u.setName("Khách khác");
            u.setShortName("Khách khác");
            u.setRole(User.Role.USER);
            u.setStatus("ACTIVE");
            return userRepository.saveAndFlush(u);
        });
        mockMvc.perform(post("/api/v1/trip-orders/{id}/review", order.getId())
                        .with(user(new CustomUserDetails(otherUser)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewBody))
                .andExpect(status().isForbidden());

        // Admin đánh dấu đơn COMPLETED -> sinh thông báo nhắc đánh giá
        mockMvc.perform(post("/api/v1/admin/trip-orders/{id}/complete", order.getId())
                        .with(user(new CustomUserDetails(admin))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderStatus", is("COMPLETED")));

        assertThat(notificationRepository.findByUserOrderByCreatedAtDesc(customer).stream()
                .anyMatch(n -> n.getType() == Notification.Type.REVIEW_REMINDER
                        && n.getTitle().contains(comboTour.getName()))).isTrue();

        // Khách đánh giá thành công -> 201 Created, Tour.rating & reviewCount cập nhật
        mockMvc.perform(post("/api/v1/trip-orders/{id}/review", order.getId())
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.rating", is(4)))
                .andExpect(jsonPath("$.data.tourCode", is("TOUR-DL-3N2D")));

        Tour refreshed = tourRepository.findById(comboTour.getId()).orElseThrow();
        assertThat(refreshed.getReviewCount()).isGreaterThanOrEqualTo(1);
        assertThat(refreshed.getRating()).isEqualByComparingTo(BigDecimal.valueOf(4.0));

        // API đọc review công khai của Tour
        mockMvc.perform(get("/api/v1/tours/{id}/reviews", comboTour.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].rating", hasItem(4)));

        // Chặn đánh giá trùng lặp cho cùng TourBooking (400)
        mockMvc.perform(post("/api/v1/trip-orders/{id}/review", order.getId())
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewBody))
                .andExpect(status().isBadRequest());
    }
}
