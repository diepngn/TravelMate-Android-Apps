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
                // Zero technical DB/implementation notes & zero emojis
                .andExpect(content().string(not(containsString("MySQL"))))
                .andExpect(content().string(not(containsString("Query trực tiếp từ database"))))
                .andExpect(content().string(not(containsString("📊"))));
    }
}
