package com.travelmate.controller.api.v1;

import com.travelmate.dto.api.ApiResponse;
import com.travelmate.dto.api.PartnerDtos.UpdateCoordinatesRequest;
import com.travelmate.dto.api.TravelDtos.AccommodationSummaryDto;
import com.travelmate.entity.Accommodation;
import com.travelmate.entity.AdminActionLog;
import com.travelmate.repository.AdminActionLogRepository;
import com.travelmate.security.CustomUserDetails;
import com.travelmate.service.AccommodationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/accommodations")
public class AdminAccommodationApiController {

    private final AccommodationService accommodationService;
    private final AdminActionLogRepository actionLogRepository;

    public AdminAccommodationApiController(AccommodationService accommodationService,
                                           AdminActionLogRepository actionLogRepository) {
        this.accommodationService = accommodationService;
        this.actionLogRepository = actionLogRepository;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<AccommodationSummaryDto>>> listAll() {
        List<AccommodationSummaryDto> list = accommodationService.getAllAccommodationsForAdmin().stream()
                .map(AccommodationSummaryDto::from)
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(list));
    }

    @PatchMapping("/{id}/coordinates")
    public ResponseEntity<ApiResponse<AccommodationSummaryDto>> updateCoordinates(
            @PathVariable Long id,
            @RequestBody UpdateCoordinatesRequest request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        Accommodation updated = accommodationService.updateCoordinatesByAdmin(
                id,
                request.latitude(),
                request.longitude(),
                request.entranceLatitude(),
                request.entranceLongitude(),
                request.verified()
        );
        String actor = principal != null ? principal.getUsername() : "admin";
        actionLogRepository.save(new AdminActionLog(
                actor,
                "ADMIN_UPDATE_COORDINATES",
                "ACCOMMODATION",
                updated.getId(),
                "Admin cập nhật tọa độ (" + updated.hasUsableCoordinates() + "): " + updated.getName(),
                null
        ));
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã cập nhật tọa độ GPS cơ sở lưu trú.",
                AccommodationSummaryDto.from(updated)));
    }
}
