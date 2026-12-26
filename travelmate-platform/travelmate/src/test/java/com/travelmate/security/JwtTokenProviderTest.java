package com.travelmate.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JwtTokenProviderTest {

    @Test
    void generateAndValidateToken_shouldReturnOriginalEmail() {
        JwtTokenProvider provider = new JwtTokenProvider(
                "TravelMateSuperSecretKeyForJwtAuthentication2026DevelopmentOnly!",
                3600000L
        );

        String token = provider.generateToken("user@travelmate.vn", "USER", 2L);

        assertThat(provider.validateToken(token)).isTrue();
        assertThat(provider.getEmailFromToken(token)).isEqualTo("user@travelmate.vn");
        assertThat(provider.validateToken("invalid.token.value")).isFalse();
    }
}
