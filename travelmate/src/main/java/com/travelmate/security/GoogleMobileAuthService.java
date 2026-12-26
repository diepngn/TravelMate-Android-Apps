package com.travelmate.security;

import com.travelmate.dto.api.AuthDtos.AuthResponse;
import com.travelmate.dto.api.AuthDtos.GoogleAuthConfigDto;
import com.travelmate.dto.api.AuthDtos.UserSummaryDto;
import com.travelmate.entity.User;
import com.travelmate.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class GoogleMobileAuthService {

    private static final String GOOGLE_JWK_SET_URI = "https://www.googleapis.com/oauth2/v3/certs";
    private static final Set<String> VALID_GOOGLE_ISSUERS = Set.of(
            "https://accounts.google.com",
            "accounts.google.com"
    );
    private static final int MAX_EMAIL_LENGTH = 100;
    private static final int MAX_NAME_LENGTH = 100;
    private static final int MAX_AVATAR_URL_LENGTH = 255;

    @FunctionalInterface
    public interface GoogleTokenClaimsVerifier {
        GoogleVerifiedClaims verify(String idToken, String expectedClientId);
    }

    public record GoogleVerifiedClaims(
            String email,
            boolean emailVerified,
            String name,
            String picture
    ) {
    }

    public enum Portal {
        CUSTOMER,
        PARTNER;

        public static Portal parse(String raw) {
            if (!StringUtils.hasText(raw)) {
                return CUSTOMER;
            }
            String normalized = raw.trim().toUpperCase(Locale.ROOT);
            return switch (normalized) {
                case "CUSTOMER", "USER" -> CUSTOMER;
                case "PARTNER" -> PARTNER;
                default -> throw new IllegalArgumentException("Cổng đăng nhập không hợp lệ: " + raw);
            };
        }
    }

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final boolean googleOAuthEnabled;
    private final String googleClientId;
    private final GoogleTokenClaimsVerifier tokenClaimsVerifier;

    @Autowired
    public GoogleMobileAuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider,
            @Value("${travelmate.oauth2.google.enabled:true}") boolean googleOAuthEnabled,
            @Value("${travelmate.oauth2.google.client-id:}") String googleClientId) {
        this(
                userRepository,
                passwordEncoder,
                jwtTokenProvider,
                googleOAuthEnabled,
                googleClientId,
                defaultJwtVerifier()
        );
    }

    GoogleMobileAuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider,
            boolean googleOAuthEnabled,
            String googleClientId,
            GoogleTokenClaimsVerifier tokenClaimsVerifier) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.googleOAuthEnabled = googleOAuthEnabled;
        this.googleClientId = googleClientId != null ? googleClientId.trim() : "";
        this.tokenClaimsVerifier = tokenClaimsVerifier;
    }

    public GoogleAuthConfigDto getPublicConfig() {
        boolean configured = googleOAuthEnabled && StringUtils.hasText(googleClientId);
        return new GoogleAuthConfigDto(configured, configured ? googleClientId : null);
    }

    public AuthResponse authenticate(String rawIdToken, String rawPortal) {
        if (!googleOAuthEnabled || !StringUtils.hasText(googleClientId)) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Google Login chưa được bật cấu hình Client ID trên máy chủ."
            );
        }
        if (!StringUtils.hasText(rawIdToken)) {
            throw new IllegalArgumentException("Thiếu mã xác thực Google ID Token.");
        }

        Portal portal = Portal.parse(rawPortal);
        GoogleVerifiedClaims claims = tokenClaimsVerifier.verify(rawIdToken.trim(), googleClientId);

        String email = normalizeEmail(claims.email());
        if (email == null || email.length() > MAX_EMAIL_LENGTH || !claims.emailVerified()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Tài khoản Google chưa xác minh email hợp lệ."
            );
        }

        User user = resolveUserForPortal(email, claims, portal);
        user = refreshGoogleAvatar(user, claims.picture());

        String token = jwtTokenProvider.generateToken(
                user.getEmail(),
                user.getRole().name(),
                user.getId(),
                user.getSafeTokenVersion()
        );
        return new AuthResponse(token, "Bearer", UserSummaryDto.from(user));
    }

    private User resolveUserForPortal(String email, GoogleVerifiedClaims claims, Portal portal) {
        if (portal == Portal.PARTNER) {
            User existing = userRepository.findByEmail(email).orElseThrow(() ->
                    new ResponseStatusException(
                            HttpStatus.FORBIDDEN,
                            "Email Google này chưa được cấp quyền tài khoản Đối tác (PARTNER). Vui lòng liên hệ Admin hoặc dùng tài khoản Đối tác đã đăng ký."
                    )
            );
            if (existing.getRole() != User.Role.PARTNER) {
                if (existing.getRole() == User.Role.USER) {
                    throw new ResponseStatusException(
                            HttpStatus.FORBIDDEN,
                            "Email này đang là tài khoản Khách hàng (USER). Vui lòng sử dụng app TravelMate bản Khách hàng!"
                    );
                }
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "App Partner chỉ dành cho tài khoản PARTNER."
                );
            }
            ensureActive(existing);
            return existing;
        }

        User user = userRepository.findByEmail(email).orElseGet(() -> createCustomerUser(email, claims));
        if (user.getRole() != User.Role.USER) {
            if (user.getRole() == User.Role.PARTNER) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Tài khoản Đối tác vui lòng sử dụng ứng dụng TravelMate Partner."
                );
            }
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Tài khoản Quản trị vui lòng sử dụng cổng quản trị Web."
            );
        }
        ensureActive(user);
        return user;
    }

    private void ensureActive(User user) {
        if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Tài khoản hiện đang bị khóa hoặc ngừng hoạt động."
            );
        }
    }

    private User createCustomerUser(String email, GoogleVerifiedClaims claims) {
        String displayName = truncateText(
                StringUtils.hasText(claims.name()) ? claims.name().trim() : "Google User",
                MAX_NAME_LENGTH
        );
        User user = new User();
        user.setEmail(email);
        user.setName(displayName);
        user.setShortName(displayName);
        user.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setPhone("");
        user.setRole(User.Role.USER);
        user.setStatus("ACTIVE");
        user.setAvatarUrl(safeAvatarUrl(claims.picture()));
        return userRepository.save(user);
    }

    private User refreshGoogleAvatar(User user, String rawPicture) {
        String picture = safeAvatarUrl(rawPicture);
        if (picture == null || picture.equals(user.getAvatarUrl())) {
            return user;
        }
        user.setAvatarUrl(picture);
        return userRepository.save(user);
    }

    private static GoogleTokenClaimsVerifier defaultJwtVerifier() {
        final JwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(GOOGLE_JWK_SET_URI).build();
        return (idToken, expectedClientId) -> {
            Jwt jwt;
            try {
                jwt = decoder.decode(idToken);
            } catch (JwtException ex) {
                throw new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Mã xác thực Google không hợp lệ hoặc đã hết hạn."
                );
            }

            String issuer = jwt.getIssuer() != null
                    ? jwt.getIssuer().toString()
                    : jwt.getClaimAsString("iss");
            if (issuer == null || !VALID_GOOGLE_ISSUERS.contains(issuer)) {
                throw new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Nguồn cấp mã xác thực Google không hợp lệ."
                );
            }

            List<String> audiences = jwt.getAudience();
            if (audiences == null || !audiences.contains(expectedClientId)) {
                throw new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Mã Google ID Token không khớp Client ID của TravelMate."
                );
            }

            String email = jwt.getClaimAsString("email");
            Boolean verified = jwt.getClaimAsBoolean("email_verified");
            if (verified == null) {
                Object rawVerified = jwt.getClaim("email_verified");
                verified = rawVerified != null && Boolean.parseBoolean(String.valueOf(rawVerified));
            }
            String name = jwt.getClaimAsString("name");
            String picture = jwt.getClaimAsString("picture");
            return new GoogleVerifiedClaims(email, Boolean.TRUE.equals(verified), name, picture);
        };
    }

    private String normalizeEmail(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        return raw.trim().toLowerCase(Locale.ROOT);
    }

    private String safeAvatarUrl(String rawPicture) {
        if (!StringUtils.hasText(rawPicture)) {
            return null;
        }
        String trimmed = rawPicture.trim();
        return trimmed.length() <= MAX_AVATAR_URL_LENGTH ? trimmed : null;
    }

    private String truncateText(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength).trim();
    }
}
