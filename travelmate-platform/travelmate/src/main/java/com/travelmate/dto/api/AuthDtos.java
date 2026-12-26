package com.travelmate.dto.api;

import com.travelmate.entity.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank(message = "Email không được để trống")
            @Email(message = "Email không hợp lệ")
            String email,

            @NotBlank(message = "Mật khẩu không được để trống")
            String password
    ) {
    }

    public record RegisterRequest(
            @NotBlank(message = "Họ không được để trống")
            String firstName,

            @NotBlank(message = "Tên không được để trống")
            String lastName,

            @NotBlank(message = "Email không được để trống")
            @Email(message = "Email không hợp lệ")
            String email,

            String phone,

            @NotBlank(message = "Mật khẩu không được để trống")
            @Size(min = 6, message = "Mật khẩu tối thiểu 6 ký tự")
            String password
    ) {
    }

    public record UserSummaryDto(
            Long id,
            String email,
            String fullName,
            String phone,
            String avatarUrl,
            String role,
            String status,
            String partnerPropertyType,
            LocalDate dateOfBirth,
            String gender
    ) {
        public UserSummaryDto(
                Long id,
                String email,
                String fullName,
                String phone,
                String avatarUrl,
                String role,
                String status,
                String partnerPropertyType
        ) {
            this(id, email, fullName, phone, avatarUrl, role, status, partnerPropertyType, null, null);
        }

        public static UserSummaryDto from(User user) {
            return new UserSummaryDto(
                    user.getId(),
                    user.getEmail(),
                    user.getName(),
                    user.getPhone(),
                    user.getAvatarUrl(),
                    user.getRole() != null ? user.getRole().name() : "USER",
                    user.getStatus(),
                    user.getPartnerPropertyType() != null ? user.getPartnerPropertyType().name() : null,
                    user.getDateOfBirth(),
                    user.getGender()
            );
        }
    }

    public record AuthResponse(
            String token,
            String tokenType,
            UserSummaryDto user
    ) {
    }

    public record GoogleLoginRequest(
            @NotBlank(message = "Thiếu mã xác thực Google ID Token")
            String idToken,
            String portal
    ) {
    }

    public record GoogleAuthConfigDto(
            boolean enabled,
            String serverClientId
    ) {
    }
}
