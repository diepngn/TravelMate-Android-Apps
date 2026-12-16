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
                // 8 main navigation items
                .andExpect(content().string(containsString("Tổng quan")))
                .andExpect(content().string(containsString("Đơn đặt")))
                .andExpect(content().string(containsString("Lưu trú")))
                .andExpect(content().string(containsString("Tour &amp; Combo")))
                .andExpect(content().string(containsString("Tài chính")))
                .andExpect(content().string(containsString("Nội dung &amp; ưu đãi")))
                .andExpect(content().string(containsString("Tài khoản")))
                .andExpect(content().string(containsString("Hỗ trợ")))
                // Audit log & View user site moved to header/account menu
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
