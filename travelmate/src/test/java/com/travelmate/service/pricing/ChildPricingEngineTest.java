package com.travelmate.service.pricing;

import com.travelmate.entity.Accommodation;
import com.travelmate.entity.Room;
import com.travelmate.entity.RoomChildAgeRule;
import com.travelmate.entity.Tour;
import com.travelmate.entity.TourDeparture;
import com.travelmate.entity.enums.ApprovalStatus;
import com.travelmate.entity.enums.ChildPricingType;
import com.travelmate.entity.enums.PropertyType;
import com.travelmate.entity.enums.TourDepartureStatus;
import com.travelmate.entity.enums.TourStatus;
import com.travelmate.entity.enums.TourType;
import com.travelmate.service.pricing.AccommodationPricingService.AccommodationPriceResult;
import com.travelmate.service.pricing.GuestAgeClassifier.RoomClassificationResult;
import com.travelmate.service.pricing.GuestAgeClassifier.TourClassificationResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ChildPricingEngine — Chính sách giá trẻ em phòng lưu trú & Tour")
class ChildPricingEngineTest {

    private GuestAgeClassifier classifier;
    private AccommodationPricingService accommodationPricingService;
    private TourPricingService tourPricingService;

    @BeforeEach
    void setUp() {
        classifier = new GuestAgeClassifier();
        accommodationPricingService = new AccommodationPricingService(classifier);
        tourPricingService = new TourPricingService(classifier);
    }

    @Test
    @DisplayName("TC01: Phòng chưa cấu hình chính sách trẻ em không tự động miễn phí trẻ em")
    void unconfiguredRoom_flagsNeedsSetupAndDoesNotGiveFreeChild() {
        Room legacy = buildRoom(2, new BigDecimal("1000000"), false);
        RoomClassificationResult res = classifier.classifyForRoom(
                legacy, List.of(), 2, 1, 1, List.of(4), 1, 0, null, legacy.getPricePerNight()
        );

        assertThat(res.valid()).isTrue();
        assertThat(res.policyNeedsSetup()).isTrue();
        assertThat(res.freeChildren()).isZero();
    }

    @Test
    @DisplayName("TC02: Phòng miễn phí tối đa 1 trẻ <6 tuổi, trẻ thứ 2 vượt hạn mức bị tính phụ thu")
    void roomFreeQuota_firstChildFreeSecondChildChargedOverflow() {
        Room room = buildRoom(2, new BigDecimal("1000000"), true);
        room.setIncludedAdults(2);
        room.setMaxAdults(2);
        room.setMaxChildren(2);
        room.setMaxOccupancy(4);
        room.setFreeChildMaxAge(6);
        room.setMaxFreeChildren(1);
        room.setAdultAgeThreshold(12);
        room.setChildPolicyMode(ChildPricingType.FIXED_AMOUNT);
        room.setChildFeeValue(new BigDecimal("150000"));

        List<RoomChildAgeRule> rules = List.of(
                rule(room, 0, 6, ChildPricingType.FREE, BigDecimal.ZERO, "PER_NIGHT", true),
                rule(room, 6, 12, ChildPricingType.FIXED_AMOUNT, new BigDecimal("150000"), "PER_NIGHT", false)
        );
        room.setChildAgeRules(rules);

        AccommodationPriceResult quote = accommodationPricingService.evaluateStay(
                room, LocalDate.now().plusDays(10), LocalDate.now().plusDays(12),
                2, 2, List.of(3, 5), 1, 0, null, null, false
        );

        assertThat(quote.bookable()).isTrue();
        assertThat(quote.nights()).isEqualTo(2);
        assertThat(quote.freeChildrenCount()).isEqualTo(1);
        assertThat(quote.chargedChildrenCount()).isEqualTo(1);
        assertThat(quote.roomBaseSubtotal()).isEqualByComparingTo("2000000");
        assertThat(quote.childSurchargeSubtotal()).isEqualByComparingTo("300000"); // 150k * 2 nights
        assertThat(quote.customerSubtotalBeforeDiscount()).isEqualByComparingTo("2300000");
    }

    @Test
    @DisplayName("TC03: Trẻ từ 12 tuổi trở lên tự động quy đổi thành Người lớn và chịu extraAdultFee nếu vượt chuẩn")
    void childAtAdultThreshold_promotedToAdultAndChargesExtraAdultFee() {
        Room room = buildRoom(2, new BigDecimal("1200000"), true);
        room.setIncludedAdults(2);
        room.setMaxAdults(3);
        room.setMaxChildren(2);
        room.setMaxOccupancy(4);
        room.setFreeChildMaxAge(6);
        room.setMaxFreeChildren(1);
        room.setAdultAgeThreshold(12);
        room.setExtraAdultFee(new BigDecimal("300000"));
        room.setChildPolicyMode(ChildPricingType.FIXED_AMOUNT);
        room.setChildFeeValue(new BigDecimal("150000"));
        room.setChildAgeRules(List.of(
                rule(room, 0, 6, ChildPricingType.FREE, BigDecimal.ZERO, "PER_NIGHT", true),
                rule(room, 6, 12, ChildPricingType.FIXED_AMOUNT, new BigDecimal("150000"), "PER_NIGHT", false)
        ));

        AccommodationPriceResult quote = accommodationPricingService.evaluateStay(
                room, LocalDate.now().plusDays(5), LocalDate.now().plusDays(7),
                2, 1, List.of(12), 1, 0, null, null, false
        );

        assertThat(quote.bookable()).isTrue();
        assertThat(quote.effectiveAdults()).isEqualTo(3);
        assertThat(quote.promotedFromChildrenCount()).isEqualTo(1);
        assertThat(quote.extraAdultCount()).isEqualTo(1);
        assertThat(quote.extraAdultFeeSubtotal()).isEqualByComparingTo("600000"); // 300k * 2 nights
        assertThat(quote.childSurchargeSubtotal()).isEqualByComparingTo("0");
        assertThat(quote.customerSubtotalBeforeDiscount()).isEqualByComparingTo("3000000");
    }

    @Test
    @DisplayName("TC04: Hỗ trợ đủ PERCENTAGE, PER_STAY, ADULT_RATE, NOT_ALLOWED và extraBedFee")
    void roomAgeRules_percentagePerStayAdultRateNotAllowedAndExtraBed() {
        Room room = buildRoom(2, new BigDecimal("1000000"), true);
        room.setIncludedAdults(2);
        room.setMaxAdults(3);
        room.setMaxChildren(3);
        room.setMaxOccupancy(5);
        room.setAdultAgeThreshold(12);
        room.setExtraAdultFee(new BigDecimal("250000"));
        room.setExtraBedAvailable(true);
        room.setExtraBedFee(new BigDecimal("400000"));
        room.setChildAgeRules(List.of(
                rule(room, 0, 5, ChildPricingType.PERCENTAGE, new BigDecimal("10"), "PER_NIGHT", false),
                rule(room, 5, 10, ChildPricingType.FIXED_AMOUNT, new BigDecimal("200000"), "PER_STAY", false),
                rule(room, 10, 12, ChildPricingType.ADULT_RATE, BigDecimal.ZERO, "PER_NIGHT", false)
        ));

        AccommodationPriceResult quote = accommodationPricingService.evaluateStay(
                room, LocalDate.now().plusDays(5), LocalDate.now().plusDays(8),
                2, 3, List.of(3, 8, 11), 1, 1, null, null, false
        );

        assertThat(quote.bookable()).isTrue();
        assertThat(quote.nights()).isEqualTo(3);
        // age 3 -> 10% of 1,000,000 * 3 nights = 300,000
        // age 8 -> 200,000 PER_STAY = 200,000
        // => childSurchargeSubtotal = 500,000
        // age 11 -> ADULT_RATE => counted as adult/extra-adult: extraAdultFee 250,000 * 3 nights = 750,000
        // extraBed = 400,000 * 3 nights = 1,200,000
        // Total = 3,000,000 + 500,000 + 750,000 + 1,200,000 = 5,450,000
        assertThat(quote.childSurchargeSubtotal()).isEqualByComparingTo("500000");
        assertThat(quote.extraAdultFeeSubtotal()).isEqualByComparingTo("750000");
        assertThat(quote.extraBedFeeSubtotal()).isEqualByComparingTo("1200000");
        assertThat(quote.customerSubtotalBeforeDiscount()).isEqualByComparingTo("5450000");

        Room strictRoom = buildRoom(2, new BigDecimal("1000000"), true);
        strictRoom.setMaxOccupancy(3);
        strictRoom.setMaxChildren(1);
        strictRoom.setChildAgeRules(List.of(
                rule(strictRoom, 0, 6, ChildPricingType.NOT_ALLOWED, BigDecimal.ZERO, "PER_NIGHT", false)
        ));
        AccommodationPriceResult blocked = accommodationPricingService.evaluateStay(
                strictRoom, LocalDate.now().plusDays(5), LocalDate.now().plusDays(6),
                2, 1, List.of(4), 1, 0, null, null, false
        );
        assertThat(blocked.bookable()).isFalse();
        assertThat(blocked.rejectionReason()).contains("không tiếp nhận trẻ");
    }

    @Test
    @DisplayName("TC05: PricingPolicyValidator chặn khoảng tuổi chồng lấn, âm trẻ em và ngưỡng tuổi sai")
    void validator_rejectsOverlapsNegativeCountsAndInvalidBounds() {
        assertThatThrownBy(() -> PricingPolicyValidator.validatePassengerCounts(1, -1, List.of(), false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("trẻ em");

        assertThatThrownBy(() -> PricingPolicyValidator.validatePassengerCounts(1, 2, List.of(5), true))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("độ tuổi");

        Room room = buildRoom(2, new BigDecimal("900000"), true);
        RoomChildAgeRule r1 = rule(room, 0, 7, ChildPricingType.FREE, BigDecimal.ZERO, "PER_NIGHT", true);
        RoomChildAgeRule r2 = rule(room, 5, 12, ChildPricingType.FIXED_AMOUNT, new BigDecimal("100000"), "PER_NIGHT", false);
        assertThatThrownBy(() -> PricingPolicyValidator.validateRoomPolicy(room, List.of(r1, r2)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("chồng lấn");

        Tour badTour = new Tour();
        badTour.setBaseAdultPrice(new BigDecimal("1000000"));
        badTour.setBaseChildPrice(new BigDecimal("700000"));
        badTour.setInfantMaxAge(6);
        badTour.setChildMinAge(4);
        badTour.setAdultMinAge(12);
        assertThatThrownBy(() -> PricingPolicyValidator.validateTourPolicy(badTour))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("TC06: Tour PERCENTAGE & Em bé <5 miễn phí + infantConsumesSlot=false + Lịch khởi hành override=0 không bị fallback")
    void tourClassification_percentageInfantSlotAndDepartureOverrides() {
        Tour tour = new Tour();
        tour.setId(10L);
        tour.setTourCode("TOUR-UNIT-01");
        tour.setName("Tour Unit Test");
        tour.setTourType(TourType.COMBO_TOUR_STAY);
        tour.setStatus(TourStatus.ACTIVE);
        tour.setChildPolicyConfigured(true);
        tour.setBaseAdultPrice(new BigDecimal("2000000"));
        tour.setChildPricingType(ChildPricingType.PERCENTAGE);
        tour.setChildPricePercentage(new BigDecimal("70"));
        tour.setBaseChildPrice(new BigDecimal("1400000"));
        tour.setBaseInfantPrice(new BigDecimal("200000"));
        tour.setInfantMaxAge(2);
        tour.setChildMinAge(2);
        tour.setAdultMinAge(12);
        tour.setInfantConsumesSlot(false);
        tour.setChildConsumesSlot(true);

        TourDeparture inheritDep = new TourDeparture();
        inheritDep.setId(100L);
        inheritDep.setTour(tour);
        inheritDep.setDepartureDate(LocalDate.now().plusDays(10));
        inheritDep.setMaxCapacity(20);
        inheritDep.setStatus(TourDepartureStatus.OPEN);
        // adultPriceOverride=null, childPriceOverride=null, infantPriceOverride=null -> inherit Tour

        TourClassificationResult res = tourPricingService.evaluateTourTickets(
                tour, inheritDep, 2, 3, List.of(1, 8, 12), List.of()
        );

        // 2 adults + age 12 promoted = 3 adults (6,000,000)
        // age 8 -> 70% = 1,400,000
        // age 1 -> infant = 200,000
        // infantConsumesSlot=false -> slotsConsumed = 3 + 1 = 4 (not 5!)
        assertThat(res.effectiveAdults()).isEqualTo(3);
        assertThat(res.promotedFromChildrenCount()).isEqualTo(1);
        assertThat(res.effectiveChildren()).isEqualTo(1);
        assertThat(res.effectiveInfants()).isEqualTo(1);
        assertThat(res.slotsConsumed()).isEqualTo(4);
        assertThat(res.tourSubtotal()).isEqualByComparingTo("7600000");

        // Now test explicit 0 override on departure (0 = miễn phí thật, KHÔNG rơi về Tour 1,400,000)
        inheritDep.setChildPriceOverride(BigDecimal.ZERO);
        inheritDep.setInfantPriceOverride(BigDecimal.ZERO);
        assertThat(inheritDep.resolveEffectiveChildPrice(tour)).isEqualByComparingTo("0");
        assertThat(inheritDep.resolveEffectiveInfantPrice(tour)).isEqualByComparingTo("0");
    }

    private Room buildRoom(int cap, BigDecimal price, boolean configured) {
        Accommodation acc = new Accommodation();
        acc.setId(1L);
        acc.setName("Test Hotel");
        acc.setPropertyType(PropertyType.HOTEL);
        acc.setApprovalStatus(ApprovalStatus.APPROVED);

        Room r = new Room();
        r.setId(10L);
        r.setRoomCode("R-TEST");
        r.setRoomName("Deluxe Room");
        r.setCapacity(cap);
        r.setPricePerNight(price);
        r.setAvailableQuantity(5);
        r.setAvailableForBooking(true);
        r.setApprovalStatus(ApprovalStatus.APPROVED);
        r.setChildPolicyConfigured(configured);
        r.setIncludedAdults(cap);
        r.setMaxAdults(cap);
        r.setMaxOccupancy(cap);
        r.setMaxChildren(cap);
        r.setAdultAgeThreshold(12);
        r.setAccommodation(acc);
        return r;
    }

    private RoomChildAgeRule rule(Room room, int minAge, Integer maxAge, ChildPricingType type,
                                  BigDecimal fee, String unit, boolean freeQuota) {
        RoomChildAgeRule r = new RoomChildAgeRule();
        r.setRoom(room);
        r.setMinAgeInclusive(minAge);
        r.setMaxAgeExclusive(maxAge);
        r.setPricingType(type);
        r.setFeeValue(fee);
        r.setChargeUnit(unit);
        r.setBeddingCondition("ANY");
        r.setCountsTowardFreeQuota(freeQuota);
        return r;
    }
}
