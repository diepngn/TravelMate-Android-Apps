# TOUR_SYSTEM_ARCHITECTURE.md — Kiến trúc Hệ sinh thái Tour Du lịch TravelMate

Cập nhật: 2026-12-14

## 1. Tổng quan đa nền tảng

TravelMate vận hành một nguồn chân lý nghiệp vụ duy nhất (Single Source of Truth) tại **Backend Spring Boot + MySQL 8**, đồng bộ cho **4 kênh ứng dụng** (2 kênh Khách hàng + 1 kênh Đối tác + 1 kênh Quản trị):

1. **Admin Web (`src/main/resources/templates/admin/**`, `AdminPageController`, `AdminTourApiController`)**:
   - Trung tâm quản trị Danh mục Tour (`TourCategory`), thông tin Tour đa điểm đến, lịch trình từng ngày (`TourItineraryDay`), chặng lưu trú (`TourStaySegment`), cơ sở liên kết (`TourAccommodationLink`), lịch khởi hành (`TourDeparture`) kèm tọa độ AR (`meetingLatitude`, `meetingLongitude`, `meetingCoordinateVerified`), đơn tổng (`TripOrder`), hoàn tiền/hủy chuyến, voucher, đánh giá và báo cáo doanh thu tách 3 luồng.
2. **Customer Web (`http://localhost:8080` Thymeleaf MVC chính thức & `travelmate-web` React SPA đồng bộ)**:
   - **Thymeleaf MVC (`TourPageController`, `HomePageController`, `AccommodationPageController`, `BookingPageController`, `PaymentController`)**: Điều hướng `Tour du lịch` (`/tours`) và `Đơn đặt của tôi` (`/my-bookings?tab=tours`), tìm kiếm Tour ngay tại Trang chủ (`index.html`), lọc danh mục/loại hình/điểm khởi hành (`tours.html`), chi tiết lịch trình & lưu trú (`tour-detail.html`), quy trình đặt 3 bước dùng chung `POST /api/v1/trip-orders/quote` & `POST /api/v1/trip-orders` (`tour-booking.html` + `tour-booking.js`), thanh toán `GET /payment/vnpay/create/trip-order/{tripOrderId}` + trang kết quả (`payment-result.html`), chi tiết đơn tổng & hủy/đánh giá (`trip-order-detail.html`), gợi ý Tour trên chi tiết khách sạn (`hotel-detail.html#recommended-tours`), trang Cẩm nang (`travel.html`), và ghép Tour trong ngày từ đơn lưu trú (`mybooking.html`).
   - **React SPA (`travelmate-web`)**: Đồng bộ routes `/tours`, `/tours/:id`, `/tour-booking`, `/trip-orders/:id`, `MyBookingsPage` 2 tab, `HomePage` tìm kiếm Tour & nổi bật, `AccommodationDetailPage` Tour gợi ý trên cùng `tours-web.css`.
3. **Customer Android App (`travelmate-android`, Jetpack Compose + Retrofit)**:
   - Duyệt/lọc Tour (`ToursScreen`), xem chi tiết đa chặng + AR điểm hẹn (`TourDetailScreen`), báo giá/chọn phòng từng chặng/voucher/idempotency & tạo `TripOrder` (`TourBookingScreen`), theo dõi đơn tổng/chặng/thanh toán VNPAY/hủy/đánh giá (`TripOrderDetailScreen`, `MyBookingsScreen`), gợi ý ghép Tour trong ngày từ phòng đã đặt, Chatbot AI tra DB thực (`CommonComponents.kt`) và Dẫn đường AR Route Ribbon (`ArNavigationOverlay`, `TravelMateDestinationAdapter`).
4. **Partner Android App (`travelmate-partner`, Jetpack Compose + Retrofit)**:
   - Lọc và nhận diện đơn phòng thuộc Tour (`PartnerBookingsScreen` tab **Từ Tour**, badge Tour/TripOrder), xem thông tin chuyến đi/chặng, bảo vệ không thu trùng 70% tại quầy đối với đơn đã bao gồm trong giá Tour hoặc đã thanh toán gộp qua TripOrder, xác nhận giữ chỗ / check-in / check-out / report no-show (tự động đồng bộ hoàn thành `TripOrder`), khóa tự ý hủy đơn tổng từ Partner UI, xem danh sách Tour liên kết cơ sở (`PropertiesScreen` tab **Tour**).

```
┌────────────────────┐      REST + JWT       ┌────────────────────────────────────┐
│  Customer Android  │ ────────────────────▶ │       Spring Boot REST & Web       │
└────────────────────┘                       │  TourService / TourLinkService     │
┌────────────────────┐  SSR + Session / REST │  TripBookingService / PaymentSvc   │
│ Customer Web (:8080│ ────────────────────▶ │  RevenueService / SettlementSvc    │
│ & React :5173)     │                       │  GlobalModelAdvice & SecurityCfg   │
└────────────────────┘                       └──────────────┬──────────────┬──────┘
┌────────────────────┐      REST + JWT                      │              │ Localhost Loopback
│  Partner Android   │ ──────────────────────────▶          │ JPA/Lock     │ RMI (127.0.0.1:1099/1098)
└────────────────────┘                                      ▼              ▼
┌────────────────────┐      Session/MVC               ┌───────────┐  ┌──────────────────┐
│   Admin Web MVC    │ ──────────────────────────▶    │  MySQL 8  │  │ RoomReservation  │
└────────────────────┘                                └───────────┘  │   RMI Service    │
                                                                     └──────────────────┘
```

- **Lớp kiểm soát hiển thị Customer (`TourService.isCustomerVisibleTour` & `TourLinkService`)**: Chỉ công khai các Tour `ACTIVE`, loại bỏ mọi mã test tự động (`^TOUR-(SLOT|EXP|ADMCAN|LC-)\d+.*`) và bắt buộc có ít nhất 1 lịch khởi hành tương lai hợp lệ (`isCustomerVisibleDeparture`). `SecurityConfig` mở công khai `/tours`, `/tours/**` và bảo vệ `/tour-booking`, `/tour-booking/**`, `/trip-orders`, `/trip-orders/**` với `ROLE_USER`.

## 2. Ranh giới Transaction & Java RMI Loopback

- **Cấu hình RMI bảo vệ**: Embedded Java RMI Registry & Serialization Coordinator ràng buộc trên `127.0.0.1:1099` và object port `1098` (`loopbackRestricted=true`), không mở cổng ra mạng ngoài (`Tailscale` hoặc LAN).
- **Ranh giới giao dịch thực tế**:
  - `TripBookingService.createTripOrder(...)` chạy trong `@Transactional` Spring kết hợp **Pessimistic Lock (`findByIdForUpdate`)** trên `TourDeparture` và từng `Room` theo thứ tự chuẩn hóa tránh deadlock, đồng thời phối hợp qua `RmiBookingClient` tới `RoomReservationRmiService` (`checkAvailability` / giữ chỗ đồng thời).
  - Trong trường hợp một chặng lưu trú thất bại (hết phòng hoặc quá tải sức chứa), exception ném ra làm Spring `@Transactional` **rollback toàn bộ** (kể cả `TripOrder`, `TourBooking`, `Booking`, `Payment`, và các cập nhật DB), không để lại đơn mồ côi giữ chỗ ảo.
  - Idempotency key (`trip_orders.idempotency_key` unique per user) ngăn tạo đơn trùng lặp khi khách bấm đặt nhiều lần hoặc mất mạng rồi gửi lại request.

## 3. Tách bạch Doanh thu 3 luồng & Chống ghi nhận trùng

- `RevenueService.calculateEcosystemRevenueSummary()` phân tách rõ 3 luồng thu:
  1. `standaloneRoomGross`: Đặt phòng lưu trú lẻ truyền thống.
  2. `tourStayGross`: Phần tiền phòng phát sinh từ `Booking` thuộc `TripOrder` (nơi `stayIncludedInTourPrice = false`). Các phòng `stayIncludedInTourPrice = true` ghi nhận `0đ` tiền phòng riêng và `0đ` hoa hồng/payout riêng để tránh thu trùng hoặc tính doanh thu 2 lần.
  3. `tourTicketGross` / `tourNetRevenue`: Doanh thu dịch vụ Tour = `tripOrder.paidAmount - sum(componentStayPaid)`, bảo đảm tổng doanh thu toàn hệ sinh thái bằng đúng số tiền thực thu từ khách hàng.
