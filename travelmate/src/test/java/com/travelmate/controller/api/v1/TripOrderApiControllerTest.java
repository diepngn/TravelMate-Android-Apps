package com.travelmate.controller.api.v1;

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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("TripOrder Integration Tests — Đặt Tour đơn lẻ, Tour nhiều chặng & Combo dùng chung tồn phòng")
class TripOrderApiControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private TourRepository tourRepository;
    @Autowired private TourDepartureRepository departureRepository;
    @Autowired private TourStaySegmentRepository segmentRepository;
    @Autowired private AccommodationRepository accommodationRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private TripOrderRepository tripOrderRepository;

    @Test
    @DisplayName("Đặt Tour trong ngày độc lập & idempotencyKey chống submit trùng")
    void createDayTourOrder_standaloneAndIdempotent() throws Exception {
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        Tour dayTour = tourRepository.findByTourCodeIgnoreCase("TOUR-DL-1D-01").orElseThrow();
        TourDeparture dep = departureRepository
                .findByTour_IdOrderByDepartureDateAsc(dayTour.getId())
                .stream()
                .filter(d -> d.getStatus() == TourDepartureStatus.OPEN
                        && d.getDepartureDate() != null
                        && !d.getDepartureDate().isBefore(LocalDate.now())
                        && d.getRemainingSlots() >= 3)
                .findFirst().orElseThrow();
        int beforeBooked = dep.getBookedGuests();

        String payload = """
                {
                  "tourId": %d,
                  "departureId": %d,
                  "adults": 2,
                  "children": 1,
                  "paymentOption": "FULL_PAYMENT",
                  "customerName": "Nguyễn Văn An",
                  "customerPhone": "0912345678",
                  "customerEmail": "user@travelmate.vn",
                  "idempotencyKey": "idem-day-tour-001",
                  "passengers": [
                    {"fullName": "Nguyễn Văn An", "passengerType": "ADULT"},
                    {"fullName": "Trần Thị Bình", "passengerType": "ADULT"},
                    {"fullName": "Bé An", "passengerType": "CHILD"}
                  ]
                }
                """.formatted(dayTour.getId(), dep.getId());

        BigDecimal expectedTourTotal = dep.getAdultPrice().multiply(BigDecimal.valueOf(2))
                .add(dep.getChildPrice());

        mockMvc.perform(post("/api/v1/trip-orders")
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.orderType", is("TOUR_ONLY")))
                .andExpect(jsonPath("$.data.totalAmount", is(expectedTourTotal.intValue())))
                .andExpect(jsonPath("$.data.roomBookings.length()", is(0)))
                .andExpect(jsonPath("$.data.tourBookings[0].passengers.length()", is(3)));

        // Submit trùng với cùng idempotencyKey -> không trừ thêm chỗ
        mockMvc.perform(post("/api/v1/trip-orders")
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated());

        TourDeparture reloadedDep = departureRepository.findById(dep.getId()).orElseThrow();
        assertThat(reloadedDep.getBookedGuests()).isEqualTo(beforeBooked + 3);
    }

    @Test
    @DisplayName("Tour 4N3Đ 2 chặng lưu trú tạo 2 Booking chuẩn & chia sẻ tồn phòng trực tiếp với luồng đặt phòng lẻ")
    void createMultiStopStayTour_createsLinkedBookingsAndSharesInventoryWithRoomBooking() throws Exception {
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        Tour multiTour = tourRepository.findByTourCodeIgnoreCase("TOUR-DLNT-4N3D").orElseThrow();
        TourDeparture dep = departureRepository
                .findByTour_IdOrderByDepartureDateAsc(multiTour.getId())
                .stream()
                .filter(d -> d.getStatus() == TourDepartureStatus.OPEN
                        && d.getDepartureDate() != null
                        && !d.getDepartureDate().isBefore(LocalDate.now())
                        && d.getRemainingSlots() >= 2)
                .findFirst().orElseThrow();

        List<TourStaySegment> segments = segmentRepository.findByTour_IdOrderBySegmentOrderAsc(multiTour.getId());
        assertThat(segments).hasSize(2);
        TourStaySegment segDalat = segments.get(0);
        TourStaySegment segNhaTrang = segments.get(1);

        Accommodation lata = accommodationRepository.findFirstByNameIgnoreCase("LATA Hotel & Apartments").orElseThrow();
        Room lataRoom = roomRepository.findByAccommodationAndApprovalStatus(lata, ApprovalStatus.APPROVED)
                .stream().filter(r -> Boolean.TRUE.equals(r.getAvailableForBooking())).findFirst().orElseThrow();
        // Thiết lập đúng 1 phòng LATA trống cho khoảng ngày chặng 1 (dùng chung công thức total - occupied)
        List<BookingStatus> occStatuses = List.of(
                BookingStatus.PENDING_PAYMENT, BookingStatus.PENDING_ADMIN_APPROVAL,
                BookingStatus.CONFIRMED, BookingStatus.CHECKED_IN);
        int activeLata = bookingRepository.sumActiveQtyForRoom(lataRoom.getId(), occStatuses);
        int occupiedLataInRange = bookingRepository.sumOverlappingQtyForRoom(
                lataRoom.getId(), dep.getDepartureDate(), dep.getDepartureDate().plusDays(2), occStatuses);
        int lataAvailBefore = 1 + occupiedLataInRange - activeLata;
        lataRoom.setAvailableQuantity(lataAvailBefore);
        roomRepository.saveAndFlush(lataRoom);

        Accommodation vinpearl = accommodationRepository.findFirstByNameIgnoreCase("Vinpearl Resort & Spa Nha Trang").orElseThrow();
        Room vinRoom = roomRepository.findByAccommodationAndApprovalStatus(vinpearl, ApprovalStatus.APPROVED)
                .stream().filter(r -> Boolean.TRUE.equals(r.getAvailableForBooking())).findFirst().orElseThrow();
        int vinAvailBefore = vinRoom.getAvailableQuantity();

        // 1. Thiếu lựa chọn phòng cho chặng 2 Nha Trang -> phải bị từ chối 400 Bad Request
        String missingSegmentPayload = """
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
                """.formatted(multiTour.getId(), dep.getId(), segDalat.getId(), lata.getId(), lataRoom.getId());

        mockMvc.perform(post("/api/v1/trip-orders")
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(missingSegmentPayload))
                .andExpect(status().isBadRequest());

        // 2. Chọn đủ 2 chặng Đà Lạt (2 đêm) + Nha Trang (1 đêm) -> 201 Created
        String fullPayload = """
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
                    {"segmentId": %d, "accommodationId": %d, "roomId": %d, "roomQuantity": 1},
                    {"segmentId": %d, "accommodationId": %d, "roomId": %d, "roomQuantity": 1}
                  ]
                }
                """.formatted(
                multiTour.getId(), dep.getId(),
                segDalat.getId(), lata.getId(), lataRoom.getId(),
                segNhaTrang.getId(), vinpearl.getId(), vinRoom.getId()
        );

        mockMvc.perform(post("/api/v1/trip-orders")
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(fullPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.orderType", is("COMBO_TOUR_STAY")))
                .andExpect(jsonPath("$.data.roomBookings.length()", is(2)))
                .andExpect(jsonPath("$.data.roomBookings[0].accommodationName", is("LATA Hotel & Apartments")))
                .andExpect(jsonPath("$.data.roomBookings[0].bookingSource", is("TOUR")))
                .andExpect(jsonPath("$.data.roomBookings[0].checkIn", is(dep.getDepartureDate().toString())))
                .andExpect(jsonPath("$.data.roomBookings[0].checkOut", is(dep.getDepartureDate().plusDays(2).toString())))
                .andExpect(jsonPath("$.data.roomBookings[1].accommodationName", is("Vinpearl Resort & Spa Nha Trang")))
                .andExpect(jsonPath("$.data.roomBookings[1].checkIn", is(dep.getDepartureDate().plusDays(2).toString())))
                .andExpect(jsonPath("$.data.roomBookings[1].checkOut", is(dep.getDepartureDate().plusDays(3).toString())));

        // Tồn phòng thực tế của LATA và Vinpearl giảm đúng 1
        assertThat(roomRepository.findById(lataRoom.getId()).orElseThrow().getAvailableQuantity())
                .isEqualTo(lataAvailBefore - 1);
        assertThat(roomRepository.findById(vinRoom.getId()).orElseThrow().getAvailableQuantity())
                .isEqualTo(vinAvailBefore - 1);

        // 3. Khách khác đặt phòng lẻ LATA đúng khoảng ngày của chặng Đà Lạt -> PHẢI bị 409 CONFLICT (hết phòng!)
        String standaloneRoomBookingPayload = """
                {
                  "roomId": %d,
                  "checkIn": "%s",
                  "checkOut": "%s",
                  "adults": 2,
                  "children": 0,
                  "roomQuantity": 1,
                  "paymentOption": "FULL_PAYMENT",
                  "customerName": "Khách Đặt Lẻ",
                  "customerPhone": "0988888888",
                  "customerEmail": "user@travelmate.vn"
                }
                """.formatted(lataRoom.getId(), dep.getDepartureDate(), dep.getDepartureDate().plusDays(2));

        mockMvc.perform(post("/api/v1/bookings")
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(standaloneRoomBookingPayload))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Tour trong ngày kết hợp đơn phòng sẵn có từ chối khi ngày khởi hành nằm ngoài checkIn-checkOut")
    void dayTourLinkedToExistingBooking_rejectsOutOfRangeDates() throws Exception {
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        Tour dayTour = tourRepository.findByTourCodeIgnoreCase("TOUR-DL-1D-01").orElseThrow();
        TourDeparture dep = departureRepository.findByTour_IdOrderByDepartureDateAsc(dayTour.getId())
                .stream()
                .filter(d -> d.getStatus() == TourDepartureStatus.OPEN
                        && d.getDepartureDate() != null
                        && !d.getDepartureDate().isBefore(LocalDate.now())
                        && d.getRemainingSlots() > 0)
                .findFirst().orElseThrow();

        Accommodation lata = accommodationRepository.findFirstByNameIgnoreCase("LATA Hotel & Apartments").orElseThrow();
        Room room = roomRepository.findByAccommodation(lata).get(0);

        // Booking diễn ra SAU ngày khởi hành tour -> không khớp
        Booking booking = new Booking();
        booking.setBookingCode("BK-MISMATCH-01");
        booking.setUser(customer);
        booking.setAccommodation(lata);
        booking.setRoom(room);
        booking.setCustomerName(customer.getName());
        booking.setCustomerPhone("0912345678");
        booking.setCustomerEmail(customer.getEmail());
        booking.setCheckIn(dep.getDepartureDate().plusDays(5));
        booking.setCheckOut(dep.getDepartureDate().plusDays(7));
        booking.setAdults(2);
        booking.setChildren(0);
        booking.setRoomQuantity(1);
        booking.setTotalAmount(new BigDecimal("1500000"));
        booking.setPaidAmount(new BigDecimal("1500000"));
        booking.setRemainingAmount(BigDecimal.ZERO);
        booking.setPaymentOption(PaymentOption.FULL_PAYMENT);
        booking.setBookingStatus(BookingStatus.CONFIRMED);
        booking.setPaymentStatus(PaymentStatus.APPROVED);
        Booking saved = bookingRepository.save(booking);

        String payload = """
                {
                  "tourId": %d,
                  "departureId": %d,
                  "adults": 2,
                  "children": 0,
                  "paymentOption": "FULL_PAYMENT",
                  "customerName": "Nguyễn Văn An",
                  "customerPhone": "0912345678",
                  "customerEmail": "user@travelmate.vn",
                  "linkedExistingBookingId": %d
                }
                """.formatted(dayTour.getId(), dep.getId(), saved.getId());

        mockMvc.perform(post("/api/v1/trip-orders")
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest());
    }
}
