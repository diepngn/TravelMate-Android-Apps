package com.travelmate.controller.api.v1;

import com.travelmate.dto.api.ApiResponse;
import com.travelmate.dto.api.AuthDtos.UserSummaryDto;
import com.travelmate.dto.api.BookingDtos.UpdateProfileRequest;
import com.travelmate.entity.User;
import com.travelmate.repository.UserRepository;
import com.travelmate.security.CustomUserDetails;
import com.travelmate.service.FileStorageService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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

    public ProfileApiController(UserRepository userRepository, FileStorageService fileStorageService) {
        this.userRepository = userRepository;
        this.fileStorageService = fileStorageService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<UserSummaryDto>> getProfile(
            @AuthenticationPrincipal CustomUserDetails principal) {
        User user = userRepository.findByEmail(principal.getEmail())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản."));
        return ResponseEntity.ok(ApiResponse.ok(UserSummaryDto.from(user)));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<UserSummaryDto>> updateProfile(
            @Valid @RequestBody UpdateProfileRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User user = userRepository.findByEmail(principal.getEmail())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản."));
        String trimmedName = request.fullName().trim();
        if (!trimmedName.isEmpty()) {
            user.setName(trimmedName);
            user.setShortName(trimmedName);
        }
        String phone = request.phone() != null ? request.phone().trim() : "";
        user.setPhone(phone.isEmpty() ? null : phone);
        User saved = userRepository.save(user);
        return ResponseEntity.ok(ApiResponse.ok("Cập nhật hồ sơ thành công", UserSummaryDto.from(saved)));
    }

    @PostMapping("/avatar")
    public ResponseEntity<ApiResponse<UserSummaryDto>> uploadAvatar(
            @RequestParam("avatarFile") MultipartFile avatarFile,
            @AuthenticationPrincipal CustomUserDetails principal) {
        User user = userRepository.findByEmail(principal.getEmail())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản."));
        if (avatarFile != null && !avatarFile.isEmpty()) {
            try {
                String url = fileStorageService.storeAvatar(avatarFile);
                if (url != null) {
                    user.setAvatarUrl(url);
                    user = userRepository.save(user);
                }
            } catch (IOException e) {
                throw new IllegalArgumentException("Không thể tải ảnh lên: " + e.getMessage());
            }
        }
        return ResponseEntity.ok(ApiResponse.ok("Cập nhật ảnh đại diện thành công", UserSummaryDto.from(user)));
    }
}
