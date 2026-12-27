package com.travelmate.controller.page;

import com.travelmate.entity.*;
import com.travelmate.entity.enums.*;
import com.travelmate.repository.*;
import com.travelmate.security.CustomUserDetails;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Stage 2 — Admin Web Tour Center, Categories, Stay Links, TripOrders & Reviews")
class AdminTourWebControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private TourRepository tourRepository;
    @Autowired private TravelDestinationRepository destinationRepository;

    @Test
    @DisplayName("Admin mở /admin/tours, /admin/tours/{id}, /admin/trip-orders, /admin/tour-reviews, /admin/revenue thành công; USER/PARTNER bị chặn")
    void adminWebPagesRenderAndEnforceRbac() throws Exception {
        User admin = userRepository.findByEmail("admin@travelmate.vn").orElseThrow();
        User customer = userRepository.findByEmail("user@travelmate.vn").orElseThrow();
        User partner = userRepository.findByEmail("partner@travelmate.vn").orElseThrow();
        Tour sample = tourRepository.findByTourCodeIgnoreCase("TOUR-DLNT-4N3D").orElseThrow();

        mockMvc.perform(get("/admin/tours").with(user(new CustomUserDetails(customer))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/trip-orders").with(user(new CustomUserDetails(partner))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/admin/tours").with(user(new CustomUserDetails(admin))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("TOUR-DLNT-4N3D")))
                .andExpect(content().string(containsString("Danh mục Tour")))
                .andExpect(content().string(containsString("Đang mở bán")))
                .andExpect(content().string(not(containsString("(Categories)"))))
                .andExpect(content().string(not(containsString("Trang Tour Public"))))
                .andExpect(content().string(not(containsString("DAY_DISCOVERY"))))
                .andExpect(content().string(not(containsString(">ACTIVE<"))));

        mockMvc.perform(get("/admin/tours/{id}", sample.getId()).with(user(new CustomUserDetails(admin))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Chặng lưu trú")))
                .andExpect(content().string(containsString("Lịch khởi hành")))
                .andExpect(content().string(containsString("departure-create-grid")))
                .andExpect(content().string(containsString("link-add-grid")))
                .andExpect(content().string(containsString("form-actions-cell")))
                .andExpect(content().string(not(containsString("name=\"baseInfantPrice\""))))
                .andExpect(content().string(not(containsString("name=\"infantPrice\""))))
                .andExpect(content().string(not(containsString("name=\"infantMaxAge\""))));

        mockMvc.perform(get("/admin/trip-orders").with(user(new CustomUserDetails(admin))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Đơn Tour &amp; Combo")))
                .andExpect(content().string(containsString("Đã xác nhận")))
                .andExpect(content().string(not(containsString(">COMBO_TOUR_STAY<"))))
                .andExpect(content().string(not(containsString(">TOUR_ONLY<"))))
                .andExpect(content().string(not(containsString(">FULL_PAYMENT<"))))
                .andExpect(content().string(not(containsString(">APPROVED<"))))
                .andExpect(content().string(not(containsString(">CONFIRMED<"))))
                .andExpect(content().string(not(containsString(">CANCELLED<"))))
                .andExpect(content().string(not(containsString(">EXPIRED<"))));

        mockMvc.perform(get("/admin/tour-reviews").with(user(new CustomUserDetails(admin))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Quản lý đánh giá Tour")));

        mockMvc.perform(get("/admin/revenue").with(user(new CustomUserDetails(admin))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Tổng hợp doanh thu theo nguồn")));
    }

    @Test
    @DisplayName("Admin tạo Tour mới từ Web form, thêm danh mục, tạo lịch trình và xóa Tour chưa có giao dịch")
    void adminCreateCategoryAndTourViaWebFormWorksEndToEnd() throws Exception {
        User admin = userRepository.findByEmail("admin@travelmate.vn").orElseThrow();
        TravelDestination dalat = destinationRepository.findBySlug("da-lat").orElseThrow();

        mockMvc.perform(post("/admin/tour-categories/create")
                        .with(user(new CustomUserDetails(admin)))
                        .param("code", "WEB_CAT_01")
                        .param("name", "Trải Nghiệm Web")
                        .param("displayOrder", "9"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/tours"));

        mockMvc.perform(post("/admin/tours/create")
                        .with(user(new CustomUserDetails(admin)))
                        .param("tourCode", "TOUR-WEB-TEST")
                        .param("name", "Tour Tạo Từ Web Admin")
                        .param("tourType", "DAY_TOUR")
                        .param("departureLocation", "Đà Lạt")
                        .param("destinationSummary", "Đà Lạt")
                        .param("primaryDestinationId", String.valueOf(dalat.getId()))
                        .param("days", "1")
                        .param("nights", "0")
                        .param("baseAdultPrice", "550000")
                        .param("baseChildPrice", "350000")
                        .param("defaultMaxGuests", "15")
                        .param("firstDepartureDate", LocalDate.now().plusDays(10).toString())
                        .param("firstDepartureTime", "08:00")
                        .param("firstMeetingPoint", "Chợ Đà Lạt"))
                .andExpect(status().is3xxRedirection());

        Tour created = tourRepository.findByTourCodeIgnoreCase("TOUR-WEB-TEST").orElseThrow();
        assertThat(created.getName()).isEqualTo("Tour Tạo Từ Web Admin");
        assertThat(created.getAdultMinAge()).isEqualTo(16);
        assertThat(created.getInfantMaxAge()).isZero();
        assertThat(created.getChildMinAge()).isZero();
        assertThat(created.getBaseInfantPrice()).isZero();

        mockMvc.perform(post("/admin/tours/{id}/delete", created.getId())
                        .with(user(new CustomUserDetails(admin))))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/tours"));

        assertThat(tourRepository.findByTourCodeIgnoreCase("TOUR-WEB-TEST")).isEmpty();
    }
}
