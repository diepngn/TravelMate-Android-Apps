package com.travelmate.dto.api;

import com.travelmate.entity.Accommodation;
import com.travelmate.entity.Tour;
import com.travelmate.entity.TourDeparture;
import com.travelmate.util.GeoCoordinateValidator;

import java.util.List;

public final class NavigationDtos {

    public static final String TYPE_ACCOMMODATION = "ACCOMMODATION";
    public static final String TYPE_TOUR_MEETING_POINT = "TOUR_MEETING_POINT";
    public static final String DEFAULT_OSM_ATTRIBUTION = "openrouteservice.org | OpenStreetMap contributors";

    private NavigationDtos() {
    }

    public record ArDestinationItemDto(
            String destinationType,
            Long destinationId,
            String name,
            String subtitle,
            String city,
            String address,
            String thumbnailUrl,
            Double latitude,
            Double longitude,
            Double entranceLatitude,
            Double entranceLongitude,
            boolean coordinateVerified
    ) {
        public static ArDestinationItemDto fromAccommodation(Accommodation a) {
            String type = a.getPropertyType() != null ? a.getPropertyType().name() : "HOTEL";
            return new ArDestinationItemDto(
                    TYPE_ACCOMMODATION,
                    a.getId(),
                    a.getName(),
                    type,
                    a.getCity(),
                    a.getAddress(),
                    a.getThumbnailUrl(),
                    a.getLatitude(),
                    a.getLongitude(),
                    a.getEntranceLatitude(),
                    a.getEntranceLongitude(),
                    a.hasUsableCoordinates()
            );
        }

        public static ArDestinationItemDto fromTourDeparture(Tour tour, TourDeparture dep) {
            String tourTitle = tour != null ? tour.getName() : "Tour TravelMate";
            String depLabel = dep.getDepartureDate() != null
                    ? dep.getDepartureDate().toString() + " " + (dep.getDepartureTime() != null ? dep.getDepartureTime() : "")
                    : dep.getDepartureCode();
            return new ArDestinationItemDto(
                    TYPE_TOUR_MEETING_POINT,
                    dep.getId(),
                    tourTitle,
                    "Điểm hẹn tour • " + depLabel.trim(),
                    tour != null ? tour.getDepartureLocation() : null,
                    dep.getMeetingPoint(),
                    tour != null ? tour.getThumbnailUrl() : null,
                    dep.getMeetingLatitude(),
                    dep.getMeetingLongitude(),
                    null,
                    null,
                    GeoCoordinateValidator.isFiniteCoordinate(dep.getMeetingLatitude(), dep.getMeetingLongitude())
                            && Boolean.TRUE.equals(dep.getMeetingCoordinateVerified())
            );
        }
    }

    public record WalkingRouteRequest(
            String destinationType,
            Long destinationId,
            Double originLatitude,
            Double originLongitude,
            Boolean bypassCache
    ) {
        public WalkingRouteRequest(
                String destinationType,
                Long destinationId,
                Double originLatitude,
                Double originLongitude
        ) {
            this(destinationType, destinationId, originLatitude, originLongitude, null);
        }
    }

    /**
     * Điểm tọa độ tuyến đường nội bộ đã chuẩn hóa (latitude trước, longitude sau).
     * elevationMeters chỉ dùng tham khảo địa hình thô, không thay thế ARCore Depth / Terrain Anchors.
     */
    public record RouteCoordinateDto(
            Double latitude,
            Double longitude,
            Double elevationMeters
    ) {
    }

    public record WalkingRouteStepDto(
            Integer distanceMeters,
            Integer durationSeconds,
            String instruction,
            String maneuver,
            String streetName,
            Double startLatitude,
            Double startLongitude,
            Double endLatitude,
            Double endLongitude,
            Integer wayPointStartIndex,
            Integer wayPointEndIndex
    ) {
    }

    public record WalkingRouteResponse(
            String destinationType,
            Long destinationId,
            String destinationName,
            Double destinationLatitude,
            Double destinationLongitude,
            Integer distanceMeters,
            Integer durationSeconds,
            Double ascentMeters,
            Double descentMeters,
            List<RouteCoordinateDto> coordinates,
            List<String> warnings,
            List<WalkingRouteStepDto> steps,
            String provider,
            String attribution,
            boolean cached,
            boolean entranceVerified,
            Double accessibleEndpointGapMeters
    ) {
        public WalkingRouteResponse(
                String destinationType,
                Long destinationId,
                String destinationName,
                Double destinationLatitude,
                Double destinationLongitude,
                Integer distanceMeters,
                Integer durationSeconds,
                Double ascentMeters,
                Double descentMeters,
                List<RouteCoordinateDto> coordinates,
                List<String> warnings,
                List<WalkingRouteStepDto> steps,
                String provider,
                String attribution,
                boolean cached
        ) {
            this(
                    destinationType,
                    destinationId,
                    destinationName,
                    destinationLatitude,
                    destinationLongitude,
                    distanceMeters,
                    durationSeconds,
                    ascentMeters,
                    descentMeters,
                    coordinates,
                    warnings,
                    steps,
                    provider,
                    attribution,
                    cached,
                    false,
                    null
            );
        }
    }
}
