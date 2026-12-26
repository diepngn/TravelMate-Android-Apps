package com.travelmate.controller.api.v1;

import com.travelmate.dto.api.ApiResponse;
import com.travelmate.dto.api.AuthDtos.AuthResponse;
import com.travelmate.dto.api.AuthDtos.GoogleAuthConfigDto;
import com.travelmate.dto.api.AuthDtos.GoogleLoginRequest;
import com.travelmate.dto.api.AuthDtos.LoginRequest;
import com.travelmate.dto.api.AuthDtos.RegisterRequest;
import com.travelmate.dto.api.AuthDtos.UserSummaryDto;
import com.travelmate.entity.User;
import com.travelmate.repository.UserRepository;
import com.travelmate.security.CustomUserDetails;
import com.travelmate.security.GoogleMobileAuthService;
import com.travelmate.security.JwtTokenProvider;
import com.travelmate.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthApiController {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;
    private final UserService userService;
    private final UserRepository userRepository;
    private final GoogleMobileAuthService googleMobileAuthService;

    public AuthApiController(AuthenticationManager authenticationManager,
                             JwtTokenProvider jwtTokenProvider,
                             UserService userService,
                             UserRepository userRepository,
                             GoogleMobileAuthService googleMobileAuthService) {
        this.authenticationManager = authenticationManager;
        this.jwtTokenProvider = jwtTokenProvider;
        this.userService = userService;
        this.userRepository = userRepository;
        this.googleMobileAuthService = googleMobileAuthService;
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request) {
        String email = request.email().trim().toLowerCase();
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, request.password()));
        CustomUserDetails principal = (CustomUserDetails) authentication.getPrincipal();
        User user = userRepository.findByEmail(principal.getEmail())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản."));

        String token = jwtTokenProvider.generateToken(
                user.getEmail(),
                user.getRole().name(),
                user.getId(),
                user.getSafeTokenVersion()
        );
        AuthResponse response = new AuthResponse(token, "Bearer", UserSummaryDto.from(user));
        return ResponseEntity.ok(ApiResponse.ok("Đăng nhập thành công", response));
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userService.existsByEmail(email)) {
            throw new IllegalArgumentException("Email này đã được đăng ký.");
        }
        User user = userService.register(
                request.firstName(),
                request.lastName(),
                email,
                request.phone(),
                request.password()
        );
        String token = jwtTokenProvider.generateToken(
                user.getEmail(),
                user.getRole().name(),
                user.getId(),
                user.getSafeTokenVersion()
        );
        AuthResponse response = new AuthResponse(token, "Bearer", UserSummaryDto.from(user));
        return ResponseEntity.ok(ApiResponse.ok("Đăng ký thành công", response));
    }

    @GetMapping("/google/config")
    public ResponseEntity<ApiResponse<GoogleAuthConfigDto>> googleConfig() {
        return ResponseEntity.ok(ApiResponse.ok(googleMobileAuthService.getPublicConfig()));
    }

    @PostMapping("/google")
    public ResponseEntity<ApiResponse<AuthResponse>> googleLogin(@Valid @RequestBody GoogleLoginRequest request) {
        AuthResponse response = googleMobileAuthService.authenticate(request.idToken(), request.portal());
        return ResponseEntity.ok(ApiResponse.ok("Đăng nhập Google thành công", response));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserSummaryDto>> me(@AuthenticationPrincipal CustomUserDetails principal) {
        User user = userRepository.findByEmail(principal.getEmail())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản."));
        return ResponseEntity.ok(ApiResponse.ok(UserSummaryDto.from(user)));
    }
}
