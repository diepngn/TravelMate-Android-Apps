package com.travelmate.controller.api.v1;

import com.travelmate.entity.*;
import com.travelmate.entity.enums.*;
import com.travelmate.repository.*;
import com.travelmate.scheduler.BookingExpiryScheduler;
import com.travelmate.security.CustomUserDetails;
import com.travelmate.service.PaymentService;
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
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Stage 6 — Unified VNPay Payment, Voucher, Expiry & Cancellation Policy")
class TripOrderPaymentVoucherCancelTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private TourRepository tourRepository;
    @Autowired private TourDepartureRepository departureRepository;
    @Autowired private TourStaySegmentRepository segmentRepository;
    @Autowired private AccommodationRepository accommodationRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private TripOrderRepository tripOrderRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private PaymentService paymentService;
    @Autowired private BookingExpiryScheduler expiryScheduler;

    @Test
    @DisplayName("Voucher TOUR10 chỉ dùng cho Tour, COMBO15 áp cho Combo và chặn voucher phòng đơn lẻ trên Combo")
    void voucherApplicability_enforcesTargetScopeAndCalculatesDiscount() throws Exception {
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        Tour dayTour = tourRepository.findByTourCodeIgnoreCase("TOUR-DL-1D-01").orElseThrow();
        TourDeparture dayDep = departureRepository.findByTour_IdOrderByDepartureDateAsc(dayTour.getId()).stream()
                .filter(d -> d.getStatus() == TourDepartureStatus.OPEN
                        && d.getDepartureDate() != null
                        && !d.getDepartureDate().isBefore(LocalDate.now())
                        && d.getRemainingSlots() >= 2)
                .findFirst().orElseThrow();

        String dayWithTour10 = """
                {
                  "tourId": %d,
                  "departureId": %d,
                  "adults": 2,
                  "children": 0,
                  "paymentOption": "FULL_PAYMENT",
                  "voucherCode": "TOUR10"
                }
                """.formatted(dayTour.getId(), dayDep.getId());

        mockMvc.perform(post("/api/v1/trip-orders/quote")
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(dayWithTour10))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.voucherCode", is("TOUR10")))
                .andExpect(jsonPath("$.data.discountAmount", greaterThan(0)));

        // TOUR10 bị từ chối cho Combo Tour+Stay
        Tour multiTour = tourRepository.findByTourCodeIgnoreCase("TOUR-DLNT-4N3D").orElseThrow();
        TourDeparture multiDep = departureRepository.findByTour_IdOrderByDepartureDateAsc(multiTour.getId()).stream()
                .filter(d -> d.getStatus() == TourDepartureStatus.OPEN
                        && d.getDepartureDate() != null
                        && !d.getDepartureDate().isBefore(LocalDate.now())
                        && d.getRemainingSlots() >= 2)
                .findFirst().orElseThrow();
        List<TourStaySegment> segs = segmentRepository.findByTour_IdOrderBySegmentOrderAsc(multiTour.getId());
        Accommodation lata = accommodationRepository.findFirstByNameIgnoreCase("LATA Hotel & Apartments").orElseThrow();
        Room lataRoom = roomRepository.findByAccommodationAndApprovalStatus(lata, ApprovalStatus.APPROVED).get(0);
        Accommodation vinpearl = accommodationRepository.findFirstByNameIgnoreCase("Vinpearl Resort & Spa Nha Trang").orElseThrow();
        Room vinRoom = roomRepository.findByAccommodationAndApprovalStatus(vinpearl, ApprovalStatus.APPROVED).get(0);

        String comboWithWrongVoucher = """
                {
                  "tourId": %d,
                  "departureId": %d,
                  "adults": 2,
                  "children": 0,
                  "paymentOption": "FULL_PAYMENT",
                  "voucherCode": "TOUR10",
                  "staySelections": [
                    {"segmentId": %d, "accommodationId": %d, "roomId": %d, "roomQuantity": 1},
                    {"segmentId": %d, "accommodationId": %d, "roomId": %d, "roomQuantity": 1}
                  ]
                }
                """.formatted(
                multiTour.getId(), multiDep.getId(),
                segs.get(0).getId(), lata.getId(), lataRoom.getId(),
                segs.get(1).getId(), vinpearl.getId(), vinRoom.getId()
        );

        mockMvc.perform(post("/api/v1/trip-orders/quote")
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(comboWithWrongVoucher))
                .andExpect(status().isBadRequest());

        String comboWithCombo15 = comboWithWrongVoucher.replace("\"TOUR10\"", "\"COMBO15\"");
        mockMvc.perform(post("/api/v1/trip-orders/quote")
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(comboWithCombo15))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.voucherCode", is("COMBO15")))
                .andExpect(jsonPath("$.data.discountAmount", is(500000)));
    }

    @Test
    @DisplayName("Thanh toán VNPay hợp nhất xác nhận toàn bộ Combo, chặn hủy lẻ 1 chặng và cho phép hủy đồng bộ có hoàn tiền")
    void unifiedVnpayConfirm_orphanGuard_andUnifiedCancellationRefund() throws Exception {
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        Tour multiTour = tourRepository.findByTourCodeIgnoreCase("TOUR-DLNT-4N3D").orElseThrow();
        TourDeparture dep = departureRepository.findByTour_IdOrderByDepartureDateAsc(multiTour.getId())
                .stream()
                .filter(d -> d.getStatus() == TourDepartureStatus.OPEN
                        && d.getDepartureDate() != null
                        && !d.getDepartureDate().isBefore(LocalDate.now().plusDays(6))
                        && d.getRemainingSlots() >= 2)
                .findFirst().orElseThrow();
        List<TourStaySegment> segs = segmentRepository.findByTour_IdOrderBySegmentOrderAsc(multiTour.getId());
        Accommodation lata = accommodationRepository.findFirstByNameIgnoreCase("LATA Hotel & Apartments").orElseThrow();
        Room lataRoom = roomRepository.findByAccommodationAndApprovalStatus(lata, ApprovalStatus.APPROVED).get(0);
        Accommodation vinpearl = accommodationRepository.findFirstByNameIgnoreCase("Vinpearl Resort & Spa Nha Trang").orElseThrow();
        Room vinRoom = roomRepository.findByAccommodationAndApprovalStatus(vinpearl, ApprovalStatus.APPROVED).get(0);

        int bookedBefore = dep.getBookedGuests();
        int lataAvailBefore = lataRoom.getAvailableQuantity();
        int vinAvailBefore = vinRoom.getAvailableQuantity();

        String createCombo = """
                {
                  "tourId": %d,
                  "departureId": %d,
                  "adults": 2,
                  "children": 0,
                  "paymentOption": "FULL_PAYMENT",
                  "customerName": "Nguyễn Văn An",
                  "customerPhone": "0912345678",
                  "customerEmail": "user@travelmate.vn",
                  "voucherCode": "COMBO15",
                  "staySelections": [
                    {"segmentId": %d, "accommodationId": %d, "roomId": %d, "roomQuantity": 1},
                    {"segmentId": %d, "accommodationId": %d, "roomId": %d, "roomQuantity": 1}
                  ]
                }
                """.formatted(
                multiTour.getId(), dep.getId(),
                segs.get(0).getId(), lata.getId(), lataRoom.getId(),
                segs.get(1).getId(), vinpearl.getId(), vinRoom.getId()
        );

        MvcResult res = mockMvc.perform(post("/api/v1/trip-orders")
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createCombo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.voucherCode", is("COMBO15")))
                .andExpect(jsonPath("$.data.discountAmount", is(500000)))
                .andReturn();

        TripOrder createdOrder = tripOrderRepository.findByUserOrderByCreatedAtDesc(customer).get(0);
        Payment unifiedPayment = paymentRepository.findByTripOrder_Id(createdOrder.getId()).orElseThrow();
        assertThat(unifiedPayment.getBooking()).isNull();
        assertThat(unifiedPayment.getAmount()).isEqualByComparingTo(createdOrder.getPaidAmount());

        // 1. Giả lập VNPay IPN thành công -> tất cả TourBooking + 2 phòng đều CONFIRMED + PARTNER_CONFIRMED
        boolean confirmed = paymentService.markGatewaySuccess(unifiedPayment.getVnpTxnRef(), Map.of(
                "vnp_ResponseCode", "00",
                "vnp_TransactionStatus", "00",
                "vnp_TransactionNo", "VNP123456"
        ));
        assertThat(confirmed).isTrue();
        TripOrder reloadedOrder = tripOrderRepository.findById(createdOrder.getId()).orElseThrow();
        assertThat(reloadedOrder.getOrderStatus()).isEqualTo(TripOrderStatus.CONFIRMED);
        assertThat(reloadedOrder.getPaymentStatus()).isEqualTo(PaymentStatus.APPROVED);
        List<Booking> componentBookings = bookingRepository.findByTripOrder_IdOrderByCheckInAsc(reloadedOrder.getId());
        assertThat(componentBookings).hasSize(2)
                .allSatisfy(b -> {
                    assertThat(b.getBookingStatus()).isEqualTo(BookingStatus.CONFIRMED);
                    assertThat(b.getPartnerStatus()).isEqualTo(PartnerBookingStatus.PARTNER_CONFIRMED);
                });

        // 2. Cố tình hủy lẻ 1 chặng phòng trong Combo -> PHẢI BỊ TỪ CHỐI 400
        mockMvc.perform(post("/api/v1/bookings/{id}/cancel", componentBookings.get(0).getId())
                        .with(user(new CustomUserDetails(customer))))
                .andExpect(status().isBadRequest());

        // 3. Hủy toàn bộ đơn hợp nhất trước hạn hủy miễn phí (dep cách >= 10 ngày > 120h) -> hoàn 100%, trả chỗ tour & 2 phòng
        mockMvc.perform(post("/api/v1/trip-orders/{id}/cancel", reloadedOrder.getId())
                        .with(user(new CustomUserDetails(customer))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderStatus", is("CANCELLED")))
                .andExpect(jsonPath("$.data.paymentStatus", is("REFUND_PENDING")))
                .andExpect(jsonPath("$.data.refundAmount", is(reloadedOrder.getPaidAmount().intValue())));

        assertThat(departureRepository.findById(dep.getId()).orElseThrow().getBookedGuests()).isEqualTo(bookedBefore);
        assertThat(roomRepository.findById(lataRoom.getId()).orElseThrow().getAvailableQuantity()).isEqualTo(lataAvailBefore);
        assertThat(roomRepository.findById(vinRoom.getId()).orElseThrow().getAvailableQuantity()).isEqualTo(vinAvailBefore);
    }

    @Test
    @DisplayName("Hết hạn thanh toán TripOrder tự trả chỗ tour & phòng và chặn thanh toán VNPay đến muộn")
    void expiredTripOrder_releasesAllInventoryAndRejectsLatePayment() throws Exception {
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        Tour multiTour = tourRepository.findByTourCodeIgnoreCase("TOUR-DL-3N2D").orElseThrow();
        TourDeparture dep = departureRepository.findByTour_IdOrderByDepartureDateAsc(multiTour.getId())
                .stream()
                .filter(d -> d.getStatus() == TourDepartureStatus.OPEN
                        && d.getDepartureDate() != null
                        && !d.getDepartureDate().isBefore(LocalDate.now().plusDays(6))
                        && d.getRemainingSlots() >= 2)
                .findFirst().orElseThrow();
        TourStaySegment seg = segmentRepository.findByTour_IdOrderBySegmentOrderAsc(multiTour.getId()).get(0);
        Accommodation lata = accommodationRepository.findFirstByNameIgnoreCase("LATA Hotel & Apartments").orElseThrow();
        Room lataRoom = roomRepository.findByAccommodationAndApprovalStatus(lata, ApprovalStatus.APPROVED).get(0);

        int bookedBefore = dep.getBookedGuests();
        int roomBefore = lataRoom.getAvailableQuantity();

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
                """.formatted(multiTour.getId(), dep.getId(), seg.getId(), lata.getId(), lataRoom.getId());

        mockMvc.perform(post("/api/v1/trip-orders")
                        .with(user(new CustomUserDetails(customer)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson))
                .andExpect(status().isCreated());

        TripOrder created = tripOrderRepository.findByUserOrderByCreatedAtDesc(customer).get(0);
        Payment payment = paymentRepository.findByTripOrder_Id(created.getId()).orElseThrow();
        created.setExpireAt(LocalDateTime.now().minusMinutes(5));
        tripOrderRepository.saveAndFlush(created);

        expiryScheduler.cancelExpiredPendingPaymentBookings();

        TripOrder expired = tripOrderRepository.findById(created.getId()).orElseThrow();
        assertThat(expired.getOrderStatus()).isEqualTo(TripOrderStatus.EXPIRED);
        assertThat(expired.getPaymentStatus()).isEqualTo(PaymentStatus.EXPIRED);
        assertThat(departureRepository.findById(dep.getId()).orElseThrow().getBookedGuests()).isEqualTo(bookedBefore);
        assertThat(roomRepository.findById(lataRoom.getId()).orElseThrow().getAvailableQuantity()).isEqualTo(roomBefore);

        // Thanh toán muộn sau khi đã hết hạn -> KHÔNG xác nhận lại đơn, trả về false!
        boolean lateConfirmed = paymentService.markGatewaySuccess(payment.getVnpTxnRef(), Map.of(
                "vnp_ResponseCode", "00",
                "vnp_TransactionStatus", "00"
        ));
        assertThat(lateConfirmed).isFalse();
        assertThat(tripOrderRepository.findById(created.getId()).orElseThrow().getOrderStatus())
                .isEqualTo(TripOrderStatus.EXPIRED);
    }
}
