package com.travelmate.service.routing;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.travelmate.dto.api.NavigationDtos;
import com.travelmate.dto.api.NavigationDtos.RouteCoordinateDto;
import com.travelmate.dto.api.NavigationDtos.WalkingRouteStepDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * OpenRouteServiceClient — Tích hợp OpenRouteService (HeiGIT) miễn phí qua GeoJSON Directions v2.
 * Sử dụng domain mới 2026: https://api.heigit.org/openrouteservice
 * Profile đi bộ: foot-walking
 */
@Component
public class OpenRouteServiceClient implements WalkingRouteProvider {

    private static final Logger log = LoggerFactory.getLogger(OpenRouteServiceClient.class);
    private static final String DEFAULT_BASE_URL = "https://api.heigit.org/openrouteservice";
    private static final MediaType APPLICATION_GEO_JSON = MediaType.parseMediaType("application/geo+json");

    private final RestClient.Builder restClientBuilder;
    private final boolean applyTimeoutFactory;

    @Value("${travelmate.navigation.ors.enabled:true}")
    private boolean orsEnabled = true;

    @Value("${travelmate.navigation.ors.api-key:}")
    private String orsApiKey = "";

    @Value("${travelmate.navigation.ors.base-url:https://api.heigit.org/openrouteservice}")
    private String orsBaseUrl = DEFAULT_BASE_URL;

    @Value("${travelmate.navigation.ors.elevation:true}")
    private boolean elevationEnabled = true;

    @Value("${travelmate.navigation.ors.language:en}")
    private String language = "en";

    @Value("${travelmate.navigation.ors.connect-timeout-ms:5000}")
    private int connectTimeoutMs = 5000;

    @Value("${travelmate.navigation.ors.read-timeout-ms:10000}")
    private int readTimeoutMs = 10000;

    @Autowired
    public OpenRouteServiceClient(@Autowired(required = false) RestClient.Builder restClientBuilder) {
        this.restClientBuilder = restClientBuilder != null ? restClientBuilder : RestClient.builder();
        this.applyTimeoutFactory = true;
    }

    public OpenRouteServiceClient(RestClient.Builder restClientBuilder,
                                  boolean orsEnabled,
                                  String orsApiKey,
                                  String orsBaseUrl,
                                  boolean elevationEnabled,
                                  String language) {
        this.restClientBuilder = restClientBuilder != null ? restClientBuilder : RestClient.builder();
        this.applyTimeoutFactory = false;
        this.orsEnabled = orsEnabled;
        this.orsApiKey = orsApiKey != null ? orsApiKey : "";
        if (orsBaseUrl != null && !orsBaseUrl.isBlank()) {
            this.orsBaseUrl = orsBaseUrl;
        }
        this.elevationEnabled = elevationEnabled;
        if (language != null && !language.isBlank()) {
            this.language = language;
        }
    }

    @Override
    public String providerId() {
        return "OPENROUTESERVICE";
    }

    @Override
    public boolean isConfigured() {
        return orsEnabled && orsApiKey != null && !orsApiKey.isBlank();
    }

    @Override
    public ProviderRouteData fetchWalkingRoute(double originLat, double originLng, double destLat, double destLng) {
        if (!isConfigured()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Chưa cấu hình OPENROUTESERVICE_API_KEY trên máy chủ để tính tuyến đi bộ miễn phí."
            );
        }

        String normalizedBaseUrl = trimTrailingSlash(orsBaseUrl);
        if (normalizedBaseUrl.contains("api.openrouteservice.org")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Domain api.openrouteservice.org đã ngừng hỗ trợ. Hãy cấu hình https://api.heigit.org/openrouteservice."
            );
        }

        // OpenRouteService yêu cầu thứ tự tọa độ [longitude, latitude]; tắt geometry_simplify để giữ nguyên mọi đỉnh góc cua
        Map<String, Object> body = Map.of(
                "coordinates", List.of(
                        List.of(originLng, originLat),
                        List.of(destLng, destLat)
                ),
                "elevation", elevationEnabled,
                "instructions", true,
                "geometry_simplify", false,
                "language", (language == null || language.isBlank()) ? "en" : language.trim(),
                "units", "m"
        );

        OrsFeatureCollection geoJson;
        try {
            RestClient.Builder builder = restClientBuilder.baseUrl(normalizedBaseUrl);
            if (applyTimeoutFactory) {
                SimpleClientHttpRequestFactory rf = new SimpleClientHttpRequestFactory();
                rf.setConnectTimeout(Math.max(1000, connectTimeoutMs));
                rf.setReadTimeout(Math.max(1000, readTimeoutMs));
                builder = builder.requestFactory(rf);
            }
            geoJson = builder.build()
                    .post()
                    .uri("/v2/directions/foot-walking/geojson")
                    .header("Authorization", orsApiKey.trim())
                    .accept(APPLICATION_GEO_JSON, MediaType.APPLICATION_JSON)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(OrsFeatureCollection.class);
        } catch (HttpStatusCodeException ex) {
            log.warn("OpenRouteService HTTP {}: {}", ex.getStatusCode(), ex.getResponseBodyAsString());
            if (ex.getStatusCode() == HttpStatus.TOO_MANY_REQUESTS) {
                throw new ResponseStatusException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "OpenRouteService vượt hạn mức miễn phí tạm thời (40 lượt/phút hoặc 2.000 lượt/ngày). Vui lòng thử lại sau."
                );
            }
            if (ex.getStatusCode() == HttpStatus.UNAUTHORIZED || ex.getStatusCode() == HttpStatus.FORBIDDEN) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "API Key OpenRouteService không hợp lệ hoặc không có quyền truy cập endpoint."
                );
            }
            if (ex.getStatusCode().is4xxClientError()) {
                throw new ResponseStatusException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "OpenRouteService không thể tìm tuyến đi bộ hợp lệ cho cặp tọa độ hiện tại."
                );
            }
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "OpenRouteService trả lỗi HTTP " + ex.getStatusCode().value() + "."
            );
        } catch (ResourceAccessException ex) {
            log.warn("OpenRouteService connection/timeout error: {}", ex.getMessage());
            if (ex.getCause() instanceof SocketTimeoutException) {
                throw new ResponseStatusException(
                        HttpStatus.GATEWAY_TIMEOUT,
                        "Hết thời gian chờ phản hồi từ OpenRouteService."
                );
            }
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Không thể kết nối tới máy chủ OpenRouteService (kiểm tra Internet)."
            );
        } catch (RestClientException ex) {
            log.warn("OpenRouteService call failed: {}", ex.getMessage());
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Không thể xử lý phản hồi định tuyến từ OpenRouteService."
            );
        }

        return parseGeoJson(geoJson);
    }

    ProviderRouteData parseGeoJson(OrsFeatureCollection geoJson) {
        if (geoJson == null || geoJson.features() == null || geoJson.features().isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "OpenRouteService không tìm thấy tuyến đi bộ phù hợp giữa hai vị trí."
            );
        }

        OrsFeature feature = geoJson.features().get(0);
        List<List<Double>> rawCoords = feature.geometry() != null ? feature.geometry().coordinates() : null;
        if (rawCoords == null || rawCoords.size() < 2) {
            throw new ResponseStatusException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "GeoJSON từ OpenRouteService không chứa danh sách tọa độ tuyến đường hợp lệ."
            );
        }

        List<RouteCoordinateDto> normalizedCoords = new ArrayList<>(rawCoords.size());
        for (List<Double> pt : rawCoords) {
            if (pt == null || pt.size() < 2 || pt.get(0) == null || pt.get(1) == null) {
                continue;
            }
            // GeoJSON coordinates có thứ tự [longitude, latitude(, elevationMeters)]
            double lon = pt.get(0);
            double lat = pt.get(1);
            Double elev = (pt.size() >= 3 && pt.get(2) != null && Double.isFinite(pt.get(2))) ? pt.get(2) : null;
            if (Double.isFinite(lat) && Double.isFinite(lon)) {
                normalizedCoords.add(new RouteCoordinateDto(lat, lon, elev));
            }
        }
        if (normalizedCoords.size() < 2) {
            throw new ResponseStatusException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "Không đủ tọa độ hợp lệ trong tuyến đi bộ GeoJSON."
            );
        }

        OrsProperties props = feature.properties();
        OrsSummary summary = props != null ? props.summary() : null;
        double totalDistance = summary != null && summary.distance() != null ? summary.distance() : 0.0;
        double totalDuration = summary != null && summary.duration() != null ? summary.duration() : 0.0;
        Double ascent = summary != null ? summary.ascent() : null;
        Double descent = summary != null ? summary.descent() : null;

        List<WalkingRouteStepDto> steps = new ArrayList<>();
        if (props != null && props.segments() != null) {
            double segDistSum = 0.0;
            double segDurSum = 0.0;
            for (OrsSegment seg : props.segments()) {
                if (seg == null) {
                    continue;
                }
                if (seg.distance() != null) segDistSum += seg.distance();
                if (seg.duration() != null) segDurSum += seg.duration();
                if (ascent == null && seg.ascent() != null) ascent = seg.ascent();
                if (descent == null && seg.descent() != null) descent = seg.descent();
                if (seg.steps() == null) {
                    continue;
                }
                for (OrsStep st : seg.steps()) {
                    if (st == null) {
                        continue;
                    }
                    Integer wpStart = (st.wayPoints() != null && !st.wayPoints().isEmpty()) ? st.wayPoints().get(0) : null;
                    Integer wpEnd = (st.wayPoints() != null && st.wayPoints().size() > 1) ? st.wayPoints().get(1) : null;
                    RouteCoordinateDto startCoord = coordinateAt(normalizedCoords, wpStart);
                    RouteCoordinateDto endCoord = coordinateAt(normalizedCoords, wpEnd);
                    String cleanStreet = (st.name() != null && !st.name().isBlank() && !"-".equals(st.name().trim()))
                            ? st.name().trim() : null;
                    String maneuverCode = mapOrsStepType(st.type());
                    String localizedInstruction = formatVietnameseInstruction(maneuverCode, cleanStreet, st.instruction());
                    steps.add(new WalkingRouteStepDto(
                            st.distance() != null ? (int) Math.round(st.distance()) : null,
                            st.duration() != null ? (int) Math.round(st.duration()) : null,
                            localizedInstruction,
                            maneuverCode,
                            cleanStreet,
                            startCoord != null ? startCoord.latitude() : null,
                            startCoord != null ? startCoord.longitude() : null,
                            endCoord != null ? endCoord.latitude() : null,
                            endCoord != null ? endCoord.longitude() : null,
                            wpStart,
                            wpEnd
                    ));
                }
            }
            if (totalDistance <= 0 && segDistSum > 0) totalDistance = segDistSum;
            if (totalDuration <= 0 && segDurSum > 0) totalDuration = segDurSum;
        }

        List<String> warnings = new ArrayList<>();
        if (props != null && props.warnings() != null) {
            for (OrsWarning w : props.warnings()) {
                if (w != null && w.message() != null && !w.message().isBlank()) {
                    warnings.add(w.message());
                }
            }
        }
        warnings.add("Chú ý quan sát đường đi thực tế; độ cao OpenRouteService chỉ mang tính tham khảo địa hình.");

        String attribution = (geoJson.metadata() != null
                && geoJson.metadata().attribution() != null
                && !geoJson.metadata().attribution().isBlank())
                ? geoJson.metadata().attribution()
                : NavigationDtos.DEFAULT_OSM_ATTRIBUTION;

        return new ProviderRouteData(
                (int) Math.round(totalDistance),
                (int) Math.round(totalDuration),
                ascent,
                descent,
                normalizedCoords,
                warnings,
                steps,
                providerId(),
                attribution
        );
    }

    static String mapOrsStepType(Integer type) {
        if (type == null) {
            return "UNKNOWN";
        }
        return switch (type) {
            case 0 -> "TURN_LEFT";
            case 1 -> "TURN_RIGHT";
            case 2 -> "TURN_SHARP_LEFT";
            case 3 -> "TURN_SHARP_RIGHT";
            case 4 -> "TURN_SLIGHT_LEFT";
            case 5 -> "TURN_SLIGHT_RIGHT";
            case 6 -> "STRAIGHT";
            case 7 -> "ROUNDABOUT_ENTER";
            case 8 -> "ROUNDABOUT_EXIT";
            case 9 -> "U_TURN";
            case 10 -> "ARRIVE";
            case 11 -> "DEPART";
            case 12 -> "KEEP_LEFT";
            case 13 -> "KEEP_RIGHT";
            default -> "UNKNOWN";
        };
    }

    /**
     * Chuẩn hóa câu chỉ dẫn sang tiếng Việt tự nhiên từ mã maneuver + tên đường + gợi ý hướng phụ (nếu có).
     */
    static String formatVietnameseInstruction(String maneuverCode, String streetName, String rawInstruction) {
        String rawLower = rawInstruction == null ? "" : rawInstruction.toLowerCase(java.util.Locale.ROOT);
        String streetSuffix = (streetName != null && !streetName.isBlank()) ? " trên " + streetName : "";
        String intoStreet = (streetName != null && !streetName.isBlank()) ? " vào " + streetName : "";

        return switch (maneuverCode == null ? "UNKNOWN" : maneuverCode) {
            case "DEPART" -> {
                String dir = extractCardinalVietnamese(rawLower);
                String dirPart = dir != null ? " về hướng " + dir : "";
                yield "Đi thẳng" + dirPart + streetSuffix;
            }
            case "STRAIGHT" -> "Đi thẳng" + streetSuffix;
            case "TURN_LEFT" -> "Rẽ trái" + intoStreet;
            case "TURN_RIGHT" -> "Rẽ phải" + intoStreet;
            case "TURN_SHARP_LEFT" -> "Rẽ ngoặt sang trái" + intoStreet;
            case "TURN_SHARP_RIGHT" -> "Rẽ ngoặt sang phải" + intoStreet;
            case "TURN_SLIGHT_LEFT" -> "Chếch nhẹ sang trái" + intoStreet;
            case "TURN_SLIGHT_RIGHT" -> "Chếch nhẹ sang phải" + intoStreet;
            case "KEEP_LEFT" -> "Đi sát bên trái" + intoStreet;
            case "KEEP_RIGHT" -> "Đi sát bên phải" + intoStreet;
            case "ROUNDABOUT_ENTER" -> "Vào vòng xoay" + intoStreet;
            case "ROUNDABOUT_EXIT" -> "Ra khỏi vòng xoay" + intoStreet;
            case "U_TURN" -> "Quay đầu" + streetSuffix;
            case "ARRIVE" -> {
                String side = rawLower.contains("on the left") ? "bên trái"
                        : (rawLower.contains("on the right") ? "bên phải" : null);
                String arriveStreet = streetName;
                if ((arriveStreet == null || arriveStreet.isBlank()) && rawInstruction != null) {
                    int atIdx = rawLower.indexOf("arrive at ");
                    if (atIdx >= 0) {
                        String rest = rawInstruction.substring(atIdx + "arrive at ".length()).trim();
                        int comma = rest.indexOf(',');
                        String extracted = (comma > 0 ? rest.substring(0, comma) : rest).trim();
                        if (!extracted.isBlank() && !extracted.equalsIgnoreCase("your destination")) {
                            arriveStreet = extracted;
                        }
                    }
                }
                String base = (arriveStreet != null && !arriveStreet.isBlank())
                        ? "Điểm đến trên " + arriveStreet
                        : "Điểm tiếp cận trên mặt đường";
                yield side != null ? (base + ", ở " + side) : ("Đã tới " + base.toLowerCase(java.util.Locale.ROOT));
            }
            default -> (rawInstruction != null && !rawInstruction.isBlank())
                    ? rawInstruction
                    : ("Tiếp tục đi bộ" + streetSuffix);
        };
    }

    private static String extractCardinalVietnamese(String lowerRaw) {
        if (lowerRaw.contains("northeast") || lowerRaw.contains("đông bắc")) return "Đông Bắc";
        if (lowerRaw.contains("northwest") || lowerRaw.contains("tây bắc")) return "Tây Bắc";
        if (lowerRaw.contains("southeast") || lowerRaw.contains("đông nam")) return "Đông Nam";
        if (lowerRaw.contains("southwest") || lowerRaw.contains("tây nam")) return "Tây Nam";
        if (lowerRaw.contains("north") || lowerRaw.contains("hướng bắc")) return "Bắc";
        if (lowerRaw.contains("south") || lowerRaw.contains("hướng nam")) return "Nam";
        if (lowerRaw.contains("east") || lowerRaw.contains("hướng đông")) return "Đông";
        if (lowerRaw.contains("west") || lowerRaw.contains("hướng tây")) return "Tây";
        return null;
    }

    private static RouteCoordinateDto coordinateAt(List<RouteCoordinateDto> coords, Integer idx) {
        if (idx == null || idx < 0 || idx >= coords.size()) {
            return null;
        }
        return coords.get(idx);
    }

    private static String trimTrailingSlash(String url) {
        if (url == null || url.isBlank()) {
            return DEFAULT_BASE_URL;
        }
        String s = url.trim();
        while (s.endsWith("/")) {
            s = s.substring(0, s.length() - 1);
        }
        return s;
    }

    record OrsFeatureCollection(List<OrsFeature> features, OrsMetadata metadata) {
    }

    record OrsMetadata(String attribution) {
    }

    record OrsFeature(OrsGeometry geometry, OrsProperties properties) {
    }

    record OrsGeometry(String type, List<List<Double>> coordinates) {
    }

    record OrsProperties(List<OrsSegment> segments, OrsSummary summary, List<OrsWarning> warnings) {
    }

    record OrsSummary(Double distance, Double duration, Double ascent, Double descent) {
    }

    record OrsSegment(Double distance, Double duration, Double ascent, Double descent, List<OrsStep> steps) {
    }

    record OrsStep(
            Double distance,
            Double duration,
            Integer type,
            String instruction,
            String name,
            @JsonProperty("way_points") List<Integer> wayPoints
    ) {
    }

    record OrsWarning(Integer code, String message) {
    }
}
