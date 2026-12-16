package com.travelmate.controller.api.v1;

import com.travelmate.dto.api.AccountDtos.*;
import com.travelmate.dto.api.ApiResponse;
import com.travelmate.dto.api.AuthDtos.AuthResponse;
import com.travelmate.dto.api.AuthDtos.UserSummaryDto;
import com.travelmate.dto.api.BookingDtos.UpdateProfileRequest;
import com.travelmate.entity.User;
import com.travelmate.repository.UserRepository;
import com.travelmate.security.CustomUserDetails;
import com.travelmate.service.AccountLifecycleService;
import com.travelmate.service.FileStorageService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/api/v1/profile")
public class ProfileApiController {

    private final UserRepository userRepository;
    private final FileStorageService fileStorageService;
    private final AccountLifecycleService accountLifecycleService;

    @Autowired
    public ProfileApiController(
            UserRepository userRepository,
            FileStorageService fileStorageService,
            AccountLifecycleService accountLifecycleService
    ) {
        this.userRepository = userRepository;
        this.fileStorageService = fileStorageService;
        this.accountLifecycleService = accountLifecycleService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<UserSummaryDto>> getProfile(
            @AuthenticationPrincipal CustomUserDetails principal) {
        User user = accountLifecycleService.requireActiveUser(principal.getEmail());
        return ResponseEntity.ok(ApiResponse.ok(UserSummaryDto.from(user)));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<UserSummaryDto>> updateProfile(
            @Valid @RequestBody UpdateProfileRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        UserSummaryDto updated = accountLifecycleService.updateProfile(principal.getEmail(), request);
        return ResponseEntity.ok(ApiResponse.ok("Cập nhật hồ sơ thành công", updated));
    }

    @PostMapping("/avatar")
    public ResponseEntity<ApiResponse<UserSummaryDto>> uploadAvatar(
            @RequestParam("avatarFile") MultipartFile avatarFile,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User user = accountLifecycleService.requireActiveUser(principal.getEmail());
        if (avatarFile == null || avatarFile.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng chọn file ảnh đại diện.");
        }
        String oldUrl = user.getAvatarUrl();
        try {
            String url = fileStorageService.storeAvatar(avatarFile);
            if (url == null) {
                throw new IllegalArgumentException("Không thể xử lý file ảnh đại diện.");
            }
            user.setAvatarUrl(url);
            user = userRepository.save(user);
            if (oldUrl != null && !oldUrl.equals(url)) {
                fileStorageService.deleteFileIfManagedUpload(oldUrl);
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("Không thể tải ảnh lên: " + e.getMessage());
        }
        return ResponseEntity.ok(ApiResponse.ok("Cập nhật ảnh đại diện thành công", UserSummaryDto.from(user)));
    }

    @DeleteMapping("/avatar")
    public ResponseEntity<ApiResponse<UserSummaryDto>> deleteAvatar(
            @AuthenticationPrincipal CustomUserDetails principal) {
        UserSummaryDto updated = accountLifecycleService.removeAvatar(principal.getEmail());
        return ResponseEntity.ok(ApiResponse.ok("Đã gỡ ảnh đại diện", updated));
    }

    @GetMapping("/preferences")
    public ResponseEntity<ApiResponse<TravelPreferencesResponse>> getPreferences(
            @AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.ok(ApiResponse.ok(accountLifecycleService.getPreferences(principal.getEmail())));
    }

    @PutMapping("/preferences")
    public ResponseEntity<ApiResponse<TravelPreferencesResponse>> savePreferences(
            @RequestBody UpdateTravelPreferencesRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã lưu sở thích du lịch",
                accountLifecycleService.savePreferences(principal.getEmail(), request)
        ));
    }

    @DeleteMapping("/preferences")
    public ResponseEntity<ApiResponse<TravelPreferencesResponse>> clearPreferences(
            @AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã xóa sở thích du lịch",
                accountLifecycleService.clearPreferences(principal.getEmail())
        ));
    }

    @PostMapping("/change-password")
    public ResponseEntity<ApiResponse<AuthResponse>> changePassword(
            @RequestBody ChangePasswordRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        AuthResponse freshSession = accountLifecycleService.changePassword(principal.getEmail(), request);
        return ResponseEntity.ok(ApiResponse.ok("Đổi mật khẩu thành công", freshSession));
    }

    @GetMapping("/delete-eligibility")
    public ResponseEntity<ApiResponse<DeleteAccountEligibilityDto>> getDeleteEligibility(
            @AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.ok(ApiResponse.ok(
                accountLifecycleService.evaluateDeleteEligibility(principal.getEmail())
        ));
    }

    @PostMapping("/delete-account")
    public ResponseEntity<ApiResponse<DeleteAccountResultDto>> deleteAccount(
            @RequestBody DeleteAccountRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        try {
            DeleteAccountResultDto result = accountLifecycleService.deleteAccount(principal.getEmail(), request);
            return ResponseEntity.ok(ApiResponse.ok(result.message(), result));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiResponse.fail(ex.getMessage()));
        }
    }
}
