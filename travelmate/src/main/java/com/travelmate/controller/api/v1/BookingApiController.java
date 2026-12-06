package com.travelmate.controller.api.v1;

import com.travelmate.dto.api.ApiResponse;
import com.travelmate.dto.api.BookingDtos.BookingSummaryDto;
import com.travelmate.dto.api.BookingDtos.CreateBookingRequest;
import com.travelmate.dto.api.BookingDtos.CreateBookingResponse;
import com.travelmate.dto.api.BookingDtos.CreateReviewRequest;
import com.travelmate.dto.api.TourLinkDtos.SuggestedDayToursForBookingResponse;
import com.travelmate.entity.Booking;
import com.travelmate.entity.Payment;
import com.travelmate.entity.Room;
import com.travelmate.entity.User;
import com.travelmate.entity.enums.BookingStatus;
import com.travelmate.entity.enums.PaymentOption;
import com.travelmate.repository.PaymentRepository;
import com.travelmate.repository.UserRepository;
import com.travelmate.security.CustomUserDetails;
import com.travelmate.service.AccommodationService;
import com.travelmate.service.BookingService;
import com.travelmate.service.ReviewService;
import com.travelmate.service.TourLinkService;
import com.travelmate.service.VnpayService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/v1")
public class BookingApiController {

    private final BookingService bookingService;
    private final AccommodationService accommodationService;
    private final ReviewService reviewService;
    private final UserRepository userRepository;
    private final PaymentRepository paymentRepository;
    private final VnpayService vnpayService;
    private final TourLinkService tourLinkService;

    public BookingApiController(BookingService bookingService,
                                AccommodationService accommodationService,
                                ReviewService reviewService,
                                UserRepository userRepository,
                                PaymentRepository paymentRepository,
                                VnpayService vnpayService,
                                TourLinkService tourLinkService) {
        this.bookingService = bookingService;
        this.accommodationService = accommodationService;
        this.reviewService = reviewService;
        this.userRepository = userRepository;
        this.paymentRepository = paymentRepository;
        this.vnpayService = vnpayService;
        this.tourLinkService = tourLinkService;
    }

    @GetMapping("/bookings")
    public ResponseEntity<ApiResponse<List<BookingSummaryDto>>> myBookings(
            @AuthenticationPrincipal CustomUserDetails principal) {
        User user = findUser(principal);
        List<Booking> bookings = bookingService.getBookingsByUser(user);
        Set<Long> reviewedIds = reviewService.getReviewedBookingIds(bookings);
        List<BookingSummaryDto> result = bookings.stream()
                .map(b -> BookingSummaryDto.from(b, reviewedIds.contains(b.getId())))
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(result));
    }

    @GetMapping("/bookings/{id}")
    public ResponseEntity<ApiResponse<BookingSummaryDto>> bookingDetail(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User user = findUser(principal);
        Booking booking = bookingService.findById(id);
        if (!booking.getUser().getId().equals(user.getId())) {
            throw new org.springframework.security.access.AccessDeniedException("Không có quyền xem đơn này.");
        }
        boolean reviewed = reviewService.hasReviewed(booking.getId());
        return ResponseEntity.ok(ApiResponse.ok(BookingSummaryDto.from(booking, reviewed)));
    }

    @PostMapping("/bookings")
    public ResponseEntity<ApiResponse<CreateBookingResponse>> createBooking(
            @Valid @RequestBody CreateBookingRequest request,
            @AuthenticationPrincipal CustomUserDetails principal,
            HttpServletRequest httpRequest) {
        User user = findUser(principal);
        Room room = accommodationService.getRoomById(request.roomId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phòng."));

        PaymentOption option;
        try {
            option = PaymentOption.valueOf(request.paymentOption().trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Phương thức thanh toán không hợp lệ.");
        }

        Booking booking = bookingService.createBooking(
                user,
                room,
                room.getAccommodation(),
                request.customerName(),
                request.customerPhone(),
                request.customerEmail(),
                request.checkIn(),
                request.checkOut(),
                request.adults(),
                request.children(),
                request.roomQuantity(),
                option,
                request.voucherCode(),
                request.partnerVoucherCode()
        );

        String vnpayUrl = buildVnpayUrlIfConfigured(booking, httpRequest);
        CreateBookingResponse response = new CreateBookingResponse(
                BookingSummaryDto.from(booking, false),
                vnpayUrl
        );
        return ResponseEntity.ok(ApiResponse.ok("Tạo đơn đặt phòng thành công", response));
    }

    @PostMapping("/bookings/{id}/cancel")
    public ResponseEntity<ApiResponse<BookingSummaryDto>> cancelBooking(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User user = findUser(principal);
        Booking updated = bookingService.cancelBooking(id, user);
        boolean reviewed = reviewService.hasReviewed(updated.getId());
        return ResponseEntity.ok(ApiResponse.ok("Đã hủy đơn đặt phòng", BookingSummaryDto.from(updated, reviewed)));
    }

    @PostMapping("/bookings/{id}/rebook")
    public ResponseEntity<ApiResponse<BookingService.RebookDraft>> rebook(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User user = findUser(principal);
        BookingService.RebookDraft draft = bookingService.prepareRebook(id, user);
        return ResponseEntity.ok(ApiResponse.ok("Đã chuẩn bị thông tin đặt lại phòng", draft));
    }

    @GetMapping("/bookings/{id}/suggested-day-tours")
    public ResponseEntity<ApiResponse<SuggestedDayToursForBookingResponse>> suggestedDayTours(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User user = findUser(principal);
        return ResponseEntity.ok(ApiResponse.ok(
                tourLinkService.getSuggestedDayToursForBooking(id, user)));
    }

    @PostMapping("/bookings/{id}/review")
    public ResponseEntity<ApiResponse<String>> createReview(
            @PathVariable Long id,
            @Valid @RequestBody CreateReviewRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User user = findUser(principal);
        reviewService.createReview(user, id, request.rating(), request.comment());
        return ResponseEntity.ok(ApiResponse.ok("Cảm ơn bạn đã đánh giá!", "OK"));
    }

    @GetMapping("/payments/vnpay-url/{bookingId}")
    public ResponseEntity<ApiResponse<Map<String, String>>> getVnpayUrl(
            @PathVariable Long bookingId,
            @AuthenticationPrincipal CustomUserDetails principal,
            HttpServletRequest httpRequest) {
        User user = findUser(principal);
        Booking booking = bookingService.findById(bookingId);
        if (!booking.getUser().getId().equals(user.getId())) {
            throw new org.springframework.security.access.AccessDeniedException("Bạn không có quyền thanh toán đơn này.");
        }
        if (booking.getBookingStatus() != BookingStatus.PENDING_PAYMENT) {
            throw new IllegalArgumentException("Đơn đặt phòng này không ở trạng thái chờ thanh toán.");
        }
        String url = buildVnpayUrlIfConfigured(booking, httpRequest);
        if (url == null) {
            throw new IllegalStateException("VNPAY Sandbox chưa được cấu hình (thiếu VNPAY_TMN_CODE / VNPAY_HASH_SECRET).");
        }
        return ResponseEntity.ok(ApiResponse.ok(Map.of("paymentUrl", url)));
    }

    private User findUser(CustomUserDetails principal) {
        return userRepository.findByEmail(principal.getEmail())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản."));
    }

    private String buildVnpayUrlIfConfigured(Booking booking, HttpServletRequest request) {
        Payment payment = paymentRepository.findByBooking(booking).orElse(null);
        if (payment == null || payment.getVnpTxnRef() == null) {
            return null;
        }
        try {
            String orderInfo = "TravelMate Booking " + booking.getBookingCode();
            String ip = request.getRemoteAddr() != null ? request.getRemoteAddr() : "127.0.0.1";
            return vnpayService.createPaymentUrl(
                    payment.getVnpTxnRef(),
                    payment.getAmount().longValue(),
                    orderInfo,
                    ip,
                    booking.getExpireAt()
            );
        } catch (IllegalStateException ex) {
            return null;
        }
    }
}
