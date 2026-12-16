package com.travelmate.controller.api.v1;

import com.travelmate.entity.Accommodation;
import com.travelmate.entity.PartnerSettlement;
import com.travelmate.entity.Room;
import com.travelmate.entity.User;
import com.travelmate.entity.enums.ApprovalStatus;
import com.travelmate.repository.AccommodationRepository;
import com.travelmate.repository.PartnerSettlementRepository;
import com.travelmate.repository.RoomRepository;
import com.travelmate.repository.UserRepository;
import com.travelmate.security.CustomUserDetails;
import com.travelmate.security.JwtTokenProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Partner REST API v1 Integration Tests")
class PartnerApiControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AccommodationRepository accommodationRepository;

    @Autowired
    private RoomRepository roomRepository;

    @Autowired
    private PartnerSettlementRepository settlementRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Test
    @DisplayName("Anonymous truy cập /api/v1/partner/dashboard trả 401 JSON")
    void anonymousPartnerDashboard_returns401Json() throws Exception {
        mockMvc.perform(get("/api/v1/partner/dashboard"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success", is(false)));
    }

    @Test
    @DisplayName("JWT của USER truy cập /api/v1/partner/dashboard trả 403 JSON")
    void userJwtAccessingPartnerDashboard_returns403Json() throws Exception {
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        String userToken = jwtTokenProvider.generateToken(customer.getEmail(), customer.getRole().name(), customer.getId());

        mockMvc.perform(get("/api/v1/partner/dashboard")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success", is(false)));
    }

    @Test
    @DisplayName("Partner hợp lệ gọi dashboard, accommodations, bookings, wallet, settlements, revenue thành công")
    void partnerEndpoints_returnOkAndValidPayload() throws Exception {
        User partner = userRepository.findByEmail("partner@travelmate.vn").orElseThrow();
        CustomUserDetails principal = new CustomUserDetails(partner);

        mockMvc.perform(get("/api/v1/partner/dashboard").with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.partnerPropertyType", is("HOTEL")));

        mockMvc.perform(get("/api/v1/partner/accommodations").with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)));

        mockMvc.perform(get("/api/v1/partner/bookings").with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)));

        mockMvc.perform(get("/api/v1/partner/wallet").with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)));

        mockMvc.perform(get("/api/v1/partner/settlements").with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)));

        mockMvc.perform(get("/api/v1/partner/revenue").with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)));

        mockMvc.perform(get("/api/v1/partner/room-status").with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)));

        mockMvc.perform(get("/api/v1/partner/vouchers").with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)));

        mockMvc.perform(get("/api/v1/partner/reviews").with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)));

        mockMvc.perform(get("/api/v1/partner/support").with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)));

        mockMvc.perform(get("/api/v1/partner/profile").with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.partnerPropertyType", is("HOTEL")));
    }

    @Test
    @DisplayName("Partner tạo/sửa cơ sở, thêm/sửa loại phòng, bật/tắt bán và xem chi tiết quyết toán")
    void partnerWriteOperationsAndSettlementDetail_workCorrectly() throws Exception {
        User partner = userRepository.findByEmail("partner@travelmate.vn").orElseThrow();
        CustomUserDetails principal = new CustomUserDetails(partner);

        // 1. Tạo cơ sở lưu trú mới (PENDING)
        mockMvc.perform(post("/api/v1/partner/accommodations")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Test Partner Hotel API",
                                  "address": "123 Trần Phú",
                                  "city": "Đà Lạt",
                                  "description": "Khách sạn test",
                                  "propertyType": "HOTEL"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.approvalStatus", is("PENDING")));

        // 2. Tạo & sửa phòng trên cơ sở đã APPROVED
        Accommodation approvedAcc = accommodationRepository
                .findByOwnerAndApprovalStatus(partner, ApprovalStatus.APPROVED)
                .get(0);

        mockMvc.perform(post("/api/v1/partner/accommodations/" + approvedAcc.getId() + "/rooms")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roomCode": "TST999",
                                  "roomName": "Deluxe Panorama API",
                                  "bedType": "1 giường King",
                                  "capacity": 2,
                                  "pricePerNight": 1200000,
                                  "availableQuantity": 4,
                                  "roomCategory": "DELUXE",
                                  "description": "Phòng test API"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.roomCategory", is("DELUXE")));

        Room approvedRoom = roomRepository
                .findByAccommodationAndApprovalStatus(approvedAcc, ApprovalStatus.APPROVED)
                .get(0);

        mockMvc.perform(put("/api/v1/partner/rooms/" + approvedRoom.getId())
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roomName": "Updated Room Name",
                                  "bedType": "2 giường đơn",
                                  "capacity": 3,
                                  "pricePerNight": 1500000,
                                  "availableQuantity": 6,
                                  "roomCategory": "VIP",
                                  "description": "Updated"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roomCategory", is("VIP")));

        mockMvc.perform(post("/api/v1/partner/rooms/" + approvedRoom.getId() + "/toggle-selling")
                        .with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)));

        // 3. Xem chi tiết quyết toán của Partner
        PartnerSettlement settlement = settlementRepository
                .findByPartnerOrderByCreatedAtDesc(partner)
                .get(0);

        mockMvc.perform(get("/api/v1/partner/settlements/" + settlement.getId())
                        .with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.settlement.id", is(settlement.getId().intValue())));
    }
}
