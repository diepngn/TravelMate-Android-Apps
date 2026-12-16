package com.travelmate.service.routing;

import com.travelmate.dto.api.NavigationDtos.RouteCoordinateDto;
import com.travelmate.dto.api.NavigationDtos.WalkingRouteStepDto;

import java.util.List;

/**
 * Giao diện trừu tượng tách nhà cung cấp định tuyến (OpenRouteService, Valhalla tự host...)
 * khỏi nghiệp vụ dẫn đường AR của TravelMate.
 */
public interface WalkingRouteProvider {

    String providerId();

    boolean isConfigured();

    ProviderRouteData fetchWalkingRoute(double originLat, double originLng, double destLat, double destLng);

    record ProviderRouteData(
            Integer distanceMeters,
            Integer durationSeconds,
            Double ascentMeters,
            Double descentMeters,
            List<RouteCoordinateDto> coordinates,
            List<String> warnings,
            List<WalkingRouteStepDto> steps,
            String provider,
            String attribution
    ) {
    }
}
