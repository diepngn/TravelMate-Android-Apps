# TOUR_KNOWN_ISSUES.md — Các Hạn chế & Lưu ý Môi trường Còn Lại

Cập nhật: 2026-12-09

1. **VNPay IPN Public Callback trên Môi trường Tailscale**:
   - Backend TravelMate chạy trên PC cá nhân qua mạng riêng Tailscale (`100.64.214.6:8080`) với Windows Firewall khóa cổng ngoài để bảo vệ bảo mật. Máy chủ VNPay Sandbox công khai bên ngoài Internet không thể tự gọi webhook IPN vào địa chỉ Tailscale CGNAT nếu không có reverse proxy/tunnel công khai.
   - Bù lại, luồng `/payment/vnpay-return` từ trình duyệt điện thoại và bảo vệ chữ ký/idempotency/`REFUND_PENDING` tại `PaymentController` + `PaymentService` đã được xác minh đầy đủ qua test chữ ký HMAC-SHA512 có kiểm soát.
2. **Customer Web Frontend (`travelmate-web`)**:
   - Phạm vi hoàn thiện lần này tập trung đúng theo kế hoạch ưu tiên trên **Backend Spring Boot + MySQL**, **Admin Web (Thymeleaf)**, **Customer Android App** và **Partner Android App**. Ứng dụng Customer React Web (`travelmate-web`) chưa bổ sung trang `/tours` riêng trong đợt nâng cấp này.
3. **Script Migration SQL (`03_tour_ecosystem_schema_and_snapshots.sql`)**:
   - Khi chạy xác minh DDL trực tiếp bằng `mysql.exe` với user `root`, mật khẩu cục bộ MySQL không trùng giá trị mặc định trong `application.properties`; toàn bộ cột mới, bảng `tour_categories`, `tour_destinations` và các trường snapshot đã được Spring Boot Hibernate đồng bộ trực tiếp vào `travelmate_db` và kiểm chứng thành công qua `356/356` bài test + khởi động ứng dụng thực tế.
4. **Dữ liệu Test Tích hợp Concurrency & Tailscale Điện thoại**:
   - Bộ test `TourStage5And7And8LifecycleIntegrationTest` tạo dữ liệu với mã prefix `TOUR-LC-*`, `TOUR-EXP*`, `TOUR-SLOT*`, `TOUR-ADMCAN*` trên MySQL thực để kiểm thử giao dịch đa luồng; trước khi nghiệm thu live đã dọn dẹp 15 tour test tạm qua API `DELETE /api/v1/admin/tours/{id}` để ứng dụng khách hàng chỉ hiển thị 4 tour mẫu sạch.
   - Thiết bị POCO X7 Pro (`100.102.145.39`) cần bật lại Tailscale app sang `Connected` nếu thử nghiệm không dây bằng 4G/5G (`http://100.64.214.6:8080/`). Hiện USB `adb reverse tcp:8080 tcp:8080` đã được bật sẵn.
5. **Trạng thái Git**:
   - Mọi thay đổi mã nguồn trên 2 workspace (`TravelMate_DACN` và `TravelMate-Android-Apps`) đã hoàn thiện local nhưng chưa commit/push lên GitHub.
