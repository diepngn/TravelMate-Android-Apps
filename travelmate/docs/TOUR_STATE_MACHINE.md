# TOUR_STATE_MACHINE.md — Máy trạng thái đồng bộ đa hệ thống

Cập nhật: 2026-12-09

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

## 2. Bảng chuyển trạng thái đồng bộ 3 hệ thống

| Sự kiện | Admin Web | Backend DB (`TripOrder` / `Booking` / `Payment`) | Customer App | Partner App |
| :--- | :--- | :--- | :--- | :--- |
| Admin công bố Tour | `status = ACTIVE` | `tours.status = ACTIVE` | Xuất hiện trên Tìm kiếm & Trang chủ | Hiện trên Tab Tour liên kết (cơ sở `APPROVED`) |
| Customer đặt TripOrder | Đơn mới `PENDING_PAYMENT` | Trừ `booked_guests` & `rooms.available_quantity` | Mở trang chi tiết + VNPAY | Chưa mở thao tác check-in |
| VNPAY xác nhận `00` | `CONFIRMED` + `APPROVED` | `TripOrder=CONFIRMED`, `Booking=CONFIRMED/PARTNER_CONFIRMED` | Cho phép theo dõi lịch trình, AR, hủy theo hạn | Nhận đơn ở tab **Từ Tour**, hiển thị cờ thanh toán |
| Partner Check-in | Thấy trạng thái đang lưu trú | `Booking=CHECKED_IN` | Xem trạng thái chặng cập nhật | Chuyển sang thao tác `Check-out` (khóa thu trùng 70%) |
| Tất cả chặng Check-out | `TripOrder` tự thành `COMPLETED` | Mọi `Booking=COMPLETED` => `TripOrder=COMPLETED` | Mở nút **Đánh giá Tour** | Đơn chuyển tab **Hoàn tất**, đưa vào kỳ đối soát |
| Customer / Admin hủy | Cập nhật trạng thái + khoản hoàn | Cộng lại `booked_guests` & `rooms.available_quantity` | Xem số tiền hoàn & lý do hủy | Đơn thành phần chuyển `CANCELLED` + nhận thông báo |
| Hết hạn giữ chỗ | `EXPIRED` | `Scheduler` nhả chỗ 1 lần; chặn callback trễ (`REFUND_PENDING`) | Hiển thị hết hạn giữ chỗ | Giải phóng phòng ngay lập tức |
