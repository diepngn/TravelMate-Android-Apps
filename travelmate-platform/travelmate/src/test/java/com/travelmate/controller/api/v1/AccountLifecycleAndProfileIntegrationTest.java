package com.travelmate.controller.api.v1;

import com.travelmate.entity.*;
import com.travelmate.entity.enums.*;
import com.travelmate.repository.*;
import com.travelmate.security.CustomUserDetails;
import com.travelmate.security.JwtTokenProvider;
import com.travelmate.service.FileStorageService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Account Lifecycle, Profile, Avatar, Preferences, Security & Deletion Tests")
class AccountLifecycleAndProfileIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private AccommodationRepository accommodationRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private UserTravelPreferenceRepository preferenceRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtTokenProvider jwtTokenProvider;
    @Autowired private FileStorageService fileStorageService;

    private User createTempCustomer(String emailSuffix) {
        User u = new User();
        u.setEmail("qa-account-" + emailSuffix + "@test.travelmate.local");
        u.setPassword(passwordEncoder.encode("SecretPass123"));
        u.setName("Nguyen Test " + emailSuffix);
        u.setShortName("Test " + emailSuffix);
        u.setPhone("0912345678");
        u.setRole(User.Role.USER);
        u.setStatus("ACTIVE");
        u.setTokenVersion(0);
        return userRepository.save(u);
    }

    @Test
    @DisplayName("Cập nhật từng trường Hồ sơ & chặn ngày sinh tương lai / SĐT sai định dạng")
    void updateProfileSingleFields_validAndInvalid() throws Exception {
        User tempUser = createTempCustomer("profile");
        CustomUserDetails principal = new CustomUserDetails(tempUser);

        mockMvc.perform(put("/api/v1/profile")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dateOfBirth":"1998-05-14"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.dateOfBirth", is("1998-05-14")))
                .andExpect(jsonPath("$.data.fullName", is(tempUser.getName())))
                .andExpect(jsonPath("$.data.email", is(tempUser.getEmail())));

        mockMvc.perform(put("/api/v1/profile")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"gender":"FEMALE"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.gender", is("FEMALE")))
                .andExpect(jsonPath("$.data.dateOfBirth", is("1998-05-14")));

        mockMvc.perform(put("/api/v1/profile")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dateOfBirth":"2099-01-01"}
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/v1/profile")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"phone":"abc12"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Upload và xóa Avatar: resize 512x512 JPEG, từ chối file giả và xóa URL khi remove")
    void avatarUploadAndDelete_worksSafely() throws Exception {
        User tempUser = createTempCustomer("avatar");
        CustomUserDetails principal = new CustomUserDetails(tempUser);

        BufferedImage img = new BufferedImage(800, 600, BufferedImage.TYPE_INT_RGB);
        img.createGraphics().setColor(Color.BLUE);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", baos);

        MockMultipartFile validPng = new MockMultipartFile(
                "avatarFile", "avatar.png", "image/png", baos.toByteArray()
        );

        mockMvc.perform(multipart("/api/v1/profile/avatar")
                        .file(validPng)
                        .with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.avatarUrl", startsWith("/media/private/avatars/")))
                .andExpect(jsonPath("$.data.avatarUrl", endsWith(".jpg")));

        User reloaded = userRepository.findById(tempUser.getId()).orElseThrow();
        String uploadedUrl = reloaded.getAvatarUrl();
        assertThat(uploadedUrl).isNotBlank();

        // Chưa đăng nhập không truy cập được avatar riêng tư
        mockMvc.perform(get(uploadedUrl))
                .andExpect(status().isUnauthorized());

        // Đã đăng nhập đọc được avatar riêng tư
        mockMvc.perform(get(uploadedUrl).with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.IMAGE_JPEG));

        // Chặn file giả mạo JPEG header
        MockMultipartFile spoofed = new MockMultipartFile(
                "avatarFile", "fake.jpg", "image/jpeg", "not-real-image".getBytes()
        );
        mockMvc.perform(multipart("/api/v1/profile/avatar")
                        .file(spoofed)
                        .with(user(principal)))
                .andExpect(status().isBadRequest());

        // Gỡ ảnh đại diện
        mockMvc.perform(delete("/api/v1/profile/avatar").with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.avatarUrl", nullValue()));

        fileStorageService.deleteFileIfManagedUpload(uploadedUrl);
    }

    @Test
    @DisplayName("Lưu & tải lại Sở thích du lịch theo đúng User đang đăng nhập")
    void travelPreferences_saveAndReloadAndClear() throws Exception {
        User tempUser = createTempCustomer("prefs");
        CustomUserDetails principal = new CustomUserDetails(tempUser);

        mockMvc.perform(put("/api/v1/profile/preferences")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "starRatings":[4,5],
                                  "travelStyles":["NATURE","RELAX"],
                                  "propertyTypes":["RESORT","VILLA"],
                                  "companions":["FAMILY"],
                                  "amenityIds":[1,2]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.selectedStarRatings", hasItems(4, 5)))
                .andExpect(jsonPath("$.data.selectedTravelStyles", hasItems("NATURE", "RELAX")))
                .andExpect(jsonPath("$.data.selectedPropertyTypes", hasItems("RESORT", "VILLA")))
                .andExpect(jsonPath("$.data.availableAmenities", not(empty())));

        mockMvc.perform(get("/api/v1/profile/preferences").with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.selectedCompanions[0]", is("FAMILY")));

        mockMvc.perform(delete("/api/v1/profile/preferences").with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.selectedStarRatings", empty()));
    }

    @Test
    @DisplayName("Đổi mật khẩu thu hồi ngay JWT cũ và cấp JWT mới")
    void changePassword_revokesOldJwtImmediately() throws Exception {
        User tempUser = createTempCustomer("pwd");
        String oldJwt = jwtTokenProvider.generateToken(
                tempUser.getEmail(), tempUser.getRole().name(), tempUser.getId(), tempUser.getSafeTokenVersion()
        );

        // Sai mật khẩu hiện tại
        mockMvc.perform(post("/api/v1/profile/change-password")
                        .header("Authorization", "Bearer " + oldJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"WrongPassword","newPassword":"NewPass999","confirmPassword":"NewPass999"}
                                """))
                .andExpect(status().isBadRequest());

        // Đổi mật khẩu thành công
        mockMvc.perform(post("/api/v1/profile/change-password")
                        .header("Authorization", "Bearer " + oldJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"SecretPass123","newPassword":"NewPass999","confirmPassword":"NewPass999"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token", not(emptyString())));

        // Token cũ bị từ chối ngay (401)
        mockMvc.perform(get("/api/v1/profile")
                        .header("Authorization", "Bearer " + oldJwt))
                .andExpect(status().isUnauthorized());

        // Token mới hoạt động bình thường
        User updated = userRepository.findById(tempUser.getId()).orElseThrow();
        String newJwt = jwtTokenProvider.generateToken(
                updated.getEmail(), updated.getRole().name(), updated.getId(), updated.getSafeTokenVersion()
        );
        mockMvc.perform(get("/api/v1/profile")
                        .header("Authorization", "Bearer " + newJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email", is(tempUser.getEmail())));
    }

    @Test
    @DisplayName("Xóa tài khoản chặn khi có đơn hoạt động; ẩn danh an toàn và giữ lịch sử khi đủ điều kiện")
    void deleteAccount_blocksActiveBooking_andAnonymizesEligibleAccount() throws Exception {
        User tempUser = createTempCustomer("delete");
        String userJwt = jwtTokenProvider.generateToken(
                tempUser.getEmail(), tempUser.getRole().name(), tempUser.getId(), tempUser.getSafeTokenVersion()
        );

        Room anyRoom = roomRepository.findAll().stream().findFirst().orElseThrow();
        Booking activeBooking = new Booking();
        activeBooking.setUser(tempUser);
        activeBooking.setAccommodation(anyRoom.getAccommodation());
        activeBooking.setRoom(anyRoom);
        activeBooking.setCheckIn(LocalDate.now().plusDays(5));
        activeBooking.setCheckOut(LocalDate.now().plusDays(7));
        activeBooking.setCustomerName(tempUser.getName());
        activeBooking.setCustomerEmail(tempUser.getEmail());
        activeBooking.setCustomerPhone(tempUser.getPhone());
        activeBooking.setTotalAmount(BigDecimal.valueOf(1_200_000));
        activeBooking.setPaymentOption(PaymentOption.FULL_PAYMENT);
        activeBooking.setPaidAmount(BigDecimal.valueOf(1_200_000));
        activeBooking.setRemainingAmount(BigDecimal.ZERO);
        activeBooking.setBookingStatus(BookingStatus.CONFIRMED);
        activeBooking.setPaymentStatus(PaymentStatus.APPROVED);
        activeBooking.setBookingCode("BK-DEL-CHECK-" + System.currentTimeMillis());
        bookingRepository.save(activeBooking);

        mockMvc.perform(get("/api/v1/profile/delete-eligibility")
                        .header("Authorization", "Bearer " + userJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.canDelete", is(false)))
                .andExpect(jsonPath("$.data.activeBookingsCount", is(1)));

        mockMvc.perform(post("/api/v1/profile/delete-account")
                        .header("Authorization", "Bearer " + userJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"SecretPass123","agreedAllConditions":true}
                                """))
                .andExpect(status().isConflict());

        // Chuyển booking sang COMPLETED để kiểm tra ẩn danh mà không xóa lịch sử giao dịch
        activeBooking.setBookingStatus(BookingStatus.COMPLETED);
        bookingRepository.save(activeBooking);

        mockMvc.perform(get("/api/v1/profile/delete-eligibility")
                        .header("Authorization", "Bearer " + userJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.canDelete", is(true)));

        mockMvc.perform(post("/api/v1/profile/delete-account")
                        .header("Authorization", "Bearer " + userJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"SecretPass123","agreedAllConditions":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deleted", is(true)));

        // PII đã được ẩn danh, JWT cũ bị thu hồi và Booking lịch sử vẫn còn nguyên
        User erased = userRepository.findById(tempUser.getId()).orElseThrow();
        assertThat(erased.getStatus()).isEqualTo("DELETED");
        assertThat(erased.getEmail()).contains("@anonymized.travelmate.invalid");
        assertThat(erased.getPhone()).isNull();
        assertThat(erased.getAvatarUrl()).isNull();
        assertThat(bookingRepository.findById(activeBooking.getId())).isPresent();

        mockMvc.perform(get("/api/v1/profile")
                        .header("Authorization", "Bearer " + userJwt))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Phân quyền USER vs PARTNER cho profile & Voucher API trả về targetType thực tế")
    void partnerForbiddenOnUserProfile_andVouchersIncludeTargetType() throws Exception {
        User partner = userRepository.findAll().stream()
                .filter(u -> u.getRole() == User.Role.PARTNER)
                .findFirst().orElseThrow();
        mockMvc.perform(get("/api/v1/profile/preferences")
                        .with(user(new CustomUserDetails(partner))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/profile/preferences"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/vouchers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].targetType", not(emptyString())));
    }
}
