package com.travelmate.controller.api.v1;

import com.travelmate.dto.api.ApiResponse;
import com.travelmate.dto.api.TourDtos.CreateTourReviewRequest;
import com.travelmate.dto.api.TourDtos.TourReviewDto;
import com.travelmate.dto.api.TripOrderDtos.*;
import com.travelmate.entity.User;
import com.travelmate.entity.enums.TripOrderType;
import com.travelmate.repository.UserRepository;
import com.travelmate.security.CustomUserDetails;
import com.travelmate.service.TourReviewService;
import com.travelmate.service.TripBookingService;
import com.travelmate.service.VnpayService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/trip-orders")
public class TripOrderApiController {

    private final TripBookingService tripBookingService;
    private final UserRepository userRepository;
    private final TourReviewService tourReviewService;
    private VnpayService vnpayService;

    public TripOrderApiController(TripBookingService tripBookingService,
                                  UserRepository userRepository) {
        this(tripBookingService, userRepository, null);
    }

    @Autowired
    public TripOrderApiController(TripBookingService tripBookingService,
                                  UserRepository userRepository,
                                  TourReviewService tourReviewService) {
        this.tripBookingService = tripBookingService;
        this.userRepository = userRepository;
        this.tourReviewService = tourReviewService;
    }

    @Autowired(required = false)
    public void setVnpayService(VnpayService vnpayService) {
        this.vnpayService = vnpayService;
    }

    @PostMapping("/quote")
    public ResponseEntity<ApiResponse<TripOrderQuoteResponse>> quote(
            @Valid @RequestBody TripOrderQuoteRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User user = principal != null ? findUser(principal) : null;
        return ResponseEntity.ok(ApiResponse.ok(tripBookingService.quoteTripOrder(request, user)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<TripOrderDetailDto>> create(
            @Valid @RequestBody TripOrderCreateRequest request,
            @AuthenticationPrincipal CustomUserDetails principal,
            HttpServletRequest httpRequest) {
        User user = findUser(principal);
        String clientIp = extractClientIp(httpRequest);
        String returnUrlOverride = vnpayService != null ? vnpayService.resolveReturnUrl(httpRequest) : null;
        TripOrderDetailDto created = tripBookingService.createTripOrder(request, user, clientIp, returnUrlOverride);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Tạo đơn đặt tour / combo thành công", created));
    }

    @GetMapping("/vouchers")
    public ResponseEntity<ApiResponse<List<TripOrderVoucherOptionDto>>> availableVouchers(
            @RequestParam(defaultValue = "0") java.math.BigDecimal amount,
            @RequestParam(required = false) String orderType) {
        TripOrderType resolvedType = TripOrderType.TOUR_ONLY;
        if (orderType != null && !orderType.isBlank()) {
            try {
                resolvedType = TripOrderType.valueOf(orderType.trim().toUpperCase());
            } catch (IllegalArgumentException ignored) {
            }
        }
        return ResponseEntity.ok(ApiResponse.ok(
                tripBookingService.getVoucherOptionsForTripOrder(amount, resolvedType)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<TripOrderSummaryDto>>> myOrders(
            @AuthenticationPrincipal CustomUserDetails principal) {
        User user = findUser(principal);
        return ResponseEntity.ok(ApiResponse.ok(tripBookingService.getTripOrdersForUser(user)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<TripOrderDetailDto>> detail(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal,
            HttpServletRequest httpRequest) {
        User user = findUser(principal);
        String returnUrlOverride = vnpayService != null ? vnpayService.resolveReturnUrl(httpRequest) : null;
        return ResponseEntity.ok(ApiResponse.ok(
                tripBookingService.getTripOrderDetail(id, user, extractClientIp(httpRequest), returnUrlOverride)));
    }

    @GetMapping("/{id}/vnpay-url")
    public ResponseEntity<ApiResponse<Map<String, String>>> getVnpayUrl(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal,
            HttpServletRequest httpRequest) {
        User user = findUser(principal);
        String returnUrlOverride = vnpayService != null ? vnpayService.resolveReturnUrl(httpRequest) : null;
        Map<String, String> payload = tripBookingService.generateVnpayLaunchPayloadForTripOrder(
                id, user, extractClientIp(httpRequest), returnUrlOverride);
        return ResponseEntity.ok(ApiResponse.ok(payload));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<TripOrderDetailDto>> cancel(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User user = findUser(principal);
        TripOrderDetailDto cancelled = tripBookingService.cancelTripOrder(id, user);
        return ResponseEntity.ok(ApiResponse.ok("Đã hủy đơn đặt tour / combo", cancelled));
    }

    @PostMapping("/{id}/review")
    public ResponseEntity<ApiResponse<TourReviewDto>> reviewTour(
            @PathVariable Long id,
            @Valid @RequestBody CreateTourReviewRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        if (tourReviewService == null) {
            throw new IllegalStateException("Chức năng đánh giá tour chưa sẵn sàng.");
        }
        User user = findUser(principal);
        TourReviewDto created = tourReviewService.createReviewForTripOrder(
                id, user, request.rating(), request.comment());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Cảm ơn bạn đã đánh giá tour!", created));
    }

    private User findUser(CustomUserDetails principal) {
        return userRepository.findByEmail(principal.getEmail())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản."));
    }

    private String extractClientIp(HttpServletRequest request) {
        if (request == null) {
            return "127.0.0.1";
        }
        String ip = request.getHeader("X-Forwarded-For");
        if (ip != null && !ip.isBlank()) {
            return ip.split(",")[0].trim();
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "127.0.0.1";
    }
}
