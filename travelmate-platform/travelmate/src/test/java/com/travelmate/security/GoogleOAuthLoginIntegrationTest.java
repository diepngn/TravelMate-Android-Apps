package com.travelmate.security;

import com.travelmate.entity.User;
import com.travelmate.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = {
        "travelmate.oauth2.google.enabled=true",
        "travelmate.oauth2.google.client-id=demo-google-client.apps.googleusercontent.com",
        "travelmate.oauth2.google.client-secret=demo-google-secret"
})
@DisplayName("Google OAuth2 Login End-to-End Integration")
class GoogleOAuthLoginIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private OAuth2LoginSuccessHandler oauth2LoginSuccessHandler;
    @Autowired private UserRepository userRepository;

    @Test
    @DisplayName("Khi co Client ID/Secret: login va register bat nut Google va redirect dung Google OAuth URI")
    void loginPageAndAuthorizationEndpointAreActiveWhenConfigured() throws Exception {
        mockMvc.perform(get("/auth/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/oauth2/authorization/google")))
                .andExpect(content().string(not(containsString("btn-google-disabled"))));

        mockMvc.perform(get("/auth/register"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/oauth2/authorization/google")))
                .andExpect(content().string(not(containsString("btn-google-disabled"))));

        mockMvc.perform(get("/oauth2/authorization/google")
                        .with(req -> {
                            req.setServerPort(8080);
                            return req;
                        }))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", containsString("https://accounts.google.com/o/oauth2/v2/auth")))
                .andExpect(header().string("Location", containsString("client_id=demo-google-client.apps.googleusercontent.com")))
                .andExpect(header().string("Location", containsString("redirect_uri=http://localhost:8080/login/oauth2/code/google")));
    }

    @Test
    @DisplayName("Sau Google OAuth callback: session giu CustomUserDetails va mo duoc /, /profile")
    void oauthSuccessPersistsCustomUserDetailsAcrossRequests() throws Exception {
        String email = "google.qa.user@gmail.com";
        DefaultOAuth2User oauthUser = new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_USER")),
                Map.of(
                        "email", email,
                        "email_verified", true,
                        "name", "Khach Google QA",
                        "picture", "/media/destinations/demo/hagiang.jpg"
                ),
                "email");

        MockHttpServletRequest callbackRequest = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        callbackRequest.setSession(session);
        MockHttpServletResponse callbackResponse = new MockHttpServletResponse();
        try {
            oauth2LoginSuccessHandler.onAuthenticationSuccess(
                    callbackRequest,
                    callbackResponse,
                    new TestingAuthenticationToken(oauthUser, null, "ROLE_USER")
            );
        } finally {
            SecurityContextHolder.clearContext();
        }

        assertThat(callbackResponse.getRedirectedUrl()).isEqualTo("/");
        User created = userRepository.findByEmail(email).orElseThrow();
        assertThat(created.getRole()).isEqualTo(User.Role.USER);
        assertThat(created.getStatus()).isEqualTo("ACTIVE");
        assertThat(created.getName()).isEqualTo("Khach Google QA");

        mockMvc.perform(get("/").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Khach Google QA")))
                .andExpect(content().string(containsString("/media/destinations/demo/hagiang.jpg")));

        mockMvc.perform(get("/profile").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(email)))
                .andExpect(content().string(containsString("Khach Google QA")));

        mockMvc.perform(get("/my-bookings").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Khach Google QA")));
    }

    @Test
    @DisplayName("Admin hoac Partner dung Google email cung khong duoc dang nhap va khong giu session")
    void adminEmailViaGoogleIsBlockedFromSession() throws Exception {
        DefaultOAuth2User adminOAuth = new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_USER")),
                Map.of("email", "admin@travelmate.vn", "email_verified", true, "name", "Admin"),
                "email");

        MockHttpServletRequest callbackRequest = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        callbackRequest.setSession(session);
        MockHttpServletResponse callbackResponse = new MockHttpServletResponse();
        try {
            oauth2LoginSuccessHandler.onAuthenticationSuccess(
                    callbackRequest,
                    callbackResponse,
                    new TestingAuthenticationToken(adminOAuth, null, "ROLE_USER")
            );
        } finally {
            SecurityContextHolder.clearContext();
        }

        assertThat(callbackResponse.getRedirectedUrl()).isEqualTo("/auth/login?oauth2Error=role");
        mockMvc.perform(get("/admin/dashboard").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("http://localhost/auth/login"));
    }

    @Test
    @DisplayName("Mobile REST Google config va xac thuc token loi hoat dong dung va khong lo secret")
    void mobileGoogleConfigAndInvalidTokenEndpointsWorkSafely() throws Exception {
        mockMvc.perform(get("/api/v1/auth/google/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.enabled").value(true))
                .andExpect(jsonPath("$.data.serverClientId").value("demo-google-client.apps.googleusercontent.com"))
                .andExpect(content().string(not(containsString("demo-google-secret"))));

        mockMvc.perform(post("/api/v1/auth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"\",\"portal\":\"CUSTOMER\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        mockMvc.perform(post("/api/v1/auth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"malformed-token\",\"portal\":\"PARTNER\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
    }
}
