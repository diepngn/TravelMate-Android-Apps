# Báo cáo Phân tích & Khắc phục Căn chỉnh Tuyến AR theo Bản đồ (`AR Route Alignment Report`)

**Phiên bản:** Stage 10.2 — Map-Aligned Route Ribbon & Official ARCore Earth Transform  
**Trạng thái kiểm thử:**
- JVM Unit Tests Android (`travelmate-android`): **PASS (`68/68`, `0` fail/error/skip)** — bao gồm `ArRouteAlignmentAndGeometryTest` (`7/7`), `RouteRibbonGeometryTest` (`5/5`), `WalkPathTrackerTest` (`4/4`) và 52 bài kiểm thử trước đó.
- Backend Maven Tests (`travelmate`): **PASS (`362/362`, `0` fail/error/skip)** — đã đóng gói lại `travelmate-0.0.1-SNAPSHOT.jar`, khởi động daemon PID `17892` (RMI loopback `127.0.0.1:1099/1098`) và kiểm thử live HTTP `200` qua Tailscale `100.64.214.6:8080` (`MyHome #66`) & `127.0.0.1:8080` (`KoChi #110`).
- Kiểm thử thực địa ngoài trời trên **POCO X7 Pro** với bản sửa mới: **ĐÃ CÀI APK (`VCJRSCAAGI896X7T`) / CHƯA TEST NGOÀI TRỜI** (`adb install -r` -> `Success`, SHA-1 `82:48:3A:...`, `CAMERA` & `ACCESS_FINE_LOCATION` granted, `server_url=http://100.64.214.6:8080/`, đang chờ người dùng rút cáp test thực tế qua 4G/5G & quay video đối chiếu).

---

## 1. Nguyên nhân gốc khiến Route Ribbon lệch bản đồ / nối thẳng về đích

Qua rà soát xuyên suốt từ `MySQL` → `OpenRouteServiceClient` → `NavigationRouteService` → `TravelMateRouteMapper` → `WalkPathTracker` → `GeospatialSessionHelper` → `RouteRibbonGeometry` → `ArNavigationOverlay` trên dữ liệu kiểm thử thực tế **MyHome DiAn Hotel #66** và **KoChi Hotel #110**:

1. **Chưa sử dụng `Earth.getPose()` khi ARCore Geospatial đã `TRACKING/LOCALIZED` (nguyên nhân chính yếu):**
   - Dù `TerrainAnchorManager` đã resolve 6 `TerrainAnchor` (`VPS Chính xác`), `GeospatialSessionHelper.resolveStableRibbonInArcoreWorld()` hoàn toàn **không gọi `Earth.getPose(lat, lng, wgs84Alt, ...)`** và **không đọc `TerrainAnchorManager.activeWorldPositions()`**.
   - Thay vào đó, mọi điểm tuyến đều quy chiếu theo **GPS thô (`realFix`, sai số ±3–4m)** và **hiệu góc `headingDeg - camAzimuthDeg` làm mượt chậm (`alpha = 0.04`)**, khiến đường dẫn kế thừa trực tiếp độ lệch ngang của GPS + độ trễ xoay la bàn ở các giây đầu mở camera.
2. **Lỗi trôi neo không đối xứng `30% / 100%` trong `GeospatialSessionHelper.kt`:**
   - Khi GPS dịch `>= 1.8m`, code cũ cập nhật `anchoredGeoOrigin = origin` **100%**, nhưng chỉ dịch `anchoredWorldX/Z` **30%** về `cameraPose` (`anchoredWorldX += (camX - anchoredWorldX) * 0.30f`). Gốc địa lý mới bị gắn lên tọa độ VIO cũ còn tụt lại `70%`, tạo độ lệch vị trí tích lũy theo bước đi.
3. **Nội suy làm mượt sai chỉ số trượt (`smoothedRawWorldPoints.mapIndexed`) khi cửa sổ tịnh tiến:**
   - `forwardPathWindow` là cửa sổ trượt bắt đầu tại `projectedPoint`. Khi đi bộ tới trước và cửa sổ cùng số lượng điểm (`size` không đổi), code cũ trộn `newRaw[i]` với `oldRaw[i]` theo index mảng thay vì ID ổn định của đỉnh tuyến, làm sai lệch tọa độ các điểm cua phía trước.
4. **Cắt lưới & chọn đoạn chưa chống nhảy nhánh song song (`WalkPathTracker.kt` + `RouteRibbonGeometry.kt`):**
   - `RouteRibbonGeometry.clipAndLimitWorldPath()` tìm điểm gần `cameraPose` nhất trên **toàn bộ danh sách điểm**, có thể nhảy cóc từ nhánh hiện tại sang nhánh song song/cạnh đối diện trên tuyến chữ U hoặc qua góc cua hẹp.
   - `WalkPathTracker.findBestSegment()` quét tới 30 đoạn (`~52m`) chỉ theo khoảng cách Euclidean mà không tính độ liên tục đoạn và hướng di chuyển thực tế, đồng thời đánh giá `hasArrived` chỉ bằng bán kính `12m` tới `destinationPoint` (có thể báo đến nơi sớm ở phía bên kia tòa nhà).
5. **Bán kính bo cua Bezier quá lớn (`3.0m`) cắt ngang góc công trình hẹp:**
   - Trên góc vuông `90°`, `trimDist = 3.0m` + nửa bề rộng ribbon `0.75m` kéo mép trong dải cắt sâu `> 1.8m` vào góc vỉa hè/nhà.
6. **Cache định tuyến ~22m quá thô & thiếu cảnh báo cổng đón chưa xác thực riêng:**
   - `NavigationRouteService.quantizeCacheKey` làm tròn lưới `5000.0` (`~22m`), dễ trả lại tuyến cũ khi người dùng rẽ qua góc hẹp hoặc vừa reroute khỏi tuyến.
   - `MyHome DiAn Hotel #66` có `entrance_latitude = NULL` (`coordinate_verified = true` trên tọa độ tâm `10.903438, 106.75543493804942`). Tuy ORS dừng trên mặt đường `Đường số 13` (`10.903392, 106.75542`), HUD chưa cảnh báo rõ khoảng hở điểm tiếp cận và còn hiển thị tiếng Anh (`Head east...`, `Arrive at ... (0m)`) vì đọc `upcoming.distanceMeters` (`0m`) thay vì khoảng cách tích lũy tới đầu bước kế tiếp (`~119m`).
7. **Làm tròn xuống số nguyên cho badge VPS:**
   - `GeospatialState.badgeLabel()` dùng `it.toInt()`, biến `0.8m` thành `±0m` gây hiểu nhầm độ chính xác thực tế.

---

## 2. Dữ liệu GeoJSON đối chiếu trước/sau từ OpenRouteService

Đã xuất sẵn 2 tuyến kiểm thử GeoJSON thực tế từ `http://127.0.0.1:8080/api/v1/navigation/walking-route` (`provider = OPENROUTESERVICE`, `foot-walking`):
- [myhome_66_test_route.geojson](file:///c:/Users/diepn/Downloads/TravelMate_DACN/travelmate/docs/geojson/myhome_66_test_route.geojson): `Đường số 6 → Đường số 13 → MyHome DiAn Hotel #66` (`355m`, `5` tọa độ, `3` bước, giữ nguyên đỉnh rẽ `10.903888, 106.753582`; điểm dừng ORS `10.903392, 106.75542` cách tâm DB `10.903438, 106.755435` là `~5.3m` do chưa có `entrance_latitude/longitude` riêng).
- [kochi_110_test_route.geojson](file:///c:/Users/diepn/Downloads/TravelMate_DACN/travelmate/docs/geojson/kochi_110_test_route.geojson): tuyến nhiều ngã rẽ tới `KoChi Hotel #110` (`1310m`, `44` tọa độ, `11` bước gồm rẽ trái, rẽ phải, `TURN_SHARP_RIGHT onto Trần Đại Nghĩa`, điểm cuối tiếp cận `10.886484, 106.781531`).

---

## 3. Tổng hợp thay đổi kỹ thuật theo 10 giai đoạn

| Hạng mục | File đã sửa / tạo | Thay đổi chính |
| :--- | :--- | :--- |
| **Giai đoạn 1–2 (Backend Routing & Entrance Check)** | `NavigationDtos.java`, `OpenRouteServiceClient.java`, `NavigationRouteService.java`, `NavigationRouteServiceTest.java` | Bổ sung `geometry_simplify: false` trong body gọi ORS; hỗ trợ `bypassCache` khi reroute + lưới cache `8000.0` (~14m); chuẩn hóa chỉ dẫn tiếng Việt tự nhiên từ `maneuver` + `streetName`; bổ sung `entranceVerified` và `accessibleEndpointGapMeters` + cảnh báo rõ khi chưa có tọa độ cổng đón riêng; không bao giờ nối đường thẳng xuyên nhà khi ORS thất bại. |
| **Giai đoạn 3 (Bảo toàn Polyline)** | `ApiModels.kt`, `WalkRoute.kt`, `TravelMateRouteMapper.kt` | Giữ nguyên `rawWaypoints` từ ORS; từ chối tuyến nếu có tọa độ lỗi ở giữa thay vì xóa rồi nối tắt hai đoạn rời; truyền `ForwardRouteVertex(point, routeDistanceMeters, stableIndex, isCorner)` xuống renderer. |
| **Giai đoạn 4 (Map Matching)** | `WalkPathTracker.kt` | Đánh dấu đỉnh góc rẽ `>= 18°`; khớp đoạn kết hợp khoảng cách chiếu + độ liên tục đoạn + hướng di chuyển thực tế (chỉ áp dụng khi đang bước `>= 0.45 m/s`, không nhảy khi đứng yên xoay camera); ngưỡng chống nhảy nhánh song song (`+5m` margin); kiểm tra `hasArrived` & `ARRIVAL_ZONE` đồng thời trên `remainingAlongRoute <= 12m/15m` VÀ `distanceToAccessibleEndpoint`. |
| **Giai đoạn 5 (Bản đồ → ARCore World)** | `GeospatialSessionHelper.kt`, `TerrainAnchorManager.kt` | Khi `Earth` đang `TRACKING` (`hAcc <= 18m`, `yawAcc <= 28°`), dùng trực tiếp **`Earth.getPose(lat, lng, streetWgs84Alt, 0,0,0,1)`** (cao độ WGS84 ellipsoid đồng nhất từ `geoPose.altitude - (camY - groundY)`) + hòa nhẹ Y theo `TerrainAnchor` tracking trong biên độ `±0.35m`; chỉ rebuild khi đổi tuyến, đổi cửa sổ, dịch Earth probe `>= 0.45m` hoặc lệch hướng Bắc `>= 1.8°`; khóa làm mượt theo `stableIndex`; sửa đồng bộ cặp `anchoredGeoOrigin + anchoredWorldX/Z` **100%** ở chế độ fallback. |
| **Giai đoạn 6 (Hình học an toàn)** | `RouteRibbonGeometry.kt`, `RouteRibbonRenderer.kt` | Hạ `DEFAULT_CORNER_RADIUS_METERS` xuống `0.90f`; tắt bo góc tại góc cua gắt (`dot < -0.35`) hoặc đoạn ngắn (`< 1.5m`) để giữ nguyên đỉnh ngã rẽ; sửa `clipAndLimitWorldPath()` quét cực tiểu cục bộ tuần tự dọc tiến độ (không nhảy sang nhánh song song/chữ U); thu gọn vòng quay đầu mặc định (`2.0m / R=0.9m`). |
| **Giai đoạn 7–8 (Reroute & Độ tin cậy)** | `ArRouteAlignmentDiagnostics.kt`, `GeospatialState.kt`, `ArGlSurfaceViewFactory.kt` | Thêm `ConfidenceRibbonPolicy`: tầm hiển thị `30m` (`HIGH`), `14–18m` (`MEDIUM`), `8.5–9m` (`LOW`), `HIDDEN` khi mất camera tracking hoặc GPS > 30m không có la bàn; sửa badge VPS hiển thị `±%.1fm` (vd `±0.8m`, `±2.1m`). |
| **Giai đoạn 9 (Hướng dẫn tiếng Việt)** | `WalkPathTracker.kt`, `ArNavigationOverlay.kt` | Bổ sung `VietnameseManeuverFormatter` ("Đi thẳng về hướng Đông trên Đường số 13", "Tiếp theo: Còn 119m • Điểm đến trên Đường số 13, ở bên trái"); tính khoảng cách dọc tuyến tới đầu `nextStep` thay vì lấy `nextStep.distanceMeters = 0m`; hiển thị ghi chú rõ nếu điểm đến chưa có tọa độ cổng đón riêng; gửi `bypassCache = true` khi reroute. |
| **Giai đoạn 10 (Chẩn đoán & Kiểm thử hình học)** | `ArRouteAlignmentDiagnostics.kt`, `ArRouteAlignmentAndGeometryTest.kt` | Log `TravelMateAR [RouteAlign]` (chế độ biến đổi tọa độ, số điểm gốc/resample/drop, độ dài 3 lớp, segment hiện tại, tiến độ mét, sai lệch tuyến, `geoErr`, lý do reanchor, trạng thái TerrainAnchor, signature, lý do reroute, tier); bổ sung `ArRouteDebugExporter` xuất báo cáo đối chiếu 3 lớp (không lộ JWT/API key). |

---

## 4. Kết quả Kiểm thử Hình học & Build APK Mới

### Android (`TravelMate-Android-Apps\travelmate-android`) — Đã chạy sau chỉnh sửa cuối (`BUILD SUCCESSFUL in 37s`, 0 warning)
- Lệnh: `.\gradlew.bat testDebugUnitTest assembleDebug --console=plain`
- Kết quả XML tổng: **`68/68` PASS (`0` failed, `0` errors, `0` skipped)**:
  - `ArRouteAlignmentAndGeometryTest`: **`7/7`** (Thẳng, L, Z, U, 2 tuyến song song, Ngã ba, Ngã tư, góc cua hẹp, vòng qua công trình không báo đến sớm, đứng yên xoay camera không trôi, khoảng cách tới maneuver `119m` + tiếng Việt, badge `±0.8m`, tầm hiển thị thích ứng, JSON đối chiếu 3 lớp).
  - `RouteRibbonGeometryTest`: **`5/5`** (bo cua trái/phải, vòng quay đầu 2 lần rẽ trái, mesh `1.50m` + UV, cắt chân/tầm xa, vùng đến nơi).
  - `WalkPathTrackerTest`: **`4/4`**, `TravelMateRouteMapperTest`: **`2/2`**, `GeoMathTest`: **`4/4`**, cùng toàn bộ 46 test khác của Customer App & ARCore module.
- Kiến trúc tách module: `ZERO_CUSTOMER_IMPORTS_OK` (`com.travelmate.arnav` không import `com.travelmate.android`).
- APK mới (`app-debug.apk`): `22,229,428` bytes, `SHA-1 = 82483ac9a6d82dcf31914ddf7a595fb6ad7012a1` (khớp OAuth Client).
- Thiết bị `adb`: **đã cài đặt thành công (`Success`)** `app-debug.apk` lên **POCO X7 Pro (`VCJRSCAAGI896X7T`, `2412DPC0AG`)**; giữ `CAMERA` + `ACCESS_FINE_LOCATION` granted, `server_url = http://100.64.214.6:8080/`, `adb reverse tcp:8080 tcp:8080`; chưa đánh dấu PASS kiểm thử ngoài trời khi chưa có video & log thực địa mới.

### Backend (`travelmate`) & Live API qua Tailscale — Đã chạy sau chỉnh sửa cuối
- Full Maven Test Suite (`.\mvnw.cmd test`): **PASS (`362/362`, `0` failed, `0` errors, `0` skipped, `50.485s`)** — gồm `NavigationRouteServiceTest` (`8/8`: check `"geometry_simplify": false`, tiếng Việt, cảnh báo thiếu cổng đón, `bypassCache`, `429/403/422/timeout`), `NavigationApiControllerIntegrationTest` (`4/4`) và toàn bộ `350` bài kiểm thử hệ sinh thái Tour/Booking/Partner/Payment/Chatbot.
- Đóng gói `.\mvnw.cmd package -DskipTests` (`11.534s`, `BUILD SUCCESS`) và khởi động lại Backend (`PID 17892`, Java RMI `127.0.0.1:1099/1098`, Tomcat `:8080`).
- Live HTTP test trên Backend mới:
  - `GET http://127.0.0.1:8080/api/v1/navigation/destinations`: HTTP `200`, `88` mục (`MyHome DiAn Hotel #66`, `KoChi Hotel #110`).
  - `POST http://100.64.214.6:8080/api/v1/navigation/walking-route` (`#66`, `bypassCache=true`): HTTP `200`, `355m`, `entranceVerified=false`, `accessibleEndpointGapMeters=5.4`, 3 bước tiếng Việt (`"Đi thẳng về hướng Nam trên Đường số 6"`, `"Rẽ trái vào Đường số 13"`, `"Điểm đến trên Đường số 13, ở bên trái"`) kèm cảnh báo chưa xác thực tọa độ cổng riêng.
  - `POST http://127.0.0.1:8080/api/v1/navigation/walking-route` (`#110`, `bypassCache=true`): HTTP `200`, `1310m`, `44` tọa độ, `entranceVerified=true`, `accessibleEndpointGapMeters=2.0`, `11` bước tiếng Việt (gồm `"Rẽ ngoặt sang phải vào Trần Đại Nghĩa"`).

---

## 5. Bước cần người dùng thực hiện để kiểm chứng ngoài trời

1. Rút cáp USB khỏi **POCO X7 Pro** (đã cài sẵn APK mới), tắt Wi-Fi, bật 4G/5G và giữ **Tailscale Connected** (`http://100.64.214.6:8080/`).
2. Kiểm thử ngoài trời tại **MyHome DiAn Hotel #66** (trên Đường số 6 → rẽ vào Đường số 13) và **KoChi Hotel #110** (tuyến nhiều ngã rẽ), quay video đối chiếu dải cyan với đường bản đồ + chỉ dẫn tiếng Việt có mét còn lại.
3. Sau khi test xong, cắm lại cáp USB và chạy `adb logcat -d -s TravelMateAR:*` để kiểm tra log `[RouteAlign]` trước khi xác nhận PASS thực địa.
