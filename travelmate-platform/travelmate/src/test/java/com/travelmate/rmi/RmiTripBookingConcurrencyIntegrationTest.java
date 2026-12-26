package com.travelmate.rmi;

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
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("RMI Multi-Resource End-to-End Concurrency — Tranh chấp Phòng cuối & Suất Tour cuối trên MySQL")
class RmiTripBookingConcurrencyIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private AccommodationRepository accommodationRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private TourRepository tourRepository;
    @Autowired private TourDepartureRepository departureRepository;
    @Autowired private TourStaySegmentRepository segmentRepository;
    @Autowired private TourAccommodationLinkRepository linkRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private TripOrderRepository tripOrderRepository;
    @Autowired private TourBookingRepository tourBookingRepository;
    @Autowired private TourPassengerRepository tourPassengerRepository;

    @Test
    @DisplayName("Đặt phòng lẻ và Đặt Tour có lưu trú tranh chấp cùng 1 phòng cuối qua RMI: đúng 1 thắng (200/201), 1 bị chặn (409)")
    void standaloneRoomVsTourCombo_racingOnLastRoom_strictlyOneWinsOneGets409() throws Exception {
        User partner = userRepository.findByEmail("partner@travelmate.vn").orElseThrow();
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        String tag = String.valueOf(System.currentTimeMillis() % 100000);

        Accommodation hotel = new Accommodation();
        hotel.setName("RMI Combo Race Hotel " + tag);
        hotel.setAddress("100 Đường Hoa");
        hotel.setCity("Đà Lạt");
        hotel.setPropertyType(PropertyType.HOTEL);
        hotel.setApprovalStatus(ApprovalStatus.APPROVED);
        hotel.setOwner(partner);
        hotel = accommodationRepository.save(hotel);

        Room lastRoom = new Room();
        lastRoom.setRoomCode("RC" + tag);
        lastRoom.setRoomName("Deluxe Cuối " + tag);
        lastRoom.setBedType("King");
        lastRoom.setCapacity(4);
        lastRoom.setPricePerNight(new BigDecimal("1000000"));
        lastRoom.setAvailableQuantity(1);
        lastRoom.setAvailableForBooking(true);
        lastRoom.setApprovalStatus(ApprovalStatus.APPROVED);
        lastRoom.setRoomCategory(RoomCategory.DELUXE);
        lastRoom.setAccommodation(hotel);
        lastRoom = roomRepository.save(lastRoom);

        Tour tour = new Tour();
        tour.setTourCode("TOUR-RACE-" + tag);
        tour.setName("Tour Đua Chỗ " + tag);
        tour.setSlug("tour-race-" + tag);
        tour.setTourType(TourType.COMBO_TOUR_STAY);
        tour.setDepartureLocation("TP. Hồ Chí Minh");
        tour.setDestinationSummary("Đà Lạt");
        tour.setDurationLabel("2 ngày 1 đêm");
        tour.setDays(2);
        tour.setNights(1);
        tour.setRequiresAccommodation(true);
        tour.setBaseAdultPrice(new BigDecimal("1200000"));
        tour.setBaseChildPrice(new BigDecimal("800000"));
        tour.setDefaultMaxGuests(10);
        tour.setStatus(TourStatus.ACTIVE);
        tour = tourRepository.save(tour);

        LocalDate checkIn = LocalDate.now().plusDays(20);
        LocalDate checkOut = checkIn.plusDays(1);

        TourDeparture dep = new TourDeparture();
        dep.setTour(tour);
        dep.setDepartureCode("DEP-RACE-" + tag);
        dep.setDepartureDate(checkIn);
        dep.setReturnDate(checkOut);
        dep.setAdultPrice(new BigDecimal("1200000"));
        dep.setChildPrice(new BigDecimal("800000"));
        dep.setMaxCapacity(10);
        dep.setBookedGuests(0);
        dep.setStatus(TourDepartureStatus.OPEN);
        dep = departureRepository.save(dep);

        TourStaySegment seg = new TourStaySegment();
        seg.setTour(tour);
        seg.setSegmentOrder(1);
        seg.setTitle("Đêm 1 Đà Lạt");
        seg.setDestinationCity("Đà Lạt");
        seg.setCheckInOffsetDays(0);
        seg.setNights(1);
        seg.setRequiredStay(true);
        seg = segmentRepository.save(seg);

        TourAccommodationLink link = new TourAccommodationLink();
        link.setTour(tour);
        link.setSegment(seg);
        link.setAccommodation(hotel);
        link.setDefaultRoom(lastRoom);
        link.setActive(true);
        link = linkRepository.save(link);

        String roomBookingJson = """
                {
                  "roomId": %d,
                  "checkIn": "%s",
                  "checkOut": "%s",
                  "adults": 2,
                  "children": 0,
                  "roomQuantity": 1,
                  "paymentOption": "FULL_PAYMENT",
                  "customerName": "Khách Phòng Lẻ",
                  "customerPhone": "0901112222",
                  "customerEmail": "user@travelmate.vn"
                }
                """.formatted(lastRoom.getId(), checkIn, checkOut);

        String comboTourJson = """
                {
                  "tourId": %d,
                  "departureId": %d,
                  "adults": 2,
                  "children": 0,
                  "paymentOption": "FULL_PAYMENT",
                  "customerName": "Khách Combo Tour",
                  "customerPhone": "0903334444",
                  "customerEmail": "user@travelmate.vn",
                  "staySelections": [
                    {"segmentId": %d, "accommodationId": %d, "roomId": %d, "roomQuantity": 1}
                  ]
                }
                """.formatted(tour.getId(), dep.getId(), seg.getId(), hotel.getId(), lastRoom.getId());

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);

        try {
            CustomUserDetails principal = new CustomUserDetails(customer);
            Future<MvcResult> roomFuture = pool.submit(() -> {
                ready.countDown();
                start.await();
                return mockMvc.perform(post("/api/v1/bookings")
                                .with(user(principal))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(roomBookingJson))
                        .andReturn();
            });
            Future<MvcResult> comboFuture = pool.submit(() -> {
                ready.countDown();
                start.await();
                return mockMvc.perform(post("/api/v1/trip-orders")
                                .with(user(principal))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(comboTourJson))
                        .andReturn();
            });

            ready.await();
            start.countDown();

            int roomStatus = roomFuture.get(15, TimeUnit.SECONDS).getResponse().getStatus();
            int comboStatus = comboFuture.get(15, TimeUnit.SECONDS).getResponse().getStatus();

            // Đúng 1 người thắng (200 cho /bookings hoặc 201 cho /trip-orders) và người kia BỊ CHẶN 409 CONFLICT
            assertThat(List.of(roomStatus, comboStatus))
                    .anyMatch(s -> s == 200 || s == 201)
                    .anyMatch(s -> s == 409);

            // Kiểm tra bất biến trên DB: chỉ có ĐÚNG 1 booking được tạo cho phòng đó!
            final Long checkedRoomId = lastRoom.getId();
            List<Booking> bookings = bookingRepository.findAll().stream()
                    .filter(b -> b.getRoom() != null && b.getRoom().getId().equals(checkedRoomId))
                    .toList();
            assertThat(bookings).hasSize(1);

            Room updatedRoom = roomRepository.findById(checkedRoomId).orElseThrow();
            assertThat(updatedRoom.getAvailableQuantity()).isZero();
        } finally {
            pool.shutdownNow();
            // Cleanup theo thứ tự FK ngược để không để lại dữ liệu rác trong MySQL
            final Long roomIdToDelete = lastRoom.getId();
            final Long depIdToDelete = dep.getId();
            final Long tourIdToDelete = tour.getId();
            final Long hotelIdToDelete = hotel.getId();

            List<Booking> createdBookings = bookingRepository.findAll().stream()
                    .filter(b -> b.getRoom() != null && b.getRoom().getId().equals(roomIdToDelete))
                    .toList();
            for (Booking b : createdBookings) {
                paymentRepository.findByBooking(b).ifPresent(paymentRepository::delete);
            }
            List<TourBooking> createdTbs = tourBookingRepository.findAll().stream()
                    .filter(tb -> tb.getDeparture() != null && tb.getDeparture().getId().equals(depIdToDelete))
                    .toList();
            for (TourBooking tb : createdTbs) {
                tourPassengerRepository.deleteAll(tourPassengerRepository.findByTourBooking_IdOrderByIdAsc(tb.getId()));
            }
            bookingRepository.deleteAll(createdBookings);
            List<Long> tripOrderIds = createdTbs.stream()
                    .map(tb -> tb.getTripOrder().getId())
                    .distinct()
                    .toList();
            tripOrderIds.forEach(oid -> paymentRepository.findByTripOrder_Id(oid).ifPresent(paymentRepository::delete));
            tourBookingRepository.deleteAll(createdTbs);
            tripOrderIds.forEach(tripOrderRepository::deleteById);

            linkRepository.deleteById(link.getId());
            segmentRepository.deleteById(seg.getId());
            departureRepository.deleteById(depIdToDelete);
            tourRepository.deleteById(tourIdToDelete);
            roomRepository.deleteById(roomIdToDelete);
            accommodationRepository.deleteById(hotelIdToDelete);
        }
    }
}
