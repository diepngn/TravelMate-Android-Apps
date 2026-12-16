package com.travelmate.service;

import com.travelmate.dto.api.NavigationDtos;
import com.travelmate.dto.api.NavigationDtos.ArDestinationItemDto;
import com.travelmate.dto.api.NavigationDtos.WalkingRouteRequest;
import com.travelmate.dto.api.NavigationDtos.WalkingRouteResponse;
import com.travelmate.entity.Accommodation;
import com.travelmate.entity.Tour;
import com.travelmate.entity.TourDeparture;
import com.travelmate.entity.enums.ApprovalStatus;
import com.travelmate.entity.enums.TourDepartureStatus;
import com.travelmate.entity.enums.TourStatus;
import com.travelmate.repository.AccommodationRepository;
import com.travelmate.repository.TourDepartureRepository;
import com.travelmate.repository.TourRepository;
import com.travelmate.service.routing.WalkingRouteProvider;
import com.travelmate.service.routing.WalkingRouteProvider.ProviderRouteData;
import com.travelmate.util.DestinationAliasUtil;
import com.travelmate.util.GeoCoordinateValidator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * NavigationRouteService — Điều phối danh sách điểm đến TravelMate và tính tuyến đi bộ AR
 * thông qua giao diện WalkingRouteProvider (hiện dùng OpenRouteService miễn phí, dễ mở rộng sang Valhalla).
 *
 * Cơ chế bảo vệ hạn mức miễn phí (Standard 2.000 lượt/ngày, 40 lượt/phút):
 *  - Cache ngắn hạn theo ô lưới gốc ~20m + ID điểm đến (mặc định 120s) để tránh gọi lặp do nhiễu GPS nhỏ.
 *  - Giới hạn tần suất cục bộ theo cửa sổ 60 giây (mặc định tối đa 35 lượt/phút) trả HTTP 429 trước khi chạm trần upstream.
 *  - Không tạo tuyến thẳng giả qua công trình hay chuyển sang dịch vụ trả phí khi lỗi hoặc thiếu API key.
 */
@Service
public class NavigationRouteService {

    private static final long ONE_MINUTE_MS = 60_000L;

    private final AccommodationService accommodationService;
    private final AccommodationRepository accommodationRepository;
    private final TourRepository tourRepository;
    private final TourDepartureRepository tourDepartureRepository;
    private final WalkingRouteProvider walkingRouteProvider;

    private final Map<RouteCacheKey, CachedRouteEntry> routeCache = new ConcurrentHashMap<>();
    private final Deque<Long> upstreamRequestTimestamps = new ArrayDeque<>();
    private final Object rateLimitLock = new Object();

    @Value("${travelmate.navigation.ors.max-requests-per-minute:35}")
    private int maxRequestsPerMinute = 35;

    @Value("${travelmate.navigation.ors.cache-ttl-seconds:120}")
    private long cacheTtlSeconds = 120L;

    @Autowired
    public NavigationRouteService(AccommodationService accommodationService,
                                  AccommodationRepository accommodationRepository,
                                  TourRepository tourRepository,
                                  TourDepartureRepository tourDepartureRepository,
                                  WalkingRouteProvider walkingRouteProvider) {
        this.accommodationService = accommodationService;
        this.accommodationRepository = accommodationRepository;
        this.tourRepository = tourRepository;
        this.tourDepartureRepository = tourDepartureRepository;
        this.walkingRouteProvider = walkingRouteProvider;
    }

    NavigationRouteService(AccommodationService accommodationService,
                           AccommodationRepository accommodationRepository,
                           TourRepository tourRepository,
                           TourDepartureRepository tourDepartureRepository,
                           WalkingRouteProvider walkingRouteProvider,
                           int maxRequestsPerMinute,
                           long cacheTtlSeconds) {
        this(accommodationService, accommodationRepository, tourRepository, tourDepartureRepository, walkingRouteProvider);
        this.maxRequestsPerMinute = maxRequestsPerMinute;
        this.cacheTtlSeconds = cacheTtlSeconds;
    }

    @Transactional(readOnly = true)
    public List<ArDestinationItemDto> listDestinations(String keyword) {
        List<ArDestinationItemDto> items = new ArrayList<>();

        for (Accommodation acc : accommodationService.searchAllTypes(keyword)) {
            items.add(ArDestinationItemDto.fromAccommodation(acc));
        }

        List<Tour> activeTours = tourRepository.findByStatusOrderByFeaturedDescCreatedAtDesc(TourStatus.ACTIVE);
        if (!activeTours.isEmpty()) {
            Map<Long, Tour> tourById = activeTours.stream()
                    .collect(Collectors.toMap(Tour::getId, Function.identity(), (a, b) -> a));
            List<TourDeparture> departures = tourDepartureRepository
                    .findByTour_IdInAndDepartureDateGreaterThanEqualOrderByDepartureDateAsc(
                            tourById.keySet(),
                            LocalDate.now()
                    );
            String normKw = DestinationAliasUtil.normalizeText(keyword);
            for (TourDeparture dep : departures) {
                if (dep.getStatus() != TourDepartureStatus.OPEN) {
                    continue;
                }
                if (dep.getMeetingPoint() == null || dep.getMeetingPoint().isBlank()) {
                    continue;
                }
                Tour tour = dep.getTour() != null ? tourById.getOrDefault(dep.getTour().getId(), dep.getTour()) : null;
                if (!normKw.isBlank() && !matchesTourKeyword(tour, dep, normKw)) {
                    continue;
                }
                items.add(ArDestinationItemDto.fromTourDeparture(tour, dep));
            }
        }

        return items;
    }

    @Transactional(readOnly = true)
    public WalkingRouteResponse computeWalkingRoute(WalkingRouteRequest request) {
        if (request == null || request.destinationId() == null) {
            throw new IllegalArgumentException("Thiếu mã điểm đến cần dẫn đường.");
        }
        GeoCoordinateValidator.validateRequiredCoordinate(
                request.originLatitude(),
                request.originLongitude(),
                "Vị trí hiện tại của người dùng"
        );

        String type = (request.destinationType() == null || request.destinationType().isBlank())
                ? NavigationDtos.TYPE_ACCOMMODATION
                : request.destinationType().trim().toUpperCase(Locale.ROOT);

        ResolvedTarget target = resolveVerifiedTarget(type, request.destinationId());

        if (walkingRouteProvider == null || !walkingRouteProvider.isConfigured()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Chưa cấu hình OPENROUTESERVICE_API_KEY trên máy chủ để tính tuyến đi bộ miễn phí."
            );
        }

        long nowMs = Instant.now().toEpochMilli();
        boolean bypassCache = Boolean.TRUE.equals(request.bypassCache());
        RouteCacheKey cacheKey = quantizeCacheKey(type, request.destinationId(),
                request.originLatitude(), request.originLongitude());
        if (cacheTtlSeconds > 0 && !bypassCache) {
            CachedRouteEntry cached = routeCache.get(cacheKey);
            if (cached != null
                    && cached.expiresAtMs() > nowMs
                    && Math.abs(cached.targetLat() - target.latitude()) < 1e-6
                    && Math.abs(cached.targetLng() - target.longitude()) < 1e-6) {
                WalkingRouteResponse r = cached.response();
                return new WalkingRouteResponse(
                        r.destinationType(), r.destinationId(), target.name(),
                        r.destinationLatitude(), r.destinationLongitude(),
                        r.distanceMeters(), r.durationSeconds(), r.ascentMeters(), r.descentMeters(),
                        r.coordinates(), r.warnings(), r.steps(),
                        r.provider(), r.attribution(), true,
                        r.entranceVerified(), r.accessibleEndpointGapMeters()
                );
            }
            if (cached != null && cached.expiresAtMs() <= nowMs) {
                routeCache.remove(cacheKey, cached);
            }
        }

        acquirePerMinuteQuotaSlot(nowMs);

        ProviderRouteData data = walkingRouteProvider.fetchWalkingRoute(
                request.originLatitude(),
                request.originLongitude(),
                target.latitude(),
                target.longitude()
        );

        NavigationDtos.RouteCoordinateDto lastCoord = data.coordinates().get(data.coordinates().size() - 1);
        double accessibleGapMeters = Math.round(
                haversineMeters(lastCoord.latitude(), lastCoord.longitude(), target.latitude(), target.longitude()) * 10.0
        ) / 10.0;

        List<String> finalWarnings = new ArrayList<>(data.warnings() != null ? data.warnings() : List.of());
        if (!target.entranceVerified()) {
            finalWarnings.add(
                    "Điểm đến chưa xác thực tọa độ cổng vào riêng; tuyến AR dừng tại lối đi bộ gần nhất trên bản đồ (~"
                            + Math.round(accessibleGapMeters)
                            + "m tới tâm công trình). Vui lòng quan sát lối vào thực tế."
            );
        } else if (accessibleGapMeters > 6.0) {
            finalWarnings.add(
                    "Điểm dừng đi bộ trên mặt đường cách cổng/tâm điểm đến ~"
                            + Math.round(accessibleGapMeters)
                            + "m; không nối đường thẳng xuyên công trình."
            );
        }

        WalkingRouteResponse response = new WalkingRouteResponse(
                type,
                request.destinationId(),
                target.name(),
                target.latitude(),
                target.longitude(),
                data.distanceMeters(),
                data.durationSeconds(),
                data.ascentMeters(),
                data.descentMeters(),
                data.coordinates(),
                List.copyOf(finalWarnings),
                data.steps(),
                data.provider(),
                data.attribution(),
                false,
                target.entranceVerified(),
                accessibleGapMeters
        );

        if (cacheTtlSeconds > 0) {
            if (routeCache.size() > 500) {
                routeCache.entrySet().removeIf(e -> e.getValue().expiresAtMs() <= nowMs);
            }
            routeCache.put(cacheKey, new CachedRouteEntry(
                    response,
                    target.latitude(),
                    target.longitude(),
                    nowMs + cacheTtlSeconds * 1000L
            ));
        }

        return response;
    }

    private void acquirePerMinuteQuotaSlot(long nowMs) {
        if (maxRequestsPerMinute <= 0) {
            return;
        }
        synchronized (rateLimitLock) {
            while (!upstreamRequestTimestamps.isEmpty()
                    && nowMs - upstreamRequestTimestamps.peekFirst() >= ONE_MINUTE_MS) {
                upstreamRequestTimestamps.pollFirst();
            }
            if (upstreamRequestTimestamps.size() >= maxRequestsPerMinute) {
                throw new ResponseStatusException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "Hệ thống đang tạm giới hạn số lượt định tuyến để bảo vệ hạn mức OpenRouteService miễn phí. Vui lòng thử lại sau ít phút."
                );
            }
            upstreamRequestTimestamps.addLast(nowMs);
        }
    }

    private static RouteCacheKey quantizeCacheKey(String type, Long id, double lat, double lng) {
        long qLat = Math.round(lat * 8000.0); // ~14m lưới bảo vệ qua các góc rẽ gần nhau
        long qLng = Math.round(lng * 8000.0);
        return new RouteCacheKey(type, id, qLat, qLng);
    }

    private static double haversineMeters(double lat1Deg, double lon1Deg, double lat2Deg, double lon2Deg) {
        double dLat = Math.toRadians(lat2Deg - lat1Deg);
        double dLon = Math.toRadians(lon2Deg - lon1Deg);
        double phi1 = Math.toRadians(lat1Deg);
        double phi2 = Math.toRadians(lat2Deg);
        double sinLat = Math.sin(dLat * 0.5);
        double sinLon = Math.sin(dLon * 0.5);
        double h = sinLat * sinLat + Math.cos(phi1) * Math.cos(phi2) * sinLon * sinLon;
        double c = 2.0 * Math.atan2(Math.sqrt(h), Math.sqrt(Math.max(0.0, 1.0 - h)));
        return 6371000.0 * c;
    }

    private ResolvedTarget resolveVerifiedTarget(String type, Long id) {
        if (NavigationDtos.TYPE_ACCOMMODATION.equals(type)) {
            Accommodation acc = accommodationRepository.findById(id)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Không tìm thấy cơ sở lưu trú #" + id
                    ));
            if (acc.getApprovalStatus() != ApprovalStatus.APPROVED) {
                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Cơ sở lưu trú chưa được duyệt hiển thị."
                );
            }
            if (!acc.hasUsableCoordinates()) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Cơ sở lưu trú '" + acc.getName() + "' chưa có tọa độ GPS xác thực để dẫn đường AR."
                );
            }
            boolean explicitEntrance = GeoCoordinateValidator.isFiniteCoordinate(
                    acc.getEntranceLatitude(),
                    acc.getEntranceLongitude()
            );
            return new ResolvedTarget(
                    acc.getName(),
                    acc.resolveNavigationLatitude(),
                    acc.resolveNavigationLongitude(),
                    explicitEntrance
            );
        }

        if (NavigationDtos.TYPE_TOUR_MEETING_POINT.equals(type)) {
            TourDeparture dep = tourDepartureRepository.findById(id)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Không tìm thấy lịch khởi hành tour #" + id
                    ));
            if (!dep.hasUsableMeetingCoordinates()) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Điểm hẹn tour chưa có tọa độ GPS xác thực để dẫn đường AR."
                );
            }
            String label = dep.getMeetingPoint() != null && !dep.getMeetingPoint().isBlank()
                    ? dep.getMeetingPoint()
                    : (dep.getTour() != null ? dep.getTour().getName() : "Điểm hẹn tour");
            return new ResolvedTarget(label, dep.getMeetingLatitude(), dep.getMeetingLongitude(), true);
        }

        throw new IllegalArgumentException("Loại điểm đến AR không hợp lệ: " + type);
    }

    private static boolean matchesTourKeyword(Tour tour, TourDeparture dep, String normKw) {
        String name = tour != null && tour.getName() != null ? DestinationAliasUtil.normalizeText(tour.getName()) : "";
        String city = tour != null && tour.getDepartureLocation() != null
                ? DestinationAliasUtil.normalizeText(tour.getDepartureLocation()) : "";
        String mp = dep.getMeetingPoint() != null ? DestinationAliasUtil.normalizeText(dep.getMeetingPoint()) : "";
        return name.contains(normKw) || city.contains(normKw) || mp.contains(normKw);
    }

    private record ResolvedTarget(String name, Double latitude, Double longitude, boolean entranceVerified) {
    }

    private record RouteCacheKey(String type, Long id, long qLat, long qLng) {
    }

    private record CachedRouteEntry(WalkingRouteResponse response, double targetLat, double targetLng, long expiresAtMs) {
    }
}
