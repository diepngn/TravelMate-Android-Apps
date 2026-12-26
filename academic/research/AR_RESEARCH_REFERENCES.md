# Tài liệu Tham chiếu Kỹ thuật: TravelMate AI AR Navigation (Giai đoạn 0)

> Tài liệu này chỉ tổng hợp các mã nguồn mở và tài liệu chính thức đã được truy cập, đọc và đối chiếu trực tiếp trong Giai đoạn 0. Không ghi nhận bất kỳ tệp hay API nào chưa được kiểm chứng trực tiếp.

---

## 1. Nguồn 1: Google ARCore Android SDK

- **Repository:** `https://github.com/google-ar/arcore-android-sdk` (nhánh `main`)
- **Giấy phép (License):** Apache License 2.0 (`LICENSE` đã kiểm tra). Cho phép tái sử dụng thuật toán, mẫu lifecycle và shader/GL patterns với điều kiện giữ thông báo bản quyền khi trích dẫn/tái sử dụng thành phần tương ứng.
- **Thư viện SDK tham chiếu trong sample:** `com.google.ar:core:1.57.0` (`samples/hello_ar_kotlin/app/build.gradle`, sample dùng `compileSdkVersion 37`; khi tích hợp vào TravelMate Customer App đang dùng `compileSdk = 35`, `minSdk = 26`, AGP `9.1.0`, cần kiểm tra tương thích phiên bản ở Giai đoạn 2).

### 1.1. `samples/hello_ar_kotlin` & `samples/hello_ar_java`
- **Tệp đã đọc:**
  - `ARCoreSessionLifecycleHelper.kt` (`common/helpers`)
  - `HelloArActivity.kt`, `HelloArRenderer.kt`
  - `HelloArActivity.java`
- **Mẫu kỹ thuật tái sử dụng cho TravelMate:**
  - **Lifecycle tách biệt (`ARCoreSessionLifecycleHelper`):** Sử dụng `DefaultLifecycleObserver` để kiểm tra `CameraPermissionHelper`, gọi `ArCoreApk.getInstance().requestInstall(activity, !installRequested)`, tạo `Session(activity, features)`, gọi `beforeSessionResume?.invoke(session)` rồi `session.resume()` trong `onResume`, `session.pause()` trong `onPause`, và **bắt buộc** `session.close()` trong `onDestroy` để giải phóng camera và tài nguyên native.
  - **Thứ tự pause/resume nghiêm ngặt:** Phải `pause()` `GLSurfaceView` trước `session.pause()` (tránh lỗi `SessionPausedException` từ render thread), và gọi `displayRotationHelper.updateSessionIfNeeded(session)` mỗi frame.
  - **Light estimation & HitTest:** Cách ước lượng ánh sáng môi trường (`sphericalHarmonicFactors`) và lọc `HitResult` theo `Plane.isPoseInPolygon(...)` hoặc `Point` có `OrientationMode.ESTIMATED_SURFACE_NORMAL`.

### 1.2. `samples/geospatial_java`
- **Tệp đã đọc:**
  - `GeospatialActivity.java` (bao gồm `createSession`, `getCurrentLocation`, `checkVpsAvailability`, `configureSession`, hysteresis state machine, `resolveAnchorOnTerrainAsync`, `StreetscapeGeometry` handling)
  - `samples/geospatial_java/app/build.gradle`
- **Mẫu kỹ thuật tái sử dụng cho TravelMate:**
  - **Bật Geospatial & Streetscape:** Cấu hình `Config.GeospatialMode.ENABLED` và `Config.StreetscapeGeometryMode.ENABLED` trên `Session`. Yêu cầu kèm thư viện `com.google.android.gms:play-services-location` và quyền `ACCESS_FINE_LOCATION` + `CAMERA` + `INTERNET`.
  - **Quyền riêng tư (Privacy Notice):** Mẫu hiển thị dialog xin phép người dùng (`PrivacyNoticeDialogFragment`) lưu vào `SharedPreferences` (`ALLOW_GEOSPATIAL_ACCESS_KEY`) trước khi cho phép ARCore Geospatial gửi dữ liệu hình ảnh/vị trí lên dịch vụ VPS.
  - **Kiểm tra khả năng VPS trước khi dẫn đường ngoài trời:** Dùng `fusedLocationClient.getCurrentLocation(...)` rồi gọi `session.checkVpsAvailabilityAsync(lat, lng, callback)` để biết khu vực hiện tại có `VpsAvailability.AVAILABLE` hay không, từ đó bật cảnh báo/fallback hợp lý.
  - **State Machine chống giật ngưỡng (Hysteresis):** Trong `GeospatialActivity.java`, trạng thái chuyển từ `LOCALIZING` -> `LOCALIZED` khi sai số ngang `<= 10m` và sai số hướng `<= 15°`, nhưng chỉ tụt lại `LOCALIZING` khi vượt quá `20m` và `25°`. Cơ chế trễ (hysteresis) này ngăn HUD và mỏ neo 3D nhấp nháy liên tục ở vùng biên tín hiệu.
  - **Terrain Anchors:** Dùng `earth.resolveAnchorOnTerrainAsync(lat, lng, altitudeAboveTerrain, qx, qy, qz, qw, callback)` và kiểm tra `Anchor.TerrainAnchorState.SUCCESS` trước khi gắn mũi tên 3D lên địa hình thực.

### 1.3. `samples/raw_depth_java` (Nguồn 1 & Nguồn 3)
- **Tệp đã đọc:** `RawDepthActivity.java`, `DepthData.java`, `PointCloudHelper.java`, `Renderer.java`
- **Mẫu kỹ thuật tái sử dụng cho TravelMate:**
  - Kiểm tra hỗ trợ thiết bị trước khi bật: `session.isDepthModeSupported(Config.DepthMode.RAW_DEPTH_ONLY)`.
  - Kiểm tra `depthImage.getTimestamp()` đổi mới (`containsNewDepthData`) trước khi xử lý lại CPU depth array, giúp tiết kiệm pin và giữ ổn định FPS.
  - **Quản lý bộ nhớ ảnh ARCore:** Dùng `try (Image depthImage = frame.acquireRawDepthImage16Bits())` (và confidence image) để `close()` ngay sau khi trích xuất dữ liệu; nếu quên đóng `Image` sẽ gây treo luồng camera của ARCore.
  - **Chiếu ngược pixel depth sang tọa độ 3D mét thực (`PointCloudHelper.java`):** Sử dụng intrinsics đã scale từ `camera.getTextureIntrinsics()`:
    - `Z = -depthMeters`
    - `X = depthM * (x - cx) / fx`
    - `Y = depthM * (cy - y) / fy`
  - **Lọc theo độ tin cậy & giới hạn mật độ (`DepthData.java` / `Renderer.java`):** Lấy confidence trong `[0..1]`, lọc ngưỡng tối thiểu (`minConfidence = 0.1f`), giới hạn số điểm xử lý (`<= 15.000` điểm hoặc vùng trung tâm trước mũi tên) để tránh quá tải CPU.

---

## 2. Nguồn 2: Google ARCore Depth Lab (`googlesamples/arcore-depth-lab`)

- **Repository:** `https://github.com/googlesamples/arcore-depth-lab` (nhánh `master` và `arcore_unity_sdk`)
- **Trang giới thiệu / Paper tham chiếu:** `https://augmentedperception.github.io/depthlab/`
- **Giấy phép (License):** Apache License 2.0 (`LICENSE` đã kiểm tra).
- **Lưu ý kiến trúc bắt buộc:** Depth Lab được viết bằng **Unity / C#** và đã ngừng cập nhật bảo trì (kho lưu trữ mẫu giai đoạn 2020–2021). TravelMate **KHÔNG** nhúng Unity vào Customer App. Chỉ trích xuất **thuật toán toán học / hình học** để cài đặt thuần bằng Kotlin + OpenGL ES 3.0.

### 2.1. Tệp đã đọc và thuật toán rút trích
1. **`AvatarNavigationHelper.cs` (`RaycastDepth`) + `AvatarController.cs`:**
   - Dò độ cao mặt đường phía trước theo từng điểm waypoint bằng **raycast thẳng đứng xuống CPU Depth Map**: quét dọc theo tia từ `start` (`y + 0.5f`) xuống `end` (`y - 1.0f`) với bước `step = 0.02f`, chiếu điểm thử 3D sang UV màn hình (`WorldToScreenPoint` / ma trận View-Projection) và đọc chiều sâu thực `realDepth`. Khi `realDepth != 0` và `pointDepth >= realDepth`, xác nhận chạm mặt đất thực.
   - Chặn biên độ nhảy vọt chiều cao (`_maxHeightAbovePawnInMeter`), lọc nhiễu rung siêu nhỏ (`_minimumDistanceChange`), nội suy làm mượt vị trí (`MoveTowards` / `PositionFilter`) để dải mũi tên 3D nâng lên hoặc hạ xuống mượt theo dốc/vỉa hè/bậc thang thay vì giật cục theo nhiễu cảm biến từng frame.
2. **`OrientedReticle.cs` (`ComputeNormalMapFromDepthWeightedMeanGradient`):**
   - Tính **vector pháp tuyến bề mặt (Surface Normal)** tại vị trí đặt mũi tên trên mặt đường bằng cửa sổ lân cận `5x5` (`_windowRadiusPixels = 2`).
   - **Loại bỏ điểm ngoại lai (Outlier Rejection):** Nếu `|neighbor_depth - center_depth| > 0.2f * depth_m`, bỏ qua điểm lân cận đó. Cơ chế này đặc biệt quan trọng ngoài trời vì ngăn mép bó vỉa hè, cột điện hoặc người đi bộ làm mũi tên chỉ đường dựng đứng bất thường.
   - Quy đổi sai phân pixel sang mét thực bằng tiêu cự camera (`pixel_width_m = depth_m / fx`), dựng hệ trục tiếp tuyến (`right = normal x up`, `forward = normal x right`) và làm mượt góc nghiêng bằng quaternion `Slerp`.
3. **`RawPointCloudBlender.cs`, `ShadowReceiverMesh.cs`, `DepthSource.cs`, `ToggleOcclusions.cs`, `DepthBackgroundRendererController.cs`:**
   - Cơ chế bật/tắt **Occlusion (che khuất vật thể ảo sau vật thể thật)** dùng tham số độ lệch `_OcclusionOffsetMeters` (khoảng `0.01f` khi bật occlusion để tránh z-fighting trên mặt phẳng gần như mặt đường).
   - Xử lý đồng bộ hiệu chỉnh gamma cho nền camera AR.

---

## 3. Nguồn 4: Google Maps Android Navigation Samples

- **Repository:** `https://github.com/googlemaps-samples/android-navigation-samples` (nhánh `main`)
- **Giấy phép (License):** Apache License 2.0.
- **Tệp đã đọc:** `README.md`, `navigation-sample/app/build.gradle.kts`, `MainActivity.kt`, `NavViewActivity.kt`, `InitializedNavScope.kt`, `ManeuverUtils.kt`, `NavForwardingManager.kt`.
- **Phân tích kiến trúc (Tại sao KHÔNG nhúng nguyên Google Navigation SDK UI):**
  - Sample sử dụng SDK thương mại `com.google.android.libraries.navigation` với `NavigationView` bản đồ 2D/3D toàn màn hình. Nếu đưa nguyên `NavigationView` vào TravelMate sẽ xung đột với trải nghiệm camera AR, làm nặng APK và trùng lặp giao diện bản đồ.
  - **Phần học hỏi và tái sử dụng thiết kế:**
    - Phân rã trạng thái điều hướng thành `Maneuver` / bước rẽ (`STRAIGHT`, `TURN_LEFT`, `TURN_RIGHT`, `TURN_SLIGHT_LEFT`, `DESTINATION`, v.v. như trong `ManeuverUtils.kt`) kết hợp cơ chế lắng nghe sự kiện `Arrival` và `RouteChanged` (`NavViewActivity.kt`).
    - Phần dữ liệu tuyến đi bộ thực tế đã **chuyển hoàn toàn khỏi Google Routes API có phí** sang **openrouteservice (`api.heigit.org`, `foot-walking/geojson`)** (hỗ trợ dự phòng tự chủ bằng **Valhalla** MIT) ở Backend TravelMate, rồi chuẩn hóa thành mô hình `RouteCoordinateDto` & `WalkingRouteStepDto` / `WalkRoute` độc lập nhà cung cấp để bộ dựng 3D AR sử dụng.

---

## 4. Nguồn 5: Tài liệu Chính thức Google (`developers.google.com` — ARCore)

Đã tra cứu và xác minh các tài liệu chính thức về ARCore (định tuyến đã tách sang Mục 4.1 bên dưới):
1. **Phân tách Google Routes API vs ARCore Geospatial API:**
   - **Routes API (`routes.googleapis.com`)** trước đây được khảo sát ở Giai đoạn 0 nhưng **đã thay thế hoàn toàn bởi openrouteservice (ORS)** để loại bỏ yêu cầu Google Cloud Billing và chi phí phát sinh cho sinh viên.
   - **ARCore Geospatial / Terrain Anchors / Depth / Scene Semantics** là nhóm dịch vụ thực tế tăng cường tách biệt hoàn toàn với nhà cung cấp đường đi (chỉ dùng từ Giai đoạn 6 trở đi trên thiết bị hỗ trợ).
2. **ARCore Geospatial & Xác thực:**
   - Phải bật **ARCore API** trên Google Cloud Project. Khuyến nghị dùng **Keyless Authorization (OAuth 2.0 Android Client ID)** gắn đúng `packageName` (`com.travelmate.android`) và `SHA-1` signing certificate (debug & release), hoặc dùng API Key có giới hạn package + API.
   - Thiết bị cần có **từ kế (Magnetometer)** đạt chuẩn Geospatial của Google, GPS/Location, kết nối mạng, và cấp quyền `CAMERA` + `ACCESS_FINE_LOCATION`.
3. **Terrain Anchors (`resolveAnchorOnTerrainAsync`):**
   - Thay thế `resolveAnchorOnTerrain` cũ; trả về `ResolveAnchorOnTerrainFuture` và `Anchor.TerrainAnchorState` (`SUCCESS`, `TASK_IN_PROGRESS`, lỗi mạng/VPS). Cho phép neo điểm với cao độ tương đối `altitudeAboveTerrain = 0` bám vào địa hình/mặt đất nơi có phủ VPS.
4. **Geospatial Depth & Streetscape Geometry:**
   - Khi bật đồng thời `DepthMode.AUTOMATIC` (hoặc phù hợp), `GeospatialMode.ENABLED` và `StreetscapeGeometryMode.ENABLED` trong vùng có VPS, ARCore kết hợp độ sâu cục bộ với dữ liệu hình học công trình/địa hình Street View để mở rộng phạm vi depth/occlusion ngoài trời lên tới **~65 mét** (so với ~20–30m của Depth cục bộ đơn thuần). Có chi phí tải dữ liệu vùng ban đầu lúc khởi tạo session.
5. **Scene Semantics API:**
   - Cấu hình `Config.SemanticMode.ENABLED` (chỉ trên thiết bị hỗ trợ), cung cấp `frame.acquireSemanticImage()` (bắt buộc `Image.close()`) và hàm nhẹ hơn `frame.getSemanticLabelFraction(SemanticLabel)` (ví dụ nhận diện tỉ lệ `ROAD`, `SIDEWALK`, `SKY`, `BUILDING`). Hữu ích cho tính năng phụ trợ cảnh báo an toàn/nghiêng camera mà không cần gọi AI Vision/LLM bên ngoài.
6. **ARCore Supported Devices & Depth API:**
   - Khai báo Manifest ở chế độ **AR Optional** (`android:value="optional"`, `<uses-feature android:name="android.hardware.camera.ar" android:required="false" />`) để toàn bộ người dùng TravelMate trên máy không có ARCore vẫn cài đặt và đặt phòng/tour bình thường; kiểm tra hỗ trợ `ArCoreApk` + `isDepthModeSupported` lúc runtime.

---

## 4.1. Nguồn 6 & 7: OpenRouteService (ORS) & Valhalla (Định tuyến Miễn phí OpenStreetMap)

Đã truy cập và đối chiếu trực tiếp tài liệu nguồn chính thức:
1. **openrouteservice (`GIScience/openrouteservice`, HeiGIT):**
   - **Repository & License:** `https://github.com/GIScience/openrouteservice` — Giấy phép **GNU GPLv3** (`LICENSE`).
   - **Tài liệu & Endpoint chính thức:**
     - `https://api.heigit.org/` (cổng đăng ký key miễn phí; Basic/Standard API Key: 2.000 directions/ngày, 40 req/phút).
     - `https://playground.heigit.org/` và `https://giscience.github.io/openrouteservice/api-reference/endpoints/directions/requests-and-return-types`.
     - **Thông báo ngừng hỗ trợ tên miền cũ (2026):** `https://ask.openrouteservice.org/t/deprecating-api-openrouteservice-org-in-favour-of-api-heigit-org/7912` — **bắt buộc dùng** `POST https://api.heigit.org/openrouteservice/v2/directions/foot-walking/geojson` và loại bỏ `api.openrouteservice.org`.
   - **Quy tắc API đã kiểm chứng:**
     - Header xác thực `Authorization: <API_KEY>`.
     - Thứ tự tọa độ trong `coordinates` (request) và `features[0].geometry.coordinates` (response GeoJSON) là **`[longitude, latitude(, elevationMeters)]`**.
     - Gửi `elevation: true`, `units: "m"`, `language: "en"` (vì `"vi"` không được đảm bảo trong enum `language` chuẩn của ORS; Backend ánh xạ `step.type` `0..13` sang mã `maneuver` chuẩn hóa kèm `way_points`).
     - Hiển thị attribution OpenStreetMap: `openrouteservice.org | OpenStreetMap contributors`.
2. **Valhalla (`valhalla/valhalla` — Giải pháp Self-Hosted Dự phòng):**
   - **Repository & License:** `https://github.com/valhalla/valhalla` — Giấy phép **MIT License** (`COPYING`), tài liệu `valhalla.github.io`.
   - **Vai trò kiến trúc:** Cho phép tự dựng Docker engine định tuyến ngoại tuyến/nội bộ bằng dữ liệu `.osm.pbf` Việt Nam (`POST :8002/route`, `costing: "pedestrian"`) qua interface `WalkingRouteProvider` của Backend mà **không** cần sửa AR Renderer hay app di động nếu sau này lượng truy cập vượt hạn mức miễn phí của ORS.

---

## 5. Tổng hợp Ma trận Phụ thuộc Dự kiến (Tương thích Customer App)

- **Customer App hiện tại (`travelmate-android`):** AGP `9.1.0`, Gradle `9.3.1`, Kotlin Compose `2.2.10`, `compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`, Java `17`.
- **Thư viện sẽ cân nhắc thêm ở Giai đoạn 2+ (KHÔNG thêm trùng lặp):**
  1. `com.google.ar:core` (kiểm tra tương thích `compileSdk = 35` khi thêm ở Giai đoạn 2; tránh nâng hàng loạt dependency khác).
  2. `com.google.android.gms:play-services-location` (bắt buộc cho `GeospatialMode.ENABLED` và Fused Location).
  3. **Tái sử dụng sẵn có trong project:** `Retrofit 2.11.0`, `OkHttp 4.12.0`, `Gson`, `Material3`, `Material Icons Extended`, `Navigation Compose 2.8.3`. Không thêm Unity, không thêm Navigation SDK bản đồ 2D nặng, không thêm LLM Vision SDK.
