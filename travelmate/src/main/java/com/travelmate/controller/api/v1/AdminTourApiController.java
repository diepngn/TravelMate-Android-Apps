package com.travelmate.controller.api.v1;

import com.travelmate.dto.EcosystemRevenueSummaryDto;
import com.travelmate.dto.api.ApiResponse;
import com.travelmate.dto.api.TourDtos.*;
import com.travelmate.dto.api.TourLinkDtos.*;
import com.travelmate.dto.api.TripOrderDtos.TripOrderDetailDto;
import com.travelmate.dto.api.TripOrderDtos.TripOrderSummaryDto;
import com.travelmate.entity.AdminActionLog;
import com.travelmate.repository.AdminActionLogRepository;
import com.travelmate.service.RevenueService;
import com.travelmate.service.TourLinkService;
import com.travelmate.service.TourReviewService;
import com.travelmate.service.TourService;
import com.travelmate.service.TripBookingService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminTourApiController {

    private final TourService tourService;
    private final TourLinkService tourLinkService;
    private final RevenueService revenueService;
    private final TripBookingService tripBookingService;
    private TourReviewService tourReviewService;
    private AdminActionLogRepository actionLogRepository;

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

    @Autowired(required = false)
    public void setTourReviewService(TourReviewService tourReviewService) {
        this.tourReviewService = tourReviewService;
    }

    @Autowired(required = false)
    public void setActionLogRepository(AdminActionLogRepository actionLogRepository) {
        this.actionLogRepository = actionLogRepository;
    }

    private void audit(Authentication auth, String actionType, String targetType, Long targetId, String description) {
        if (actionLogRepository == null) {
            return;
        }
        String email = (auth != null && auth.getName() != null) ? auth.getName() : "admin@travelmate.vn";
        actionLogRepository.save(new AdminActionLog(email, actionType, targetType, targetId, description, null));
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

    @DeleteMapping("/tours/{id}")
    public ResponseEntity<ApiResponse<String>> deleteOrDeactivateTour(
            @PathVariable Long id, Authentication auth) {
        boolean hardDeleted = tourService.deleteTourOrDeactivate(id);
        String msg = hardDeleted ? "Đã xóa tour vĩnh viễn" : "Tour đã có lịch sử giao dịch — đã ngừng mở bán (INACTIVE)";
        audit(auth, hardDeleted ? "DELETE_TOUR" : "DEACTIVATE_TOUR", "TOUR", id, msg);
        return ResponseEntity.ok(ApiResponse.ok(msg, hardDeleted ? "DELETED" : "DEACTIVATED"));
    }

    @DeleteMapping("/departures/{departureId}")
    public ResponseEntity<ApiResponse<Void>> deleteDeparture(
            @PathVariable Long departureId, Authentication auth) {
        tourService.deleteDepartureIfUnused(departureId);
        audit(auth, "DELETE_TOUR_DEPARTURE", "TOUR_DEPARTURE", departureId, "Xóa lịch khởi hành chưa phát sinh đặt chỗ");
        return ResponseEntity.ok(ApiResponse.ok("Đã xóa lịch khởi hành", null));
    }

    @PostMapping("/departures/{departureId}/cancel")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> cancelDeparture(
            @PathVariable Long departureId,
            @RequestBody(required = false) Map<String, String> body,
            Authentication auth) {
        if (tripBookingService == null) {
            throw new IllegalStateException("TripBookingService chưa sẵn sàng.");
        }
        String reason = body != null ? body.get("reason") : null;
        int cancelledOrders = tripBookingService.cancelDepartureAndAffectedOrdersByAdmin(departureId, reason);
        audit(auth, "CANCEL_TOUR_DEPARTURE", "TOUR_DEPARTURE", departureId,
                "Hủy lịch khởi hành và xử lý hoàn tiền " + cancelledOrders + " đơn liên quan");
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã hủy lịch khởi hành và xử lý " + cancelledOrders + " đơn bị ảnh hưởng",
                Map.of("cancelledOrders", cancelledOrders)));
    }

    @GetMapping("/tour-categories")
    public ResponseEntity<ApiResponse<List<TourCategoryDto>>> listCategories() {
        return ResponseEntity.ok(ApiResponse.ok(tourService.getAllCategoriesForAdmin()));
    }

    @PostMapping("/tour-categories")
    public ResponseEntity<ApiResponse<TourCategoryDto>> createCategory(
            @Valid @RequestBody TourCategoryUpsertRequest request, Authentication auth) {
        TourCategoryDto created = tourService.createCategory(request);
        audit(auth, "CREATE_TOUR_CATEGORY", "TOUR_CATEGORY", created.id(), "Tạo danh mục " + created.code());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Tạo danh mục tour thành công", created));
    }

    @PutMapping("/tour-categories/{id}")
    public ResponseEntity<ApiResponse<TourCategoryDto>> updateCategory(
            @PathVariable Long id,
            @Valid @RequestBody TourCategoryUpsertRequest request,
            Authentication auth) {
        TourCategoryDto updated = tourService.updateCategory(id, request);
        audit(auth, "UPDATE_TOUR_CATEGORY", "TOUR_CATEGORY", id, "Cập nhật danh mục " + updated.code());
        return ResponseEntity.ok(ApiResponse.ok("Cập nhật danh mục tour thành công", updated));
    }

    @PatchMapping("/tour-categories/{id}/toggle")
    public ResponseEntity<ApiResponse<TourCategoryDto>> toggleCategory(
            @PathVariable Long id, Authentication auth) {
        TourCategoryDto toggled = tourService.toggleCategory(id);
        audit(auth, "TOGGLE_TOUR_CATEGORY", "TOUR_CATEGORY", id,
                "Chuyển trạng thái danh mục " + toggled.code() + " -> " + (toggled.active() ? "ACTIVE" : "INACTIVE"));
        return ResponseEntity.ok(ApiResponse.ok("Đã cập nhật trạng thái danh mục", toggled));
    }

    @GetMapping("/trip-orders")
    public ResponseEntity<ApiResponse<List<TripOrderSummaryDto>>> listTripOrders(
            @RequestParam(required = false) String status) {
        if (tripBookingService == null) {
            return ResponseEntity.ok(ApiResponse.ok(List.of()));
        }
        return ResponseEntity.ok(ApiResponse.ok(tripBookingService.getAllTripOrdersForAdmin(status)));
    }

    @GetMapping("/trip-orders/{id}")
    public ResponseEntity<ApiResponse<TripOrderDetailDto>> getTripOrderDetail(@PathVariable Long id) {
        if (tripBookingService == null) {
            throw new IllegalStateException("TripBookingService chưa sẵn sàng.");
        }
        return ResponseEntity.ok(ApiResponse.ok(tripBookingService.getTripOrderDetailForAdmin(id)));
    }

    @PostMapping("/trip-orders/{id}/cancel")
    public ResponseEntity<ApiResponse<TripOrderDetailDto>> cancelTripOrder(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, Object> body,
            Authentication auth) {
        if (tripBookingService == null) {
            throw new IllegalStateException("TripBookingService chưa sẵn sàng.");
        }
        String reason = body != null && body.get("reason") != null ? body.get("reason").toString() : null;
        boolean fullRefund = body == null || !Boolean.FALSE.equals(body.get("fullRefund"));
        TripOrderDetailDto res = tripBookingService.cancelTripOrderByAdmin(id, reason, fullRefund);
        audit(auth, "CANCEL_TRIP_ORDER", "TRIP_ORDER", id,
                "Admin hủy đơn " + res.tripCode() + (fullRefund ? " (hoàn 100%)" : " (theo chính sách)"));
        return ResponseEntity.ok(ApiResponse.ok("Đã hủy đơn du lịch", res));
    }

    @PostMapping("/trip-orders/{id}/mark-refunded")
    public ResponseEntity<ApiResponse<TripOrderDetailDto>> markTripOrderRefunded(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body,
            Authentication auth) {
        if (tripBookingService == null) {
            throw new IllegalStateException("TripBookingService chưa sẵn sàng.");
        }
        String note = body != null ? body.get("note") : null;
        TripOrderDetailDto res = tripBookingService.markTripOrderRefundedByAdmin(id, note);
        audit(auth, "MARK_TRIP_ORDER_REFUNDED", "TRIP_ORDER", id, "Xác nhận hoàn tiền đơn " + res.tripCode());
        return ResponseEntity.ok(ApiResponse.ok("Đã ghi nhận hoàn tiền", res));
    }

    @GetMapping("/tour-reviews")
    public ResponseEntity<ApiResponse<List<TourReviewDto>>> listTourReviews(
            @RequestParam(required = false) Long tourId) {
        if (tourReviewService == null) {
            return ResponseEntity.ok(ApiResponse.ok(List.of()));
        }
        return ResponseEntity.ok(ApiResponse.ok(tourReviewService.getAllReviewsForAdmin(tourId)));
    }

    @PostMapping("/tour-reviews/{id}/hide")
    public ResponseEntity<ApiResponse<TourReviewDto>> hideTourReview(@PathVariable Long id, Authentication auth) {
        if (tourReviewService == null) {
            throw new IllegalStateException("TourReviewService chưa sẵn sàng.");
        }
        TourReviewDto dto = tourReviewService.setReviewHiddenByAdmin(id, true);
        audit(auth, "HIDE_TOUR_REVIEW", "TOUR_REVIEW", id, "Ẩn đánh giá tour #" + id);
        return ResponseEntity.ok(ApiResponse.ok("Đã ẩn đánh giá tour", dto));
    }

    @PostMapping("/tour-reviews/{id}/unhide")
    public ResponseEntity<ApiResponse<TourReviewDto>> unhideTourReview(@PathVariable Long id, Authentication auth) {
        if (tourReviewService == null) {
            throw new IllegalStateException("TourReviewService chưa sẵn sàng.");
        }
        TourReviewDto dto = tourReviewService.setReviewHiddenByAdmin(id, false);
        audit(auth, "UNHIDE_TOUR_REVIEW", "TOUR_REVIEW", id, "Hiện lại đánh giá tour #" + id);
        return ResponseEntity.ok(ApiResponse.ok("Đã hiện lại đánh giá tour", dto));
    }
}
