package com.travelmate.controller.api.v1;

import com.travelmate.entity.Accommodation;
import com.travelmate.entity.User;
import com.travelmate.entity.enums.ApprovalStatus;
import com.travelmate.repository.AccommodationRepository;
import com.travelmate.repository.UserRepository;
import com.travelmate.security.CustomUserDetails;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@org.springframework.test.context.TestPropertySource(properties = "travelmate.navigation.ors.api-key=")
@DisplayName("AR Navigation Coordinate & OpenRouteService Proxy Integration Tests")
class NavigationApiControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccommodationRepository accommodationRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    @DisplayName("GET /api/v1/navigation/destinations công khai và không giả lập tọa độ")
    void publicDestinations_listsRealDataWithDefaultUnverifiedCoords() throws Exception {
        mockMvc.perform(get("/api/v1/navigation/destinations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.length()", greaterThan(0)))
                .andExpect(jsonPath("$.data[?(@.destinationType=='ACCOMMODATION')].coordinateVerified",
                        hasItem(is(false))));
    }

    @Test
    @DisplayName("Phân quyền cập nhật tọa độ: USER bị 403, Admin xác thực thành công")
    void coordinateMutation_enforcesRbacAndPersistsVerification() throws Exception {
        User normalUser = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        User admin = userRepository.findByEmail("admin@travelmate.vn").orElseThrow();
        Accommodation target = accommodationRepository.findAll().stream()
                .filter(a -> a.getApprovalStatus() == ApprovalStatus.APPROVED)
                .findFirst()
                .orElseThrow();

        String body = """
                {
                  "latitude": 11.940419,
                  "longitude": 108.458313,
                  "entranceLatitude": 11.940500,
                  "entranceLongitude": 108.458400,
                  "verified": true
                }
                """;

        mockMvc.perform(patch("/api/v1/admin/accommodations/{id}/coordinates", target.getId())
                        .with(user(new CustomUserDetails(normalUser)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/admin/accommodations/{id}/coordinates", target.getId())
                        .with(user(new CustomUserDetails(admin)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.latitude", is(11.940419)))
                .andExpect(jsonPath("$.data.entranceLatitude", is(11.940500)))
                .andExpect(jsonPath("$.data.coordinateVerified", is(true)));

        mockMvc.perform(get("/api/v1/accommodations/{id}", target.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accommodation.coordinateVerified", is(true)))
                .andExpect(jsonPath("$.data.accommodation.entranceLongitude", is(108.458400)));

        String routeReq = """
                {
                  "destinationType": "ACCOMMODATION",
                  "destinationId": %d,
                  "originLatitude": 11.939000,
                  "originLongitude": 108.457000
                }
                """.formatted(target.getId());

        mockMvc.perform(post("/api/v1/navigation/walking-route")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(routeReq))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.success", is(false)));
    }

    @Test
    @DisplayName("Partner chỉ cập nhật tọa độ cơ sở mình sở hữu và coordinateVerified mặc định false")
    void partnerUpdateCoordinates_respectsOwnershipAndResetsVerification() throws Exception {
        User partner1 = userRepository.findByEmail("partner@travelmate.vn").orElseThrow();
        Accommodation ownAcc = accommodationRepository.findByOwner(partner1).stream()
                .filter(a -> a.getPropertyType() == partner1.getPartnerPropertyType())
                .findFirst()
                .orElseThrow();

        String partnerPayload = """
                {
                  "latitude": 11.945001,
                  "longitude": 108.460002
                }
                """;

        mockMvc.perform(patch("/api/v1/partner/accommodations/{id}/coordinates", ownAcc.getId())
                        .with(user(new CustomUserDetails(partner1)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(partnerPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.latitude", is(11.945001)))
                .andExpect(jsonPath("$.data.longitude", is(108.460002)))
                .andExpect(jsonPath("$.data.coordinateVerified", is(false)));

        Accommodation foreignAcc = accommodationRepository.findAll().stream()
                .filter(a -> a.getOwner() == null || !a.getOwner().getId().equals(partner1.getId()))
                .findFirst()
                .orElseThrow();

        mockMvc.perform(patch("/api/v1/partner/accommodations/{id}/coordinates", foreignAcc.getId())
                        .with(user(new CustomUserDetails(partner1)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(partnerPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)));
    }

    @Test
    @DisplayName("Admin Web UI /admin/accommodations render modal tọa độ AR và form POST lưu tọa độ hoạt động")
    void adminWebCoordinateForm_rendersAndSavesCoordinates() throws Exception {
        User admin = userRepository.findByEmail("admin@travelmate.vn").orElseThrow();
        Accommodation target = accommodationRepository.findAll().stream()
                .filter(a -> a.getApprovalStatus() == ApprovalStatus.APPROVED)
                .findFirst()
                .orElseThrow();

        mockMvc.perform(get("/admin/accommodations")
                        .with(user(new CustomUserDetails(admin))))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.containsString("acc-coord-modal")));

        mockMvc.perform(post("/admin/accommodations/{id}/coordinates", target.getId())
                        .with(user(new CustomUserDetails(admin)))
                        .param("latitude", "11.940419")
                        .param("longitude", "108.458313")
                        .param("verified", "true"))
                .andExpect(status().is3xxRedirection());
    }
}
