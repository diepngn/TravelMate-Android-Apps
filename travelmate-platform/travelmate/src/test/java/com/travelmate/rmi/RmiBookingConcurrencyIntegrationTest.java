package com.travelmate.rmi;

import com.travelmate.entity.Accommodation;
import com.travelmate.entity.Booking;
import com.travelmate.entity.Room;
import com.travelmate.entity.User;
import com.travelmate.entity.enums.ApprovalStatus;
import com.travelmate.entity.enums.BookingStatus;
import com.travelmate.entity.enums.PropertyType;
import com.travelmate.entity.enums.RoomCategory;
import com.travelmate.repository.AccommodationRepository;
import com.travelmate.repository.BookingRepository;
import com.travelmate.repository.PaymentRepository;
import com.travelmate.repository.RoomRepository;
import com.travelmate.repository.UserRepository;
import com.travelmate.security.CustomUserDetails;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("RMI + Serialization Integration — Tranh chấp phòng cuối qua REST API & MySQL")
class RmiBookingConcurrencyIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccommodationRepository accommodationRepository;

    @Autowired
    private RoomRepository roomRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RmiBookingClient rmiBookingClient;

    @Test
    @DisplayName("2 khách đồng thời POST /api/v1/bookings trên 1 phòng cuối: 1 thành công (200), 1 hết phòng (409)")
    void concurrentApiBookingLastRoom_strictlyOneProceedsOneGets409SoldOut() throws Exception {
        User partner = userRepository.findByEmail("partner@travelmate.vn").orElseThrow();
        User customer1 = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        User customer2 = userRepository.findByEmail("partner2@travelmate.vn")
                .map(u -> customer1) // Fallback nếu chưa có user thứ 2
                .orElse(customer1);

        Accommodation acc = new Accommodation();
        acc.setName("RMI Contention Test Hotel " + System.currentTimeMillis());
        acc.setAddress("01 Đường RMI");
        acc.setCity("Đà Nẵng");
        acc.setDescription("Khách sạn test tranh chấp phòng cuối");
        acc.setPropertyType(PropertyType.HOTEL);
        acc.setApprovalStatus(ApprovalStatus.APPROVED);
        acc.setOwner(partner);
        acc = accommodationRepository.save(acc);

        Room lastRoom = new Room();
        lastRoom.setRoomCode("RMI" + (System.currentTimeMillis() % 100000));
        lastRoom.setRoomName("Phòng Cuối RMI Test");
        lastRoom.setBedType("1 giường đôi");
        lastRoom.setCapacity(2);
        lastRoom.setPricePerNight(new BigDecimal("900000"));
        lastRoom.setAvailableQuantity(1);
        lastRoom.setAvailableForBooking(true);
        lastRoom.setApprovalStatus(ApprovalStatus.APPROVED);
        lastRoom.setRoomCategory(RoomCategory.STANDARD);
        lastRoom.setAccommodation(acc);
        lastRoom = roomRepository.save(lastRoom);

        Long testRoomId = lastRoom.getId();
        Long testAccId = acc.getId();

        LocalDate checkIn = LocalDate.now().plusDays(12);
        LocalDate checkOut = LocalDate.now().plusDays(14);

        String payload1 = """
                {
                  "roomId": %d,
                  "checkIn": "%s",
                  "checkOut": "%s",
                  "adults": 2,
                  "children": 0,
                  "roomQuantity": 1,
                  "paymentOption": "FULL_PAYMENT",
                  "customerName": "Khách Hàng 1",
                  "customerPhone": "0901234567",
                  "customerEmail": "khach1@travelmate.vn"
                }
                """.formatted(testRoomId, checkIn, checkOut);

        String payload2 = """
                {
                  "roomId": %d,
                  "checkIn": "%s",
                  "checkOut": "%s",
                  "adults": 2,
                  "children": 0,
                  "roomQuantity": 1,
                  "paymentOption": "FULL_PAYMENT",
                  "customerName": "Khách Hàng 2",
                  "customerPhone": "0907654321",
                  "customerEmail": "khach2@travelmate.vn"
                }
                """.formatted(testRoomId, checkIn, checkOut);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);

        try {
            CustomUserDetails principal1 = new CustomUserDetails(customer1);
            CustomUserDetails principal2 = new CustomUserDetails(customer2);

            Future<MvcResult> f1 = pool.submit(() -> {
                ready.countDown();
                start.await();
                return mockMvc.perform(post("/api/v1/bookings")
                                .with(user(principal1))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(payload1))
                        .andReturn();
            });

            Future<MvcResult> f2 = pool.submit(() -> {
                ready.countDown();
                start.await();
                return mockMvc.perform(post("/api/v1/bookings")
                                .with(user(principal2))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(payload2))
                        .andReturn();
            });

            ready.await();
            start.countDown();

            MvcResult r1 = f1.get();
            MvcResult r2 = f2.get();

            int s1 = r1.getResponse().getStatus();
            int s2 = r2.getResponse().getStatus();

            assertThat(List.of(s1, s2)).containsExactlyInAnyOrder(200, 409);

            MvcResult loser = (s1 == 409) ? r1 : r2;
            String loserJson = loser.getResponse().getContentAsString();
            assertThat(loserJson).contains("Đã hết phòng");

            MvcResult winner = (s1 == 200) ? r1 : r2;
            String winnerJson = winner.getResponse().getContentAsString();
            assertThat(winnerJson).contains("Tạo đơn đặt phòng thành công");

            Room reloaded = roomRepository.findById(testRoomId).orElseThrow();
            assertThat(reloaded.getAvailableQuantity()).isZero();

            List<Booking> createdBookings = bookingRepository.findOverlappingForRoom(
                    testRoomId, checkIn, checkOut, List.of(BookingStatus.PENDING_PAYMENT));
            assertThat(createdBookings).hasSize(1);

            RoomContentionStats stats = rmiBookingClient.getContentionStats();
            assertThat(stats).isNotNull();
            assertThat(stats.getTotalRequests()).isGreaterThanOrEqualTo(2);
            assertThat(stats.getTotalSoldOutBlocked()).isGreaterThanOrEqualTo(1);

            mockMvc.perform(get("/api/v1/home/rmi-status"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.serializationActive").value(true));
        } finally {
            pool.shutdownNow();
            // Dọn sạch dữ liệu test đã commit vào DB
            List<Booking> testBookings = bookingRepository.findAll().stream()
                    .filter(b -> b.getRoom() != null && testRoomId.equals(b.getRoom().getId()))
                    .toList();
            for (Booking b : testBookings) {
                paymentRepository.findByBooking(b).ifPresent(paymentRepository::delete);
                bookingRepository.delete(b);
            }
            roomRepository.findById(testRoomId).ifPresent(roomRepository::delete);
            accommodationRepository.findById(testAccId).ifPresent(accommodationRepository::delete);
        }
    }
}
