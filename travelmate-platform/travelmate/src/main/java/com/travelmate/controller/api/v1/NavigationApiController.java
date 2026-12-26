package com.travelmate.controller.api.v1;

import com.travelmate.dto.api.ApiResponse;
import com.travelmate.dto.api.NavigationDtos.ArDestinationItemDto;
import com.travelmate.dto.api.NavigationDtos.WalkingRouteRequest;
import com.travelmate.dto.api.NavigationDtos.WalkingRouteResponse;
import com.travelmate.service.NavigationRouteService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/navigation")
public class NavigationApiController {

    private final NavigationRouteService navigationRouteService;

    public NavigationApiController(NavigationRouteService navigationRouteService) {
        this.navigationRouteService = navigationRouteService;
    }

    @GetMapping("/destinations")
    public ResponseEntity<ApiResponse<List<ArDestinationItemDto>>> listDestinations(
            @RequestParam(required = false, defaultValue = "") String keyword) {
        return ResponseEntity.ok(ApiResponse.ok(navigationRouteService.listDestinations(keyword)));
    }

    @PostMapping("/walking-route")
    public ResponseEntity<ApiResponse<WalkingRouteResponse>> computeWalkingRoute(
            @RequestBody WalkingRouteRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(navigationRouteService.computeWalkingRoute(request)));
    }
}
