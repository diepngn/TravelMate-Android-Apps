# TOUR_KNOWN_ISSUES.md — Các Hạn chế & Lưu ý Môi trường Còn Lại

Cập nhật: 2026-12-14

1. **VNPay Sandbox External Merchant Approval (`BLOCKED_EXTERNAL`) & Tailscale IPN**:
   - **Merchant Sandbox bên ngoài**: Terminal `VNPAY_TMN_CODE = JQ****O0` trên cổng công khai `sandbox.vnpayment.vn` hiện trả thông báo `"Website này chưa được phê duyệt"` (mã `71`). Đây là chặn từ phía cổng đối tác VNPAY Sandbox, nằm ngoài kiểm soát mã nguồn nội bộ (`BLOCKED_EXTERNAL`).
   - **IPN trên Tailscale/Local**: Backend chạy trên máy cục bộ/Tailscale (`100.64.214.6:8080`) với Windows Firewall khóa cổng ngoài, nên webhook IPN công khai từ VNPAY không gọi trực tiếp vào IP nội bộ khi không có public tunnel. Toàn bộ quy trình sinh URL `HMAC-SHA512`, `/payment/vnpay/create/trip-order/{id}`, `/payment/vnpay-return`, `/payment/vnpay-ipn`, idempotency (`RspCode=02`) và `REFUND_PENDING` đã được xác minh tự động PASS tại Backend.
2. **Customer Web (`localhost:8080` Thymeleaf MVC & `travelmate-web`) — ĐÃ XỬ LÝ**:
   - Đã hoàn thiện đồng bộ đầy đủ phân hệ Tour & TripOrder trên cả Thymeleaf MVC (`http://localhost:8080`: `/tours`, `/tours/{id}`, `/tour-booking`, `/trip-orders/{id}`, `/my-bookings?tab=tours`, `index.html`, `hotel-detail.html`, `travel.html`) lẫn `travelmate-web` React SPA.
3. **Script Migration SQL (`03_tour_ecosystem_schema_and_snapshots.sql`)**:
   - Toàn bộ bảng/cột và snapshot đã được Spring Boot Hibernate đồng bộ trực tiếp vào `travelmate_db` và xác minh qua `379/379` bài test + khởi động ứng dụng thực tế.
4. **Dữ liệu Test Tích hợp & Bộ lọc Ẩn Tour Test Tạm — ĐÃ XỬ LÝ**:
   - `TourService.isCustomerVisibleTour` hiện chặn sẵn ở tầng dịch vụ mọi Tour `INACTIVE`, Tour hết lịch khởi hành tương lai hợp lệ và mã test tự động (`^TOUR-(SLOT|EXP|ADMCAN|LC-)\d+.*`); `GET /api/v1/tours` trả về sạch đúng `4` Tour thương mại đang mở bán.
   - Thiết bị POCO X7 Pro (`100.102.145.39`) vẫn dùng chung cấu hình Tailscale (`http://100.64.214.6:8080/`) và USB `adb reverse tcp:8080 tcp:8080` không thay đổi.
5. **Dữ liệu Copy Nhỏ & Trạng thái Git**:
   - Lịch trình `Ngày 1` trong dữ liệu mẫu DB của Tour `TOUR-DLNT-4N3D` chứa sẵn tiền tố `"Ngày 1: ..."` khiến tiêu đề accordion hiển thị `"Ngày 1: Ngày 1: TP.HCM - Đà Lạt - Check-in Chặng 1"` (không ảnh hưởng bố cục hay nghiệp vụ).
   - Toàn bộ thay đổi mã nguồn trên `TravelMate_DACN` đang ở nhánh `main` local, chưa tự động commit/push lên GitHub theo đúng yêu cầu.
