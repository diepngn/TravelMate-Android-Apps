package com.travelmate.service;

import com.travelmate.dto.api.NavigationDtos.WalkingRouteRequest;
import com.travelmate.dto.api.NavigationDtos.WalkingRouteResponse;
import com.travelmate.entity.Accommodation;
import com.travelmate.entity.Tour;
import com.travelmate.entity.TourDeparture;
import com.travelmate.entity.enums.ApprovalStatus;
import com.travelmate.entity.enums.PropertyType;
import com.travelmate.repository.AccommodationRepository;
import com.travelmate.repository.TourDepartureRepository;
import com.travelmate.repository.TourRepository;
import com.travelmate.service.routing.OpenRouteServiceClient;
import com.travelmate.util.GeoCoordinateValidator;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.net.SocketTimeoutException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@ExtendWith(MockitoExtension.class)
@DisplayName("OpenRouteServiceClient, NavigationRouteService & Quota Guard Tests")
class NavigationRouteServiceTest {

    private static final String ORS_URL =
            "https://api.heigit.org/openrouteservice/v2/directions/foot-walking/geojson";

    @Mock
    private AccommodationService accommodationService;
    @Mock
    private AccommodationRepository accommodationRepository;
    @Mock
    private TourRepository tourRepository;
    @Mock
    private TourDepartureRepository tourDepartureRepository;

    private Accommodation buildVerifiedAccommodation(Long id, String name, double lat, double lng,
                                                     Double eLat, Double eLng) {
        Accommodation acc = new Accommodation();
        acc.setId(id);
        acc.setName(name);
        acc.setApprovalStatus(ApprovalStatus.APPROVED);
        acc.setPropertyType(PropertyType.HOTEL);
        acc.setLatitude(lat);
        acc.setLongitude(lng);
        acc.setEntranceLatitude(eLat);
        acc.setEntranceLongitude(eLng);
        acc.setCoordinateVerified(true);
        return acc;
    }

    @Test
    @DisplayName("GeoCoordinateValidator kiểm tra đúng ngưỡng WGS84 và từ chối cặp thiếu/0-0")
    void geoValidator_validatesBoundsAndPairs() {
        assertThat(GeoCoordinateValidator.isFiniteCoordinate(10.903438, 106.755435)).isTrue();
        assertThat(GeoCoordinateValidator.isFiniteCoordinate(0.0, 0.0)).isFalse();
        assertThat(GeoCoordinateValidator.isFiniteCoordinate(95.0, 108.0)).isFalse();
        assertThat(GeoCoordinateValidator.isFiniteCoordinate(10.90, null)).isFalse();

        assertThatThrownBy(() -> GeoCoordinateValidator.validatePairOrBothNull(10.90, null, "Tọa độ"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("đầy đủ cả vĩ độ và kinh độ");
    }

    @Test
    @DisplayName("Từ chối HTTP 409 khi cơ sở lưu trú chưa xác thực tọa độ GPS")
    void computeWalkingRoute_unverifiedAccommodation_returns409() {
        Accommodation acc = new Accommodation();
        acc.setId(1L);
        acc.setName("LATA Hotel");
        acc.setApprovalStatus(ApprovalStatus.APPROVED);
        acc.setPropertyType(PropertyType.HOTEL);
        acc.setLatitude(11.9404);
        acc.setLongitude(108.4583);
        acc.setCoordinateVerified(false);

        when(accommodationRepository.findById(1L)).thenReturn(Optional.of(acc));

        OpenRouteServiceClient client = new OpenRouteServiceClient(
                RestClient.builder(), true, "ors-key",
                "https://api.heigit.org/openrouteservice", true, "en");
        NavigationRouteService service = new NavigationRouteService(
                accommodationService, accommodationRepository, tourRepository, tourDepartureRepository,
                client, 35, 120);

        assertThatThrownBy(() -> service.computeWalkingRoute(
                new WalkingRouteRequest("ACCOMMODATION", 1L, 11.9410, 108.4590)))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode())
                        .isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    @DisplayName("Trả HTTP 503 khi thiếu OPENROUTESERVICE_API_KEY (không dùng Google và không tạo tuyến giả)")
    void computeWalkingRoute_missingOrsKey_returns503() {
        Accommodation acc = buildVerifiedAccommodation(66L, "MyHome DiAn Hotel",
                10.903438, 106.755435, null, null);
        when(accommodationRepository.findById(66L)).thenReturn(Optional.of(acc));

        OpenRouteServiceClient client = new OpenRouteServiceClient(
                RestClient.builder(), true, "",
                "https://api.heigit.org/openrouteservice", true, "en");
        NavigationRouteService service = new NavigationRouteService(
                accommodationService, accommodationRepository, tourRepository, tourDepartureRepository,
                client, 35, 120);

        assertThatThrownBy(() -> service.computeWalkingRoute(
                new WalkingRouteRequest("ACCOMMODATION", 66L, 10.9020, 106.7540)))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode())
                        .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }

    @Test
    @DisplayName("Từ chối domain cũ api.openrouteservice.org đã ngừng hỗ trợ")
    void client_rejectsDeprecatedOrsDomain() {
        OpenRouteServiceClient client = new OpenRouteServiceClient(
                RestClient.builder(), true, "ors-key",
                "https://api.openrouteservice.org", true, "en");

        assertThatThrownBy(() -> client.fetchWalkingRoute(10.902, 106.754, 10.903438, 106.755435))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode())
                        .isEqualTo(HttpStatus.BAD_GATEWAY));
    }

    @Test
    @DisplayName("Gửi đúng [lng, lat] tới api.heigit.org foot-walking GeoJSON, parse độ cao, bước rẽ và tái sử dụng cache")
    void computeWalkingRoute_callsOrsGeoJsonAndCachesResult() {
        Accommodation acc = buildVerifiedAccommodation(66L, "MyHome DiAn Hotel",
                10.903400, 106.755400, 10.903438, 106.755435);
        when(accommodationRepository.findById(66L)).thenReturn(Optional.of(acc));

        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(ORS_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "test-ors-standard-key"))
                .andExpect(jsonPath("$.coordinates[0][0]", Matchers.is(106.754)))
                .andExpect(jsonPath("$.coordinates[0][1]", Matchers.is(10.902)))
                .andExpect(jsonPath("$.coordinates[1][0]", Matchers.is(106.755435)))
                .andExpect(jsonPath("$.coordinates[1][1]", Matchers.is(10.903438)))
                .andExpect(jsonPath("$.elevation", Matchers.is(true)))
                .andExpect(jsonPath("$.geometry_simplify", Matchers.is(false)))
                .andExpect(jsonPath("$.units", Matchers.is("m")))
                .andRespond(withSuccess("""
                        {
                          "type": "FeatureCollection",
                          "features": [
                            {
                              "type": "Feature",
                              "geometry": {
                                "type": "LineString",
                                "coordinates": [
                                  [106.754000, 10.902000, 18.5],
                                  [106.754800, 10.902900, 19.2],
                                  [106.755435, 10.903438, 20.1]
                                ]
                              },
                              "properties": {
                                "segments": [
                                  {
                                    "distance": 235.6,
                                    "duration": 169.4,
                                    "steps": [
                                      {
                                        "distance": 130.0,
                                        "duration": 94.0,
                                        "type": 11,
                                        "instruction": "Head northeast on Đường số 13",
                                        "name": "Đường số 13",
                                        "way_points": [0, 1]
                                      },
                                      {
                                        "distance": 105.6,
                                        "duration": 75.4,
                                        "type": 1,
                                        "instruction": "Turn right onto Nguyễn Trãi",
                                        "name": "Nguyễn Trãi",
                                        "way_points": [1, 2]
                                      }
                                    ]
                                  }
                                ],
                                "summary": {
                                  "distance": 235.6,
                                  "duration": 169.4,
                                  "ascent": 1.6,
                                  "descent": 0.0
                                }
                              }
                            }
                          ],
                          "metadata": {
                            "attribution": "openrouteservice.org | OpenStreetMap contributors"
                          }
                        }
                        """, MediaType.parseMediaType("application/geo+json")));

        OpenRouteServiceClient client = new OpenRouteServiceClient(
                builder, true, "test-ors-standard-key",
                "https://api.heigit.org/openrouteservice", true, "en");
        NavigationRouteService service = new NavigationRouteService(
                accommodationService, accommodationRepository, tourRepository, tourDepartureRepository,
                client, 35, 120);

        WalkingRouteResponse res1 = service.computeWalkingRoute(
                new WalkingRouteRequest("ACCOMMODATION", 66L, 10.9020, 106.7540));

        server.verify();
        assertThat(res1.cached()).isFalse();
        assertThat(res1.provider()).isEqualTo("OPENROUTESERVICE");
        assertThat(res1.attribution()).contains("OpenStreetMap contributors");
        assertThat(res1.distanceMeters()).isEqualTo(236);
        assertThat(res1.durationSeconds()).isEqualTo(169);
        assertThat(res1.ascentMeters()).isEqualTo(1.6);
        assertThat(res1.coordinates()).hasSize(3);
        // Xác nhận đảo ngược về (latitude, longitude, elevationMeters) chuẩn hóa
        assertThat(res1.coordinates().get(0).latitude()).isEqualTo(10.902000);
        assertThat(res1.coordinates().get(0).longitude()).isEqualTo(106.754000);
        assertThat(res1.coordinates().get(0).elevationMeters()).isEqualTo(18.5);
        assertThat(res1.steps()).hasSize(2);
        assertThat(res1.steps().get(0).maneuver()).isEqualTo("DEPART");
        assertThat(res1.steps().get(0).instruction()).contains("Đường số 13");
        assertThat(res1.steps().get(1).maneuver()).isEqualTo("TURN_RIGHT");
        assertThat(res1.steps().get(1).instruction()).isEqualTo("Rẽ phải vào Nguyễn Trãi");
        assertThat(res1.steps().get(1).streetName()).isEqualTo("Nguyễn Trãi");
        assertThat(res1.steps().get(1).startLatitude()).isEqualTo(10.902900);
        assertThat(res1.steps().get(1).startLongitude()).isEqualTo(106.754800);
        assertThat(res1.entranceVerified()).isTrue();
        assertThat(res1.accessibleEndpointGapMeters()).isEqualTo(0.0);

        // Gọi lần 2 trong cùng ô ~14m phải dùng cache (không gọi thêm HTTP lên ORS)
        WalkingRouteResponse res2 = service.computeWalkingRoute(
                new WalkingRouteRequest("ACCOMMODATION", 66L, 10.90205, 106.75405));
        assertThat(res2.cached()).isTrue();
        assertThat(res2.coordinates()).hasSize(3);
    }

    @Test
    @DisplayName("Cảnh báo khi chưa có cổng riêng, bypassCache gọi ORS mới và giữ nguyên toàn bộ đỉnh góc cua")
    void computeWalkingRoute_unverifiedEntranceWarningAndBypassCache() {
        Accommodation acc = buildVerifiedAccommodation(66L, "MyHome DiAn Hotel",
                10.903438, 106.755435, null, null);
        when(accommodationRepository.findById(66L)).thenReturn(Optional.of(acc));

        String orsMultiTurn = """
                {
                  "type": "FeatureCollection",
                  "features": [{
                    "type": "Feature",
                    "geometry": {
                      "type": "LineString",
                      "coordinates": [
                        [106.753598, 10.905202, 33.5],
                        [106.753582, 10.903888, 33.0],
                        [106.753828, 10.903861, 32.3],
                        [106.755420, 10.903392, 31.5]
                      ]
                    },
                    "properties": {
                      "summary": { "distance": 355.0, "duration": 255.0 },
                      "segments": [{
                        "steps": [
                          { "distance": 146.0, "duration": 105.0, "type": 11, "instruction": "Head south on Đường số 6", "name": "Đường số 6", "way_points": [0, 1] },
                          { "distance": 209.0, "duration": 150.0, "type": 0, "instruction": "Turn left onto Đường số 13", "name": "Đường số 13", "way_points": [1, 3] },
                          { "distance": 0.0, "duration": 0.0, "type": 10, "instruction": "Arrive at Đường số 13, on the left", "name": "-", "way_points": [3, 3] }
                        ]
                      }]
                    }
                  }]
                }
                """;

        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(ORS_URL)).andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(orsMultiTurn, MediaType.APPLICATION_JSON));
        server.expect(requestTo(ORS_URL)).andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(orsMultiTurn, MediaType.APPLICATION_JSON));

        OpenRouteServiceClient client = new OpenRouteServiceClient(
                builder, true, "test-ors-key",
                "https://api.heigit.org/openrouteservice", true, "en");
        NavigationRouteService service = new NavigationRouteService(
                accommodationService, accommodationRepository, tourRepository, tourDepartureRepository,
                client, 35, 120);

        WalkingRouteResponse first = service.computeWalkingRoute(
                new WalkingRouteRequest("ACCOMMODATION", 66L, 10.905200, 106.753800));
        assertThat(first.entranceVerified()).isFalse();
        assertThat(first.accessibleEndpointGapMeters()).isGreaterThan(4.0);
        assertThat(first.warnings()).anyMatch(w -> w.contains("chưa xác thực tọa độ cổng vào riêng"));
        assertThat(first.coordinates()).hasSize(4);
        assertThat(first.steps().get(2).instruction()).contains("Đường số 13").contains("bên trái");

        WalkingRouteResponse refreshed = service.computeWalkingRoute(
                new WalkingRouteRequest("ACCOMMODATION", 66L, 10.905200, 106.753800, true));
        assertThat(refreshed.cached()).isFalse();
        server.verify();
    }

    @Test
    @DisplayName("Hỗ trợ điểm hẹn tour qua OpenRouteService và bảo vệ giới hạn lượt gọi/phút bằng HTTP 429")
    void computeWalkingRoute_tourMeetingPointAndLocalRateLimit() {
        Tour tour = new Tour();
        tour.setId(2L);
        tour.setName("Tour Đà Lạt 1N");

        TourDeparture dep = new TourDeparture();
        dep.setId(55L);
        dep.setTour(tour);
        dep.setMeetingPoint("Quảng trường Lâm Viên");
        dep.setMeetingLatitude(11.9404);
        dep.setMeetingLongitude(108.4425);
        dep.setMeetingCoordinateVerified(true);

        when(tourDepartureRepository.findById(55L)).thenReturn(Optional.of(dep));

        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(ORS_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {
                          "type": "FeatureCollection",
                          "features": [{
                            "type": "Feature",
                            "geometry": { "type": "LineString", "coordinates": [[108.441, 11.939], [108.4425, 11.9404]] },
                            "properties": { "summary": { "distance": 180.0, "duration": 130.0 }, "segments": [] }
                          }]
                        }
                        """, MediaType.APPLICATION_JSON));

        OpenRouteServiceClient client = new OpenRouteServiceClient(
                builder, true, "test-ors-key",
                "https://api.heigit.org/openrouteservice", false, "en");
        NavigationRouteService service = new NavigationRouteService(
                accommodationService, accommodationRepository, tourRepository, tourDepartureRepository,
                client, 1, 120);

        WalkingRouteResponse ok = service.computeWalkingRoute(
                new WalkingRouteRequest("TOUR_MEETING_POINT", 55L, 11.9390, 108.4410));
        assertThat(ok.destinationType()).isEqualTo("TOUR_MEETING_POINT");
        assertThat(ok.distanceMeters()).isEqualTo(180);

        // Điểm xuất phát khác >20m -> miss cache -> chạm trần maxRequestsPerMinute = 1 -> HTTP 429
        assertThatThrownBy(() -> service.computeWalkingRoute(
                new WalkingRouteRequest("TOUR_MEETING_POINT", 55L, 11.9300, 108.4300)))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode())
                        .isEqualTo(HttpStatus.TOO_MANY_REQUESTS));
    }

    @Test
    @DisplayName("Xử lý đúng lỗi HTTP 429, 403, timeout và GeoJSON rỗng từ OpenRouteService")
    void openRouteServiceClient_handlesQuotaInvalidKeyEmptyAndTimeout() {
        RestClient.Builder b429 = RestClient.builder();
        MockRestServiceServer.bindTo(b429).build()
                .expect(requestTo(ORS_URL)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        OpenRouteServiceClient c429 = new OpenRouteServiceClient(
                b429, true, "k", "https://api.heigit.org/openrouteservice", true, "en");
        assertThatThrownBy(() -> c429.fetchWalkingRoute(10.9, 106.7, 10.903, 106.755))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode())
                        .isEqualTo(HttpStatus.TOO_MANY_REQUESTS));

        RestClient.Builder b403 = RestClient.builder();
        MockRestServiceServer.bindTo(b403).build()
                .expect(requestTo(ORS_URL)).andRespond(withStatus(HttpStatus.FORBIDDEN));
        OpenRouteServiceClient c403 = new OpenRouteServiceClient(
                b403, true, "bad", "https://api.heigit.org/openrouteservice", true, "en");
        assertThatThrownBy(() -> c403.fetchWalkingRoute(10.9, 106.7, 10.903, 106.755))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode())
                        .isEqualTo(HttpStatus.BAD_GATEWAY));

        RestClient.Builder bEmpty = RestClient.builder();
        MockRestServiceServer.bindTo(bEmpty).build()
                .expect(requestTo(ORS_URL)).andRespond(withSuccess("{\"type\":\"FeatureCollection\",\"features\":[]}", MediaType.APPLICATION_JSON));
        OpenRouteServiceClient cEmpty = new OpenRouteServiceClient(
                bEmpty, true, "k", "https://api.heigit.org/openrouteservice", true, "en");
        assertThatThrownBy(() -> cEmpty.fetchWalkingRoute(10.9, 106.7, 10.903, 106.755))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode())
                        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY));

        RestClient.Builder bTimeout = RestClient.builder();
        MockRestServiceServer.bindTo(bTimeout).build()
                .expect(requestTo(ORS_URL))
                .andRespond(withException(new ResourceAccessException("timed out", new SocketTimeoutException("read timed out"))
                        .getCause() instanceof java.io.IOException io ? io : new SocketTimeoutException("read timed out")));
        OpenRouteServiceClient cTimeout = new OpenRouteServiceClient(
                bTimeout, true, "k", "https://api.heigit.org/openrouteservice", true, "en");
        assertThatThrownBy(() -> cTimeout.fetchWalkingRoute(10.9, 106.7, 10.903, 106.755))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode())
                        .isEqualTo(HttpStatus.GATEWAY_TIMEOUT));
    }
}
