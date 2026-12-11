package com.travelmate.controller.api.v1;

import com.travelmate.entity.Accommodation;
import com.travelmate.entity.Booking;
import com.travelmate.entity.Room;
import com.travelmate.entity.Tour;
import com.travelmate.entity.TourDeparture;
import com.travelmate.entity.User;
import com.travelmate.entity.enums.BookingStatus;
import com.travelmate.entity.enums.PaymentOption;
import com.travelmate.entity.enums.PaymentStatus;
import com.travelmate.entity.enums.TourDepartureStatus;
import com.travelmate.repository.AccommodationRepository;
import com.travelmate.repository.BookingRepository;
import com.travelmate.repository.RoomRepository;
import com.travelmate.repository.TourDepartureRepository;
import com.travelmate.repository.TourRepository;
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
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Tour & Admin Tour REST API v1 Integration Tests")
class TourApiControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TourRepository tourRepository;

    @Autowired
    private TourDepartureRepository departureRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AccommodationRepository accommodationRepository;

    @Autowired
    private RoomRepository roomRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Test
    @DisplayName("Public GET /api/v1/tours trả danh sách tour mẫu đang ACTIVE không cần đăng nhập")
    void publicSearchTours_returnsSeededTours() throws Exception {
        mockMvc.perform(get("/api/v1/tours"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.length()", greaterThanOrEqualTo(4)))
                .andExpect(jsonPath("$.data[*].tourCode", hasItem("TOUR-DL-1D-01")))
                .andExpect(jsonPath("$.data[*].tourCode", hasItem("TOUR-DLNT-4N3D")));
    }

    @Test
    @DisplayName("Public GET /api/v1/tours/{id} trả chi tiết tour gồm lịch trình từng ngày và nhiều lịch khởi hành")
    void publicTourDetail_returnsItineraryAndDepartures() throws Exception {
        Long tourId = tourRepository.findByTourCodeIgnoreCase("TOUR-DLNT-4N3D")
                .orElseThrow().getId();

        mockMvc.perform(get("/api/v1/tours/{id}", tourId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.tourCode", is("TOUR-DLNT-4N3D")))
                .andExpect(jsonPath("$.data.days", is(4)))
                .andExpect(jsonPath("$.data.nights", is(3)))
                .andExpect(jsonPath("$.data.itineraryDays.length()", is(4)))
                .andExpect(jsonPath("$.data.departures.length()", greaterThanOrEqualTo(2)));
    }

    @Test
    @DisplayName("USER và PARTNER không thể gọi /api/v1/admin/tours (403 Forbidden)")
    void nonAdminCannotMutateTours() throws Exception {
        User normalUser = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        User partnerUser = userRepository.findByEmail("partner@travelmate.vn").orElseThrow();

        mockMvc.perform(get("/api/v1/admin/tours")
                        .with(user(new CustomUserDetails(normalUser))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/admin/tours")
                        .with(user(new CustomUserDetails(partnerUser))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/admin/tours"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("ADMIN tạo Tour mới + nhiều lịch khởi hành + cập nhật trạng thái thành công")
    void adminCreateTourAndManageDepartures_endToEnd() throws Exception {
        User admin = userRepository.findByEmail("admin@travelmate.vn").orElseThrow();
        LocalDate dep1 = LocalDate.now().plusDays(12);
        LocalDate dep2 = LocalDate.now().plusDays(20);

        String createPayload = """
                {
                  "tourCode": "TOUR-DNHA-3N2D-TEST",
                  "name": "Tour Đà Nẵng - Hội An 3N2Đ (Test)",
                  "tourType": "MULTI_DAY_STAY",
                  "departureLocation": "Hà Nội",
                  "destinationSummary": "Đà Nẵng - Hội An",
                  "destinationsText": "Đà Nẵng, Hội An",
                  "shortDescription": "Khám phá Bà Nà Hills & phố cổ Hội An",
                  "days": 3,
                  "nights": 2,
                  "requiresAccommodation": true,
                  "transportMode": "Xe du lịch",
                  "organizerName": "TravelMate Experience",
                  "baseAdultPrice": 2800000,
                  "baseChildPrice": 1900000,
                  "defaultMaxGuests": 20,
                  "freeCancelHoursBefore": 72,
                  "itineraryDays": [
                    {"dayNumber": 1, "title": "Ngày 1: Đến Đà Nẵng", "destinationCity": "Đà Nẵng", "stayCity": "Đà Nẵng"},
                    {"dayNumber": 2, "title": "Ngày 2: Hội An Phố Cổ", "destinationCity": "Hội An", "stayCity": "Hội An"},
                    {"dayNumber": 3, "title": "Ngày 3: Trở về Hà Nội", "destinationCity": "Đà Nẵng"}
                  ],
                  "departures": [
                    {
                      "departureDate": "%s",
                      "departureTime": "08:00",
                      "meetingPoint": "Sân bay Đà Nẵng",
                      "adultPrice": 2850000,
                      "childPrice": 1950000,
                      "maxCapacity": 15
                    }
                  ]
                }
                """.formatted(dep1);

        MvcResult createdResult = mockMvc.perform(post("/api/v1/admin/tours")
                        .with(user(new CustomUserDetails(admin)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.tourCode", is("TOUR-DNHA-3N2D-TEST")))
                .andExpect(jsonPath("$.data.itineraryDays.length()", is(3)))
                .andExpect(jsonPath("$.data.departures.length()", is(1)))
                .andReturn();

        Long createdTourId = tourRepository.findByTourCodeIgnoreCase("TOUR-DNHA-3N2D-TEST")
                .orElseThrow().getId();

        String addDepPayload = """
                {
                  "departureDate": "%s",
                  "departureTime": "09:00",
                  "meetingPoint": "Trung tâm Đà Nẵng",
                  "adultPrice": 3100000,
                  "childPrice": 2100000,
                  "maxCapacity": 22
                }
                """.formatted(dep2);

        mockMvc.perform(post("/api/v1/admin/tours/{tourId}/departures", createdTourId)
                        .with(user(new CustomUserDetails(admin)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addDepPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.maxCapacity", is(22)))
                .andExpect(jsonPath("$.data.adultPrice", is(3100000)));

        mockMvc.perform(patch("/api/v1/admin/tours/{id}/status", createdTourId)
                        .with(user(new CustomUserDetails(admin)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status", is("INACTIVE")));

        // Public API must hide INACTIVE tour
        mockMvc.perform(get("/api/v1/tours/{id}", createdTourId))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Liên kết 2 chiều: Tour 4N3Đ trả 2 chặng lưu trú thực tế & Khách sạn trả Tour gợi ý")
    void bilateralLinks_tourToAccommodationsAndAccommodationToTours() throws Exception {
        Long multiStopTourId = tourRepository.findByTourCodeIgnoreCase("TOUR-DLNT-4N3D")
                .orElseThrow().getId();

        // Tour -> 2 chặng lưu trú thực tế (Đà Lạt 2 đêm, Nha Trang 1 đêm)
        mockMvc.perform(get("/api/v1/tours/{id}/linked-accommodations", multiStopTourId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.segments.length()", is(2)))
                .andExpect(jsonPath("$.data.segments[0].segment.destinationCity", is("Đà Lạt")))
                .andExpect(jsonPath("$.data.segments[0].segment.nights", is(2)))
                .andExpect(jsonPath("$.data.segments[0].accommodations[*].accommodationName",
                        hasItem("LATA Hotel & Apartments")))
                .andExpect(jsonPath("$.data.segments[1].segment.destinationCity", is("Nha Trang")))
                .andExpect(jsonPath("$.data.segments[1].segment.nights", is(1)))
                .andExpect(jsonPath("$.data.segments[1].accommodations[*].accommodationName",
                        hasItem("Vinpearl Resort & Spa Nha Trang")));

        // Accommodation -> Tour gợi ý
        Accommodation lata = accommodationRepository.findFirstByNameIgnoreCase("LATA Hotel & Apartments")
                .orElseThrow();
        mockMvc.perform(get("/api/v1/accommodations/{id}/recommended-tours", lata.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data[*].tourCode", hasItem("TOUR-DL-3N2D")))
                .andExpect(jsonPath("$.data[*].tourCode", hasItem("TOUR-DLNT-4N3D")));
    }

    @Test
    @DisplayName("Admin không được liên kết cơ sở PENDING với Tour & Booking sẵn có gợi ý được Tour trong ngày phù hợp")
    void adminCannotLinkPendingHotel_andConfirmedBookingSuggestsMatchingDayTours() throws Exception {
        User admin = userRepository.findByEmail("admin@travelmate.vn").orElseThrow();
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        Long tourId = tourRepository.findByTourCodeIgnoreCase("TOUR-DL-3N2D").orElseThrow().getId();
        Accommodation pendingAcc = accommodationRepository.findFirstByNameIgnoreCase("Da Lat Mountain Boutique Hotel")
                .orElseThrow();

        String badLinkPayload = """
                {
                  "accommodationId": %d,
                  "packageRole": "STANDARD"
                }
                """.formatted(pendingAcc.getId());

        mockMvc.perform(post("/api/v1/admin/tours/{tourId}/linked-accommodations", tourId)
                        .with(user(new CustomUserDetails(admin)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badLinkPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)));

        // Tạo 1 Booking CONFIRMED tại Đà Lạt trùng ngày với lịch khởi hành Tour trong ngày TOUR-DL-1D-01
        Accommodation lata = accommodationRepository.findFirstByNameIgnoreCase("LATA Hotel & Apartments")
                .orElseThrow();
        Room room = roomRepository.findByAccommodation(lata).get(0);
        Tour dayTour = tourRepository.findByTourCodeIgnoreCase("TOUR-DL-1D-01").orElseThrow();
        TourDeparture upcomingDep = departureRepository.findByTour_IdOrderByDepartureDateAsc(dayTour.getId())
                .stream()
                .filter(d -> d.getStatus() == TourDepartureStatus.OPEN
                        && d.getDepartureDate() != null
                        && !d.getDepartureDate().isBefore(LocalDate.now())
                        && d.getRemainingSlots() > 0)
                .findFirst().orElseThrow();
        LocalDate depDay = upcomingDep.getDepartureDate();

        Booking booking = new Booking();
        booking.setBookingCode("BK-SUGGEST-01");
        booking.setUser(customer);
        booking.setAccommodation(lata);
        booking.setRoom(room);
        booking.setCustomerName(customer.getName());
        booking.setCustomerPhone("0912345678");
        booking.setCustomerEmail(customer.getEmail());
        booking.setCheckIn(depDay.minusDays(1));
        booking.setCheckOut(depDay.plusDays(2));
        booking.setAdults(2);
        booking.setChildren(0);
        booking.setRoomQuantity(1);
        booking.setTotalAmount(new BigDecimal("1950000"));
        booking.setPaidAmount(new BigDecimal("1950000"));
        booking.setRemainingAmount(BigDecimal.ZERO);
        booking.setPaymentOption(PaymentOption.FULL_PAYMENT);
        booking.setBookingStatus(BookingStatus.CONFIRMED);
        booking.setPaymentStatus(PaymentStatus.APPROVED);
        Booking savedBooking = bookingRepository.save(booking);

        mockMvc.perform(get("/api/v1/bookings/{id}/suggested-day-tours", savedBooking.getId())
                        .with(user(new CustomUserDetails(customer))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.suggestedTours[*].tourCode", hasItem("TOUR-DL-1D-01")));
    }
}
