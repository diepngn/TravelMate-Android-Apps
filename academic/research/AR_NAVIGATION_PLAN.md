# Kế hoạch Kiến trúc & Triển khai: TravelMate AI AR Navigation

> Tài liệu này thiết kế lộ trình triển khai **TravelMate AI AR Navigation** theo từng giai đoạn nhỏ cho **Customer App** (`travelmate-android`), tách lớp nghiệp vụ cốt lõi để tái sử dụng cho **Partner App** (`travelmate-partner`) trong tương lai, dựa 100% trên hiện trạng mã nguồn đã kiểm toán ở Giai đoạn 0.

---

## 1. Kết quả Kiểm toán Hiện trạng & Điểm Tái sử dụng

### 1.1. Thành phần có thể tái sử dụng ngay
1. **Customer App (`travelmate-android`, 17 tệp Kotlin):**
   - Kiến trúc Jetpack Compose + Material 3 (`TravelMateTheme.kt`, `TmBlue`) ổn định.
   - `MainActivity.kt` (L125–135) đang dùng `Scaffold(floatingActionButton = { if (showBottomBar) { FloatingActionButton(...) { Icon(Icons.Default.SmartToy, ...) } } })` để mở `ChatbotDialog` — đây là điểm neo lý tưởng để xếp thêm nút icon **Map** ngay phía trên nút Chatbot AI bằng `Column(verticalArrangement = Arrangement.spacedBy(12.dp))`.
   - `ApiClient.kt` + `TravelMateApi.kt` (`Retrofit 2` + `Gson` + `SessionManager` JWT) và `WorkspaceModal.kt` (hiệu ứng modal overlay + backdrop blur sẵn có) có thể tái sử dụng cho BottomSheet/Overlay chọn điểm đến.
   - Luồng dữ liệu điểm đến có sẵn từ: `getAccommodationDetail(id)` (`AccommodationDetailScreen.kt`), `searchAccommodations(...)` (`AccommodationsScreen.kt`), và `getMyBookings()` (`MyBookingsScreen.kt`).
2. **Backend Spring Boot + MySQL (`travelmate_db`):**
   - Đang có `47` cơ sở lưu trú (`accommodations`) gồm khách sạn, villa, homestay, resort và `4` tour (`tours` + `tour_departures`).
   - Đã có `AccommodationApiController` (`/api/v1/accommodations`), `BookingApiController`, `TourApiController` (`/api/v1/tours`).

### 1.2. Các khoảng trống (Gaps) bắt buộc bổ sung trước/trong khi triển khai
1. **Thiếu hoàn toàn tọa độ GPS trong CSDL & DTO:**
   - Bảng `accommodations`, `travel_destinations`, `tours`, `tour_departures` trong `travelmate_db` và `Accommodation.java` / `TravelDtos.AccommodationSummaryDto` / `ApiModels.kt` **chưa có** cột/trường `latitude`, `longitude`, tọa độ cổng đón (`entrance_latitude`, `entrance_longitude`) hay cờ `coordinate_verified`.
   - Tuyệt đối không hardcode tọa độ giả. Phải mở rộng schema + API để lưu và xác thực tọa độ thực tế; các cơ sở chưa xác thực tọa độ sẽ hiển thị rõ trạng thái "Chưa có tọa độ xác thực" khi chọn dẫn đường.
2. **Cấu hình OpenRouteService API Key & ARCore Geospatial tách biệt:**
   - Định tuyến đi bộ **không dùng Google Routes API / Billing**, mà dùng **openrouteservice miễn phí (`https://api.heigit.org/openrouteservice/v2/directions/foot-walking/geojson`)** với khóa `OPENROUTESERVICE_API_KEY` cấu hình trong `travelmate/.env.local`. Khi chưa đặt key thật vào `.env.local`, Backend trả HTTP `503` an toàn và chưa thể test tuyến thực tế qua internet.
   - Phần **ARCore API (Keyless OAuth cho Geospatial/VPS)** là dịch vụ AR tách biệt dùng ở Giai đoạn 6 và hiện chưa cấu hình trong `AndroidManifest.xml` / `build.gradle.kts`.
3. **Customer App chưa tiêu thụ API Tour / Điểm tập trung Tour:**
   - Backend đã có `TourApiController` (`/api/v1/tours`) và `TourDeparture.meetingPoint`, nhưng `TravelMateApi.kt` trên Android hiện mới dừng ở phòng/cơ sở lưu trú. Khi mở rộng chỉ đường tới điểm tập trung Tour, cần đồng bộ endpoint/DTO tương ứng ở giai đoạn liên quan.
4. **Chưa có thiết bị Android vật lý hỗ trợ ARCore kết nối ADB & chưa có AVD Emulator:**
   - `adb devices -l` và `emulator -list-avds` hiện đều trống. Do đó chỉ có thể kiểm thử Unit Test JVM và biên dịch Gradle trên máy phát triển cho tới khi kết nối điện thoại thật hỗ trợ ARCore.

---

## 2. Ràng buộc Giao diện & Lưu ý Kỹ thuật Quan trọng

- **Giữ nguyên 100%** Theme, Bottom Navigation (`home`, `search`, `travel`, `my-bookings`, `profile`), các màn hình đặt phòng, thanh toán, tài khoản và chức năng `ChatbotDialog` đang hoạt động.
- **Vị trí nút nổi Map:** Đặt ngay **phía trên** nút `FloatingActionButton(SmartToy)` ở góc dưới bên phải, giữ khoảng cách dọc hợp lý để hai nút không bao giờ chồng chéo.
- **Lưu ý thực tế từ mã nguồn `MainActivity.kt`:** Hiện tại `floatingActionButton` đang bọc trong điều kiện `if (showBottomBar)` (`showBottomBar` chỉ đúng ở 5 tab chính, bị ẩn khi vào màn hình `detail/{id}`). Khi sang Giai đoạn 3, cần xác nhận rõ có giữ nguyên hiển thị ở 5 tab chính hay giữ cả cụm nút nổi khi mở `detail/{id}` để phục vụ yêu cầu *"Ưu tiên hiển thị điểm đến đang được khách hàng xem"*. Trong mọi trường hợp, `MainActivity` sẽ lưu trạng thái `currentViewedAccommodation` khi người dùng vừa xem `AccommodationDetailScreen` để bảng chọn điểm đến ưu tiên gợi ý ngay cả khi quay ra tab chính.
- **Luồng trải nghiệm Overlay AR:** Nhấn icon Map -> mở Overlay / Bottom Sheet chọn điểm đến trên màn hình hiện tại -> Xác nhận bắt đầu -> mở **AR Camera Overlay toàn màn hình tạm thời** (không thêm route tab vào Bottom Navigation) -> Nhấn Đóng / Back -> gọi `onPause()`/`session.close()` giải phóng hoàn toàn camera & OpenGL ES, trở về đúng màn hình trước đó.

---

## 3. Thiết kế Kiến trúc Phân lớp (Sẵn sàng tái sử dụng cho Partner App)

Qua kiểm toán repo `TravelMate-Android-Apps`, `travelmate-android` và `travelmate-partner` hiện là **hai dự án Gradle độc lập** (`settings.gradle.kts` tách riêng). Để đáp ứng nguyên tắc *"không thay đổi cấu trúc dự án nếu không cần thiết"* ở giai đoạn đầu nhưng vẫn *tái sử dụng cho Partner App sau này*:

```text
com.travelmate.arnav/                  <-- Core độc lập (0 phụ thuộc vào Booking/Chatbot Customer UI)
├── domain/
│   ├── model/                         <-- GeoPoint, ArDestination, WalkRoute, RouteStep, ArNavState
│   └── repository/                    <-- ArDestinationProvider (interface), RouteProvider (interface)
├── geo/
│   ├── GeoMath.kt                     <-- WGS84 -> Local ENU (m), Haversine, Bearing, OffRouteDetector
│   ├── GeospatialSessionHelper.kt     <-- ARCore Lifecycle + VPS availability + Hysteresis + TerrainAnchor
│   └── DepthSurfaceSampler.kt         <-- Thuật toán DepthLab: RaycastDepth + 5x5 Normal Gradient + Slerp
├── routing/
│   ├── NavigationRouteClient.kt       <-- Gọi Backend TravelMate proxy (/api/v1/navigation/walking-route) nhận danh sách tọa độ & bước đi chuẩn hóa từ ORS/Valhalla
│   └── WalkPathTracker.kt             <-- Nội suy waypoint 1.5m–2m từ tọa độ (lat, lng, elevationMeters), track tiến độ, re-route khi đi chệch
└── render/
    ├── ArGlSurfaceViewFactory.kt      <-- Compose AndroidView host cho GLSurfaceView
    ├── CameraBackgroundRenderer.kt    <-- Render feed camera + điều chỉnh occlusion depth offset
    └── ArrowRibbonRenderer.kt         <-- Mũi tên 3D chuyển động cuộn pha (phase scroll), bám địa hình thực

com.travelmate.android.ui.ar/          <-- Lớp gắn riêng cho Customer App
├── TravelMateDestinationAdapter.kt    <-- Implement ArDestinationProvider từ Accommodation/Booking/Tour
├── ArDestinationPickerSheet.kt        <-- ModalBottomSheet chọn điểm đến (sắp xếp ưu tiên theo ngữ cảnh)
├── ArNavigationOverlay.kt             <-- Màn hình AR Camera tạm thời + HUD tối giản + dọn dẹp Camera
└── ArNavigationViewModel.kt           <-- Điều phối state cho Customer App
```

- **Lợi ích tái sử dụng:** Partner App (`travelmate-partner`) sau này có thể tách thẳng package `com.travelmate.arnav` sang thư viện Gradle dùng chung (ví dụ `:shared-ar-nav` qua `includeBuild` trong `settings.gradle.kts`) để đối tác dùng AR kiểm tra hoặc ghim đúng tọa độ cổng khách sạn của mình mà không viết lại một dòng logic AR/Depth/Geospatial nào.

---

## 4. Lộ trình Triển khai 10 Giai đoạn Nhỏ (Có Build & Kiểm thử Sau Mỗi Bước)

| Giai đoạn | Mục tiêu cụ thể | Phạm vi tác động | Tiêu chí nghiệm thu (Exit Criteria) |
| :--- | :--- | :--- | :--- |
| **Giai đoạn 0** | **Kiểm toán & Nghiên cứu (HIỆN TẠI)** | Chỉ tạo 5 tài liệu tại `travelmate/docs/` | Kiểm toán xong 2 app + backend + DB; đọc xong 5 nguồn; build baseline OK; báo cáo rõ gaps. |
| **Giai đoạn 1** | **Backend & DB Tọa độ + Proxy ORS Miễn phí** | MySQL `accommodations`, `tour_departures`; `WalkingRouteProvider` (`OpenRouteServiceClient`); Retrofit DTO Customer | Thêm `latitude`, `longitude`, `entrance_*`, `coordinate_verified`; proxy `api.heigit.org` GeoJSON (có cache + rate-limiter) trả dữ liệu chuẩn hóa độc lập provider; unit test Backend & DTO Android PASS. |
| **Giai đoạn 2** | **Cấu hình AR Optional, Quyền & Capability Checker** | `app/build.gradle.kts`, `AndroidManifest.xml`, `arnav.geo` | Thêm `ar:core` & `play-services-location`; xử lý runtime check ARCore / Depth / Từ kế; Unit Test + APK build PASS trên cả máy không hỗ trợ AR. |
| **Giai đoạn 3** | **Nút nổi Map & Overlay Chọn Điểm đến** | `MainActivity.kt` (chỉ thêm icon Map trên nút Chatbot) + `ArDestinationPickerSheet` | Hai nút nổi xếp thẳng hàng không đè nhau; ưu tiên nơi đang xem / booking sắp tới / danh sách có tọa độ; chặn hoặc gắn nhãn cơ sở chưa xác thực tọa độ. |
| **Giai đoạn 4** | **Engine Tuyến Đi bộ & Hình học Không gian Thuần Kotlin** | `arnav.domain`, `arnav.geo.GeoMath`, `arnav.routing` | Tiêu thụ tọa độ tuyến chuẩn hóa `(lat, lng, elevationMeters)` & bước rẽ từ Backend (ORS/Valhalla), nội suy điểm cách 1.5m–2m, phát hiện đi chệch > 15m, chuyển WGS84->ENU; **Unit Test JVM chạy 100% không cần thiết bị**. |
| **Giai đoạn 5** | **Camera AR Overlay Tạm thời & Vòng đời Session** | `ArNavigationOverlay`, `ArGlSurfaceViewFactory`, `CameraBackgroundRenderer` | Mở Overlay camera full-screen từ BottomSheet; khi thoát/Pause lập tức giải phóng `ARCore Session` + camera, quay về màn hình trước không crash/leak. |
| **Giai đoạn 6** | **Geospatial Pose, VPS & Terrain Anchors** | `GeospatialSessionHelper`, `TerrainAnchorManager` | Kiểm tra `checkVpsAvailabilityAsync`; hysteresis độ chính xác; đặt chuỗi `TerrainAnchor` theo cửa sổ 5m–45m phía trước; có fallback la bàn+GPS khi mất VPS. |
| **Giai đoạn 7** | **Dải Mũi tên 3D Chuyển động & Bám Địa hình Depth** | `ArrowRibbonRenderer`, `DepthSurfaceSampler` | Vẽ dải mũi tên 3D trượt theo hướng đi (Instanced OpenGL ES); lấy CPU Depth + lọc ngoại lai 5x5 + nội suy mượt theo dốc/bậc/vỉa hè + Occlusion. |
| **Giai đoạn 8** | **HUD An toàn, Scene Semantics & Trải nghiệm Đến nơi** | `ArNavigationOverlay` HUD, Scene Semantics check | Banner hướng dẫn nhẹ, khoảng cách/ETA, cảnh báo quan sát giao thông, nhận biết đến cổng khách sạn (`<= 12–15m`), giữ nguyên Chatbot AI tách biệt (không gọi AI mỗi frame). |
| **Giai đoạn 9** | **Tối ưu Hiệu năng, Nhiệt độ & Chuẩn bị Tái sử dụng Partner** | Audit toàn bộ `com.travelmate.arnav` | Kiểm tra ổn định FPS, đóng `Image` chuẩn xác, test vòng lặp mở/đóng camera nhiều lần, xác nhận `arnav` không import ngược package Customer UI. |
| **Giai đoạn 10** | **Kiểm thử Thực địa Thiết bị Thật & Hoàn thiện Nghiệm thu** | Thực địa trên Android hỗ trợ ARCore + Depth | Kiểm thử ngoài trời tại điểm có/không có VPS, dốc/vỉa hè, vật cản che khuất; cập nhật đầy đủ `AR_NAVIGATION_TEST_REPORT.md`. |
