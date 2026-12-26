package com.travelmate.security;

import com.travelmate.dto.api.AuthDtos.AuthResponse;
import com.travelmate.dto.api.AuthDtos.GoogleAuthConfigDto;
import com.travelmate.entity.User;
import com.travelmate.entity.enums.PropertyType;
import com.travelmate.repository.UserRepository;
import com.travelmate.security.GoogleMobileAuthService.GoogleVerifiedClaims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("GoogleMobileAuthService - Customer & Partner Google Sign-In")
class GoogleMobileAuthServiceTest {

    private static final String TEST_CLIENT_ID = "411737721793-testclient.apps.googleusercontent.com";

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;

    private JwtTokenProvider jwtTokenProvider;
    private GoogleVerifiedClaims nextClaims;
    private GoogleMobileAuthService service;

    @BeforeEach
    void setUp() {
        jwtTokenProvider = new JwtTokenProvider(
                "TravelMateSuperSecretKeyForJwtAuthentication2026DevelopmentOnly!",
                604800000L
        );
        service = new GoogleMobileAuthService(
                userRepository,
                passwordEncoder,
                jwtTokenProvider,
                true,
                TEST_CLIENT_ID,
                (token, expectedAudience) -> {
                    assertThat(expectedAudience).isEqualTo(TEST_CLIENT_ID);
                    return nextClaims;
                }
        );
    }

    @Test
    void publicConfigExposesOnlyEnabledAndClientIdWithoutSecret() {
        GoogleAuthConfigDto config = service.getPublicConfig();
        assertThat(config.enabled()).isTrue();
        assertThat(config.serverClientId()).isEqualTo(TEST_CLIENT_ID);
    }

    @Test
    void customerGoogleLoginCreatesUserAndIssuesJwt() {
        nextClaims = new GoogleVerifiedClaims(" New.Customer@gmail.com ", true, "Khach Google", "https://lh3.googleusercontent.com/avatar");
        when(userRepository.findByEmail("new.customer@gmail.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode(any())).thenReturn("encoded-pw");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(77L);
            return u;
        });

        AuthResponse response = service.authenticate("valid-google-id-token", "CUSTOMER");

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getRole()).isEqualTo(User.Role.USER);
        assertThat(captor.getValue().getStatus()).isEqualTo("ACTIVE");
        assertThat(response.token()).isNotBlank();
        assertThat(jwtTokenProvider.validateToken(response.token())).isTrue();
        assertThat(jwtTokenProvider.getEmailFromToken(response.token())).isEqualTo("new.customer@gmail.com");
        assertThat(response.user().role()).isEqualTo("USER");
    }

    @Test
    void customerPortalRejectsPartnerAccount() {
        User partner = user(10L, "partner@travelmate.vn", User.Role.PARTNER, "ACTIVE");
        nextClaims = new GoogleVerifiedClaims("partner@travelmate.vn", true, "Partner", null);
        when(userRepository.findByEmail("partner@travelmate.vn")).thenReturn(Optional.of(partner));

        assertThatThrownBy(() -> service.authenticate("valid-token", "CUSTOMER"))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void partnerGoogleLoginSucceedsForExistingActivePartner() {
        User partner = user(20L, "partner.hotel@gmail.com", User.Role.PARTNER, "ACTIVE");
        partner.setPartnerPropertyType(PropertyType.HOTEL);
        nextClaims = new GoogleVerifiedClaims("partner.hotel@gmail.com", true, "Hotel Owner", "https://lh3.googleusercontent.com/partner");
        when(userRepository.findByEmail("partner.hotel@gmail.com")).thenReturn(Optional.of(partner));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthResponse response = service.authenticate("valid-partner-token", "PARTNER");

        assertThat(response.user().role()).isEqualTo("PARTNER");
        assertThat(response.user().email()).isEqualTo("partner.hotel@gmail.com");
        assertThat(jwtTokenProvider.validateToken(response.token())).isTrue();
    }

    @Test
    void partnerPortalRejectsUnknownOrCustomerEmailWithoutAutoCreatingPartner() {
        nextClaims = new GoogleVerifiedClaims("random@gmail.com", true, "Random", null);
        when(userRepository.findByEmail("random@gmail.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.authenticate("valid-token", "PARTNER"))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        User customer = user(30L, "cust@gmail.com", User.Role.USER, "ACTIVE");
        nextClaims = new GoogleVerifiedClaims("cust@gmail.com", true, "Customer", null);
        when(userRepository.findByEmail("cust@gmail.com")).thenReturn(Optional.of(customer));

        assertThatThrownBy(() -> service.authenticate("valid-token", "PARTNER"))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void unverifiedGoogleEmailIsRejectedWithUnauthorized() {
        nextClaims = new GoogleVerifiedClaims("unverified@gmail.com", false, "No Verify", null);

        assertThatThrownBy(() -> service.authenticate("valid-token", "CUSTOMER"))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    private User user(Long id, String email, User.Role role, String status) {
        User u = new User();
        u.setId(id);
        u.setEmail(email);
        u.setName("Test User");
        u.setShortName("Test");
        u.setRole(role);
        u.setStatus(status);
        u.setPassword("hash");
        return u;
    }
}
