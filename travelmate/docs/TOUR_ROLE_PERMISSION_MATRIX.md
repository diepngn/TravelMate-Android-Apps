# TOUR_ROLE_PERMISSION_MATRIX.md — Ma trận Phân quyền 3 Vai trò

Cập nhật: 2026-12-09

| Nhóm chức năng / Tài nguyên | GUEST / CUSTOMER (`USER`) | PARTNER (`PARTNER`) | ADMIN (`ADMIN`) | Ghi chú thực thi & Kiểm thử |
| :--- | :---: | :---: | :---: | :--- |
| Xem Tour `ACTIVE`, lịch trình, phòng gợi ý | Cho phép | Cho phép | Cho phép | Public `/api/v1/tours/**` |
| Xem Tour `DRAFT`/`INACTIVE` | Cấm (`404`/lọc bỏ) | Cấm | Toàn quyền | `TourService.searchActiveTours` |
| Tạo / Sửa / Xóa Tour, Danh mục, Lịch, Chặng | Cấm (`403`) | Cấm (`403`) | Toàn quyền | `SecurityConfig` + `/api/v1/admin/**` |
| Hủy lịch khởi hành & đánh dấu hoàn tiền | Cấm (`403`) | Cấm (`403`) | Toàn quyền | Audit ghi `AdminActionLog` |
| Tính báo giá & Tạo `TripOrder` | Cho phép (bản thân) | Cấm (`USER` flow) | Quản trị xem toàn bộ | Không tin tổng tiền client |
| Xem / Thanh toán / Hủy `TripOrder` của người khác | Cấm (`403`/`4xx`) | Cấm | Xem & can thiệp hoàn tiền | `TourStage5And7And8LifecycleIntegrationTest` đã test |
| Xem danh sách Tour liên kết cơ sở của mình | — | Chỉ đọc (`linked-tours`) | Toàn quyền | Lọc theo `owner = partner` |
| Xem & Check-in/Check-out đơn phòng chặng Tour thuộc cơ sở mình | Cấm (`403`) | Cho phép (cơ sở mình) | Toàn quyền | `stayIncludedInTourPrice`/`paidInTripOrder` ẩn nút thu 70% |
| Xem / Thao tác đơn phòng thuộc Partner khác | Cấm (`403`) | Cấm (`403`/`4xx`) | Toàn quyền | `PartnerApiController` kiểm tra `owner` |
| Tự hủy đơn tổng `TripOrder` từ Partner | Cấm (`403`) | Cấm (ẩn `Hủy giữ`) | Cho phép | Khóa trên Partner UI + Backend check |
| Báo cáo doanh thu 3 luồng & Hoa hồng hệ thống | Cấm | Chỉ thấy phần cơ sở mình | Toàn hệ thống | `RevenueService` & `SettlementService` |
