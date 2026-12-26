# TOUR_API_CONTRACT.md — Hợp đồng API REST Ecosystem Tour & TripOrder

Cập nhật: 2026-12-14  
Tất cả response API sử dụng chuẩn `ApiResponse<T> { success, message, data }` với HTTP status chuẩn hóa. Các route Customer Web MVC (`/tours`, `/tour-booking`, `/trip-orders/{id}`, `/payment/vnpay/create/trip-order/{id}`) dùng cùng `TourService`, `TourLinkService`, `TripBookingService`, `VnpayService` và `PaymentService`.

## 1. Customer Public & Authenticated APIs (`/api/v1/tours`, `/api/v1/trip-orders`)

| Method & Path | Quyền | Mô tả |
| :--- | :--- | :--- |
| `GET /api/v1/tours/categories` | Public | Danh sách `TourCategoryDto` đang `active`. |
| `GET /api/v1/tours` | Public | Tìm kiếm & lọc Tour đã công bố (`keyword`, `tourType`, `categoryId`, `categoryCode`, `destinationSlug`, `departureLocation`, `departureDate`, `guests`, `minPrice`, `maxPrice`, `maxDays`, `requiresAccommodation`, `sortBy`). Chỉ trả về `TourStatus.ACTIVE` có lịch khởi hành hợp lệ và loại bỏ mã test tạm. |
| `GET /api/v1/tours/{id}` | Public | Chi tiết Tour (`TourDetailDto`): danh mục, đa điểm đến, lịch trình từng ngày, lịch khởi hành còn hiệu lực, chặng lưu trú (`stayIncludedInTourPrice`). |
| `GET /api/v1/tours/{id}/departures` | Public | Danh sách lịch khởi hành sắp tới. |
| `GET /api/v1/tours/{id}/linked-accommodations` | Public | Danh sách khách sạn/resort/villa/homestay & phòng còn trống thực tế theo ngày chặng (`departureId`). |
| `GET /api/v1/tours/{id}/reviews` | Public | Đánh giá hiển thị của Tour. |
| `GET /api/v1/tours/recommended-for-accommodation/{accId}` | Public | Gợi ý Tour/Combo liên kết cơ sở lưu trú (chỉ trả Tour đang mở bán và có lịch khởi hành hợp lệ). |
| `GET /api/v1/bookings/{id}/suggested-day-tours` | USER (Owner) | Gợi ý Day Tour trùng thành phố & khoảng lưu trú của đơn phòng đã đặt. |
| `GET /api/v1/trip-orders/vouchers` | USER | Danh sách voucher kèm `eligible`, `estimatedDiscount`, `ineligibleReason` theo tổng tiền & `orderType`. |
| `POST /api/v1/trip-orders/quote` | USER | Tính báo giá Backend (`tourSubtotal`, `accommodationSubtotal`, `discountAmount`, `totalAmount`, `paidAmount`, `remainingAmount`, `bookable`). Không tin giá từ client. |
| `POST /api/v1/trip-orders` | USER | Tạo `TripOrder` nguyên tử + giữ suất Tour + giữ phòng qua RMI/Pessimistic Lock, hỗ trợ `idempotencyKey`, trả về `TripOrderDetailDto` kèm `vnpayUrl`. |
| `GET /api/v1/trip-orders` | USER | Lịch sử đơn tổng của khách hàng đang đăng nhập. |
| `GET /api/v1/trip-orders/{id}` | USER (Owner) | Chi tiết đơn tổng kèm snapshot lịch trình, tọa độ AR và các chặng lưu trú. |
| `GET /api/v1/trip-orders/{id}/vnpay-url` | USER (Owner) | Lấy lại URL thanh toán VNPAY khi đơn đang `PENDING_PAYMENT` và chưa quá hạn. |
| `POST /api/v1/trip-orders/{id}/cancel` | USER (Owner) | Hủy đồng bộ toàn bộ đơn tổng + hoàn trả suất Tour & phòng theo chính sách. |
| `POST /api/v1/trip-orders/{id}/review` | USER (Owner) | Đánh giá Tour sau khi `TripOrder` ở trạng thái `COMPLETED`. |

## 2. Admin Management APIs (`/api/v1/admin/**`)

- Categories: `GET/POST /tour-categories`, `PUT /tour-categories/{id}`, `POST /tour-categories/{id}/toggle`
- Tours & Components: `GET/POST /tours`, `GET/PUT/DELETE /tours/{id}`, `POST /tours/{tourId}/itinerary`, `POST /tours/{tourId}/departures`, `PUT/DELETE /departures/{departureId}`, `POST /departures/{departureId}/cancel`, `POST /tours/{tourId}/stay-segments`, `POST /tours/{tourId}/linked-accommodations`
- TripOrder Operations: `GET /trip-orders`, `GET /trip-orders/{id}`, `POST /trip-orders/{id}/complete`, `POST /trip-orders/{id}/cancel`, `POST /trip-orders/{id}/mark-refunded`
- Reviews: `GET /tour-reviews`, `POST /tour-reviews/{id}/toggle-visibility`

## 3. Partner APIs (`/api/v1/partner/**`)

- `GET /api/v1/partner/linked-tours`: Danh sách Tour/Combo có liên kết với các cơ sở thuộc quyền sở hữu của Partner hiện tại (chỉ đọc).
- `GET /api/v1/partner/bookings` & `GET /api/v1/partner/bookings/{id}`: Trả thêm `tripCode`, `tourCode`, `tourName`, `tourDepartureDate`, `tourDepartureTime`, `tourStaySegmentTitle`, `stayIncludedInTourPrice`, `paidInTripOrder`. Chặn cross-partner access (`403`).
- `POST /api/v1/partner/bookings/{id}/check-in`, `/check-in-with-confirm`, `/check-out`, `/report-no-show`, `/confirm-hold`: Vận hành lưu trú; khi tất cả chặng lưu trú của `TripOrder` hoàn tất (`COMPLETED`), Backend tự chuyển `TripOrder` sang `COMPLETED`.

## 4. Chatbot, VNPay & AR Navigation APIs

- `POST /api/chatbot/message`: Tư vấn Tour/Combo từ dữ liệu DB thật.
- `GET /api/v1/navigation/destinations` & `POST /api/v1/navigation/walking-route`: Hỗ trợ `destinationType = "TOUR_MEETING_POINT"` (truyền `destinationId = departureId`) và `"ACCOMMODATION"`.
- `GET /payment/vnpay-return` & `GET /payment/vnpay-ipn`: Xác thực chữ ký `HMAC-SHA512`, kiểm tra số tiền, xử lý idempotency (`RspCode=02`) và giao dịch đến trễ sau hạn giữ chỗ (`REFUND_PENDING`).

## 5. Customer Web MVC & Unified Payment Redirect Routes (`:8080`)

| Method & Route | Quyền | Mô tả |
| :--- | :--- | :--- |
| `GET /tours` | Public | Danh sách Tour & Combo lọc theo từ khóa, loại hình, danh mục, `departureLocation`, ngày khởi hành, số khách, giá trần, sắp xếp & phân trang. |
| `GET /tours/{tourId}` | Public | Trang chi tiết Tour (lịch trình ngày, lịch khởi hành hợp lệ, chặng lưu trú liên kết, đánh giá). Trả `404` nếu Tour `INACTIVE` hoặc mã test tạm. |
| `GET /tour-booking` | `ROLE_USER` | Quy trình đặt Tour 3 bước (`tourId`, tùy chọn `departureId`, `adults`, `children`, `linkedBookingId`), dùng chung `/api/v1/trip-orders/quote` và `POST /api/v1/trip-orders`. |
| `GET /trip-orders/{tripOrderId}` | `ROLE_USER` (Owner) | Chi tiết `TripOrder`, snapshot lịch trình & lưu trú, nút thanh toán lại VNPAY, hủy đơn và gửi đánh giá. |
| `GET /payment/vnpay/create/trip-order/{tripOrderId}` | `ROLE_USER` (Owner) | Sinh URL VNPAY đã ký qua `TripBookingService.generateVnpayLaunchPayloadForTripOrder` và chuyển hướng sang cổng thanh toán VNPAY. |
| `GET /my-bookings?tab=tours` | `ROLE_USER` | Quản lý đơn thống nhất tách hai tab **Lưu trú** (`tripOrder == null`) và **Tour & Combo** (`TripOrder` kèm ghép Tour trong ngày). |
