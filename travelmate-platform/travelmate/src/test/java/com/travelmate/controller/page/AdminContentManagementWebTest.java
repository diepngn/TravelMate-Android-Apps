package com.travelmate.controller.page;

import com.travelmate.entity.User;
import com.travelmate.repository.UserRepository;
import com.travelmate.security.CustomUserDetails;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Admin Quản lý nội dung — Clean Tables, Vietnamese Labels & Detail Modals")
class AdminContentManagementWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;

    private User adminUser() {
        return userRepository.findByEmail("admin@travelmate.vn").orElseThrow();
    }

    @Test
    @DisplayName("RBAC: Khách bị chặn khỏi nhóm Quản lý nội dung")
    void contentManagementRbacRejectsCustomer() throws Exception {
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();

        mockMvc.perform(get("/admin/accommodations").with(user(new CustomUserDetails(customer))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/admin/users").with(user(new CustomUserDetails(customer))))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("/admin/accommodations: giao diện sạch, tiếng Việt đầy đủ, chi tiết và tọa độ AR trong modal")
    void accommodationsPageRendersCleanAndLocalized() throws Exception {
        mockMvc.perform(get("/admin/accommodations").with(user(new CustomUserDetails(adminUser()))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Quản lý cơ sở lưu trú")))
                .andExpect(content().string(containsString("Khách sạn")))
                .andExpect(content().string(containsString("acc-detail-modal")))
                .andExpect(content().string(containsString("acc-coord-modal")))
                .andExpect(content().string(containsString("Chi tiết")))
                .andExpect(content().string(not(containsString("Duyệt hoặc từ chối listing"))))
                .andExpect(content().string(not(containsString("🏨"))))
                .andExpect(content().string(not(containsString("📍 Chưa xác thực GPS"))))
                .andExpect(content().string(not(containsString("⏳ Chờ duyệt"))))
                .andExpect(content().string(not(containsString("✅ Đã duyệt"))))
                .andExpect(content().string(not(containsString("❌ Từ chối"))))
                .andExpect(content().string(not(containsString("📭"))));
    }

    @Test
    @DisplayName("/admin/rooms: lược bỏ cột chi tiết khỏi bảng ngoài và không còn emoji/note thừa")
    void roomsPageRendersCleanAndMovesDetailsToModal() throws Exception {
        mockMvc.perform(get("/admin/rooms").with(user(new CustomUserDetails(adminUser()))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Quản lý duyệt phòng")))
                .andExpect(content().string(containsString("Chi tiết")))
                .andExpect(content().string(containsString("Chi tiết phòng / căn")))
                .andExpect(content().string(not(containsString("Luồng duyệt phòng:"))))
                .andExpect(content().string(not(containsString("<th>Loại giường</th>"))))
                .andExpect(content().string(not(containsString("<th>Tiện nghi</th>"))))
                .andExpect(content().string(not(containsString("<th>Commission</th>"))))
                .andExpect(content().string(not(containsString("📌 Lưu ý:"))))
                .andExpect(content().string(not(containsString("✅ Khách có thể đặt"))))
                .andExpect(content().string(not(containsString("🛏"))));
    }

    @Test
    @DisplayName("/admin/reviews: bảng ngoài gọn, nội dung đánh giá đầy đủ đưa vào modal Chi tiết")
    void reviewsPageRendersCleanAndMovesDetailsToModal() throws Exception {
        mockMvc.perform(get("/admin/reviews").with(user(new CustomUserDetails(adminUser()))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Quản lý đánh giá")))
                .andExpect(content().string(containsString("review-detail-modal")))
                .andExpect(content().string(containsString("Chi tiết")))
                .andExpect(content().string(not(containsString("Kiểm duyệt đánh giá cơ sở lưu trú"))))
                .andExpect(content().string(not(containsString("<th>Mã booking</th>"))))
                .andExpect(content().string(not(containsString("<th>Nội dung</th>"))))
                .andExpect(content().string(not(containsString("📌 Lưu ý:"))))
                .andExpect(content().string(not(containsString("🙈"))));
    }

    @Test
    @DisplayName("/admin/travel-posts: card/bảng gọn, không emoji/hint thừa, giữ nguyên modal Chi tiết")
    void travelPostsPageRendersCleanWithoutClutter() throws Exception {
        mockMvc.perform(get("/admin/travel-posts").with(user(new CustomUserDetails(adminUser()))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Bài viết du lịch")))
                .andExpect(content().string(containsString("viewOverlay")))
                .andExpect(content().string(containsString("Chi tiết bài viết")))
                .andExpect(content().string(not(containsString("Quản lý nội dung 3 danh mục"))))
                .andExpect(content().string(not(containsString("Hệ thống tự chuẩn hóa:"))))
                .andExpect(content().string(not(containsString("tp-card-summary"))))
                .andExpect(content().string(not(containsString("📝"))))
                .andExpect(content().string(not(containsString("🧳"))));
    }

    @Test
    @DisplayName("/admin/users: tiếng Việt hoàn toàn, bỏ banner MySQL và chuyển chi tiết vào modal")
    void usersPageRendersCleanVietnameseLabelsAndDetailModal() throws Exception {
        mockMvc.perform(get("/admin/users").with(user(new CustomUserDetails(adminUser()))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Quản lý người dùng")))
                .andExpect(content().string(containsString("Khách hàng")))
                .andExpect(content().string(containsString("Đối tác")))
                .andExpect(content().string(containsString("Quản trị viên")))
                .andExpect(content().string(containsString("Hoạt động")))
                .andExpect(content().string(containsString("user-detail-modal")))
                .andExpect(content().string(containsString("Chi tiết")))
                .andExpect(content().string(not(containsString("MySQL"))))
                .andExpect(content().string(not(containsString("Người dùng (USER)"))))
                .andExpect(content().string(not(containsString("Đối tác (PARTNER)"))))
                .andExpect(content().string(not(containsString("Quản trị (ADMIN)"))))
                .andExpect(content().string(not(containsString("<th>Email</th>"))))
                .andExpect(content().string(not(containsString("<th>Loại hình (Partner)</th>"))))
                .andExpect(content().string(not(containsString("👤 User"))))
                .andExpect(content().string(not(containsString("🏨 Partner"))))
                .andExpect(content().string(not(containsString("✅ Hoạt động"))));
    }
}
