# CROSS_PLATFORM_SYNC_REPORT.md — Báo cáo Đồng bộ Hệ sinh thái Đa nền tảng TravelMate

Cập nhật: 2026-12-14

## 1. Ma trận Đồng bộ 1 Backend – 1 MySQL – 4 Kênh Ứng dụng

| Luồng nghiệp vụ | Customer Web (`:8080` & `:5173`) | Customer Android (`travelmate-android`) | Partner Android (`travelmate-partner`) | Admin Web (`/admin/**`) | Backend & Concurrency Source of Truth |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Danh mục & Hiển thị Tour** | `/`, `/tours`, `/accommodations/{id}` | `ToursScreen`, `HomeScreen` | Tab **Tour liên kết** (`PropertiesScreen`) | `/admin/tours`, `tour-detail` | `TourService.isCustomerVisibleTour` (`ACTIVE`, có lịch hợp lệ, ẩn `^TOUR-(SLOT\|EXP\|ADMCAN\|LC-)\d+.*`) |
| **Tìm kiếm & Lọc** | `keyword`, `tourType`, `categoryCode`, `departureLocation`, `departureDate`, `guests`, `maxPrice`, `sortBy` | Bộ lọc `ToursScreen` + `rememberSaveable` | `GET /api/v1/partner/linked-tours` | Lọc quản trị Tour & lịch khởi hành | `GET /api/v1/tours`, `GET /api/v1/tours/categories`, `TourService` |
| **Tồn kho phòng dùng chung** | Bước 2 `/tour-booking` đọc `/api/v1/tours/{id}/linked-accommodations` | `TourBookingScreen` đọc cùng endpoint | Tab phòng & lịch trống (`PartnerRoomDto`) | Quản lý phòng & chặng lưu trú | `rooms.available_quantity` + Pessimistic Lock (`findByIdForUpdate`) + Java RMI Loopback (`127.0.0.1:1099`/`1098`) |
| **Lưu trú gộp trong giá Tour** | Hiển thị `0 đ (Gồm trong Tour)` trên Bước 2 & `trip-order-detail` | Hiển thị gộp trong giá Tour | Cờ `stayIncludedInTourPrice`, `paidInTripOrder` chặn thu trùng 70% tại quầy | Xem & đối soát snapshot | `TripBookingService.captureRoomSegmentFinancialSnapshot`, `RevenueService` tách 3 luồng thu |
| **Quản lý Đơn & Check-out** | `/my-bookings?tab=tours` (tách khỏi đơn lưu trú lẻ `tripOrder == null`), `/trip-orders/{id}` | `MyBookingsScreen`, `TripOrderDetailScreen` | Tab **Từ Tour**, xác nhận / check-in / check-out đồng bộ `TripOrder.COMPLETED` | `/admin/trip-orders`, hủy lịch hoàn 100% | `TripBookingService`, `BookingService`, `BookingExpiryScheduler` |
| **Thanh toán VNPAY** | `/payment/vnpay/create/trip-order/{id}`, `/payment/vnpay-return`, `payment-result.html` | VNPAY Intent + `travelmate://payment-result` | Hiển thị trạng thái thanh toán đồng bộ | Theo dõi `PaymentStatus` & `mark-refunded` | `VnpayService` (`HMAC-SHA512`), `PaymentService.confirmUnifiedTripOrderPayment`, `RspCode=02` idempotent |
| **AI Chatbot & AR Navigation** | Floating Chatbot tra DB thật trên toàn site Web (giữ nguyên vị trí nút) | Chatbot + AR Route Ribbon (`TOUR_MEETING_POINT`) | Không áp dụng AR dẫn đường khách | Cấu hình tọa độ verified điểm hẹn | `ChatbotService`, `NavigationRouteService`, OpenRouteService |

## 2. Kết quả Kiểm tra Đồng bộ Các Điểm Quan trọng

1. **Không rò rỉ dữ liệu thử nghiệm**: Khi chạy thật trên `localhost:8080`, `GET /api/v1/tours` và `/tours` chỉ hiển thị đúng `4` Tour thương mại hợp lệ (`id=1..4`). Các mã test `TOUR-SLOT*`, `TOUR-EXP*`, `TOUR-ADMCAN*`, `TOUR-LC-*` và các Tour `INACTIVE` bị chặn hoàn toàn khỏi kênh khách hàng trong khi vẫn bảo toàn dữ liệu lịch sử trong Admin/DB.
2. **Nhất quán giữa Customer Web và Customer App**: Cả hai sử dụng chung DTO, giá người lớn/trẻ em theo từng `TourDeparture`, tồn kho theo khoảng ngày lưu trú của chặng, chính sách voucher (`ALL`, `TOUR_ONLY`, `COMBO_TOUR_STAY`) và idempotency key.
3. **Không đụng chạm phần ổn định ngoài phạm vi**: Không thay đổi cấu hình Firewall, Tailscale (`100.64.214.6:8080`), USB `adb reverse`, ARCore Geospatial OAuth, Route Ribbon hay cài đặt lại APK Android.
