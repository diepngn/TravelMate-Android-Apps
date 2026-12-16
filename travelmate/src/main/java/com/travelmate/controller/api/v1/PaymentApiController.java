package com.travelmate.controller.api.v1;

import com.travelmate.dto.api.ApiResponse;
import com.travelmate.entity.User;
import com.travelmate.repository.UserRepository;
import com.travelmate.security.CustomUserDetails;
import com.travelmate.service.PaymentService;
import com.travelmate.service.PaymentService.PaymentVerificationResult;
import com.travelmate.service.VnpayService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentApiController {

    private final PaymentService paymentService;
    private final UserRepository userRepository;
    private final VnpayService vnpayService;

    public PaymentApiController(PaymentService paymentService,
                                UserRepository userRepository,
                                VnpayService vnpayService) {
        this.paymentService = paymentService;
        this.userRepository = userRepository;
        this.vnpayService = vnpayService;
    }

    @GetMapping("/gateway-info")
    public ResponseEntity<ApiResponse<Map<String, Object>>> gatewayInfo(
            @AuthenticationPrincipal CustomUserDetails principal,
            HttpServletRequest request) {
        findUser(principal);
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("gatewayConfigured", vnpayService.isGatewayConfigured());
        info.put("maskedTmnCode", vnpayService.getMaskedTmnCode());
        info.put("resolvedReturnUrl", vnpayService.resolveReturnUrl(request));
        info.put("androidReturnUri", vnpayService.getConfiguredAndroidReturnUri());
        info.put("queryDrSupported", vnpayService.isGatewayConfigured());
        return ResponseEntity.ok(ApiResponse.ok(info));
    }

    @GetMapping("/status/{vnpTxnRef}")
    public ResponseEntity<ApiResponse<PaymentVerificationResult>> getStatus(
            @PathVariable String vnpTxnRef,
            @RequestParam(defaultValue = "true") boolean queryGateway,
            @AuthenticationPrincipal CustomUserDetails principal,
            HttpServletRequest request) {
        User user = findUser(principal);
        PaymentVerificationResult result = paymentService.verifyAndSyncStatusForUser(
                vnpTxnRef, user, extractClientIp(request), queryGateway);
        return ResponseEntity.ok(ApiResponse.ok(result));
    }

    @PostMapping("/{vnpTxnRef}/query-dr")
    public ResponseEntity<ApiResponse<PaymentVerificationResult>> triggerQueryDr(
            @PathVariable String vnpTxnRef,
            @AuthenticationPrincipal CustomUserDetails principal,
            HttpServletRequest request) {
        User user = findUser(principal);
        PaymentVerificationResult result = paymentService.verifyAndSyncStatusForUser(
                vnpTxnRef, user, extractClientIp(request), true);
        return ResponseEntity.ok(ApiResponse.ok(result));
    }

    @PostMapping("/verify-return")
    public ResponseEntity<ApiResponse<PaymentVerificationResult>> verifyReturn(
            @RequestBody Map<String, String> vnpParams,
            @AuthenticationPrincipal CustomUserDetails principal,
            HttpServletRequest request) {
        User user = findUser(principal);
        PaymentVerificationResult result = paymentService.verifySignedReturnForUser(
                vnpParams, user, extractClientIp(request));
        return ResponseEntity.ok(ApiResponse.ok(result));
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
}
