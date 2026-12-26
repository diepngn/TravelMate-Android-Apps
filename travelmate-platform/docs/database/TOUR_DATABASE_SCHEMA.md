# TOUR_DATABASE_SCHEMA.md — Chuẩn hóa Lược đồ CSDL Tour & TripOrder

Cập nhật: 2026-12-09  
Script migration MySQL 8: [V03__tour_ecosystem_schema_and_snapshots.sql](file:///c:/Users/diepn/Downloads/TravelMate_DACN/database/migrations/V03__tour_ecosystem_schema_and_snapshots.sql)

## 1. Bảng lõi Module Tour & Đa điểm đến

| Bảng | Entity Java | Vai trò & Ràng buộc chính |
| :--- | :--- | :--- |
| `tour_categories` | `TourCategory` | Danh mục Tour (`code` unique, `name`, `slug`, `display_order`, `active`). |
| `tours` | `Tour` | Thông tin Tour chuẩn, FK `category_id -> tour_categories.id`, `primary_destination_id -> travel_destinations.id`, `base_adult_price`, `base_child_price`, `free_cancel_hours_before`, `cancellation_policy`, `status` (`DRAFT`/`ACTIVE`/`INACTIVE`). |
| `tour_destinations` | `Tour.destinations` | Bảng nối `@ManyToMany` lưu danh sách nhiều tỉnh/điểm đến theo thứ tự cho một Tour (`tour_id`, `destination_id`). |
| `tour_itinerary_days` | `TourItineraryDay` | Lịch trình chi tiết theo ngày (`day_number`, `title`, `destination_city`, `attractions`, `meals`, `stay_city`, `description`). |
| `tour_departures` | `TourDeparture` | Lịch khởi hành (`departure_code` unique per tour, `departure_date`, `return_date`, `max_capacity`, `booked_guests`, `adult_price`, `child_price`, `meeting_point`, `meeting_latitude`, `meeting_longitude`, `meeting_coordinate_verified`, `status`: `OPEN`/`FULL`/`CANCELLED`/`COMPLETED`). |
| `tour_stay_segments` | `TourStaySegment` | Chặng lưu trú theo lịch trình (`segment_order`, `title`, `destination_city`, `check_in_offset_days`, `nights`, `required_stay`, `stay_included_in_tour_price`). |
| `tour_accommodation_links` | `TourAccommodationLink` | Liên kết Tour/Chặng với cơ sở lưu trú trong hệ thống (`tour_id`, `segment_id`, `accommodation_id`, `default_room_id`, `package_role`, `combo_discount_percent`, `active`). |
| `tour_reviews` | `TourReview` | Đánh giá Tour gắn với `trip_order_id` (`rating` 1..5, `comment`, `hidden`). |

## 2. Bảng Đơn hàng Tổng, Thành phần & Snapshot bất biến

| Bảng | Entity Java | Vai trò & Snapshot bảo toàn lịch sử |
| :--- | :--- | :--- |
| `trip_orders` | `TripOrder` | Đơn tổng (`trip_code` unique, `idempotency_key` unique, `order_type`, `order_status`, `payment_status`, `payment_option`, `tour_subtotal`, `accommodation_subtotal`, `voucher_code`, `discount_amount`, `total_amount`, `paid_amount`, `remaining_amount`, `refund_amount`, `cancellation_fee`, `cancellation_policy_snapshot`, `free_cancel_hours_snapshot`, `expire_at`, `confirmed_at`, `completed_at`, `cancelled_at`, `refunded_at`, `refund_note`). |
| `tour_bookings` | `TourBooking` | Đơn thành phần Tour (`tour_code_snapshot`, `tour_name_snapshot`, `duration_label_snapshot`, `departure_location_snapshot`, `destination_summary_snapshot`, `departure_time_snapshot`, `meeting_point_snapshot`, `meeting_latitude_snapshot`, `meeting_longitude_snapshot`, `meeting_coordinate_verified_snapshot`, `cancellation_policy_snapshot`, `free_cancel_hours_snapshot`, `itinerary_snapshot_json`, `unit_adult_price`, `unit_child_price`, `tour_amount`, `status`). |
| `tour_passengers` | `TourPassenger` | Danh sách hành khách (`full_name`, `passenger_type`: `ADULT`/`CHILD`, `phone`, `identity_number`, `note`). |
| `bookings` | `Booking` | Bổ sung liên kết `trip_order_id`, `tour_stay_segment_id`, `stay_included_in_tour_price`, `stay_segment_title_snapshot`, `room_name_snapshot`, `accommodation_name_snapshot`, dùng **chung tồn kho `rooms.available_quantity`** với đơn đặt phòng lẻ. |
| `payments` | `Payment` | Thanh toán gộp theo `trip_order_id` hoặc đơn phòng lẻ `booking_id` (`vnp_txn_ref` unique, `payment_status`, `amount`, `raw_return_payload`, `raw_ipn_payload`). |

## 3. Chính sách bảo toàn dữ liệu khi sửa/xóa

1. Khi Admin chỉnh sửa Tour, lịch trình hoặc giá sau khi đơn đã tạo: mọi đơn đã phát sinh đọc giá, lịch trình JSON, chính sách hủy và điểm hẹn từ các cột `*_snapshot` trên `trip_orders`, `tour_bookings` và `bookings`.
2. Không xóa cứng Tour đã phát sinh `TourBooking`; API `DELETE /api/v1/admin/tours/{id}` tự chuyển sang trạng thái `INACTIVE` để bảo toàn lịch sử kiểm toán và đối soát.
3. Không cho giảm `max_capacity` của `TourDeparture` xuống thấp hơn `booked_guests`, và không cho thay đổi ngày khởi hành khi đã có khách đặt (`booked_guests > 0`).
