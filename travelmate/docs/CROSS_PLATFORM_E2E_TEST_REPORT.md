# CROSS_PLATFORM_E2E_TEST_REPORT.md — Báo cáo Kiểm thử E2E Đợt Cập nhật Customer Web (`2026-12-14`)

Cập nhật: 2026-12-14

## 1. Tổng hợp Kết quả Kiểm thử Tự động (Sau lần chỉnh sửa cuối cùng)

| Hệ thống | Lệnh thực thi | Kết quả xác minh thực tế |
| :--- | :--- | :--- |
| **Backend Spring Boot + Thymeleaf MVC (`travelmate`)** | `.\mvnw.cmd package` | **PASS: `Tests run: 379, Failures: 0, Errors: 0, Skipped: 0`** (`01:19 min`), đóng gói thành công `target/travelmate-0.0.1-SNAPSHOT.jar` (`189.53 MB`) |
| **React Customer SPA (`travelmate-web`)** | `npm run lint` & `npm run build` | **PASS**: `oxlint` `0` errors (`13` warnings có sẵn trên 26 files); `vite build` `✓ 54 modules transformed`, `✓ built in 384ms` |

- Các test mới và test được cập nhật trọng tâm trong `379/379`:
  - `CustomerWebTourSyncIntegrationTest` (`3` `@Test`): xác minh SSR `/tours`, lọc theo `departureLocation`, ẩn Tour `INACTIVE` / hết hạn / mã test tạm (`TOUR-SLOT*`), RBAC `/tour-booking` & `/trip-orders/{id}` (`403` cho khách khác), bảo vệ API quote/create `TripOrder` qua `MockMvc`.
  - `UserPortalFlowTemplateTest` (`17` test PASS): xác minh mẫu giao diện Portal Trang chủ & Điều hướng không hồi quy.
  - `TripOrderApiControllerTest`, `TourRoomSyncAndInventoryIntegrationTest`, `TourReviewServiceTest`, `TripOrderPaymentVoucherCancelTest`, `EcosystemRevenueAndSettlementTest`: chuẩn hóa bộ chọn lịch khởi hành theo `d.evaluateAvailability(tour, needed, LocalDateTime.now(TourDeparture.VIETNAM_ZONE)).bookable()` tránh sai lệch do mốc giờ cut-off `05:30` cùng ngày trên múi giờ Việt Nam (`2026-12-14`).

## 2. Kiểm thử Runtime & API Trực tiếp (`http://localhost:8080`)

- **Process**: Spring Boot v3.5.14 khởi chạy trực tiếp từ JAR vừa build (`target\travelmate-0.0.1-SNAPSHOT.jar`) bằng Java 21.0.7.
- **Java RMI Loopback**: `RmiServerLifecycleManager` ràng buộc thành công tại `rmi://127.0.0.1:1099/TravelMateRoomReservationService` (`objectPort=1098, loopbackRestricted=true`).
- **API Live Verification**: `GET http://127.0.0.1:8080/api/v1/tours` -> HTTP `200 OK`, trả về `4` Tour hợp lệ (`id=1` `DAY_TOUR` `2026-12-16`, `id=2` `MULTI_DAY_STAY` `2026-12-18`, `id=3` `MULTI_DAY_STAY` `2026-12-22`, `id=4` `COMBO_TOUR_STAY` `2026-12-19`), không có bất kỳ Tour test nào bị lộ.

## 3. Kiểm thử Trình duyệt Thực tế Chrome CDP & Soi Ảnh Responsive (21 PNGs)

Thực thi bằng Headless Chrome CDP (`user@travelmate.vn` đã xác thực phiên thực):

- **Lỗi Runtime / Mạng**: `consoleErrors: []`, `badResponses: []` (`0` lỗi console JS, `0` HTTP `>= 400`).
- **Kiểm tra Tràn ngang & Kích thước Viewport thực (`320, 390, 768, 1024, 1366, 1440, 1920`)**:
  - `/` (`home`): `scrollW === innerW` (`320=320`, `390=390`, `overflowX: false`), `hasTourTab: true`, `tabSwitched: true`, `hasFeaturedSection: true` (`featuredCount: 4`).
  - `/tours`: `scrollW === innerW` (`320=320`, `390=390`, `overflowX: false`), `cardCount: 4`, `leakedCodes: 0`, 6 chip lọc không trùng lặp.
  - `/tours/3` (`tour_detail`): `overflowX: false` across all 7 widths; gallery `410px` cân đối trên desktop `1366px` và xếp gọn trên `390px`.
  - `/tour-booking?tourId=3`: `overflowX: false` (`320=320`, `390=390`), `depCount: 2`, `segCount: 2`, quote Bước 1 & Bước 2 đồng bộ `10.855.000 đ` trên một dòng ở `Thanh toán hôm nay`.
  - `/my-bookings?tab=tours`: `overflowX: false` (`320=320`, `390=390`), chuyển đổi 2 tab **Lưu trú** và **Tour & Combo** tách bạch.
  - `/trip-orders/311`: `overflowX: false` ở `390=390` và `1366px`, snapshot hành trình & chặng hiển thị đầy đủ.
  - `/accommodations/1`: `overflowX: false` (`320=320`, `390=390`), mục **Tour & Combo gợi ý** (`#recommended-tours`) hiển thị đồng bộ.
- **Đánh giá trực quan từ subagent kiểm ảnh (21 PNG)**: **PASS** trên toàn bộ các hạng mục (header mobile gọn không zoom out `465px`, `ĐƠN ĐẶT CỦA TÔI` tách thoáng khỏi `VN / EN`, không còn khoảng trắng dư dưới gallery chi tiết Tour, nút & badge Bước 1 căn đều, chip lọc không trùng và không rớt gạch dọc trên mobile).

## 4. Trạng thái Thanh toán VNPay Sandbox Bên ngoài (`BLOCKED_EXTERNAL`)

- **Nội bộ hệ thống**: Toàn bộ luồng tạo URL thanh toán `HMAC-SHA512` (`GET /payment/vnpay/create/trip-order/{tripOrderId}`), kiểm tra chủ sở hữu đơn, xử lý callback `vnpayReturn` / `vnpayIpn`, idempotency `RspCode=02` và `REFUND_PENDING` cho giao dịch quá hạn đều đã xác minh **PASS** trong `PaymentControllerTest`, `VnpayServiceAndPaymentVerificationTest` và `TourStage5And7And8LifecycleIntegrationTest`.
- **Cổng VNPay Sandbox bên ngoài (`sandbox.vnpayment.vn`)**: **BLOCKED_EXTERNAL** — Terminal `VNPAY_TMN_CODE = JQ****O0` trả lỗi `"Website này chưa được phê duyệt"` (mã `71`) từ hệ thống bên ngoài của VNPAY khi chuyển hướng thực tế.
