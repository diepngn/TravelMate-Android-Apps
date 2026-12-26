package com.travelmate.controller.api.v1;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.travelmate.dto.EcosystemRevenueSummaryDto;
import com.travelmate.entity.*;
import com.travelmate.entity.enums.*;
import com.travelmate.repository.*;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Cross-Platform Child Pricing Engine E2E Integration Tests")
class CrossPlatformChildPricingIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private AccommodationRepository accommodationRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private RoomChildAgeRuleRepository roomChildAgeRuleRepository;
    @Autowired private TourRepository tourRepository;
    @Autowired private TourDepartureRepository departureRepository;
    @Autowired private TourStaySegmentRepository segmentRepository;
    @Autowired private TourAccommodationLinkRepository linkRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private TripOrderRepository tripOrderRepository;
    @Autowired private RevenueService revenueService;
    @Autowired private TripBookingService tripBookingService;

    @Test
    @DisplayName("E2E Booking: Quote API -> Tamper 409 Guard -> Create Snapshot -> Historical Immutability & Partner Policy Update")
    void bookingQuoteGuardSnapshotAndPartnerPolicySync() throws Exception {
        String tag = String.valueOf(System.nanoTime() % 1000000);
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        User partner = userRepository.findByEmail("partner@travelmate.vn").orElseThrow();

        Accommodation acc = new Accommodation();
        acc.setName("Hotel Policy " + tag);
        acc.setAddress("100 Tran Phu");
        acc.setCity("Đà Lạt");
        acc.setPropertyType(PropertyType.HOTEL);
        acc.setApprovalStatus(ApprovalStatus.APPROVED);
        acc.setOwner(partner);
        acc = accommodationRepository.save(acc);

        Room room = new Room();
        room.setRoomCode("RP" + tag);
        room.setRoomName("Deluxe Suite " + tag);
        room.setBedType("King");
        room.setCapacity(2);
        room.setPricePerNight(new BigDecimal("1000000"));
        room.setAvailableQuantity(5);
        room.setAvailableForBooking(true);
        room.setApprovalStatus(ApprovalStatus.APPROVED);
        room.setRoomCategory(RoomCategory.DELUXE);
        room.setAccommodation(acc);
        room.setChildPolicyConfigured(false);
        room = roomRepository.save(room);

        // 1. Legacy unconfigured room flags policyNeedsSetup=true & does NOT treat child as free
        LocalDate ci = LocalDate.now().plusDays(15);
        LocalDate co = ci.plusDays(2);
        String quoteBody = """
                {
                  "roomId": %d,
                  "checkIn": "%s",
                  "checkOut": "%s",
                  "adults": 1,
                  "children": 1,
                  "childrenAges": [4],
                  "roomQuantity": 1,
                  "extraBedCount": 0,
                  "paymentOption": "FULL_PAYMENT"
                }
                """.formatted(room.getId(), ci, co);
        mockMvc.perform(post("/api/v1/bookings/quote")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(quoteBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookable").value(true))
                .andExpect(jsonPath("$.data.policyNeedsSetup").value(true))
                .andExpect(jsonPath("$.data.freeChildrenCount").value(0));

        // 2. Partner configures tiered child policy via REST API
        String partnerPolicyJson = """
                {
                  "includedAdults": 2,
                  "includedChildren": 0,
                  "maxAdults": 3,
                  "maxChildren": 2,
                  "maxOccupancy": 4,
                  "extraAdultFee": 250000,
                  "maxFreeChildren": 1,
                  "freeChildMaxAge": 6,
                  "adultAgeThreshold": 12,
                  "childPolicyMode": "FIXED_AMOUNT",
                  "childFeeValue": 150000,
                  "extraBedAvailable": true,
                  "extraBedFee": 300000,
                  "childPolicyConfigured": true,
                  "ageRules": [
                    {"minAgeInclusive": 0, "maxAgeExclusive": 6, "pricingType": "FREE", "feeValue": 0, "chargeUnit": "PER_NIGHT", "beddingCondition": "SHARED_BED", "countsTowardFreeQuota": true},
                    {"minAgeInclusive": 6, "maxAgeExclusive": 12, "pricingType": "FIXED_AMOUNT", "feeValue": 150000, "chargeUnit": "PER_NIGHT", "beddingCondition": "ANY", "countsTowardFreeQuota": false}
                  ]
                }
                """;
        mockMvc.perform(put("/api/v1/partner/rooms/" + room.getId() + "/child-policy")
                        .with(user(new CustomUserDetails(partner)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(partnerPolicyJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.childPolicy.childPolicyConfigured").value(true));

        // 3. Re-quote with 2 adults + 2 children [4, 8] + 1 extra bed over 2 nights
        // Base=2,000,000; age 4 free=0; age 8 surcharge=150k*2=300,000; extraBed=300k*2=600,000 -> total=2,900,000
        String quoteConfigured = """
                {
                  "roomId": %d,
                  "checkIn": "%s",
                  "checkOut": "%s",
                  "adults": 2,
                  "children": 2,
                  "childrenAges": [4, 8],
                  "roomQuantity": 1,
                  "extraBedCount": 1,
                  "paymentOption": "DEPOSIT_30"
                }
                """.formatted(room.getId(), ci, co);
        MvcResult quoteResult = mockMvc.perform(post("/api/v1/bookings/quote")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(quoteConfigured))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookable").value(true))
                .andExpect(jsonPath("$.data.freeChildrenCount").value(1))
                .andExpect(jsonPath("$.data.chargedChildrenCount").value(1))
                .andExpect(jsonPath("$.data.childSurchargeSubtotal").value(300000))
                .andExpect(jsonPath("$.data.extraBedFeeSubtotal").value(600000))
                .andExpect(jsonPath("$.data.totalAmount").value(2900000))
                .andExpect(jsonPath("$.data.paidAmount").value(870000))
                .andReturn();
        JsonNode qJson = objectMapper.readTree(quoteResult.getResponse().getContentAsString()).path("data");
        String sig = qJson.get("quoteSignature").asText();

        // 4. Reject tampered expectedTotalAmount with 409 Conflict
        String tamperedBooking = """
                {
                  "roomId": %d,
                  "checkIn": "%s",
                  "checkOut": "%s",
                  "adults": 2,
                  "children": 2,
                  "childrenAges": [4, 8],
                  "roomQuantity": 1,
                  "extraBedCount": 1,
                  "paymentOption": "DEPOSIT_30",
                  "customerName": "Nguyen Test",
                  "customerPhone": "0901234567",
                  "customerEmail": "user@travelmate.vn",
                  "expectedTotalAmount": 2000000,
                  "quoteSignature": "%s"
                }
                """.formatted(room.getId(), ci, co, sig);
        mockMvc.perform(post("/api/v1/bookings")
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(tamperedBooking))
                .andExpect(status().isConflict());

        // 5. Submit valid booking -> persists full immutable snapshots
        String validBooking = tamperedBooking
                .replace("2000000", "2900000");
        MvcResult createdRes = mockMvc.perform(post("/api/v1/bookings")
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBooking))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.booking.totalAmount").value(2900000))
                .andExpect(jsonPath("$.data.booking.childSurchargeSnapshot").value(300000))
                .andExpect(jsonPath("$.data.booking.extraBedFeeSnapshot").value(600000))
                .andReturn();
        Long bookingId = objectMapper.readTree(createdRes.getResponse().getContentAsString())
                .path("data").path("booking").get("id").asLong();

        // 6. Modify accommodation & room names + double price AFTER booking -> historical snapshot untouched!
        acc.setName("Renamed Hotel " + tag);
        accommodationRepository.save(acc);
        room.setRoomName("Renamed Suite " + tag);
        room.setPricePerNight(new BigDecimal("9900000"));
        roomRepository.save(room);

        Booking savedBooking = bookingRepository.findById(bookingId).orElseThrow();
        assertThat(savedBooking.getAccommodationNameSnapshot()).isEqualTo("Hotel Policy " + tag);
        assertThat(savedBooking.getRoomNameSnapshot()).isEqualTo("Deluxe Suite " + tag);
        assertThat(savedBooking.getTotalAmount()).isEqualByComparingTo("2900000");

        // 7. Partner Direct Booking negative children guard -> 400 Bad Request
        String badDirect = """
                {
                  "roomId": %d,
                  "checkIn": "%s",
                  "checkOut": "%s",
                  "adults": 1,
                  "children": -1,
                  "roomQuantity": 1,
                  "customerName": "Walk In",
                  "customerPhone": "0909998887"
                }
                """.formatted(room.getId(), ci.plusDays(5), co.plusDays(5));
        mockMvc.perform(post("/api/v1/partner/direct-booking")
                        .with(user(new CustomUserDetails(partner)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badDirect))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("E2E Combo: Tour & Hotel classify ages independently + stayIncluded non-double charge + Departure null inherit vs 0 free + Conservation")
    void comboDualAgeClassificationAndIncludedStayAndRevenueConservation() throws Exception {
        String tag = String.valueOf(System.nanoTime() % 1000000);
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        User partner = userRepository.findByEmail("partner@travelmate.vn").orElseThrow();

        Accommodation acc = new Accommodation();
        acc.setName("Combo Hotel " + tag);
        acc.setAddress("12 Ho Xuan Huong");
        acc.setCity("Đà Lạt");
        acc.setPropertyType(PropertyType.HOTEL);
        acc.setApprovalStatus(ApprovalStatus.APPROVED);
        acc.setOwner(partner);
        acc = accommodationRepository.save(acc);

        Room room = new Room();
        room.setRoomCode("RC" + tag);
        room.setRoomName("Combo King " + tag);
        room.setBedType("King");
        room.setCapacity(2);
        room.setPricePerNight(new BigDecimal("1000000"));
        room.setAvailableQuantity(6);
        room.setAvailableForBooking(true);
        room.setApprovalStatus(ApprovalStatus.APPROVED);
        room.setRoomCategory(RoomCategory.DELUXE);
        room.setAccommodation(acc);
        room.setIncludedAdults(2);
        room.setMaxAdults(3);
        room.setMaxChildren(3);
        room.setMaxOccupancy(5);
        room.setFreeChildMaxAge(6);
        room.setMaxFreeChildren(1);
        room.setAdultAgeThreshold(12);
        room.setExtraAdultFee(new BigDecimal("300000"));
        room.setChildPolicyMode(ChildPricingType.FIXED_AMOUNT);
        room.setChildFeeValue(new BigDecimal("180000"));
        room.setChildPolicyConfigured(true);
        room = roomRepository.save(room);

        RoomChildAgeRule freeU6 = new RoomChildAgeRule();
        freeU6.setRoom(room);
        freeU6.setMinAgeInclusive(0);
        freeU6.setMaxAgeExclusive(6);
        freeU6.setPricingType(ChildPricingType.FREE);
        freeU6.setFeeValue(BigDecimal.ZERO);
        freeU6.setChargeUnit("PER_NIGHT");
        freeU6.setBeddingCondition("SHARED_BED");
        freeU6.setCountsTowardFreeQuota(true);

        RoomChildAgeRule paid6to12 = new RoomChildAgeRule();
        paid6to12.setRoom(room);
        paid6to12.setMinAgeInclusive(6);
        paid6to12.setMaxAgeExclusive(12);
        paid6to12.setPricingType(ChildPricingType.FIXED_AMOUNT);
        paid6to12.setFeeValue(new BigDecimal("180000"));
        paid6to12.setChargeUnit("PER_NIGHT");
        paid6to12.setBeddingCondition("ANY");
        paid6to12.setCountsTowardFreeQuota(false);
        roomChildAgeRuleRepository.saveAll(List.of(freeU6, paid6to12));

        // Tour policy: <5 FREE (infantMaxAge=5, childMinAge=5, adultMinAge=12, infantConsumesSlot=false)
        // Base Adult=2,000,000; Child=70% (1,400,000); Infant=0
        Tour tour = new Tour();
        tour.setTourCode("TOUR-CP-" + tag);
        tour.setName("Combo Child Policy " + tag);
        tour.setSlug(("tour-cp-" + tag).toLowerCase(Locale.ROOT));
        tour.setTourType(TourType.COMBO_TOUR_STAY);
        tour.setDepartureLocation("TP. Hồ Chí Minh");
        tour.setDestinationSummary("Đà Lạt");
        tour.setDurationLabel("3 ngày 2 đêm");
        tour.setDays(3);
        tour.setNights(2);
        tour.setRequiresAccommodation(true);
        tour.setChildPolicyConfigured(true);
        tour.setBaseAdultPrice(new BigDecimal("2000000"));
        tour.setChildPricingType(ChildPricingType.PERCENTAGE);
        tour.setChildPricePercentage(new BigDecimal("70"));
        tour.setBaseChildPrice(new BigDecimal("1400000"));
        tour.setBaseInfantPrice(BigDecimal.ZERO);
        tour.setInfantMaxAge(5);
        tour.setChildMinAge(5);
        tour.setAdultMinAge(12);
        tour.setInfantConsumesSlot(false);
        tour.setChildConsumesSlot(true);
        tour.setDefaultMaxGuests(10);
        tour.setStatus(TourStatus.ACTIVE);
        tour = tourRepository.save(tour);

        LocalDate depDate = LocalDate.now().plusDays(20);
        TourDeparture dep = new TourDeparture();
        dep.setTour(tour);
        dep.setDepartureCode("DEP-CP-" + tag);
        dep.setDepartureDate(depDate);
        dep.setReturnDate(depDate.plusDays(2));
        dep.setAdultPrice(tour.getBaseAdultPrice());
        dep.setChildPrice(tour.getBaseChildPrice());
        dep.setMaxCapacity(10);
        dep.setBookedGuests(0);
        dep.setStatus(TourDepartureStatus.OPEN);
        dep = departureRepository.save(dep);

        TourStaySegment seg = new TourStaySegment();
        seg.setTour(tour);
        seg.setSegmentOrder(1);
        seg.setTitle("Chặng Đà Lạt (2 đêm)");
        seg.setDestinationCity("Đà Lạt");
        seg.setCheckInOffsetDays(0);
        seg.setNights(2);
        seg.setRequiredStay(true);
        seg.setStayIncludedInTourPrice(false);
        seg = segmentRepository.save(seg);

        TourAccommodationLink link = new TourAccommodationLink();
        link.setTour(tour);
        link.setSegment(seg);
        link.setAccommodation(acc);
        link.setDefaultRoom(room);
        link.setActive(true);
        linkRepository.save(link);

        // Customer travels with 2 adults + 2 children ages [5, 11]:
        // On Tour: 5 >= childMinAge(5) -> CHILD (1,400,000); 11 -> CHILD (1,400,000) => Tour = 6,800,000!
        // On Hotel: 5 < freeChildMaxAge(6) -> FREE (0); 11 -> CHILD 180k * 2 nights = 360,000; room base = 2,000,000 => Stay = 2,360,000!
        // Combined Total = 9,160,000! (Independent dual classification verified!)
        String quoteReq = """
                {
                  "tourId": %d,
                  "departureId": %d,
                  "adults": 2,
                  "children": 2,
                  "childrenAges": [5, 11],
                  "paymentOption": "FULL_PAYMENT",
                  "staySelections": [
                    {"segmentId": %d, "accommodationId": %d, "roomId": %d, "roomQuantity": 1, "extraBedCount": 0}
                  ]
                }
                """.formatted(tour.getId(), dep.getId(), seg.getId(), acc.getId(), room.getId());

        MvcResult qRes = mockMvc.perform(post("/api/v1/trip-orders/quote")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(quoteReq))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.effectiveAdults").value(2))
                .andExpect(jsonPath("$.data.effectiveChildren").value(2))
                .andExpect(jsonPath("$.data.effectiveInfants").value(0))
                .andExpect(jsonPath("$.data.tourSubtotal").value(6800000))
                .andExpect(jsonPath("$.data.accommodationSubtotal").value(2360000))
                .andExpect(jsonPath("$.data.totalAmount").value(9160000))
                .andExpect(jsonPath("$.data.staySegments[0].childSurchargeSubtotal").value(360000))
                .andExpect(jsonPath("$.data.staySegments[0].childBreakdowns[0].ageGroup").value("FREE_CHILD"))
                .andExpect(jsonPath("$.data.staySegments[0].childBreakdowns[1].ageGroup").value("CHARGED_CHILD"))
                .andExpect(jsonPath("$.data.tourChildBreakdowns[0].ageGroup").value("CHILD"))
                .andReturn();

        JsonNode quoteNode = objectMapper.readTree(qRes.getResponse().getContentAsString()).path("data");
        String sig = quoteNode.get("quoteSignature").asText();

        EcosystemRevenueSummaryDto revBefore = revenueService.calculateEcosystemRevenueSummary();

        String createReq = """
                {
                  "tourId": %d,
                  "departureId": %d,
                  "adults": 2,
                  "children": 2,
                  "childrenAges": [5, 11],
                  "paymentOption": "FULL_PAYMENT",
                  "customerName": "Nguyen Test",
                  "customerPhone": "0901234567",
                  "customerEmail": "user@travelmate.vn",
                  "expectedTotalAmount": 9160000,
                  "quoteSignature": "%s",
                  "staySelections": [
                    {"segmentId": %d, "accommodationId": %d, "roomId": %d, "roomQuantity": 1, "extraBedCount": 0}
                  ],
                  "passengers": [
                    {"fullName": "A1", "passengerType": "ADULT"},
                    {"fullName": "A2", "passengerType": "ADULT"},
                    {"fullName": "C1", "passengerType": "CHILD", "dateOfBirth": "%s"},
                    {"fullName": "C2", "passengerType": "CHILD", "dateOfBirth": "%s"}
                  ]
                }
                """.formatted(tour.getId(), dep.getId(), sig, seg.getId(), acc.getId(), room.getId(),
                depDate.minusYears(5), depDate.minusYears(11));

        MvcResult createdOrderRes = mockMvc.perform(post("/api/v1/trip-orders")
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createReq))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.totalAmount").value(9160000))
                .andReturn();
        Long orderId = objectMapper.readTree(createdOrderRes.getResponse().getContentAsString()).path("data").get("id").asLong();

        // Check slot consumption (4 slots = 2 adults + 2 children)
        assertThat(tripOrderRepository.findById(orderId)).isPresent();
        TourDeparture afterOrderDep = departureRepository.findById(dep.getId()).orElseThrow();
        assertThat(afterOrderDep.getBookedGuests()).isEqualTo(4);

        // Now mark stayIncludedInTourPrice=true on a new quote with 1 child age 1 (merged into unified Child <16 group!) and 1 child age 16 (promoted to Adult >=16!)
        seg.setStayIncludedInTourPrice(true);
        segmentRepository.save(seg);

        tour.setAdultMinAge(16);
        tour.setInfantMaxAge(0);
        tour.setChildMinAge(0);
        tourRepository.save(tour);

        String includedQuoteReq = """
                {
                  "tourId": %d,
                  "departureId": %d,
                  "adults": 2,
                  "children": 2,
                  "childrenAges": [1, 16],
                  "paymentOption": "FULL_PAYMENT",
                  "staySelections": [
                    {"segmentId": %d, "accommodationId": %d, "roomId": %d, "roomQuantity": 1, "extraBedCount": 0}
                  ]
                }
                """.formatted(tour.getId(), dep.getId(), seg.getId(), acc.getId(), room.getId());

        mockMvc.perform(post("/api/v1/trip-orders/quote")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(includedQuoteReq))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.effectiveAdults").value(3))
                .andExpect(jsonPath("$.data.promotedToAdultCount").value(1))
                .andExpect(jsonPath("$.data.effectiveChildren").value(1))
                .andExpect(jsonPath("$.data.effectiveInfants").value(0))
                .andExpect(jsonPath("$.data.tourSubtotal").value(7400000))
                .andExpect(jsonPath("$.data.accommodationSubtotal").value(0)) // Included stay NOT double-charged
                .andExpect(jsonPath("$.data.totalAmount").value(7400000));

        // Cancel first order -> slots restored cleanly
        tripBookingService.cancelTripOrderByAdmin(orderId, "Test restore", true);
        TourDeparture afterCancelDep = departureRepository.findById(dep.getId()).orElseThrow();
        assertThat(afterCancelDep.getBookedGuests()).isZero();

        EcosystemRevenueSummaryDto revAfter = revenueService.calculateEcosystemRevenueSummary();
        assertThat(revAfter.getTourNetRevenue()).isGreaterThanOrEqualTo(revBefore.getTourNetRevenue());
    }
}
