package com.travelmate.controller.page;

import com.travelmate.entity.PartnerSettlement;
import com.travelmate.entity.User;
import com.travelmate.repository.PartnerSettlementRepository;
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
@DisplayName("Admin Tài chính — Clean Views, Vietnamese Labels & Detail Modals")
class AdminFinanceManagementWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PartnerSettlementRepository settlementRepository;

    private User adminUser() {
        return userRepository.findByEmail("admin@travelmate.vn").orElseThrow();
    }

    @Test
    @DisplayName("RBAC: Khách bị chặn khỏi nhóm Tài chính")
    void financePagesRejectCustomer() throws Exception {
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();

        mockMvc.perform(get("/admin/revenue").with(user(new CustomUserDetails(customer))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/admin/vouchers").with(user(new CustomUserDetails(customer))))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("/admin/revenue: bỏ policy-banner, bỏ emoji/tiếng Anh thừa, giữ modal Chi tiết")
    void revenuePageRendersCleanWithDetailModal() throws Exception {
        mockMvc.perform(get("/admin/revenue").with(user(new CustomUserDetails(adminUser()))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Quản lý doanh thu")))
                .andExpect(content().string(containsString("Khách sạn")))
                .andExpect(content().string(containsString("rev-detail-modal")))
                .andExpect(content().string(containsString("Chi tiết")))
                .andExpect(content().string(containsString("Quyết toán đối tác")))
                .andExpect(content().string(not(containsString("policy-banner"))))
                .andExpect(content().string(not(containsString("DIRECT/MANUAL_BLOCK"))))
                .andExpect(content().string(not(containsString("Standalone"))))
                .andExpect(content().string(not(containsString("Xem Settlements"))))
                .andExpect(content().string(not(containsString("🏨"))))
                .andExpect(content().string(not(containsString("🏡"))))
                .andExpect(content().string(not(containsString("🏖"))))
                .andExpect(content().string(not(containsString("•"))));
    }

    @Test
    @DisplayName("/admin/settlements & /admin/settlements/{id}: bảng gọn, bỏ hướng dẫn demo-mode và emoji thừa")
    void settlementsAndDetailRenderClean() throws Exception {
        User admin = adminUser();

        mockMvc.perform(get("/admin/settlements").with(user(new CustomUserDetails(admin))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Quyết toán đối tác")))
                .andExpect(content().string(containsString("Tổng kỳ quyết toán")))
                .andExpect(content().string(containsString("Chi tiết")))
                .andExpect(content().string(not(containsString("flow-info"))))
                .andExpect(content().string(not(containsString("travelmate.demo-mode"))))
                .andExpect(content().string(not(containsString("MANUAL_BLOCK"))))
                .andExpect(content().string(not(containsString("🏦"))))
                .andExpect(content().string(not(containsString("🔍"))))
                .andExpect(content().string(not(containsString("⏳"))));

        PartnerSettlement settlement = settlementRepository.findAll().stream()
                .findFirst()
                .orElseThrow(() -> new AssertionError("Default settlement not found"));

        mockMvc.perform(get("/admin/settlements/{id}", settlement.getId())
                        .with(user(new CustomUserDetails(admin))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Chi tiết quyết toán đối tác")))
                .andExpect(content().string(containsString("Chi trả đối tác")))
                .andExpect(content().string(not(containsString("(Gross)"))))
                .andExpect(content().string(not(containsString("Payout cho đối tác"))))
                .andExpect(content().string(not(containsString("🏦"))));
    }

    @Test
    @DisplayName("/admin/withdrawals: bảng gọn 7 cột, xử lý và chi tiết đưa vào modal")
    void withdrawalsPageRendersCleanWithActionAndDetailModals() throws Exception {
        mockMvc.perform(get("/admin/withdrawals").with(user(new CustomUserDetails(adminUser()))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Yêu cầu rút tiền đối tác")))
                .andExpect(content().string(containsString("withdrawal-detail-modal")))
                .andExpect(content().string(containsString("withdrawal-action-modal")))
                .andExpect(content().string(containsString("Chi tiết")))
                .andExpect(content().string(not(containsString("withdraw-info"))))
                .andExpect(content().string(not(containsString("snapshot tại thời điểm"))))
                .andExpect(content().string(not(containsString("<th>Ghi chú Admin</th>"))))
                .andExpect(content().string(not(containsString("🏦"))));
    }

    @Test
    @DisplayName("/admin/vouchers: bảng gọn, nhãn phạm vi tiếng Việt và modal chi tiết voucher")
    void vouchersPageRendersCleanWithDetailModal() throws Exception {
        mockMvc.perform(get("/admin/vouchers").with(user(new CustomUserDetails(adminUser()))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Quản lý Voucher")))
                .andExpect(content().string(containsString("voucher-detail-modal")))
                .andExpect(content().string(containsString("Chi tiết")))
                .andExpect(content().string(containsString("Phát hành voucher mới")))
                .andExpect(content().string(not(containsString("Admin là bên duy nhất"))))
                .andExpect(content().string(not(containsString(">USER_GLOBAL<"))))
                .andExpect(content().string(not(containsString(">PARTNER_ROOM<"))))
                .andExpect(content().string(not(containsString("🛡"))))
                .andExpect(content().string(not(containsString("⏸"))))
                .andExpect(content().string(not(containsString("🎟"))));
    }
}
