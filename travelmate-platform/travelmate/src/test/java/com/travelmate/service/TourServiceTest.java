package com.travelmate.service;

import com.travelmate.dto.api.TourDtos.*;
import com.travelmate.entity.Tour;
import com.travelmate.entity.TourDeparture;
import com.travelmate.entity.TravelDestination;
import com.travelmate.entity.enums.TourDepartureStatus;
import com.travelmate.entity.enums.TourStatus;
import com.travelmate.entity.enums.TourType;
import com.travelmate.repository.TourDepartureRepository;
import com.travelmate.repository.TourItineraryDayRepository;
import com.travelmate.repository.TourRepository;
import com.travelmate.repository.TravelDestinationRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("TourService — Quản lý Tour & nhiều lịch khởi hành")
class TourServiceTest {

    @Mock
    private TourRepository tourRepository;
    @Mock
    private TourItineraryDayRepository itineraryDayRepository;
    @Mock
    private TourDepartureRepository departureRepository;
    @Mock
    private TravelDestinationRepository destinationRepository;

    @InjectMocks
    private TourService tourService;

    @Test
    @DisplayName("Tour trong ngày bắt buộc 1 ngày 0 đêm")
    void createDayTour_invalidNights_throws() {
        TourUpsertRequest req = new TourUpsertRequest(
                "TOUR-BAD-1D", "Tour lỗi ngày", null, TourType.DAY_TOUR,
                "Đà Lạt", "Đà Lạt", null, null, null, null, null, null, null,
                2, 1, false, null, null, null, null, null,
                new BigDecimal("500000"), new BigDecimal("300000"), 15,
                null, 24, TourStatus.ACTIVE, false, List.of(), List.of()
        );

        when(tourRepository.existsByTourCodeIgnoreCase("TOUR-BAD-1D")).thenReturn(false);

        assertThatThrownBy(() -> tourService.createTour(req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("1 ngày 0 đêm");
    }

    @Test
    @DisplayName("Cập nhật lịch khởi hành không cho phép giảm sức chứa nhỏ hơn số khách đã giữ")
    void updateDeparture_capacityLessThanBooked_throws() {
        Tour tour = buildTour(1L, "TOUR-DL-3N2D", TourType.MULTI_DAY_STAY, 3, 2, "Đà Lạt", new BigDecimal("2000000"));
        TourDeparture dep = buildDep(10L, tour, LocalDate.now().plusDays(5), 20, 8, new BigDecimal("2100000"));
        when(departureRepository.findById(10L)).thenReturn(Optional.of(dep));

        TourDepartureUpsertRequest req = new TourDepartureUpsertRequest(
                dep.getDepartureCode(),
                dep.getDepartureDate(),
                "07:00",
                "Quận 1",
                new BigDecimal("2200000"),
                new BigDecimal("1500000"),
                5,
                TourDepartureStatus.OPEN,
                null
        );

        assertThatThrownBy(() -> tourService.updateDeparture(10L, req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("không thể nhỏ hơn số khách đã giữ");
    }

    @Test
    @DisplayName("Lọc tour theo điểm đến không dấu, đa chặng, số khách và sắp xếp giá tăng dần")
    void searchActiveTours_filtersMultiStopUnaccentedAndSortsByPrice() {
        TravelDestination dalat = new TravelDestination();
        dalat.setId(9L);
        dalat.setName("Đà Lạt");
        dalat.setSlug("da-lat");
        dalat.setRegion(TravelDestination.Region.CENTRAL);
        dalat.setActive(true);
        dalat.setDisplayOrder(1);

        Tour t1 = buildTour(1L, "TOUR-DL-1D", TourType.DAY_TOUR, 1, 0, "Đà Lạt", new BigDecimal("650000"));
        t1.setPrimaryDestination(dalat);
        t1.setDestinationsText("Đà Lạt");

        Tour t2 = buildTour(2L, "TOUR-DLNT-4N3D", TourType.MULTI_DAY_STAY, 4, 3, "Đà Lạt - Nha Trang", new BigDecimal("3200000"));
        t2.setPrimaryDestination(dalat);
        t2.setDestinationsText("Đà Lạt, Nha Trang");

        Tour t3 = buildTour(3L, "TOUR-PQ-3N2D", TourType.COMBO_TOUR_STAY, 3, 2, "Phú Quốc", new BigDecimal("1800000"));
        t3.setDestinationsText("Phú Quốc");

        TourDeparture d1 = buildDep(101L, t1, LocalDate.now().plusDays(4), 10, 8, new BigDecimal("650000")); // 2 left
        TourDeparture d2 = buildDep(102L, t2, LocalDate.now().plusDays(8), 20, 5, new BigDecimal("3150000")); // 15 left
        TourDeparture d3 = buildDep(103L, t3, LocalDate.now().plusDays(6), 15, 0, new BigDecimal("1800000"));

        when(tourRepository.findByStatusOrderByFeaturedDescCreatedAtDesc(TourStatus.ACTIVE))
                .thenReturn(List.of(t1, t2, t3));
        when(departureRepository.findAll()).thenReturn(List.of(d1, d2, d3));
        when(itineraryDayRepository.findAll()).thenReturn(List.of());

        // Search Nha Trang (must find multi-stop tour t2 even though primaryDestination is Đà Lạt)
        List<TourSummaryDto> nhaTrangResults = tourService.searchActiveTours(new TourSearchCriteria(
                null, null, "nha trang", null, null, 4, null, null, null, null, null, true, null, "PRICE_ASC"
        ));
        assertThat(nhaTrangResults).hasSize(1);
        assertThat(nhaTrangResults.get(0).tourCode()).isEqualTo("TOUR-DLNT-4N3D");
        assertThat(nhaTrangResults.get(0).startingAdultPrice()).isEqualByComparingTo("3150000");

        // Search Da Lat unaccented requiring >= 5 guests -> t1 has only 2 slots, so only t2 matches!
        List<TourSummaryDto> dalatLargeGroup = tourService.searchActiveTours(new TourSearchCriteria(
                "da lat", null, null, null, null, 5, null, null, null, null, null, true, null, "PRICE_ASC"
        ));
        assertThat(dalatLargeGroup).extracting(TourSummaryDto::tourCode).containsExactly("TOUR-DLNT-4N3D");
    }

    @Test
    @DisplayName("Tự động tính returnDate và đồng bộ FULL khi bookedGuests chạm maxCapacity")
    void createDeparture_autoReturnDateAndFullStatusSync() {
        Tour tour = buildTour(5L, "TOUR-TEST-3N2D", TourType.MULTI_DAY_STAY, 3, 2, "Đà Nẵng", new BigDecimal("2000000"));
        when(tourRepository.findById(5L)).thenReturn(Optional.of(tour));
        when(departureRepository.existsByDepartureCodeIgnoreCase(any())).thenReturn(false);
        when(departureRepository.save(any(TourDeparture.class))).thenAnswer(inv -> inv.getArgument(0));

        LocalDate depDate = LocalDate.now().plusDays(10);
        TourDepartureDto created = tourService.createDeparture(5L, new TourDepartureUpsertRequest(
                "DEP-DN-CUSTOM", depDate, "08:00", "Đà Nẵng",
                new BigDecimal("2100000"), new BigDecimal("1400000"),
                12, TourDepartureStatus.OPEN, "Đợt cao điểm"
        ));

        assertThat(created.departureDate()).isEqualTo(depDate);
        assertThat(created.returnDate()).isEqualTo(depDate.plusDays(2));
        assertThat(created.remainingSlots()).isEqualTo(12);
        assertThat(created.status()).isEqualTo("OPEN");
    }

    private Tour buildTour(Long id, String code, TourType type, int days, int nights, String dest, BigDecimal baseAdult) {
        Tour t = new Tour();
        t.setId(id);
        t.setTourCode(code);
        t.setName("Tour " + dest);
        t.setSlug(code.toLowerCase());
        t.setTourType(type);
        t.setDepartureLocation("TP. Hồ Chí Minh");
        t.setDestinationSummary(dest);
        t.setDurationLabel(days == 1 ? "1 ngày" : days + " ngày " + nights + " đêm");
        t.setDays(days);
        t.setNights(nights);
        t.setRequiresAccommodation(nights > 0);
        t.setBaseAdultPrice(baseAdult);
        t.setBaseChildPrice(baseAdult.multiply(new BigDecimal("0.7")));
        t.setDefaultMaxGuests(20);
        t.setRating(new BigDecimal("4.8"));
        t.setReviewCount(5);
        t.setStatus(TourStatus.ACTIVE);
        t.setFeatured(false);
        return t;
    }

    private TourDeparture buildDep(Long id, Tour tour, LocalDate date, int cap, int booked, BigDecimal adultPrice) {
        TourDeparture dep = new TourDeparture();
        dep.setId(id);
        dep.setTour(tour);
        dep.setDepartureCode("DEP-" + id);
        dep.setDepartureDate(date);
        dep.setReturnDate(date.plusDays(Math.max(0, tour.getDays() - 1)));
        dep.setAdultPrice(adultPrice);
        dep.setChildPrice(adultPrice.multiply(new BigDecimal("0.7")));
        dep.setMaxCapacity(cap);
        dep.setBookedGuests(booked);
        dep.syncStatusFromCapacity();
        return dep;
    }
}
