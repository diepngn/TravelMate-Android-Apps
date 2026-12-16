# TOUR_E2E_TEST_REPORT.md — Báo cáo Kiểm thử & Nghiệm thu Toàn hệ thống

Cập nhật: 2026-12-09

## 1. Kết quả Kiểm thử Tự động Sau Lần Sửa Code Cuối Cùng

| Hệ thống / Bộ test | Lệnh thực thi | Kết quả quan sát thực tế |
| :--- | :--- | :--- |
| **Backend Spring Boot + MySQL (`travelmate`)** | `.\mvnw.cmd package` | **PASS: `361` tests run, `0` failures, `0` errors, `0` skipped** (thời gian `01:58 min` gồm cả test + build JAR). Bao gồm 3 test tích hợp mới trong `TourRoomSyncAndInventoryIntegrationTest`, 2 test trong `TourDepartureAvailabilityIntegrationTest`, `TourStage5And7And8LifecycleIntegrationTest` (`4`), `TourEcosystemStage1IntegrationTest` (`3`), `AdminTourWebControllerTest` (`2`), `RmiTripBookingConcurrencyIntegrationTest` (`1`), `RmiBookingConcurrencyIntegrationTest` (`1`), `ChatbotTourIntegrationTest` (`2`), `NavigationRouteServiceTest` (`7`), `PaymentServiceTest` (`6`), `SettlementService*` (`21`). |
| **Backend Packaging** | `.\mvnw.cmd package` | **BUILD SUCCESS**: `target/travelmate-0.0.1-SNAPSHOT.jar` (`198,611,427` bytes). |
| **Customer Android (`travelmate-android`) Unit Tests** | `.\gradlew.bat testDebugUnitTest` | **PASS: `61` tests across `18` test suites, `0` failures, `0` errors, `0` skipped** (gồm mới thêm `TourBookingSelectionPolicyTest`: `4/4` test Gson ánh xạ `LinkedRoomOptionDto`, phát hiện thiếu giá/tồn kho không giấu sau `0`, lọc phòng hết chỗ/xóa lựa chọn cũ, và chặn quote lệch/out-of-order; cùng `TourDepartureSelectionPolicyTest`: `3/3`, `ChatbotPulsePolicyTest`: `4/4`, `CustomerNavigationPolicyTest`: `3/3`, `TourTripOrderModelsTest`: `3/3`, toàn bộ module AR `arnav.*`). |
| **Customer Android APK Build** | `.\gradlew.bat assembleDebug` + `apksigner verify --print-certs` | **BUILD SUCCESS** (`app-debug.apk`: `22,229,428` bytes); Certificate SHA-1 xác nhận: `82483ac9a6d82dcf31914ddf7a595fb6ad7012a1` (khớp OAuth Client `82:48:3A:C9:A6:D8:2D:CF:31:91:4D:DF:7A:59:5F:B6:AD:70:12:A1`). |
| **Partner Android (`travelmate-partner`) APK Build** | `.\gradlew.bat assembleDebug` | **BUILD SUCCESS** (`app-debug.apk`: `18,247,689` bytes; bổ sung `PartnerRoomDto.totalQuantity` + hiển thị tổng quota thực tế trong `PropertyDetailScreen`). |

## 2. Kết quả Kiểm thử Tích hợp Trực tiếp Trên Máy Chủ & Thiết Bị Thật

1. **Khởi động Backend & RMI Loopback**:
   - Process Java 21 chạy daemon (`PID 18016`) với cổng HTTP `8080` và Java RMI Registry ràng buộc chặt `127.0.0.1:1099` / object port `1098` (`loopbackRestricted=true`), MySQL running tại cổng `3306` (`Asia/Ho_Chi_Minh`).
2. **Kiểm thử HTTP Live qua `127.0.0.1:8080` và Tailscale `100.64.214.6:8080` (sau bản sửa lỗi số suất & lịch khởi hành)**:
   - `GET /api/v1/tours` (sau khi dọn test tour tạm): HTTP 200 trả `4` Tour mở bán đồng bộ hoàn toàn (`TOUR-DL-1D-01`: `3` đợt / `34` suất, `TOUR-DL-3N2D`: `3` đợt / `60` suất, `TOUR-DLNT-4N3D`: `2` đợt / `40` suất, `TOUR-PQ-3N2D-COMBO`: `1` đợt / `18` suất).
   - `GET /api/v1/tours/1`: HTTP 200 trả đúng `3` lịch hợp lệ (`DEP-DL1D-20261210`, `DEP-DL1D-20261216`, `DEP-TOURDL1D01-20261217`), tự động loại lịch quá hạn `DEP-DL1D-20261207` (`2026-12-07`) khỏi lựa chọn của Customer trong khi `/admin/tours/1` vẫn giữ nguyên lịch sử `DEP-DL1D-20261207`.
   - `POST /api/v1/trip-orders/quote` qua Tailscale `100.64.214.6:8080`:
     - Quá hạn `DEP-DL1D-20261207` (`id=1`, còn 12 suất, đặt 1 khách): `bookable=false`, trả chính xác `"Lịch khởi hành DEP-DL1D-20261207 đã kết thúc (quá hạn ngày khởi hành 2026-12-07)."`.
     - Quá giờ nhận đặt `DEP-PQ3N2D-20261209` (`id=9`, `09/12/2026 09:00`): `bookable=false`, trả chính xác `"Đã hết thời hạn nhận đặt Tour cho lịch khởi hành DEP-PQ3N2D-20261209 (hạn nhận khách: 09/12/2026 09:00)."`.
     - `DEP-DL1D-20261216` (còn 2 suất): đặt `2` khách -> `bookable=true`; đặt `3` khách -> `bookable=false`, trả `"Lịch khởi hành DEP-DL1D-20261216 chỉ còn 2 suất, không đủ cho 3 khách."`.
     - `DEP-TOURDL1D01-20261217` (`650.000đ`, còn 16 suất) + `1` khách + `WELCOME50`: `FULL_PAYMENT` -> `bookable=true`, `totalAmount = 600,000đ`, `discountAmount = 50,000đ`; `DEPOSIT_30` -> `paidAmount = 195,000đ`, `bookable=true`.
   - Partner JWT (`partner@travelmate.vn`): `GET /api/v1/partner/linked-tours` -> `7` bản ghi (`openDeparturesCount` đồng bộ theo lịch còn mở bán).
   - Admin Web MVC (`/admin/tours/1`, `/admin/tours`, `/admin/trip-orders`, `/admin/tour-reviews`, `/admin/revenue`): đều trả **HTTP 200** và giữ nguyên đầy đủ lịch sử `DEP-DL1D-20261207`.
3. **Cài đặt & Kiểm thử Trực tiếp Trên Thiết bị Thật (`POCO X7 Pro` — `VCJRSCAAGI896X7T`)**:
   - Đã cài đè thành công APK debug mới nhất (`app-debug.apk`, `22,229,428` bytes, `Performing Streamed Install: Success`, `adb reverse tcp:8080 tcp:8080`, `PID 20288`, `0` crash trong `logcat`), đồng thời `tailscale status` ghi nhận PC `100.64.214.6` và `poco-x7-pro` `100.102.145.39` đang sẵn sàng.
   - Kiểm thử thao tác trực tiếp trên màn hình POCO X7 Pro (`Tour -> TOUR-DL-1D-01 -> Đặt Tour ngay -> Đặt Tour & Lưu trú`):
     - Danh sách Tour hiển thị đồng bộ `Khởi hành gần: 2026-12-10 | Còn 34 chỗ (3 đợt)`.
     - Màn chi tiết và đặt Tour chỉ cho chọn `3` lịch hợp lệ (`2026-12-10` 16 suất, `2026-12-16` 2 suất, `2026-12-17` 16 suất), hoàn toàn không còn lịch quá hạn `2026-12-07`.
     - Chọn lịch `2026-12-17`, giảm `Người lớn` xuống `1` (`0` trẻ em, `0` chặng lưu trú) và chọn voucher `WELCOME50`: màn hình hiển thị chính xác `Vé Tour (1 NL, 0 TE): 650.000 VND`, `Giảm voucher (WELCOME50): -50.000 VND`, `Tổng hóa đơn: 600.000 VND`, nút **Xác nhận & Thanh toán** đạt trạng thái **`enabled=true`**.
   - Các phiên kiểm tra trước đó (cài APK khung tròn HUTECH Chatbot + Pulse Ripple `PID 28692`, và kiểm thử điều hướng 5 tab `PID 8908`) đều chạy ổn định `0` crash trên thiết bị thật.

## 3. Phân biệt Kết quả VNPay, Đổi mật khẩu & Kiểm thử Thủ công Còn Lại

- **Thanh toán VNPay trong báo cáo này**: toàn bộ xác minh callback `/payment/vnpay-ipn` và `/payment/vnpay-return` (chữ ký `HMAC-SHA512` hợp lệ/sai, sai số tiền, replay callback `RspCode=02`, callback trễ sau `expireAt` chuyển `REFUND_PENDING`) được kiểm chứng bằng **simulated signed VNPay callbacks** ở cấp `MockMvc` trong `TourStage5And7And8LifecycleIntegrationTest` nhằm giữ nguyên chính sách bảo mật (không mở port Router, không tắt Firewall). Chưa thực hiện callback trực tiếp từ máy chủ VNPay Sandbox công khai vào IP Tailscale nội bộ.
- **Đổi mật khẩu trong Tài khoản**: Backend hiện chỉ có `POST /api/v1/auth/forgot-password` và `PUT /api/v1/profile`, chưa có endpoint đổi mật khẩu trực tiếp cho phiên đã đăng nhập nên `ProfileScreen` giữ nguyên đúng các chức năng hiện có.
- **Tương tác giao diện đầu-cuối bằng tay trên màn hình cảm ứng**: đã xác minh cài đặt thành công APK mới lên POCO X7 Pro (`VCJRSCAAGI896X7T`), khởi động lại Backend (`PID 18288`, HTTP `:8080`, RMI `127.0.0.1:1099`/`1098`) và xác minh JSON/E2E live trên cả `127.0.0.1:8080` lẫn Tailscale `100.64.214.6:8080`; riêng thao tác mở khóa màn hình PIN/vân tay của POCO X7 Pro để chạm kiểm tra giao diện màn `Đặt Tour & Lưu trú` và `Quản lý phòng` trực tiếp trên màn hình cảm ứng cần bạn tự mở khóa và kiểm tra trực tiếp trên máy.

## 4. Kết quả Sửa lỗi Giá phòng & Tồn kho Tour/Lưu trú (`2026-12-09`)

- **Nguyên nhân gốc đã xác định**:
  1. **Lệch tên trường DTO trên Android (`ApiModels.kt` — `LinkedRoomOptionDto`)**: Backend `TourLinkDtos.LinkedRoomOptionDto` trả về `effectiveNightlyPrice`, `availableQuantity`, `imageUrl`, `availableForBooking`, `defaultForTour`; nhưng DTO Kotlin cũ khai báo `effectivePricePerNight = 0.0`, `availableRooms = 0`, `thumbnailUrl = null` thiếu `@SerializedName`, khiến Gson rơi về giá trị mặc định `0` dù API báo giá `POST /api/v1/trip-orders/quote` vẫn tính đủ `6.015.000 VNĐ` (`4.780.000` Tour 2 NL `DEP-DL3N2D-20261218` + `1.235.000` LATA-STD `617.500 × 2 đêm`) và trả `bookable=true`.
  2. **Tồn kho âm trong DB làm ẩn phòng ở API `Lưu trú` & hiển thị âm ở `Partner`**: Do `BookingService` và `TripBookingService` trừ `rooms.available_quantity` theo từng booking không trùng ngày (`LATA-STD=-1, LATA-DLX=-3, LATA-FAM=-1, LATA-SUI=-1`), `AccommodationApiController.detail` lại gọi `getAvailableRooms()` lọc `available_quantity > 0` nên trả `rooms: []` ở mục `Lưu trú`; `PartnerRoomDto` chỉ trả `availableQuantity` âm thay vì tổng quota thực tế (`totalRooms = availableQuantity + sumAllActive = 7, 5, 4, 1`), và `AccommodationService.updateRoomByPartner` cần cập nhật theo công thức `availableQuantity = newQuota - sumAllActive`.
  3. **`TourBookingScreen.kt` chưa lọc/vô hiệu hóa phòng hết chỗ và chưa chống race/stale quote**: UI tự động chọn `firstRoom` bất kể tồn kho `0`, cho tăng vượt quá phòng trống, và chưa gắn chữ ký lựa chọn (`acceptedQuoteSignature`) + bộ đếm tuần tự cho async quote.
  4. **`stayIncludedInTourPrice = true` trong `TripBookingService.captureRoomSegmentFinancialSnapshot`**: trước đó ghi đè `commissionBaseAmount`, `commissionAmountSnapshot`, `partnerPayoutSnapshot` về `0`; đã sửa để giữ khoản thu thêm từ khách = `0đ` đồng thời tính và lưu đúng giá trị hợp đồng & payout cho Partner (`SettlementService` + `RevenueService` không tính trùng doanh thu hệ sinh thái).
- **Xác minh thực tế sau sửa (Live Backend `PID 18288` & POCO X7 Pro)**:
  - `GET /api/v1/accommodations/1?checkIn=2026-12-18&checkOut=2026-12-20` = `GET /api/v1/tours/2/linked-accommodations?departureId=5` = `GET /api/v1/partner/availability?checkIn=2026-12-18&checkOut=2026-12-20`: khớp tuyệt đối **4 phòng LATA** (`LATA-STD`: `650.000đ` / `617.500đ` combo / còn `7`; `LATA-DLX`: `850.000đ` / `807.500đ` / còn `5`; `LATA-FAM`: `1.200.000đ` / `1.140.000đ` / còn `4`; `LATA-SUI`: `1.800.000đ` / `1.710.000đ` / còn `1`).
  - Live `TripOrder` E2E trên DB thật (`FULL_PAYMENT` `6.015.000 VNĐ`): giữ chỗ đồng bộ khiến cả `Lưu trú` và `Đặt Tour` giảm đồng thời `7 → 6`, Admin thấy đơn ngay lập tức, hủy đơn phục hồi sạch `6 → 7`; `DEPOSIT_30` trả chính xác `paidAmount=1.804.500 VNĐ` / `remainingAmount=4.210.500 VNĐ`.
  - Đã rà soát đầy đủ cả **4 Tour demo** (`TOUR-DL-1D-01`, `TOUR-DL-3N2D`, `TOUR-DLNT-4N3D`, `TOUR-PQ-3N2D-COMBO`) qua `/api/v1/tours/{id}/linked-accommodations`, toàn bộ giá & tồn phòng đều đồng bộ chính xác (`sell=True`).

## 5. Nghiệm thu Giai đoạn 11 — Customer Web Tour & Cross-Platform Ecosystem (`2026-12-14`)

- **Backend & Thymeleaf MVC (`travelmate`)**: `.\mvnw.cmd package` -> **PASS: `379` tests run, `0` failures, `0` errors, `0` skipped** (`01:19 min`), đóng gói thành công `target/travelmate-0.0.1-SNAPSHOT.jar` (`189.53 MB`). Bao gồm `CustomerWebTourSyncIntegrationTest` (`3` `@Test`), `UserPortalFlowTemplateTest` (`17`), cập nhật kiểm tra `bookable` theo múi giờ VN `2026-12-14` ở `TripOrderApiControllerTest`, `TourRoomSyncAndInventoryIntegrationTest`, `TourReviewServiceTest`, `TripOrderPaymentVoucherCancelTest`, `EcosystemRevenueAndSettlementTest`, cùng toàn bộ test RMI Loopback, Voucher, Payment & Chatbot.
- **Secondary React SPA (`travelmate-web`)**: `npm run lint` (`0` errors, `13` pre-existing warnings) và `npm run build` (`vite build`: `✓ 54 modules transformed`, `✓ built in 384ms`).
- **Live Server & API Verification (`http://localhost:8080`)**: Spring Boot JAR đang chạy với Java RMI Loopback `rmi://127.0.0.1:1099/TravelMateRoomReservationService` (`objectPort=1098, loopbackRestricted=true`). `GET /api/v1/tours` trả về đúng `4` Tour công khai sạch (không lộ Tour `INACTIVE`, hết hạn hay prefix test).
- **Live Headless Chrome CDP QA & Audit 21 PNGs**:
  - Đã đăng nhập phiên `user@travelmate.vn` trên Chrome CDP và kiểm tra qua 7 viewport (`1920`, `1440`, `1366`, `1024`, `768`, `390`, `320`): `overflowX=false` (`320=320px`, `390=390px` ở toàn bộ 7 tuyến `/`, `/tours`, `/tours/3`, `/tour-booking?tourId=3`, `/my-bookings?tab=tours`, `/accommodations/1`, `/trip-orders/311`), `consoleErrors: []`, `badResponses: []`.
  - Xác nhận tương tác trực tiếp: chuyển tab tìm kiếm Tour tại Trang chủ (`tabSwitched: true`), `4` Tour nổi bật tại Trang chủ, `6` chip lọc không trùng lặp tại `/tours`, báo giá Bước 1–2 `10.855.000 đ` khớp server, đồng bộ thẻ đơn `TripOrderDetail`.
- **VNPay Sandbox External Status**: `BLOCKED_EXTERNAL` tại cổng bên ngoài `sandbox.vnpayment.vn` (Terminal `VNPAY_TMN_CODE = JQ****O0` trả lỗi `"Website này chưa được phê duyệt"`, mã `71` khi kiểm thử thực tế từ bên ngoài). Chữ ký URL `HMAC-SHA512`, `GET /payment/vnpay/create/trip-order/{tripOrderId}`, `vnpayReturn`, `vnpayIpn`, idempotency `RspCode=02` và `REFUND_PENDING` tại Backend đều đã **PASS** trong kiểm thử tự động.
