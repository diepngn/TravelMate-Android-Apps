package com.travelmate.controller.api.v1;

import com.travelmate.dto.api.ApiResponse;
import com.travelmate.dto.api.TourDtos.TourCategoryDto;
import com.travelmate.dto.api.TourDtos.TourDepartureDto;
import com.travelmate.dto.api.TourDtos.TourDetailDto;
import com.travelmate.dto.api.TourDtos.TourReviewDto;
import com.travelmate.dto.api.TourDtos.TourSearchCriteria;
import com.travelmate.dto.api.TourDtos.TourSummaryDto;
import com.travelmate.dto.api.TourLinkDtos.TourStayOptionsResponse;
import com.travelmate.entity.enums.TourType;
import com.travelmate.service.TourLinkService;
import com.travelmate.service.TourReviewService;
import com.travelmate.service.TourService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/tours")
public class TourApiController {

    private final TourService tourService;
    private final TourLinkService tourLinkService;
    private final TourReviewService tourReviewService;

    public TourApiController(TourService tourService,
                             TourLinkService tourLinkService) {
        this(tourService, tourLinkService, null);
    }

    @Autowired
    public TourApiController(TourService tourService,
                             TourLinkService tourLinkService,
                             TourReviewService tourReviewService) {
        this.tourService = tourService;
        this.tourLinkService = tourLinkService;
        this.tourReviewService = tourReviewService;
    }

    @GetMapping("/categories")
    public ResponseEntity<ApiResponse<List<TourCategoryDto>>> getActiveCategories() {
        return ResponseEntity.ok(ApiResponse.ok(tourService.getActiveCategories()));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<TourSummaryDto>>> searchTours(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long destinationId,
            @RequestParam(required = false) String destination,
            @RequestParam(required = false) String departureLocation,
            @RequestParam(required = false) String tourType,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String categoryCode,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate departureDate,
            @RequestParam(required = false) Integer guests,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) Integer minDays,
            @RequestParam(required = false) Integer maxDays,
            @RequestParam(required = false) Boolean hasAccommodation,
            @RequestParam(required = false) Boolean availableOnly,
            @RequestParam(required = false) BigDecimal minRating,
            @RequestParam(required = false) String sortBy) {

        TourType parsedType = null;
        if (tourType != null && !tourType.isBlank() && !"ALL".equalsIgnoreCase(tourType)) {
            try {
                parsedType = TourType.valueOf(tourType.trim().toUpperCase());
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("Loại tour không hợp lệ: " + tourType);
            }
        }

        TourSearchCriteria criteria = new TourSearchCriteria(
                keyword, destinationId, destination, parsedType, departureDate, guests,
                minPrice, maxPrice, minDays, maxDays, hasAccommodation, availableOnly,
                minRating, sortBy, categoryId, categoryCode, departureLocation
        );
        return ResponseEntity.ok(ApiResponse.ok(tourService.searchActiveTours(criteria)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<TourDetailDto>> getTourDetail(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(tourService.getActiveTourDetail(id)));
    }

    @GetMapping("/{id}/departures")
    public ResponseEntity<ApiResponse<List<TourDepartureDto>>> getTourDepartures(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) Integer guests,
            @RequestParam(required = false, defaultValue = "false") boolean availableOnly) {
        return ResponseEntity.ok(ApiResponse.ok(
                tourService.getActiveTourDepartures(id, fromDate, guests, availableOnly)));
    }

    @GetMapping("/{id}/linked-accommodations")
    public ResponseEntity<ApiResponse<TourStayOptionsResponse>> getLinkedAccommodations(
            @PathVariable Long id,
            @RequestParam(required = false) Long departureId) {
        return ResponseEntity.ok(ApiResponse.ok(
                tourLinkService.getStayOptionsForTour(id, departureId)));
    }

    @GetMapping("/{id}/reviews")
    public ResponseEntity<ApiResponse<List<TourReviewDto>>> getTourReviews(@PathVariable Long id) {
        List<TourReviewDto> reviews = tourReviewService != null
                ? tourReviewService.getVisibleReviewsForTour(id)
                : List.of();
        return ResponseEntity.ok(ApiResponse.ok(reviews));
    }
}
