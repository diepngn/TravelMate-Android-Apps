package com.travelmate.controller.api.v1;

import com.travelmate.dto.api.ApiResponse;
import com.travelmate.dto.api.BookingDtos.BookingQuoteRequest;
import com.travelmate.dto.api.BookingDtos.BookingQuoteResponse;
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
import com.travelmate.service.PaymentService;
import com.travelmate.service.ReviewService;
import com.travelmate.service.TourLinkService;
import com.travelmate.service.VnpayService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.HashMap;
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
    private PaymentService paymentService;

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

    @Autowired(required = false)
    public void setPaymentService(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping("/bookings")
    public ResponseEntity<ApiResponse<List<BookingSummaryDto>>> myBookings(
            @RequestParam(defaultValue = "false") boolean includeTripStays,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User user = findUser(principal);
        List<Booking> rawBookings = bookingService.getBookingsByUser(user);
        List<Booking> bookings = includeTripStays
                ? rawBookings
                : rawBookings.stream().filter(b -> b.getTripOrder() == null).toList();
        Set<Long> reviewedIds = reviewService.getReviewedBookingIds(bookings);
        Map<Long, Payment> paymentMap = new HashMap<>();
        if (!bookings.isEmpty()) {
            List<Long> bookingIds = bookings.stream().map(Booking::getId).toList();
            for (Payment p : paymentRepository.findByBooking_IdIn(bookingIds)) {
                if (p.getBooking() != null) {
                    paymentMap.putIfAbsent(p.getBooking().getId(), p);
                }
            }
        }
        List<BookingSummaryDto> result = bookings.stream()
                .map(b -> BookingSummaryDto.from(b, reviewedIds.contains(b.getId()), paymentMap.get(b.getId())))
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
        Payment payment = paymentRepository.findByBooking(booking).orElse(null);
        return ResponseEntity.ok(ApiResponse.ok(BookingSummaryDto.from(booking, reviewed, payment)));
    }

    @PostMapping("/bookings/quote")
    public ResponseEntity<ApiResponse<BookingQuoteResponse>> quoteBooking(
            @Valid @RequestBody BookingQuoteRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User user = principal != null ? findUser(principal) : null;
        return ResponseEntity.ok(ApiResponse.ok(bookingService.quoteBooking(request, user)));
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
                request.partnerVoucherCode(),
                request.childrenAges(),
                request.extraBedCount(),
                request.roomAllocations(),
                request.expectedTotalAmount(),
                request.quoteSignature(),
                request.requireExplicitAges()
        );

        Payment payment = paymentRepository.findByBooking(booking).orElse(null);
        String vnpayUrl = buildVnpayUrlIfConfigured(booking, payment, httpRequest);
        Payment refreshedPayment = paymentRepository.findByBooking(booking).orElse(payment);
        CreateBookingResponse response = new CreateBookingResponse(
                BookingSummaryDto.from(booking, false, refreshedPayment),
                vnpayUrl,
                refreshedPayment != null ? refreshedPayment.getVnpTxnRef() : null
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
        Payment payment = paymentRepository.findByBooking(updated).orElse(null);
        return ResponseEntity.ok(ApiResponse.ok("Đã hủy đơn đặt phòng", BookingSummaryDto.from(updated, reviewed, payment)));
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
        if (booking.getTripOrder() != null) {
            throw new IllegalArgumentException(
                    "Đơn phòng này nằm trong đơn tổng " + booking.getTripOrder().getTripCode()
                            + ". Vui lòng thanh toán qua đơn Tour & Combo.");
        }
        if (booking.getBookingStatus() != BookingStatus.PENDING_PAYMENT) {
            throw new IllegalArgumentException("Đơn đặt phòng này không ở trạng thái chờ thanh toán.");
        }
        if (booking.getExpireAt() != null && booking.getExpireAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Phiên giữ phòng đã hết hạn thanh toán. Vui lòng đặt lại.");
        }
        Payment payment = paymentRepository.findByBooking(booking)
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy thông tin giao dịch thanh toán."));
        String ip = extractClientIp(httpRequest);
        if (paymentService != null) {
            payment = paymentService.preparePaymentForLaunch(payment, ip);
        }
        String url = buildVnpayUrlIfConfigured(booking, payment, httpRequest);
        if (url == null) {
            throw new IllegalStateException("VNPAY Sandbox chưa được cấu hình (thiếu VNPAY_TMN_CODE / VNPAY_HASH_SECRET).");
        }
        return ResponseEntity.ok(ApiResponse.ok(Map.of(
                "paymentUrl", url,
                "vnpTxnRef", payment.getVnpTxnRef()
        )));
    }

    private User findUser(CustomUserDetails principal) {
        return userRepository.findByEmail(principal.getEmail())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản."));
    }

    private String extractClientIp(HttpServletRequest request) {
        if (request == null) return "127.0.0.1";
        String fwd = request.getHeader("X-Forwarded-For");
        if (fwd != null && !fwd.isBlank()) {
            return fwd.split(",")[0].trim();
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "127.0.0.1";
    }

    private String buildVnpayUrlIfConfigured(Booking booking, Payment payment, HttpServletRequest request) {
        if (payment == null || payment.getVnpTxnRef() == null) {
            return null;
        }
        try {
            if (paymentService != null && payment.getVnpayLaunchedAt() == null) {
                payment = paymentService.preparePaymentForLaunch(payment, extractClientIp(request));
            }
            String orderInfo = "TravelMate Booking " + booking.getBookingCode();
            String ip = extractClientIp(request);
            String effectiveReturnUrl = vnpayService.resolveReturnUrl(request);
            return vnpayService.createPaymentUrl(
                    payment.getVnpTxnRef(),
                    payment.getAmount().longValue(),
                    orderInfo,
                    ip,
                    booking.getExpireAt(),
                    effectiveReturnUrl
            );
        } catch (IllegalStateException ex) {
            return null;
        }
    }
}
