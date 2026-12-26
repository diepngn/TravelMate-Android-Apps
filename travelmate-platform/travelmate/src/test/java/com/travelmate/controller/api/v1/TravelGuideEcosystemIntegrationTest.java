package com.travelmate.controller.api.v1;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Stage 8 — Travel Guide (TravelPost), Home & Destination Ecosystem Integration")
class TravelGuideEcosystemIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("GET /api/v1/home trả về cả featuredAccommodations và featuredTours")
    void homeApi_returnsFeaturedToursAlongsideAccommodations() throws Exception {
        mockMvc.perform(get("/api/v1/home"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.featuredAccommodations", not(empty())))
                .andExpect(jsonPath("$.data.featuredTours", not(empty())))
                .andExpect(jsonPath("$.data.featuredTours[0].tourCode", not(blankOrNullString())));
    }

    @Test
    @DisplayName("GET /api/v1/travel?destination=dalat và /api/v1/travel/ecosystem hợp nhất Cẩm nang, Tour, Combo & Lưu trú")
    void travelEcosystemApi_linksGuidesToursCombosAndAccommodationsByDestination() throws Exception {
        mockMvc.perform(get("/api/v1/travel").param("destination", "dalat"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.destinationMode", is(true)))
                .andExpect(jsonPath("$.data.destinationLabel", is("Đà Lạt")))
                .andExpect(jsonPath("$.data.recommendedTours", not(empty())))
                .andExpect(jsonPath("$.data.recommendedTours[*].tourCode", hasItem("TOUR-DL-3N2D")))
                .andExpect(jsonPath("$.data.recommendedAccommodations", not(empty())))
                .andExpect(jsonPath("$.data.recommendedAccommodations[*].city", everyItem(containsString("Đà Lạt"))));

        mockMvc.perform(get("/api/v1/travel/ecosystem").param("destination", "nha-trang"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.destinationSlug", is("nha-trang")))
                .andExpect(jsonPath("$.data.destinationLabel", is("Nha Trang")))
                .andExpect(jsonPath("$.data.tours[*].tourCode", hasItem("TOUR-DLNT-4N3D")))
                .andExpect(jsonPath("$.data.combos[*].tourCode", hasItem("TOUR-DLNT-4N3D")))
                .andExpect(jsonPath("$.data.accommodations[*].name", hasItem("Vinpearl Resort & Spa Nha Trang")));
    }

    @Test
    @DisplayName("GET /travel?destination=dalat trên web render 200 OK và gắn recommendedTours/Accommodations")
    void webTravelPage_bindsEcosystemRecommendationsWithoutBreakingView() throws Exception {
        mockMvc.perform(get("/travel").param("destination", "dalat"))
                .andExpect(status().isOk())
                .andExpect(view().name("user/travel"))
                .andExpect(model().attributeExists("destinationPosts", "recommendedTours", "recommendedAccommodations"));
    }
}
