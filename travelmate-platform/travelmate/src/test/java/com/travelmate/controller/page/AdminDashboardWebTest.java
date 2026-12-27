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
@DisplayName("Admin V2.0 — Layout, Navigation & Dashboard Real Data Verification")
class AdminDashboardWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;

    @Test
    @DisplayName("RBAC: Khách và Partner bị chặn, Admin mở /admin/dashboard hiển thị đủ 8 mục điều hướng và 4 KPI")
    void dashboardRbacAndLayoutRender() throws Exception {
        User admin = userRepository.findByEmail("admin@travelmate.vn").orElseThrow();
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        User partner = userRepository.findByEmail("partner@travelmate.vn").orElseThrow();

        mockMvc.perform(get("/admin/dashboard"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(get("/admin/dashboard").with(user(new CustomUserDetails(customer))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/admin/dashboard").with(user(new CustomUserDetails(partner))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/admin/dashboard").with(user(new CustomUserDetails(admin))))
                .andExpect(status().isOk())
                // Tổng quan + 5 expandable parent navigation groups
                .andExpect(content().string(containsString("Tổng quan")))
                .andExpect(content().string(containsString("Quản lý đặt phòng")))
                .andExpect(content().string(containsString("Quản lý Tour &amp; Combo")))
                .andExpect(content().string(containsString("Quản lý nội dung")))
                .andExpect(content().string(containsString("Tài chính")))
                .andExpect(content().string(containsString("Hỗ trợ")))
                // Key child navigation routes under parent groups
                .andExpect(content().string(containsString("/admin/bookings")))
                .andExpect(content().string(containsString("/admin/tours")))
                .andExpect(content().string(containsString("/admin/travel-posts")))
                .andExpect(content().string(containsString("/admin/revenue")))
                .andExpect(content().string(containsString("/admin/settlements")))
                .andExpect(content().string(containsString("/admin/withdrawals")))
                .andExpect(content().string(containsString("/admin/vouchers")))
                .andExpect(content().string(containsString("/admin/support")))
                // Audit log & View user site in header/account menu
                .andExpect(content().string(containsString("/admin/audit-log")))
                .andExpect(content().string(containsString("Xem trang người dùng")))
                // 4 main KPI cards
                .andExpect(content().string(containsString("Tiền thu trực tuyến")))
                .andExpect(content().string(containsString("Doanh thu nền tảng")))
                .andExpect(content().string(containsString("Chờ quyết toán đối tác")))
                .andExpect(content().string(containsString("Đơn đặt hệ sinh thái")))
                // Charts & Service Structure
                .andExpect(content().string(containsString("tm-dashboard-chart-data")))
                .andExpect(content().string(containsString("Cơ cấu dịch vụ")))
                .andExpect(content().string(containsString("Công việc cần xử lý")))
                // Zero technical DB/implementation notes, verbose helper captions & zero emojis
                .andExpect(content().string(not(containsString("Theo dõi doanh thu, cơ cấu dịch vụ"))))
                .andExpect(content().string(not(containsString("tách bạch giữa phòng lẻ"))))
                .andExpect(content().string(not(containsString("Gộp đơn phòng lẻ"))))
                .andExpect(content().string(not(containsString("Chọn từng mục để xử lý nghiệp vụ tồn đọng"))))
                .andExpect(content().string(not(containsString("MySQL"))))
                .andExpect(content().string(not(containsString("Query trực tiếp từ database"))))
                .andExpect(content().string(not(containsString("📊"))));
    }

    @Test
    @DisplayName("Trang /admin/bookings render sạch, lược bỏ nguồn/SĐT/email/phòng/icon ngày và trạng thái ngắn gọn")
    void bookingsPageRendersCleanCompactRows() throws Exception {
        User admin = userRepository.findByEmail("admin@travelmate.vn").orElseThrow();

        mockMvc.perform(get("/admin/bookings").with(user(new CustomUserDetails(admin))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Quản lý đặt phòng")))
                .andExpect(content().string(containsString("Chi tiết")))
                // Lược bỏ thông tin dư thừa đã nằm trong chi tiết
                .andExpect(content().string(not(containsString("Đặt qua TravelMate"))))
                .andExpect(content().string(not(containsString("Phân loại nguồn booking"))))
                .andExpect(content().string(not(containsString("🗓️ Tình trạng"))))
                .andExpect(content().string(not(containsString("Cần kiểm tra trạng thái giữ phòng/căn"))))
                .andExpect(content().string(not(containsString("TravelMate đã thu:"))))
                .andExpect(content().string(not(containsString("Theo dõi toàn bộ đơn đặt phòng"))));
    }

    @Test
    @DisplayName("Dark Mode CSS và các trang Admin không dùng chữ tối #0f172a hoặc nền trắng cứng trên bảng")
    void darkModeCompatCssAndAdminPagesAvoidHardcodedLightContrast() throws Exception {
        User admin = userRepository.findByEmail("admin@travelmate.vn").orElseThrow();

        mockMvc.perform(get("/assets/css/admin-v2-compat.css"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(".tm-content .avail-table-wrap")))
                .andExpect(content().string(containsString(":root[data-theme=\"dark\"] .tm-content [style*=\"color:#0f172a\"]")))
                .andExpect(content().string(containsString(":root[data-theme=\"dark\"] .wd-modal-card")));

        for (String path : new String[]{
                "/admin/availability",
                "/admin/tours",
                "/admin/settlements",
                "/admin/withdrawals",
                "/admin/audit-log",
                "/admin/support",
                "/admin/reviews"
        }) {
            mockMvc.perform(get(path).with(user(new CustomUserDetails(admin))))
                    .andExpect(status().isOk())
                    .andExpect(content().string(not(containsString("color:#0f172a"))))
                    .andExpect(content().string(not(containsString("color: #0f172a"))))
                    .andExpect(content().string(not(containsString("background:#fff;"))))
                    .andExpect(content().string(not(containsString("background: #fff;"))))
                    .andExpect(content().string(not(containsString("background:#fafafa;"))));
        }
    }
}
