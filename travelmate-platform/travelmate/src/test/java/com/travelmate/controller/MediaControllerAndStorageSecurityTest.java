package com.travelmate.controller;

import com.travelmate.config.StorageProperties;
import com.travelmate.entity.User;
import com.travelmate.security.CustomUserDetails;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("MediaController & Security — Kiểm thử phân quyền /media/** công khai và riêng tư")
class MediaControllerAndStorageSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StorageProperties storageProperties;

    private CustomUserDetails principalFor(User.Role role) {
        User u = new User();
        u.setId(role == User.Role.ADMIN ? 9991L : role == User.Role.PARTNER ? 9992L : 9993L);
        u.setEmail(role.name().toLowerCase() + ".media.test@travelmate.local");
        u.setPassword("encoded");
        u.setName("Media Tester " + role.name());
        u.setRole(role);
        u.setStatus("ACTIVE");
        return new CustomUserDetails(u);
    }

    @Test
    @DisplayName("GET /media/accommodations/demo/... mở công khai cho mọi người")
    void publicDemoImage_isAccessibleWithoutAuth() throws Exception {
        mockMvc.perform(get("/media/accommodations/demo/resort.jpg"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.IMAGE_JPEG));
    }

    @Test
    @DisplayName("GET /media/private/avatars/... chặn 401 khi chưa đăng nhập, cho phép 200 khi đã đăng nhập")
    void privateAvatar_requiresAuthentication() throws Exception {
        String filename = "test-avatar-" + UUID.randomUUID() + ".jpg";
        Path avatarFile = storageProperties.resolvePrivateFile("avatars", filename);
        Files.createDirectories(avatarFile.getParent());
        Files.write(avatarFile, new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0});
        try {
            mockMvc.perform(get("/media/private/avatars/" + filename))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(get("/media/private/avatars/" + filename)
                            .with(user(principalFor(User.Role.USER))))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.IMAGE_JPEG));
        } finally {
            Files.deleteIfExists(avatarFile);
        }
    }

    @Test
    @DisplayName("GET /media/private/partner-documents/... chặn 401 unauth, chặn 403 USER, cho 200 PARTNER & ADMIN")
    void privatePartnerDocument_restrictsToPartnerAndAdmin() throws Exception {
        String filename = "test-doc-" + UUID.randomUUID() + ".pdf";
        Path docFile = storageProperties.resolvePrivateFile("partner-documents", filename);
        Files.createDirectories(docFile.getParent());
        Files.writeString(docFile, "%PDF-1.4 sample");
        try {
            mockMvc.perform(get("/media/private/partner-documents/" + filename))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(get("/media/private/partner-documents/" + filename)
                            .with(user(principalFor(User.Role.USER))))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/media/private/partner-documents/" + filename)
                            .with(user(principalFor(User.Role.PARTNER))))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PDF));

            mockMvc.perform(get("/media/private/partner-documents/" + filename)
                            .with(user(principalFor(User.Role.ADMIN))))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PDF));
        } finally {
            Files.deleteIfExists(docFile);
        }
    }

    @Test
    @DisplayName("Chặn Path Traversal và category/bucket không hợp lệ qua HTTP")
    void invalidCategoryOrTraversal_isRejected() throws Exception {
        mockMvc.perform(get("/media/unknown/demo/resort.jpg"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/media/unknown/demo/resort.jpg")
                        .with(user(principalFor(User.Role.USER))))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/media/private/avatars/..%2Fsecret.jpg")
                        .with(user(principalFor(User.Role.ADMIN))))
                .andExpect(status().is4xxClientError());
    }
}
