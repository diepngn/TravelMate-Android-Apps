# Hướng dẫn Cài đặt Môi trường & Điều kiện Tiên quyết: TravelMate AI AR Navigation

> Tài liệu hướng dẫn chuẩn bị môi trường cho **Giai đoạn 1 – Giai đoạn 10**. Hệ thống định tuyến đi bộ sử dụng **openrouteservice (`api.heigit.org`) miễn phí** (dựa trên dữ liệu OpenStreetMap, **không dùng `GOOGLE_ROUTES_API_KEY` và không bật Google Cloud Billing** cho chỉ đường) với khóa lưu tại Backend (`travelmate/.env.local`), sẵn sàng cắm thêm máy chủ tự chủ **Valhalla** (MIT) qua interface `WalkingRouteProvider`. Từ Giai đoạn 2, Customer App đã tích hợp `com.google.ar:core:1.57.0` và `play-services-location:21.4.0` theo chế độ **AR Optional** cùng bộ kiểm tra năng lực `com.travelmate.arnav`.

---

## 1. Môi trường Máy Phát triển Đã Kiểm chứng

- **Android SDK Path:** `C:\Users\diepn\AppData\Local\Android\Sdk`
  - Đã cài sẵn SDK Platforms: `android-34`, `android-35`, `android-36`, `android-36.1`.
  - NDK đã cài: `28.2.13676358`.
- **Android Build Toolchain (Customer App `travelmate-android`):**
  - Gradle Wrapper: `9.3.1`
  - Android Gradle Plugin: `9.1.0`
  - Kotlin Compose Plugin: `2.2.10`
  - `compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`, Java `17`.
- **Lưu ý `local.properties` trong monorepo Git (`TravelMate-Android-Apps`):**
  - Thư mục `TravelMate-Android-Apps\travelmate-android` hiện **chưa có** tệp `local.properties` (tệp này thường bị `.gitignore` bỏ qua). Khi chạy Gradle từ terminal cần thiết lập biến môi trường `ANDROID_HOME=C:\Users\diepn\AppData\Local\Android\Sdk` hoặc tạo tệp `local.properties` cục bộ chứa `sdk.dir=C\:\\Users\\diepn\\AppData\\Local\\Android\\Sdk` (không commit lên Git).

---

## 2. Cấu hình Định tuyến Miễn phí & Xác thực ARCore (Tách biệt Hai Dịch vụ)

> **Nguyên tắc chi phí:** Chức năng tìm đường đi bộ (`foot-walking`) hoàn toàn **KHÔNG** sử dụng Google Maps Routes API và **KHÔNG** cần bật Google Cloud Billing. Phần ARCore Geospatial / VPS (Giai đoạn 6) là dịch vụ định vị 3D tách biệt hoàn toàn với nhà cung cấp tuyến đường.

### 2.1. Đăng ký & Cấu hình `openrouteservice` (ORS) Miễn phí (Thay thế Google Routes API)
1. Truy cập cổng đăng ký miễn phí chính thức của HeiGIT: `https://api.heigit.org/` -> đăng ký/đăng nhập tài khoản -> tạo/lấy **Basic / Standard API Key** (hạn mức miễn phí cho Directions v2: `2.000` request/ngày và `40` request/phút, không yêu cầu thẻ tín dụng).
2. Endpoint sử dụng chính thức năm 2026+:
   - `POST https://api.heigit.org/openrouteservice/v2/directions/foot-walking/geojson`
   - **Lưu ý quan trọng:** Không dùng tên miền cũ `api.openrouteservice.org` (đã ngừng hỗ trợ/deprecated theo thông báo chính thức của HeiGIT/openrouteservice).
   - Mảng tọa độ trong request GeoJSON luôn theo thứ tự **`[longitude, latitude]`**.
3. Cấu hình API Key ở phía **Backend Spring Boot** (`travelmate/.env.local`, tệp này không commit lên GitHub và **không** hardcode vào APK Android):
   ```env
   OPENROUTESERVICE_ENABLED=true
   OPENROUTESERVICE_API_KEY=<dán_key_openrouteservice_của_bạn>
   OPENROUTESERVICE_BASE_URL=https://api.heigit.org/openrouteservice
   ```
4. **Giải pháp tự chủ dự phòng (`Valhalla` — MIT License):** Nếu vượt hạn mức miễn phí hoặc muốn chạy nội bộ không giới hạn trên server riêng, có thể dựng container Docker `valhalla` với dữ liệu `.osm.pbf` Việt Nam (`POST http://<valhalla-host>:8002/route`, `costing: "pedestrian"`) và triển khai thêm một bean `WalkingRouteProvider` ở Backend mà không cần sửa UI/AR Renderer trên Android App.

### 2.2. Bật ARCore API & Thiết lập Xác thực AR (Chỉ cho Giai đoạn 6: Geospatial + VPS)
1. Truy cập Google Cloud Console -> Chọn hoặc tạo Project cho TravelMate *(không liên quan đến tính tuyến đường bộ ORS)*.
2. Vào **APIs & Services -> Library -> Tìm "ARCore API" -> Enable**.
3. Khuyến nghị dùng **Keyless Authorization (OAuth 2.0)** thay vì gắn API key tĩnh vào APK:
   - Chạy `.\gradlew.bat signingReport` trong `travelmate-android` để lấy mã **SHA-1** của debug keystore (và release keystore sau này).
   - Tại Google Cloud Console -> **Credentials -> Create Credentials -> OAuth client ID -> Application type: Android**.
   - Điền **Package name:** `com.travelmate.android` và **SHA-1 certificate fingerprint**.
   - *(Nếu dùng dự phòng cho Partner App về sau, tạo thêm 1 OAuth Client ID cho `com.travelmate.partner`.)*
   - *(Nếu thiết bị/khu vực không dùng Geospatial VPS ở Giai đoạn 6, AR Navigation vẫn còn chế độ dự phòng bằng ARCore Motion Tracking + Depth API + GPS/La bàn trên thiết bị.)*

---

## 3. Cơ sở Dữ liệu & Backend Đã Triển khai ở Giai đoạn 1

Kiểm toán tại `travelmate_db` sau Giai đoạn 1 cho thấy:
1. Các cột mới đã được thêm vào `accommodations` (`latitude`, `longitude`, `entrance_latitude`, `entrance_longitude`, `coordinate_verified`) và `tour_departures` (`meeting_latitude`, `meeting_longitude`, `meeting_coordinate_verified`), đồng bộ với script [02_ar_navigation_coordinates.sql](sql/02_ar_navigation_coordinates.sql).
2. Các cơ sở lưu trú trong DB giữ nguyên nguyên tắc trung thực dữ liệu (chỉ bật `coordinate_verified = true` khi có tọa độ thực, ví dụ tài khoản test partner `MyHome DiAn Hotel #66` tại Dĩ An; các cơ sở còn lại giữ `NULL` cho tới khi xác thực). Có thể cập nhật tọa độ thực qua:
   - Giao diện Web Admin (`http://localhost:8080/admin/accommodations`): nhấn nút **`📍 Tọa độ AR`**, bấm link mở Google Maps theo tên/địa chỉ cơ sở, chuột phải lấy tọa độ cổng đón thực tế, dán vào ô tách nhanh `lat, lng` và tích xác nhận.
   - Partner sở hữu cơ sở: `PATCH /api/v1/partner/accommodations/{id}/coordinates`
   - Admin REST API: `PATCH /api/v1/admin/accommodations/{id}/coordinates` (với `"verified": true`)
   - Hoặc cập nhật trường `meetingLatitude`/`meetingLongitude`/`meetingCoordinateVerified` qua `AdminTourApiController`.
3. **Walking Route Proxy chuẩn hóa (`NavigationApiController` + `OpenRouteServiceClient`):** `POST /api/v1/navigation/walking-route` đọc biến môi trường `OPENROUTESERVICE_API_KEY` (khai báo trong `travelmate/.env.local`), tích hợp cache TTL ngắn (`120s` theo lưới ~20m) và giới hạn tần suất (`35 req/phút` < mức `40 req/phút` của ORS), trả dữ liệu tọa độ `(latitude, longitude, elevationMeters)` và danh sách bước rẽ độc lập nhà cung cấp. Nếu chưa đặt key, endpoint sẽ trả HTTP `503` an toàn thay vì trả dữ liệu giả hay fallback sang API trả phí.
4. **Quy tắc trung thực dữ liệu:** Cơ sở nào có `coordinate_verified = true` mới cho phép bắt đầu dẫn đường AR; cơ sở chưa có tọa độ phải báo thiếu dữ liệu hoặc mời Partner/Admin cập nhật tọa độ thật.

---

## 4. Quyền & Cấu hình Android Manifest (Đã hoàn thành ở Giai đoạn 2)

`travelmate-android/app/src/main/AndroidManifest.xml` đã được cấu hình theo hướng **AR Optional** để không chặn người dùng sử dụng máy không hỗ trợ ARCore:
- Quyền đã khai báo: `android.permission.CAMERA`, `android.permission.ACCESS_FINE_LOCATION`, `android.permission.ACCESS_COARSE_LOCATION` (bên cạnh `INTERNET`).
- Tính năng không bắt buộc (`required="false"`): `android.hardware.camera`, `android.hardware.camera.ar`, `android.hardware.location.gps`.
- Trong `<application>`: `<meta-data android:name="com.google.ar.core" android:value="optional" />`.

---

## 5. Thiết bị Thật Kiểm thử via ADB

Kết quả kiểm tra ADB mới nhất ghi nhận thiết bị thật **`VCJRSCAAGI896X7T`** (`Xiaomi 2412DPC0AG`, Android `16`, SDK `36`) đang kết nối qua USB:
- Đã cài sẵn **`com.google.ar.core` (`1.58.263130293`)** cùng đầy đủ phần cứng camera sau, `accelerometer`, `gyroscope`, `compass` (từ kế) và `GPS`.
- Trước khi test kết nối APK thật từ điện thoại vào Backend cục bộ trên Windows, chạy:
  ```powershell
  adb reverse tcp:8080 tcp:8080
  ```
- Khi kiểm thử Geospatial/VPS ở Giai đoạn 6+, **phải thử ở ngoài trời** nơi có tín hiệu GPS và độ phủ dữ liệu Street View/VPS (tránh test Geospatial trong phòng kín vì VPS không định vị được và sẽ rơi về chế độ dự phòng).
