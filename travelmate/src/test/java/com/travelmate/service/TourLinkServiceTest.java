package com.travelmate.service;

import com.travelmate.dto.RoomAvailabilityDto;
import com.travelmate.dto.api.TourLinkDtos.*;
import com.travelmate.entity.*;
import com.travelmate.entity.enums.*;
import com.travelmate.repository.*;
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
@DisplayName("TourLinkService — Liên kết hai chiều Tour <-> Cơ sở lưu trú")
class TourLinkServiceTest {

    @Mock private TourRepository tourRepository;
    @Mock private TourDepartureRepository departureRepository;
    @Mock private TourStaySegmentRepository segmentRepository;
    @Mock private TourAccommodationLinkRepository linkRepository;
    @Mock private AccommodationRepository accommodationRepository;
    @Mock private RoomRepository roomRepository;
    @Mock private TravelDestinationRepository destinationRepository;
    @Mock private AvailabilityService availabilityService;
    @Mock private BookingRepository bookingRepository;

    @InjectMocks
    private TourLinkService tourLinkService;

    @Test
    @DisplayName("Từ chối liên kết Tour với cơ sở lưu trú PENDING hoặc REJECTED")
    void linkAccommodation_nonApprovedAccommodation_throws() {
        Tour tour = buildTour(1L, "TOUR-DL-3N2D", TourType.MULTI_DAY_STAY, 3, 2, "Đà Lạt");
        Accommodation pendingAcc = new Accommodation();
        pendingAcc.setId(10L);
        pendingAcc.setName("Da Lat Mountain Boutique Hotel");
        pendingAcc.setCity("Đà Lạt");
        pendingAcc.setApprovalStatus(ApprovalStatus.PENDING);

        when(tourRepository.findById(1L)).thenReturn(Optional.of(tour));
        when(accommodationRepository.findById(10L)).thenReturn(Optional.of(pendingAcc));

        LinkAccommodationRequest req = new LinkAccommodationRequest(
                null, 10L, null, TourAccommodationRole.STANDARD, BigDecimal.ZERO, 1, true, true, null);

        assertThatThrownBy(() -> tourLinkService.linkAccommodation(1L, req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("APPROVED");
    }

    @Test
    @DisplayName("Từ chối chặng lưu trú vượt quá số đêm của tour")
    void replaceStaySegments_exceedsTourNights_throws() {
        Tour tour = buildTour(2L, "TOUR-DLNT-4N3D", TourType.MULTI_DAY_STAY, 4, 3, "Đà Lạt - Nha Trang");
        when(tourRepository.findById(2L)).thenReturn(Optional.of(tour));

        List<StaySegmentUpsertRequest> badSegments = List.of(
                new StaySegmentUpsertRequest(1, "Đà Lạt", "Đà Lạt", null, 0, 2, true, null),
                new StaySegmentUpsertRequest(2, "Nha Trang", "Nha Trang", null, 2, 2, true, null) // 2 + 2 = 4 > 3 nights!
        );

        assertThatThrownBy(() -> tourLinkService.replaceStaySegments(2L, badSegments))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("vượt quá số đêm");
    }

    @Test
    @DisplayName("Từ chối liên kết khách sạn khác thành phố với chặng lưu trú")
    void linkAccommodation_wrongCityForSegment_throws() {
        Tour tour = buildTour(2L, "TOUR-DLNT-4N3D", TourType.MULTI_DAY_STAY, 4, 3, "Đà Lạt - Nha Trang");
        TourStaySegment dalatSeg = new TourStaySegment(21L, tour, 1, "Chặng Đà Lạt", "Đà Lạt", null, 0, 2, true, null);

        Accommodation nhaTrangResort = new Accommodation();
        nhaTrangResort.setId(8L);
        nhaTrangResort.setName("Vinpearl Resort & Spa Nha Trang");
        nhaTrangResort.setCity("Nha Trang");
        nhaTrangResort.setApprovalStatus(ApprovalStatus.APPROVED);

        when(tourRepository.findById(2L)).thenReturn(Optional.of(tour));
        when(accommodationRepository.findById(8L)).thenReturn(Optional.of(nhaTrangResort));
        when(segmentRepository.findByIdAndTour_Id(21L, 2L)).thenReturn(Optional.of(dalatSeg));

        LinkAccommodationRequest req = new LinkAccommodationRequest(
                21L, 8L, null, TourAccommodationRole.LUXURY, BigDecimal.ZERO, 1, true, true, null);

        assertThatThrownBy(() -> tourLinkService.linkAccommodation(2L, req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("không khớp thành phố");
    }

    @Test
    @DisplayName("Tính đúng ngày nhận/trả phòng từng chặng theo lịch khởi hành và tồn phòng thời gian thực")
    void getStayOptionsForTour_resolvesMultiStopDatesAndRealtimeAvailability() {
        Tour tour = buildTour(2L, "TOUR-DLNT-4N3D", TourType.MULTI_DAY_STAY, 4, 3, "Đà Lạt - Nha Trang");
        LocalDate depDate = LocalDate.now().plusDays(10);
        TourDeparture dep = new TourDeparture();
        dep.setId(50L);
        dep.setTour(tour);
        dep.setDepartureDate(depDate);
        dep.setReturnDate(depDate.plusDays(3));
        dep.setStatus(TourDepartureStatus.OPEN);

        TourStaySegment seg1 = new TourStaySegment(21L, tour, 1, "Đà Lạt 2 đêm", "Đà Lạt", null, 0, 2, true, null);
        TourStaySegment seg2 = new TourStaySegment(22L, tour, 2, "Nha Trang 1 đêm", "Nha Trang", null, 2, 1, true, null);

        Accommodation lata = new Accommodation();
        lata.setId(1L);
        lata.setName("LATA Hotel & Apartments");
        lata.setCity("Đà Lạt");
        lata.setPropertyType(PropertyType.HOTEL);
        lata.setApprovalStatus(ApprovalStatus.APPROVED);

        Room lataRoom = new Room();
        lataRoom.setId(101L);
        lataRoom.setRoomCode("STD-K");
        lataRoom.setRoomName("Standard King");
        lataRoom.setAccommodation(lata);
        lataRoom.setPricePerNight(new BigDecimal("1000000"));
        lataRoom.setAvailableQuantity(4);
        lataRoom.setAvailableForBooking(true);
        lataRoom.setApprovalStatus(ApprovalStatus.APPROVED);

        TourAccommodationLink link1 = new TourAccommodationLink();
        link1.setId(301L);
        link1.setTour(tour);
        link1.setSegment(seg1);
        link1.setAccommodation(lata);
        link1.setComboDiscountPercent(new BigDecimal("10.00"));
        link1.setPackageRole(TourAccommodationRole.STANDARD);
        link1.setActive(true);

        when(tourRepository.findById(2L)).thenReturn(Optional.of(tour));
        when(departureRepository.findById(50L)).thenReturn(Optional.of(dep));
        when(segmentRepository.findByTour_IdOrderBySegmentOrderAsc(2L)).thenReturn(List.of(seg1, seg2));
        when(linkRepository.findByTour_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(2L)).thenReturn(List.of(link1));
        when(roomRepository.findByAccommodationAndApprovalStatus(lata, ApprovalStatus.APPROVED))
                .thenReturn(List.of(lataRoom));
        RoomAvailabilityDto availDto = new RoomAvailabilityDto(
                101L, "STD-K", "Standard King", "STANDARD",
                1L, "LATA Hotel & Apartments", "Đà Lạt", "HOTEL", "Partner",
                new BigDecimal("1000000"), 5, 3, 2);
        when(availabilityService.checkAvailabilityForAccommodation(lata, depDate, depDate.plusDays(2)))
                .thenReturn(List.of(availDto));

        TourStayOptionsResponse resp = tourLinkService.getStayOptionsForTour(2L, 50L);

        assertThat(resp.segments()).hasSize(2);
        SegmentStayOptionsDto dlSeg = resp.segments().get(0);
        assertThat(dlSeg.segment().resolvedCheckIn()).isEqualTo(depDate);
        assertThat(dlSeg.segment().resolvedCheckOut()).isEqualTo(depDate.plusDays(2));
        assertThat(dlSeg.accommodations()).hasSize(1);
        LinkedRoomOptionDto roomOpt = dlSeg.accommodations().get(0).availableRooms().get(0);
        assertThat(roomOpt.availableQuantity()).isEqualTo(2);
        assertThat(roomOpt.effectiveNightlyPrice()).isEqualByComparingTo("900000"); // 10% combo discount

        SegmentStayOptionsDto ntSeg = resp.segments().get(1);
        assertThat(ntSeg.segment().resolvedCheckIn()).isEqualTo(depDate.plusDays(2));
        assertThat(ntSeg.segment().resolvedCheckOut()).isEqualTo(depDate.plusDays(3));
    }

    @Test
    @DisplayName("Chống trùng lặp: một khách sạn có cả link theo chặng và link segment=null chỉ xuất hiện 1 lần trong chặng")
    void getStayOptionsForTour_deduplicatesSameAccommodationAcrossExplicitAndNullSegmentLinks() {
        Tour tour = buildTour(3L, "TOUR-DLNT-4N3D", TourType.MULTI_DAY_STAY, 4, 3, "Đà Lạt - Nha Trang");
        LocalDate depDate = LocalDate.now().plusDays(5);
        TourDeparture dep = new TourDeparture();
        dep.setId(7L);
        dep.setTour(tour);
        dep.setDepartureDate(depDate);
        dep.setReturnDate(depDate.plusDays(3));
        dep.setStatus(TourDepartureStatus.OPEN);

        TourStaySegment seg1 = new TourStaySegment(2L, tour, 1, "Chặng 1", "Đà Lạt", null, 0, 2, true, null);

        Accommodation lata = new Accommodation();
        lata.setId(1L);
        lata.setName("LATA Hotel & Apartments");
        lata.setCity("Đà Lạt");
        lata.setPropertyType(PropertyType.HOTEL);
        lata.setApprovalStatus(ApprovalStatus.APPROVED);

        TourAccommodationLink explicitSegLink = new TourAccommodationLink();
        explicitSegLink.setId(7L);
        explicitSegLink.setTour(tour);
        explicitSegLink.setSegment(seg1);
        explicitSegLink.setAccommodation(lata);
        explicitSegLink.setComboDiscountPercent(new BigDecimal("5.00"));
        explicitSegLink.setRecommended(true);
        explicitSegLink.setActive(true);

        TourAccommodationLink strayNullSegLink = new TourAccommodationLink();
        strayNullSegLink.setId(81L);
        strayNullSegLink.setTour(tour);
        strayNullSegLink.setSegment(null);
        strayNullSegLink.setAccommodation(lata);
        strayNullSegLink.setComboDiscountPercent(new BigDecimal("5.00"));
        strayNullSegLink.setRecommended(false);
        strayNullSegLink.setActive(true);

        when(tourRepository.findById(3L)).thenReturn(Optional.of(tour));
        when(departureRepository.findById(7L)).thenReturn(Optional.of(dep));
        when(segmentRepository.findByTour_IdOrderBySegmentOrderAsc(3L)).thenReturn(List.of(seg1));
        when(linkRepository.findByTour_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(3L))
                .thenReturn(List.of(strayNullSegLink, explicitSegLink));
        when(roomRepository.findByAccommodationAndApprovalStatus(lata, ApprovalStatus.APPROVED))
                .thenReturn(List.of());

        TourStayOptionsResponse resp = tourLinkService.getStayOptionsForTour(3L, 7L);
        assertThat(resp.segments()).hasSize(1);
        assertThat(resp.segments().get(0).accommodations()).hasSize(1);
        assertThat(resp.segments().get(0).accommodations().get(0).linkId()).isEqualTo(7L);
        assertThat(resp.segments().get(0).accommodations().get(0).segmentId()).isEqualTo(2L);
    }

    @Test
    @DisplayName("Từ chối liên kết thiếu segmentId trên Tour đã cấu hình chặng lưu trú")
    void linkAccommodation_nullSegmentOnSegmentedTour_throws() {
        Tour tour = buildTour(3L, "TOUR-DLNT-4N3D", TourType.MULTI_DAY_STAY, 4, 3, "Đà Lạt - Nha Trang");
        TourStaySegment seg1 = new TourStaySegment(2L, tour, 1, "Chặng 1", "Đà Lạt", null, 0, 2, true, null);
        Accommodation lata = new Accommodation();
        lata.setId(1L);
        lata.setName("LATA Hotel & Apartments");
        lata.setCity("Đà Lạt");
        lata.setApprovalStatus(ApprovalStatus.APPROVED);

        when(tourRepository.findById(3L)).thenReturn(Optional.of(tour));
        when(accommodationRepository.findById(1L)).thenReturn(Optional.of(lata));
        when(segmentRepository.findByTour_IdOrderBySegmentOrderAsc(3L)).thenReturn(List.of(seg1));

        LinkAccommodationRequest req = new LinkAccommodationRequest(
                null, 1L, null, TourAccommodationRole.STANDARD, BigDecimal.ZERO, 1, false, true, null);

        assertThatThrownBy(() -> tourLinkService.linkAccommodation(3L, req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("chặng lưu trú");
    }

    private Tour buildTour(Long id, String code, TourType type, int days, int nights, String dest) {
        Tour t = new Tour();
        t.setId(id);
        t.setTourCode(code);
        t.setName("Tour " + dest);
        t.setSlug(code.toLowerCase());
        t.setTourType(type);
        t.setDays(days);
        t.setNights(nights);
        t.setStatus(TourStatus.ACTIVE);
        return t;
    }
}
