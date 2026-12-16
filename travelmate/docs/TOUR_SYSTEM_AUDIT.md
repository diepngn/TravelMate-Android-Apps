# KIỂM KÊ TOÀN BỘ HỆ THỐNG TOUR DU LỊCH TRAVELMATE (GIAI ĐOẠN 0)

> **Thời điểm kiểm kê:** `2026-12-09`
> **Phạm vi:** Backend Spring Boot (`travelmate`), MySQL (`travelmate_db`), Admin Web Thymeleaf, Customer React Web (`travelmate-web`), Customer Android App (`travelmate-android`), Partner Android App (`travelmate-partner`), Java RMI, VNPay, AI Chatbot, AR Navigation.

---

## 1. Thống kê Thành phần Hiện tại

| Tầng hệ thống | Số lượng / Hiện trạng kiểm kê thực tế | Chi tiết chính |
|---|---|---|
| **MySQL `travelmate_db`** | `30` bảng dữ liệu thực | Đã có bảng `tours` (`4`), `tour_departures` (`10`), `tour_itinerary_days` (`11`), `tour_stay_segments` (`4`), `tour_accommodation_links` (`14`), `trip_orders` (`1`), `tour_bookings` (`1`), `tour_passengers` (`1`), `tour_reviews` (`1`), `bookings` (`115`), `payments` (`104`), `vouchers` (`24`), `partner_settlements` (`13`), `partner_wallets` (`8`), `admin_action_logs` (`129`). Chưa có bảng `tour_categories`, chưa có bảng nối đa điểm đến `tour_destinations`, và chưa có cột snapshot lịch trình/chính sách trên `tour_bookings`/`trip_orders`. |
| **Backend Entities & Enums** | `29` entities, `24` enums | Đã có `Tour`, `TourItineraryDay`, `TourDeparture`, `TourStaySegment`, `TourAccommodationLink`, `TripOrder`, `TourBooking`, `TourPassenger`, `TourReview`, `Booking`, `Payment`, `Voucher`, `PartnerSettlement`, `AdminActionLog`. Thiếu `TourCategory`, trường `stayIncludedInTourPrice` trên `TourStaySegment`, liên kết nhiều `TravelDestination` trên `Tour`, và các cột snapshot bất biến. |
| **Backend Repositories & Services** | `29` repositories, `30` services/routing | Đã có `TourService`, `TourLinkService`, `TripBookingService`, `TourReviewService`, `PaymentService`, `BookingService`, `AvailabilityService`, `RevenueService`, `SettlementService`, `VoucherService`, `ChatbotService`, `NotificationService`, `NavigationRouteService`. |
| **Java RMI** | `21` file trong `com.travelmate.rmi` | `RmiServerLifecycleManager` (`127.0.0.1:1099`, object port `1098`, `LoopbackRmiServerSocketFactory`), `RoomReservationRmiServiceImpl` có `acquireReservation` và `acquireCompositeReservation` (`DEPARTURE` trước -> `ROOM` ID tăng dần -> TTL & rollback). |
| **Backend REST Controllers** | `17` API controllers | Đã có `TourApiController` (`/api/v1/tours/**`), `TripOrderApiController` (`/api/v1/trip-orders/**`), `AdminTourApiController` (`/api/v1/admin/tours/**`), `PartnerApiController` (`/api/v1/partner/bookings?source=...`, `/linked-tours`), `BookingApiController` (`/bookings/{id}/suggested-day-tours`), `AccommodationApiController` (`/{id}/recommended-tours`). |
| **Admin Web (Thymeleaf)** | `16` file trong `templates/admin/` + `AdminPageController` (`1110` dòng) | **Chưa có bất kỳ trang Admin Web nào cho Tour**: không có `/admin/tours`, `/admin/trip-orders`, `/admin/tour-reviews`, sidebar `admin-sidebar.html` chưa có mục Tour; `admin/vouchers.html` chưa chọn `VoucherTargetType`; `admin/revenue.html` chưa tách doanh thu Tour/Combo (`EcosystemRevenueSummaryDto`); `admin/bookings.html` chưa lọc/hiển thị nhãn `TOUR`/`COMBO`. |
| **Customer Android App (`travelmate-android`)** | `43` file Kotlin chính, `13` file unit test (`44/44` PASS) | **`0` API & DTO cho Tour / TripOrder** trong `TravelMateApi.kt` & `ApiModels.kt`. Chưa có luồng Tìm Tour → Chi tiết → Lịch trình → Chọn lịch khởi hành → Số khách → Chọn cơ sở lưu trú từng chặng → Báo giá → Voucher → TripOrder → VNPay → Lịch sử/Hủy/Đánh giá. AR Navigation đã có `RouteRibbonRenderer` + hỗ trợ `TOUR_MEETING_POINT` qua `NavigationApiController`, nhưng chưa lấy điểm đến từ `TripOrder` sắp tới của khách. |
| **Partner Android App (`travelmate-partner`)** | `14` file Kotlin | `PartnerBookingDto` trong `PartnerModels.kt` thiếu các trường Tour/TripOrder (`bookingSourceLabel`, `tripOrderId`, `tripCode`, `tourStaySegmentId`, `tourStaySegmentTitle`, thông tin Tour/khởi hành); `PartnerApi.kt` chưa gọi `GET /api/v1/partner/linked-tours`; `PartnerBookingsScreen.kt` chưa có filter `Tour/Combo`, chưa hiển thị badge đơn phòng thuộc Tour hay cảnh báo không thu lại tiền phòng khi đã thanh toán trọn gói qua `TripOrder`. |
| **Customer React Web (`travelmate-web`)** | `46` file trong `src/`, `13` routes | Giao diện khách hàng Web chỉ hỗ trợ phòng/cẩm nang (`/travel` chỉ là bài viết), **0** route/API cho `/tours` hay `/trip-orders`. |
| **Git Repositories** | `TravelMate_DACN` (`main` @ `77aa386`), `TravelMate-Android-Apps` (`main` @ `6ab1726`) | Cả 2 repo đã đồng bộ sạch với `origin/main` trước khi bắt đầu nâng cấp hệ sinh thái Tour đa nền tảng. |

---

## 2. Phân loại Trạng thái Các Chức năng Theo 5 Nhóm

### Nhóm 1: Đã triển khai và kiểm thử End-to-End
- Đặt phòng đơn lẻ (`Accommodation` -> `Room` -> `AvailabilityService` -> Java RMI `acquireReservation` -> `Booking` -> VNPay -> Partner Check-in/Check-out -> `PartnerSettlement` -> `PartnerWallet`).
- AR Navigation Customer App (`com.travelmate.arnav.*` + OpenRouteService Proxy + `RouteRibbonRenderer` + Tailscale/Firewall + Loopback RMI).

### Nhóm 2: Đã triển khai Backend nhưng CHƯA tích hợp Mobile hoặc Admin Web
- Toàn bộ API tìm kiếm/chi tiết Tour (`GET /api/v1/tours/**`), liên kết chặng nghỉ (`GET /api/v1/tours/{id}/linked-accommodations`, `GET /api/v1/accommodations/{id}/recommended-tours`, `GET /api/v1/bookings/{id}/suggested-day-tours`).
- Luồng đặt đơn tổng hợp `TripOrder` (`/api/v1/trip-orders/quote`, `/api/v1/trip-orders`, `/cancel`, `/vnpay-url`, `/review`).
- API quản trị Tour (`AdminTourApiController`: CRUD Tour, Departure, Stay Segments, Linked Accommodations, Revenue Summary) chưa có giao diện Admin Web.
- API Partner cho Tour (`GET /api/v1/partner/bookings?source=TOUR|COMBO`, `GET /api/v1/partner/linked-tours`) chưa được nối vào `travelmate-partner`.

### Nhóm 3: Đã có mã nguồn nhưng CHƯA kiểm thử ổn định / phụ thuộc thời gian
- 4 bài test integration Tour/TripOrder/Chatbot (`TourApiControllerTest`, `TripOrderApiControllerTest`, `TripOrderPaymentVoucherCancelTest`, `ChatbotTourIntegrationTest`) chạy trên MySQL dev `travelmate_db` bị lỗi ngày `2026-12-09` do `TourDataInitializer` chỉ seed 1 lần ngày `2026-12-04` khiến các lịch khởi hành mẫu cũ đi qua ngày hiện tại hoặc nhỏ hơn `freeCancelHoursBefore`.
- `UserPortalFlowTemplateTest#hotelDetailGalleryUsesUploadedRoomImagesBeforeFallback` bị lỗi assertion `\n` vs `\r\n` trên Windows CRLF.
- VNPay IPN thật trên đường truyền ngoài Tailscale chưa thể nhận server-to-server callback công khai nếu không có public tunnel (giữ nguyên nguyên tắc không tắt Firewall/mở port Router, dùng test có kiểm soát + Return/IPN ký chữ ký hợp lệ).

### Nhóm 4: Có lỗi logic hoặc thiếu nghiệp vụ phát hiện khi kiểm kê
1. **Thiếu Snapshot bất biến trên đơn đã đặt (`TourBooking` / `TripOrder` / component `Booking`):** Sửa tên Tour, lịch trình, điểm đón, chính sách hủy (`freeCancelHoursBefore`) trên `Tour` có thể làm sai lịch sử đơn cũ và tính sai phí hủy trong `TripBookingService.cancelTripOrder()`.
2. **`TourLinkService.replaceStaySegments()` lỗi FK khi Tour đã có Booking:** Gọi `deleteAllInBatch(existingSegments)` sẽ crash `ConstraintViolationException` nếu có `Booking.tour_stay_segment_id` trỏ tới chặng cũ.
3. **Thiếu cờ "Phòng đã bao gồm trong giá Tour" (`stayIncludedInTourPrice`):** Chưa phân biệt giữa Tour bao gồm phòng sẵn trong giá vé (chỉ giữ tồn kho & tạo đơn cho Partner, giá cộng thêm cho khách = `0đ`) và Tour/Combo cộng thêm giá phòng.
4. **Thiếu luồng Admin Hủy lịch khởi hành (`cancelDeparture`) & Hủy cứng guard:** Chưa có thao tác hủy 1 lịch khởi hành đang có khách kèm hoàn tiền/hủy đồng bộ `TripOrder` và chưa chặn xóa cứng Tour đã phát sinh giao dịch.
5. **Thiếu endpoint Voucher riêng cho Tour/Combo (`GET /api/v1/trip-orders/vouchers`)** để Customer App tải kho voucher hợp lệ (`TOUR_ONLY`, `COMBO_ONLY`, `TOUR_AND_COMBO`, `ALL`) và xem trước mức giảm.
6. **Đồng bộ `TripOrder` khi Partner Check-in/Check-out/Hủy giữ & Khóa phòng ảnh hưởng Tour:** Partner chưa bị chặn hiểu nhầm thu tiền phòng 2 lần trên giao diện Mobile/Web; chưa có đồng bộ tự động `TripOrder -> COMPLETED` khi toàn bộ chặng lưu trú (nếu có) hoàn tất qua ngày về hoặc cảnh báo Admin khi Partner báo `cancelHold` / tắt bán phòng có đơn Tour sắp tới.
7. **Lệch cấu hình thời hạn giữ chỗ (`BookingService`: `vnpay.expire-minutes=15` vs `TripBookingService`: `travelmate.vnpay.expire-minutes=3`).**

### Nhóm 5: Chưa triển khai
- **Quản trị Web Admin Tour hoàn chỉnh** (`/admin/tours`, `/admin/trip-orders`, `/admin/tour-reviews`, cập nhật `admin/bookings`, `admin/vouchers`, `admin/revenue`, `admin/dashboard`, `admin-sidebar`).
- **Trải nghiệm đặt Tour trọn vẹn trên Customer Android App** (Danh sách & lọc Tour, Chi tiết Tour + Lịch trình + Đánh giá + AR điểm hẹn, Đặt Tour không kèm phòng / kèm 1 chặng / kèm nhiều chặng đa đối tác, Báo giá + Voucher + VNPay, Màn hình Theo dõi `TripOrder` + Đơn thành phần + Hủy + Đánh giá + Gợi ý Tour trong ngày theo Booking sẵn có).
- **Quản trị đơn phòng Tour trên Partner Android App** (Nhãn nguồn Tour/Combo, Thông tin Tour/Chặng/Ngày khởi hành, Trạng thái thanh toán rõ ràng tránh thu tiền lặp, Xem danh sách Tour đang liên kết).
- **Script migration SQL đầy đủ cho module Tour (`03_tour_ecosystem_schema_and_snapshots.sql`)** kèm bộ 10 tài liệu kiến trúc & nghiệm thu E2E.
