package com.travelmate.service;

import com.travelmate.dto.api.TourDtos.TourCategoryDto;
import com.travelmate.dto.api.TourDtos.TourCategoryUpsertRequest;
import com.travelmate.dto.api.TourDtos.TourDepartureDto;
import com.travelmate.dto.api.TourDtos.TourDepartureUpsertRequest;
import com.travelmate.dto.api.TourDtos.TourDetailDto;
import com.travelmate.dto.api.TourDtos.TourItineraryDayInput;
import com.travelmate.dto.api.TourDtos.TourSearchCriteria;
import com.travelmate.dto.api.TourDtos.TourSummaryDto;
import com.travelmate.dto.api.TourDtos.TourUpsertRequest;
import com.travelmate.dto.api.TourLinkDtos.LinkAccommodationRequest;
import com.travelmate.dto.api.TourLinkDtos.StaySegmentUpsertRequest;
import com.travelmate.dto.api.TripOrderDtos.StaySelectionRequest;
import com.travelmate.dto.api.TripOrderDtos.TripOrderCreateRequest;
import com.travelmate.dto.api.TripOrderDtos.TripOrderDetailDto;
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
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
@DisplayName("Stage 1 — Tour Category, Included-Stay Pricing, Immutable Snapshots & Integrity Guards")
class TourEcosystemStage1IntegrationTest {

    @Autowired private TourService tourService;
    @Autowired private TourLinkService tourLinkService;
    @Autowired private TripBookingService tripBookingService;
    @Autowired private PaymentService paymentService;
    @Autowired private BookingService bookingService;
    @Autowired private AccommodationService accommodationService;
    @Autowired private TourRepository tourRepository;
    @Autowired private TourCategoryRepository tourCategoryRepository;
    @Autowired private TravelDestinationRepository destinationRepository;
    @Autowired private AccommodationRepository accommodationRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private UserRepository userRepository;

    @Test
    @DisplayName("Danh mục Tour & nhiều điểm đến (tour_destinations) hoạt động và lọc chính xác")
    void categoryAndMultiDestinationsFilter_workAccurately() {
        TourCategoryDto created = tourService.createCategory(new TourCategoryUpsertRequest(
                "ADVENTURE_TEST", "Khám phá Tây Nguyên & Biển", "Thử nghiệm danh mục", 10, true));
        assertThat(created.id()).isNotNull();

        List<TourSummaryDto> byCategory = tourService.searchActiveTours(new TourSearchCriteria(
                null, null, null, null, null, null, null, null, null, null, null, null, null, null,
                null, "MULTI_STOP_JOURNEY"));
        assertThat(byCategory).isNotEmpty();
        assertThat(byCategory).extracting(TourSummaryDto::tourCode).contains("TOUR-DLNT-4N3D");

        TourDetailDto dlntDetail = tourService.getActiveTourDetail(
                tourRepository.findByTourCodeIgnoreCase("TOUR-DLNT-4N3D").orElseThrow().getId());
        assertThat(dlntDetail.categoryCode()).isEqualTo("MULTI_STOP_JOURNEY");
        assertThat(dlntDetail.destinations()).hasSizeGreaterThanOrEqualTo(2);
    }

    @Test
    @DisplayName("Chặng lưu trú stayIncludedInTourPrice=true vẫn giữ phòng + tạo đơn Partner nhưng khách không bị tính tiền phòng 2 lần")
    void includedStaySegment_reservesInventoryWithZeroRoomChargeAndCheckoutWorks() {
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        Accommodation lata = accommodationRepository.findFirstByNameIgnoreCase("LATA Hotel & Apartments").orElseThrow();
        User lataOwner = lata.getOwner();
        Room room = roomRepository.findByAccommodationAndApprovalStatus(lata, ApprovalStatus.APPROVED)
                .stream().filter(r -> Boolean.TRUE.equals(r.getAvailableForBooking())).findFirst().orElseThrow();
        int roomBefore = room.getAvailableQuantity();

        TravelDestination dalat = destinationRepository.findBySlug("da-lat").orElseThrow();
        TourCategory cat = tourCategoryRepository.findByCodeIgnoreCase("RESORT_COMBO").orElseThrow();
        LocalDate depDate = LocalDate.now().plusDays(12);

        TourDetailDto tourDto = tourService.createTour(new TourUpsertRequest(
                "TOUR-INC-STAY-TEST",
                "Tour Trọn Gói Bao Gồm Khách Sạn 2N1Đ",
                null,
                TourType.COMBO_TOUR_STAY,
                "TP.HCM",
                "Đà Lạt",
                dalat.getId(),
                "Đà Lạt",
                "Giá tour đã bao gồm 1 đêm phòng",
                "Mô tả chi tiết tour trọn gói bao gồm khách sạn",
                null,
                List.of(),
                "2 ngày 1 đêm",
                2,
                1,
                true,
                "Nghỉ dưỡng trọn gói",
                "Xe Limousine",
                "TravelMate",
                "Đã gồm 1 đêm lưu trú tiêu chuẩn",
                "Chi phí cá nhân",
                new BigDecimal("2500000"),
                new BigDecimal("1500000"),
                12,
                "Hủy trước 72h miễn phí",
                72,
                TourStatus.ACTIVE,
                false,
                List.of(
                        new TourItineraryDayInput(1, "Ngày 1: Đến Đà Lạt", "Đà Lạt", "Hồ Xuân Hương", "Trưa, Tối", "Đà Lạt", "Nhận phòng"),
                        new TourItineraryDayInput(2, "Ngày 2: Tham quan & về", "Đà Lạt", "Đồi chè", "Sáng", null, "Trả phòng")
                ),
                List.of(new TourDepartureUpsertRequest(
                        "DEP-INC-TEST-01", depDate, "07:00", "Q1 TP.HCM",
                        new BigDecimal("2500000"), new BigDecimal("1500000"), 12,
                        TourDepartureStatus.OPEN, null, 10.77, 106.70, true)),
                cat.getId(),
                List.of(dalat.getId())
        ));

        var segs = tourLinkService.replaceStaySegments(tourDto.id(), List.of(
                new StaySegmentUpsertRequest(1, "Đêm 1 Đà Lạt (Included)", "Đà Lạt", dalat.getId(), 0, 1, true,
                        "Đã bao gồm trong giá Tour", true)
        ));
        tourLinkService.linkAccommodation(tourDto.id(), new LinkAccommodationRequest(
                segs.get(0).id(), lata.getId(), null, TourAccommodationRole.STANDARD,
                BigDecimal.ZERO, 1, true, true, "Bao gồm trong giá"
        ));

        TripOrderDetailDto created = tripBookingService.createTripOrder(new TripOrderCreateRequest(
                tourDto.id(),
                tourDto.departures().get(0).id(),
                2,
                0,
                "FULL_PAYMENT",
                "Trần Bảo Ngọc",
                "0911112222",
                "user@travelmate.vn",
                null,
                List.of(new StaySelectionRequest(segs.get(0).id(), lata.getId(), room.getId(), 1)),
                List.of(),
                null,
                null,
                "idem-inc-stay-1"
        ), customer);

        assertThat(created.tourSubtotal()).isEqualByComparingTo("5000000");
        assertThat(created.accommodationSubtotal()).isEqualByComparingTo("0");
        assertThat(created.totalAmount()).isEqualByComparingTo("5000000");
        assertThat(created.roomBookings()).hasSize(1);
        assertThat(created.roomBookings().get(0).stayIncludedInTourPrice()).isTrue();
        assertThat(created.roomBookings().get(0).totalAmount()).isEqualByComparingTo("0");
        assertThat(roomRepository.findById(room.getId()).orElseThrow().getAvailableQuantity())
                .isEqualTo(roomBefore - 1);

        // Partner không thể tắt mở bán phòng trong lúc đang giữ chỗ chờ thanh toán
        assertThatThrownBy(() -> accommodationService.toggleRoomBookingAvailability(lataOwner, room.getId()))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Tour/Combo");

        // Xác nhận thanh toán VNPay giả lập -> check-in -> check-out đồng bộ hoàn thành TripOrder
        Payment pay = paymentRepository.findByTripOrder_Id(created.id()).orElseThrow();
        assertThat(paymentService.markGatewaySuccess(pay.getVnpTxnRef(), Map.of("vnp_ResponseCode", "00"))).isTrue();

        Long bookingId = created.roomBookings().get(0).bookingId();
        Booking roomBooking = bookingRepository.findById(bookingId).orElseThrow();
        // Force checkIn = today để test check-in/check-out đối tác end-to-end
        roomBooking.setCheckIn(LocalDate.now());
        roomBooking.setCheckOut(LocalDate.now().plusDays(1));
        bookingRepository.saveAndFlush(roomBooking);

        bookingService.checkInByPartner(bookingId, lataOwner);
        bookingService.markCompletedByPartner(bookingId, lataOwner);

        TripOrderDetailDto afterCheckout = tripBookingService.getTripOrderDetail(created.id(), customer);
        assertThat(afterCheckout.orderStatus()).isEqualTo("COMPLETED");
        assertThat(afterCheckout.canReview()).isTrue();
    }

    @Test
    @DisplayName("Snapshot đơn đặt giữ nguyên tên Tour, lịch trình & chính sách hủy khi Admin sửa Tour sau khi đã đặt")
    void tripOrderSnapshots_remainImmutableAfterAdminEditsTourAndProtectLinkedSegment() {
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        Tour multiTour = tourRepository.findByTourCodeIgnoreCase("TOUR-DL-3N2D").orElseThrow();
        TourDetailDto beforeDetail = tourService.getTourDetailForAdmin(multiTour.getId());
        TourDepartureDto dep = beforeDetail.departures().stream()
                .filter(d -> "OPEN".equals(d.status())
                        && d.departureDate() != null
                        && !d.departureDate().isBefore(LocalDate.now().plusDays(6))
                        && d.remainingSlots() >= 2)
                .findFirst().orElseThrow();

        Accommodation lata = accommodationRepository.findFirstByNameIgnoreCase("LATA Hotel & Apartments").orElseThrow();
        Room room = roomRepository.findByAccommodationAndApprovalStatus(lata, ApprovalStatus.APPROVED).get(0);
        Long segId = beforeDetail.staySegments().get(0).id();

        TripOrderDetailDto order = tripBookingService.createTripOrder(new TripOrderCreateRequest(
                multiTour.getId(),
                dep.id(),
                2,
                0,
                "FULL_PAYMENT",
                "Khách Snapshot",
                "0909090909",
                "user@travelmate.vn",
                null,
                List.of(new StaySelectionRequest(segId, lata.getId(), room.getId(), 1)),
                List.of(),
                null,
                null,
                "idem-snap-1"
        ), customer);

        String originalName = order.tourBookings().get(0).tourName();
        int originalItineraryCount = order.tourBookings().get(0).itinerarySnapshot().size();
        Integer originalFreeHours = order.freeCancelHoursBefore();

        // Chặng đang có Booking -> replaceStaySegments xóa chặng đó phải bị chặn an toàn (không vỡ FK)
        assertThatThrownBy(() -> tourLinkService.replaceStaySegments(multiTour.getId(), List.of()))
                .isInstanceOf(IllegalStateException.class);

        // Admin sửa tên Tour, thời gian hủy miễn phí & lịch trình sau khi khách đã đặt
        tourService.updateTour(multiTour.getId(), new TourUpsertRequest(
                multiTour.getTourCode(),
                "Tên Tour Mới Đã Đổi Sau Khi Đặt",
                multiTour.getSlug(),
                multiTour.getTourType(),
                multiTour.getDepartureLocation(),
                multiTour.getDestinationSummary(),
                multiTour.getPrimaryDestination() != null ? multiTour.getPrimaryDestination().getId() : null,
                multiTour.getDestinationsText(),
                multiTour.getShortDescription(),
                multiTour.getDescription(),
                multiTour.getThumbnailUrl(),
                multiTour.resolveGalleryList(),
                multiTour.getDurationLabel(),
                multiTour.getDays(),
                multiTour.getNights(),
                multiTour.getRequiresAccommodation(),
                multiTour.getHighlights(),
                multiTour.getTransportMode(),
                multiTour.getOrganizerName(),
                multiTour.getIncludedServices(),
                multiTour.getExcludedServices(),
                new BigDecimal("9990000"),
                new BigDecimal("5550000"),
                multiTour.getDefaultMaxGuests(),
                "Chính sách mới cực gắt",
                24,
                TourStatus.ACTIVE,
                false,
                List.of(new TourItineraryDayInput(1, "Ngày 1 đã sửa", "Đà Lạt", "Mới", "Sáng", null, "Mới")),
                List.of(),
                null,
                null
        ));

        TripOrderDetailDto afterEdit = tripBookingService.getTripOrderDetail(order.id(), customer);
        assertThat(afterEdit.tourBookings().get(0).tourName()).isEqualTo(originalName);
        assertThat(afterEdit.tourBookings().get(0).itinerarySnapshot()).hasSize(originalItineraryCount);
        assertThat(afterEdit.freeCancelHoursBefore()).isEqualTo(originalFreeHours);
    }
}
