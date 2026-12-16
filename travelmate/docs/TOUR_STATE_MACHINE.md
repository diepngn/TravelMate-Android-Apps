# TOUR_STATE_MACHINE.md — Máy trạng thái đồng bộ đa hệ thống

Cập nhật: 2026-12-14

## 1. Luồng trạng thái `TripOrder` & `TourBooking`

```
 [Customer tạo đơn] ──▶ PENDING_PAYMENT (expireAt = now + 15m)
                             │
         ┌───────────────────┼───────────────────────┐
         ▼                   ▼                       ▼
  (VNPAY 00 & chưa    (Quá expireAt /         (Khách hủy / VNPAY lỗi
   quá hạn)            Scheduler quét)         hoặc hết hạn giao dịch)
         │                   │                       │
         ▼                   ▼                       ▼
     CONFIRMED            EXPIRED               CANCELLED
   (giữ chỗ chính    (mở lại Tour + phòng;    (giữ/hoàn theo snapshot;
    thức; gửi Partner) nếu IPN 00 về trễ ──▶   nếu đã trả ──▶ REFUND_PENDING
         │            REFUND_PENDING)          ──▶ Admin mark-refunded ──▶ REFUNDED)
         │
         ├──▶ [Admin hủy lịch khởi hành] ──▶ CANCELLED + REFUND_PENDING (hoàn 100%)
         │
         ├──▶ [Admin hoặc tất cả Partner check-out] ──▶ COMPLETED (cho phép đánh giá)
```

## 2. Bảng chuyển trạng thái đồng bộ 4 kênh hệ thống

| Sự kiện | Admin Web | Backend DB (`TripOrder` / `Booking` / `Payment`) | Customer App & Customer Web (`:8080` / `:5173`) | Partner App |
| :--- | :--- | :--- | :--- | :--- |
| Admin công bố Tour | `status = ACTIVE` | `tours.status = ACTIVE` | Xuất hiện trên Trang chủ, `/tours`, Tìm kiếm & Gợi ý khách sạn | Hiện trên Tab Tour liên kết (cơ sở `APPROVED`) |
| Customer đặt TripOrder | Đơn mới `PENDING_PAYMENT` | Trừ `booked_guests` & `rooms.available_quantity` | Mở `/trip-orders/{id}` + chuyển VNPAY (`/payment/vnpay/create/trip-order/{id}`) | Chưa mở thao tác check-in |
| VNPAY xác nhận `00` | `CONFIRMED` + `APPROVED` | `TripOrder=CONFIRMED`, `Booking=CONFIRMED/PARTNER_CONFIRMED` | Theo dõi lịch trình, AR (App), nút hủy theo hạn trên Web/App | Nhận đơn ở tab **Từ Tour**, hiển thị cờ thanh toán |
| Partner Check-in | Thấy trạng thái đang lưu trú | `Booking=CHECKED_IN` | Xem trạng thái chặng cập nhật trên `TripOrderDetail` | Chuyển sang thao tác `Check-out` (khóa thu trùng 70%) |
| Tất cả chặng Check-out | `TripOrder` tự thành `COMPLETED` | Mọi `Booking=COMPLETED` => `TripOrder=COMPLETED` | Mở biểu mẫu **Đánh giá Tour** (`/api/v1/trip-orders/{id}/review`) | Đơn chuyển tab **Hoàn tất**, đưa vào kỳ đối soát |
| Customer / Admin hủy | Cập nhật trạng thái + khoản hoàn | Cộng lại `booked_guests` & `rooms.available_quantity` | Xem số tiền hoàn & lý do hủy trên Web & App | Đơn thành phần chuyển `CANCELLED` + nhận thông báo |
| Hết hạn giữ chỗ | `EXPIRED` | `Scheduler` nhả chỗ 1 lần; chặn callback trễ (`REFUND_PENDING`) | Hiển thị hết hạn giữ chỗ (`payment-result` / `TripOrderDetail`) | Giải phóng phòng ngay lập tức |
