package com.travelmate.security;

import com.travelmate.entity.User;
import com.travelmate.repository.UserRepository;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.context.DelegatingSecurityContextRepository;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.SavedRequest;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.UUID;

/**
 * Google OAuth2 chỉ dành cho USER.
 * Partner/Admin vẫn đăng nhập bằng tài khoản hệ thống để tránh leo quyền qua OAuth.
 */
@Component
public class OAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {

    private static final int MAX_EMAIL_LENGTH = 100;
    private static final int MAX_NAME_LENGTH = 100;
    private static final int MAX_AVATAR_URL_LENGTH = 255;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final HttpSessionRequestCache requestCache = new HttpSessionRequestCache();
    private final SecurityContextRepository securityContextRepository = new DelegatingSecurityContextRepository(
            new RequestAttributeSecurityContextRepository(),
            new HttpSessionSecurityContextRepository()
    );

    public OAuth2LoginSuccessHandler(UserRepository userRepository,
                                     PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request,
                                        HttpServletResponse response,
                                        Authentication authentication) throws IOException, ServletException {
        if (!(authentication.getPrincipal() instanceof OAuth2User oAuth2User)) {
            clearAuthentication(request, response);
            response.sendRedirect("/auth/login?oauth2Error=true");
            return;
        }

        String email = normalizeEmail(oAuth2User.getAttribute("email"));
        if (email == null || email.length() > MAX_EMAIL_LENGTH || !isEmailVerified(oAuth2User)) {
            clearAuthentication(request, response);
            response.sendRedirect("/auth/login?oauth2Error=email");
            return;
        }

        User user = userRepository.findByEmail(email).orElseGet(() -> createGoogleUser(email, oAuth2User));
        if (user.getRole() != User.Role.USER) {
            clearAuthentication(request, response);
            response.sendRedirect("/auth/login?oauth2Error=role");
            return;
        }
        if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            clearAuthentication(request, response);
            response.sendRedirect("/auth/login?oauth2Error=inactive");
            return;
        }

        user = refreshGoogleProfile(user, oAuth2User);

        CustomUserDetails userDetails = new CustomUserDetails(user);
        UsernamePasswordAuthenticationToken travelMateAuth =
                new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
        // Spring Security 6 does not auto-save SecurityContextHolder mutations back to HttpSession.
        // OAuth2LoginAuthenticationFilter saved the raw OAuth2 token before calling this handler,
        // so persist the CustomUserDetails context explicitly for subsequent web requests.
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(travelMateAuth);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);

        SavedRequest savedRequest = requestCache.getRequest(request, response);
        if (savedRequest != null) {
            String targetUrl = savedRequest.getRedirectUrl();
            requestCache.removeRequest(request, response);
            response.sendRedirect(targetUrl);
            return;
        }

        response.sendRedirect("/");
    }

    private User createGoogleUser(String email, OAuth2User oAuth2User) {
        String name = truncateText(
                firstText(oAuth2User.getAttribute("name"), oAuth2User.getAttribute("given_name"), "Google User"),
                MAX_NAME_LENGTH
        );

        User user = new User();
        user.setEmail(email);
        user.setName(name);
        user.setShortName(name);
        user.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setPhone("");
        user.setRole(User.Role.USER);
        user.setStatus("ACTIVE");
        user.setAvatarUrl(safeAvatarUrl(oAuth2User.getAttribute("picture")));

        return userRepository.save(user);
    }

    private User refreshGoogleProfile(User user, OAuth2User oAuth2User) {
        String picture = safeAvatarUrl(oAuth2User.getAttribute("picture"));
        if (picture == null || picture.equals(user.getAvatarUrl())) {
            return user;
        }
        user.setAvatarUrl(picture);
        return userRepository.save(user);
    }

    private void clearAuthentication(HttpServletRequest request, HttpServletResponse response) {
        SecurityContext emptyContext = SecurityContextHolder.createEmptyContext();
        SecurityContextHolder.setContext(emptyContext);
        securityContextRepository.saveContext(emptyContext, request, response);
    }

    private boolean isEmailVerified(OAuth2User oAuth2User) {
        Object rawVerified = oAuth2User.getAttribute("email_verified");
        if (rawVerified == null) {
            return true;
        }
        if (rawVerified instanceof Boolean verified) {
            return verified;
        }
        return Boolean.parseBoolean(String.valueOf(rawVerified).trim());
    }

    private String safeAvatarUrl(Object rawPicture) {
        String picture = optionalText(rawPicture);
        if (picture == null || picture.length() > MAX_AVATAR_URL_LENGTH) {
            return null;
        }
        return picture;
    }

    private String truncateText(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength).trim();
    }

    private String normalizeEmail(Object rawEmail) {
        if (!(rawEmail instanceof String email) || email.isBlank()) {
            return null;
        }
        return email.trim().toLowerCase();
    }

    private String optionalText(Object value) {
        if (value instanceof String text && !text.isBlank()) {
            return text.trim();
        }
        return null;
    }

    private String firstText(Object... values) {
        for (Object value : values) {
            if (value instanceof String text && !text.isBlank()) {
                return text.trim();
            }
        }
        return "Google User";
    }
}
