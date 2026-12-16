# VNPAY_INTEGRATION_REPORT.md — Báo cáo Tích hợp, Đối soát & Xử lý Lỗi VNPAY Sandbox

**Ngày cập nhật:** 2026-12-12  
**Môi trường kiểm thử:** Backend Spring Boot (`http://127.0.0.1:8080` & Tailscale `http://100.64.214.6:8080`) + Customer Android App (`com.travelmate.android`)

---

## 1. Điều tra nguyên nhân gốc lỗi `"Website này chưa được phê duyệt"`

### 1.1 Bằng chứng thực tế
- Trên thiết bị POCO X7 Pro (ảnh chụp thực địa lúc `12/12/2026 10:40:54 CH`), khi mở URL VNPAY Sandbox từ đơn `BK-TLP-STD-000479` (`Tulip Hotel 2 Dalat`, `430.000 VNĐ`), cổng VNPAY Sandbox trả trang lỗi:
  - Thông báo: **"Website này chưa được phê duyệt"**
  - Mã tra cứu giao dịch VNPAY: `Jp1Xa4boQN`
- Khi kiểm tra trực tiếp bằng request tạo URL ký hợp lệ trên đơn `#496` (`BK-LATA-STD-000496`) gửi tới `https://sandbox.vnpayment.vn/paymentv2/vpcpay.html` và đối chứng thêm với request cố ý sai `vnp_SecureHash=0000...`, cả hai đều trả HTTP `200` cùng màn hình **"Website này chưa được phê duyệt"** (`IP6gxaQGcu` và `qIGSbxaMKv`, header máy chủ VNPAY `Sat, 12 Dec 2026 16:08:47 GMT`) trước bước kiểm tra chữ ký.
- Đối chiếu cấu hình thực tế tại `.env.local`:
  - `VNPAY_TMN_CODE`: `JQ****O0` (đã mask bảo mật)
  - `VNPAY_HASH_SECRET`: chuỗi 32 ký tự đã cấu hình đúng độ dài HMAC-SHA512
  - Thông báo hộp thư đăng ký trước đây (`17/05/2026`, `mcCode=20260517162213`) cho thấy tài khoản Sandbox cũ (`merchantv2`) hết hạn mật khẩu 90 ngày và cổng Sandbox VNPAY chuyển luồng kích hoạt/đối tác mới sang `https://pay.vnpaytest.vn/dev-registration` (có reCAPTCHA) / `https://doitac-test.vnpaytest.vn/`.

### 1.2 Nguyên nhân kỹ thuật bổ sung phát hiện trên Mobile + Tailscale
1. **`VNPAY_RETURN_URL` hardcode `http://localhost:8080/payment/vnpay-return`**:
   - Khi mở VNPAY từ điện thoại qua Tailscale (`100.64.214.6:8080`), trình duyệt Chrome trên điện thoại bị điều hướng về `localhost:8080` của chính điện thoại thay vì Backend trên PC (`100.64.214.6:8080`).
2. **Đơn `#479` hết hạn sau lỗi VNPAY**:
   - `BK-TLP-STD-000479` được tạo lúc `2026-12-12T22:40:52`, gặp lỗi `Jp1Xa4boQN` lúc `22:40:54`, sau đó hết hạn giữ chỗ 15 phút nên `BookingExpiryScheduler` chuyển sang `CANCELLED` / `PaymentStatus = EXPIRED`.
3. **Rủi ro thanh toán trễ và nhấn thanh toán lại (Retry / Double Pay)**:
   - Thiếu bước QueryDR trước khi mở lại cổng cho một giao dịch từng mở trình duyệt (`vnpayLaunchedAt != null`), và thiếu xoay vòng `vnpTxnRef` khi tạo phiên thanh toán mới cho cùng giao dịch.
   - Luồng nhận `"00"` muộn trên đơn đặt phòng độc lập từng thiếu nhánh ghi nhận `REFUND_PENDING` khi đơn đã quá hạn `expireAt`.

---

## 2. Những thành phần VNPAY & Đối soát đã hoàn thiện

### 2.1 Signing, Return URL động theo Tailscale/USB & Bảo mật chữ ký (`VnpayService.java`)
- `isGatewayConfigured()` và `getMaskedTmnCode()` (mask ký tự giữa, không lộ secret ra API hay log).
- `resolveReturnUrl(HttpServletRequest)`: giữ `vnpay.return-url` nếu đã đặt domain public, nhưng tự động ánh xạ `localhost` / `127.0.0.1` sang `Host` thực tế của request (ví dụ `http://100.64.214.6:8080/payment/vnpay-return` khi gọi từ Tailscale và `http://127.0.0.1:8080/payment/vnpay-return` khi gọi từ USB/Local).
- `verifySignature(Map<String, String>)`: xác minh đầy đủ chữ ký HMAC-SHA512 (bỏ qua các trường rỗng đúng chuẩn VNPAY v2.1.0), đồng thời **kiểm tra bắt buộc `vnp_TmnCode` khớp với cấu hình hệ thống** nếu tham số này được gửi kèm.

### 2.2 VNPAY QueryDR API v2.1.0 (`VnpayService.java`, `PaymentService.java`)
- Triển khai `VnpayService.queryTransaction(...)`: gửi `POST` JSON tới `vnpay.query-dr-url` (`https://sandbox.vnpayment.vn/merchant_webapi/api/transaction`) với chữ ký pipe-delimited HMAC-SHA512 chuẩn VNPAY (`requestId|version|command|tmnCode|txnRef|transactionDate|createDate|ipAddr|orderInfo`), kèm kiểm tra chữ ký phản hồi từ VNPAY và `QueryDrTransport` cho phép mock an toàn khi unit test.
- Cooldown chống spam QueryDR trên giao dịch đang chờ (`lastQueriedAt`, `gatewayQueryCount`).
- Khi mở lại cổng VNPAY (`preparePaymentForLaunch`):
  - Nếu trước đó đã từng mở cổng (`vnpayLaunchedAt != null`), Backend chủ động đối soát `QueryDR` (`force = true`). Nếu VNPAY báo giao dịch trước đã thành công (`00/00`), Backend đồng bộ `APPROVED` ngay và chặn mở phiên thanh toán trùng.
  - Nếu vẫn `PENDING_PAYMENT`, Backend **xoay vòng `vnpTxnRef` mới** (`TM...R...`) để tránh lỗi trùng mã giao dịch phía VNPAY.

### 2.3 API REST cho Customer App & Web Deep Link
- **REST Endpoints (`PaymentApiController.java`):**
  - `GET /api/v1/payments/gateway-info` (authenticated): kiểm tra trạng thái cấu hình và `resolvedReturnUrl` theo từng giao diện mạng (Local vs Tailscale).
  - `GET /api/v1/payments/status/{vnpTxnRef}?queryGateway=true`: kiểm tra sở hữu tài khoản (`403` nếu truy cập chéo đơn của người khác) và đối soát `LOCAL_DB` / `QUERYDR`.
  - `POST /api/v1/payments/{vnpTxnRef}/query-dr`: kích hoạt đối soát chủ động (bảo vệ cooldown).
  - `POST /api/v1/payments/verify-return`: xác minh tham số ký `vnp_*` nhận qua Deep Link (`SIGNED_RETURN`), từ chối xác nhận nếu chữ ký bị sửa (`INVALID_SIGNATURE`) hoặc sai số tiền (`AMOUNT_MISMATCH`).
- **Trang kết quả & Deep Link Android (`PaymentController.java`, `payment-result.html`, `AndroidManifest.xml`, `MainActivity.kt`, `PaymentResultScreen.kt`):**
  - Thêm nút **Quay lại ứng dụng TravelMate** (`travelmate://payment-result?...`) trên trang HTML kết quả VNPAY.
  - `MainActivity` cấu hình `launchMode="singleTop"`, bắt Deep Link `travelmate://payment-result` lẫn tự động nhận diện quay lại từ trình duyệt Chrome qua `ON_RESUME` để chuyển sang `PaymentResultScreen`.

---

## 3. Phân định rõ mức độ xác thực (Unit Test vs Mock Gateway vs Live Sandbox)

| Hạng mục | Phương thức kiểm thử | Kết quả |
|---|---|---|
| Tạo URL ký HMAC-SHA512, kiểm tra sai `vnp_SecureHash` & sai `vnp_TmnCode` | Unit test (`VnpayServiceAndPaymentVerificationTest`, JDK HMAC thực) | **PASS** |
| Chặn giả mạo IPN / Return / Cross-user AuthZ (`403 Forbidden`), lọc đơn TripOrder khỏi `/api/v1/bookings` | MockMvc + Mockito (`VnpayServiceAndPaymentVerificationTest`) | **PASS** |
| Luồng `QueryDR` (mô phỏng transport JSON HMAC-SHA512 + xử lý timeout mạng), chống double-pay & xoay vòng `vnpTxnRef` | Unit test (`VnpayServiceAndPaymentVerificationTest`) | **PASS** |
| Thanh toán `"00"` đến muộn sau khi giữ chỗ hết hạn (`EXPIRED`) -> `REFUND_PENDING`, giữ nguyên không trừ phòng | Unit test (`VnpayServiceAndPaymentVerificationTest` + `PaymentServiceTest`) | **PASS** |
| Phân giải `resolvedReturnUrl` động qua Tailscale (`http://100.64.214.6:8080/payment/vnpay-return`) | Live Backend (`task-8708` PID `1768`) + MockMvc | **PASS** |
| Thanh toán trực tiếp trên trang web `https://sandbox.vnpayment.vn/paymentv2/vpcpay.html` bằng mã `JQ****O0` | Kiểm thử trực tiếp cổng Sandbox bên ngoài | **BLOCKED (Lỗi 71)** — Mã `JQ****O0` chưa được VNPAY Sandbox phê duyệt/kích hoạt lại |

---

## 4. Thao tác thủ công cần người dùng thực hiện để mở khóa Live VNPAY Sandbox

Do cổng đăng ký/kích hoạt Sandbox mới của VNPAY (`https://pay.vnpaytest.vn/dev-registration` và `https://doitac-test.vnpaytest.vn/`) được bảo vệ bởi **reCAPTCHA** và yêu cầu tài khoản đối tác/email xác thực của chủ sở hữu, hệ thống không thể tự động đăng ký hoặc phê duyệt `TmnCode`:

1. Truy cập `https://pay.vnpaytest.vn/dev-registration` (hoặc đăng nhập/khôi phục tại `https://doitac-test.vnpaytest.vn/` theo email `travelmatek23@gmail.com`) để lấy cặp **`VNPAY_TMN_CODE`** và **`VNPAY_HASH_SECRET`** mới đã được VNPAY Sandbox phê duyệt (trạng thái Active/Approved).
2. Cập nhật đúng 2 giá trị đó vào file cấu hình cục bộ `.env.local` tại `c:\Users\diepn\Downloads\TravelMate_DACN\travelmate\.env.local` (không commit file `.env.local` lên Git) và khởi động lại Backend Spring Boot.
3. Mở lại một đơn phòng hoặc Tour còn hiệu lực (`PENDING_PAYMENT`) trên Customer App: liên kết VNPAY sẽ mở thẳng trang chọn phương thức thanh toán Sandbox (QR / NCB `9704198526191432198`, chủ thẻ `NGUYEN VAN A`, OTP `123456`) và tự quay về `PaymentResultScreen` sau khi thanh toán xong.
