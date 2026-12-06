package com.travelmate.controller.api.v1;

import com.travelmate.dto.EcosystemRevenueSummaryDto;
import com.travelmate.dto.api.ApiResponse;
import com.travelmate.dto.api.TourDtos.*;
import com.travelmate.dto.api.TourLinkDtos.*;
import com.travelmate.dto.api.TripOrderDtos.TripOrderDetailDto;
import com.travelmate.service.RevenueService;
import com.travelmate.service.TourLinkService;
import com.travelmate.service.TourService;
import com.travelmate.service.TripBookingService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminTourApiController {

    private final TourService tourService;
    private final TourLinkService tourLinkService;
    private final RevenueService revenueService;
    private final TripBookingService tripBookingService;

    public AdminTourApiController(TourService tourService,
                                  TourLinkService tourLinkService) {
        this(tourService, tourLinkService, null, null);
    }

    public AdminTourApiController(TourService tourService,
                                  TourLinkService tourLinkService,
                                  RevenueService revenueService) {
        this(tourService, tourLinkService, revenueService, null);
    }

    @Autowired
    public AdminTourApiController(TourService tourService,
                                  TourLinkService tourLinkService,
                                  RevenueService revenueService,
                                  TripBookingService tripBookingService) {
        this.tourService = tourService;
        this.tourLinkService = tourLinkService;
        this.revenueService = revenueService;
        this.tripBookingService = tripBookingService;
    }

    @PostMapping("/trip-orders/{id}/complete")
    public ResponseEntity<ApiResponse<TripOrderDetailDto>> completeTripOrder(@PathVariable Long id) {
        if (tripBookingService == null) {
            throw new IllegalStateException("TripBookingService chưa sẵn sàng.");
        }
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã đánh dấu hoàn thành đơn du lịch",
                tripBookingService.markTripOrderCompleted(id)));
    }

    @GetMapping("/tours/revenue-summary")
    public ResponseEntity<ApiResponse<EcosystemRevenueSummaryDto>> ecosystemRevenueSummary() {
        EcosystemRevenueSummaryDto summary = revenueService != null
                ? revenueService.calculateEcosystemRevenueSummary()
                : new EcosystemRevenueSummaryDto();
        return ResponseEntity.ok(ApiResponse.ok(summary));
    }

    @GetMapping("/tours")
    public ResponseEntity<ApiResponse<List<TourSummaryDto>>> listAllTours() {
        return ResponseEntity.ok(ApiResponse.ok(tourService.getAllToursForAdmin()));
    }

    @GetMapping("/tours/{id}")
    public ResponseEntity<ApiResponse<TourDetailDto>> getTourDetail(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(tourService.getTourDetailForAdmin(id)));
    }

    @PostMapping("/tours")
    public ResponseEntity<ApiResponse<TourDetailDto>> createTour(@Valid @RequestBody TourUpsertRequest request) {
        TourDetailDto created = tourService.createTour(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Tạo tour du lịch thành công", created));
    }

    @PutMapping("/tours/{id}")
    public ResponseEntity<ApiResponse<TourDetailDto>> updateTour(
            @PathVariable Long id,
            @Valid @RequestBody TourUpsertRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Cập nhật tour du lịch thành công", tourService.updateTour(id, request)));
    }

    @PatchMapping("/tours/{id}/status")
    public ResponseEntity<ApiResponse<TourSummaryDto>> updateTourStatus(
            @PathVariable Long id,
            @Valid @RequestBody TourStatusUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Cập nhật trạng thái tour thành công", tourService.updateTourStatus(id, request.status())));
    }

    @PostMapping("/tours/{tourId}/departures")
    public ResponseEntity<ApiResponse<TourDepartureDto>> createDeparture(
            @PathVariable Long tourId,
            @Valid @RequestBody TourDepartureUpsertRequest request) {
        TourDepartureDto created = tourService.createDeparture(tourId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Tạo lịch khởi hành thành công", created));
    }

    @PutMapping("/departures/{departureId}")
    public ResponseEntity<ApiResponse<TourDepartureDto>> updateDeparture(
            @PathVariable Long departureId,
            @Valid @RequestBody TourDepartureUpsertRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Cập nhật lịch khởi hành thành công", tourService.updateDeparture(departureId, request)));
    }

    @GetMapping("/tours/{tourId}/stay-links")
    public ResponseEntity<ApiResponse<TourStayOptionsResponse>> getStayLinks(
            @PathVariable Long tourId,
            @RequestParam(required = false) Long departureId) {
        return ResponseEntity.ok(ApiResponse.ok(tourLinkService.getAdminStayLinksOverview(tourId, departureId)));
    }

    @PutMapping("/tours/{tourId}/segments")
    public ResponseEntity<ApiResponse<List<TourStaySegmentDto>>> replaceStaySegments(
            @PathVariable Long tourId,
            @Valid @RequestBody ReplaceStaySegmentsRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Cập nhật chặng lưu trú thành công",
                tourLinkService.replaceStaySegments(tourId, request.segments())));
    }

    @PostMapping("/tours/{tourId}/linked-accommodations")
    public ResponseEntity<ApiResponse<LinkedAccommodationOptionDto>> linkAccommodation(
            @PathVariable Long tourId,
            @Valid @RequestBody LinkAccommodationRequest request) {
        LinkedAccommodationOptionDto created = tourLinkService.linkAccommodation(tourId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Liên kết cơ sở lưu trú với tour thành công", created));
    }

    @DeleteMapping("/tours/{tourId}/linked-accommodations/{linkId}")
    public ResponseEntity<ApiResponse<Void>> unlinkAccommodation(
            @PathVariable Long tourId,
            @PathVariable Long linkId) {
        tourLinkService.unlinkAccommodation(tourId, linkId);
        return ResponseEntity.ok(ApiResponse.ok("Đã gỡ liên kết cơ sở lưu trú khỏi tour", null));
    }
}
