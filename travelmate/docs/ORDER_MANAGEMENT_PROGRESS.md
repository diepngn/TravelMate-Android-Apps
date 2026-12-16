# ORDER_MANAGEMENT_PROGRESS.md — Tiến độ Hoàn thiện Đơn đặt, Chi tiết Đơn & Đồng bộ 3 Vai trò TravelMate

**Ngày cập nhật:** 2026-12-12  
**Workspace chính thức:**
- Backend & Admin Web: `c:\Users\diepn\Downloads\TravelMate_DACN\travelmate`
- Customer & Partner Android Apps: `C:\Users\diepn\AndroidStudioProjects\TravelMate-Android-Apps`

---

## 1. Tóm tắt kiến trúc & phạm vi đã hoàn thành

### 1.1 Backend Spring Boot (`travelmate`)
- **Phân tách rõ Đơn lưu trú lẻ và Đơn thuộc TripOrder (`BookingApiController`):**
  - `GET /api/v1/bookings?includeTripStays=false` (mặc định `false`) lọc chỉ trả đơn lưu trú độc lập (`b.getTripOrder() == null`), không nhân bản các chặng lưu trú của Tour & Combo ra tab Lưu trú.
  - Bổ sung batch-load `PaymentRepository.findByBooking_IdIn(List<Long>)` để gắn thông tin giao dịch VNPAY mới nhất cho danh sách và `GET /api/v1/bookings/{id}`.
  - Khi tạo URL thanh toán (`GET /api/v1/payments/vnpay-url/{bookingId}` hoặc `GET /api/v1/trip-orders/{id}/vnpay-url`), Backend tự động kiểm tra hết hạn giữ chỗ (`Booking` / `TripOrder`), gọi `paymentService.preparePaymentForLaunch(...)` (QueryDR chống thanh toán trùng + xoay vòng `vnpTxnRef`), và phân giải `returnUrl` động theo `Host` (hỗ trợ cả USB `127.0.0.1:8080` và Tailscale `100.64.214.6:8080`).
- **DTO chi tiết đồng bộ cho cả Lưu trú & Tour/Combo (`BookingDtos.java`, `TripOrderDtos.java`):**
  - Bổ sung `PaymentSummaryDto` (che giấu dữ liệu nhạy cảm, giữ lại `vnpTxnRef`, `vnpTransactionNo`, `vnpBankCode`, `vnpPayDate`, `paymentStatus`, `vnpayLaunchedAt`, `lastQueriedAt`, `refundedAt`, `refundNote`).
  - `BookingSummaryDto` bổ sung: `accommodationAddress`, `nights`, `customerName`, `customerPhone`, `customerEmail`, `note`, `refundAmount`, `cancellationFee`, `bookingSource`, `tripOrderId`, `tripCode`, `stayIncludedInTourPrice`, `remainingPaymentStatus`, `cancellationPolicy`, `canPay`, `canCancel`, `canReview`, `vnpTxnRef`, `latestPayment`.
  - `SegmentStayBookingDto`, `TripOrderSummaryDto` và `TripOrderDetailDto` bổ sung: `primaryTourImageUrl`, `primaryTourDurationLabel`, `primaryTourDestination`, ảnh/địa chỉ/tọa độ AR của từng cơ sở lưu trú chặng, `nights`, `vnpTxnRef`, `latestPayment`.
- **Hoàn tiền & Chống lỗi giữ phòng khi VNPAY gọi trễ (`PaymentService.java`, `BookingService.java`):**
  - Xử lý trường hợp giao dịch đơn đặt phòng nhận tín hiệu VNPAY `"00"` sau khi đơn đã `CANCELLED`/`EXPIRED` hoặc quá `expireAt`: không giữ/trừ phòng lại, chuyển `PaymentStatus = REFUND_PENDING` và ghi `refundAmount` để Admin đối soát hoàn tiền.
  - `BookingService.markRefundedByAdmin` đồng bộ cập nhật `payment.refundedAt` và `payment.refundNote`.

### 1.2 Customer Android App (`travelmate-android`)
- **Màn hình Đơn đặt của tôi (`MyBookingsScreen.kt`):**
  - Đổi tiêu đề thành **Đơn đặt của tôi**, giữ Segmented Control 2 tab kích thước đồng đều (**Lưu trú** | **Tour & Combo**), chip lọc ngang tiếng Việt hoàn toàn từ `OrderFilterKey` (`Tất cả`, `Chờ thanh toán`, `Đã xác nhận`, `Đang diễn ra`, `Hoàn thành`, `Đã hủy`, `Đang hoàn tiền`) — không hiển thị tên enum kỹ thuật.
  - Bỏ nút `+ Đặt Tour` trùng lặp ở header; đưa điều hướng khám phá vào trạng thái danh sách rỗng.
  - Hiển thị Skeleton Loading khi tải, Card theo phân cấp thị giác (`Badge trạng thái` -> `Thumbnail 92dp` -> `Tên cơ sở/Tour & thông số icon` -> `Tổng giá \u00A0đ` + nút `Chi tiết` / `Đánh giá` + CTA `Thanh toán ngay` khi `canPay = true`).
  - Lọc ẩn các bản ghi test tổng hợp cũ qua `OrderManagementPolicy.filterDisplayableBookings` / `filterDisplayableTripOrders` tại tầng hiển thị (giữ nguyên toàn bộ lịch sử DB/Admin/Partner).
  - Giữ trạng thái tab, bộ lọc và vị trí cuộn (`LazyListState` hoisted tại `MainActivity`) khi đi vào Chi tiết và nhấn Quay lại.
- **Màn hình Chi tiết đơn phòng (`BookingDetailScreen.kt`):**
  - `TopAppBar` gọn `56dp` ("Chi tiết đơn đặt"), Card trạng thái + mã đơn có nút sao chép (`LocalClipboardManager`), ảnh lớn cơ sở lưu trú, địa chỉ, 2 ô `Nhận phòng` / `Trả phòng` (`dd/MM/yyyy`), thông số số đêm/khách/phòng dùng icon, nút dẫn đường AR (khi có tọa độ đã xác minh).
  - 4 Accordion mặc định thu gọn (`OrderAccordionCard`): **Thông tin khách hàng**, **Chi tiết giá và thanh toán**, **Chính sách hủy phòng**, **Hỗ trợ đơn đặt** (bao gồm đối soát QueryDR, Trợ lý AI và Trung tâm hỗ trợ).
  - Thanh tác vụ cố định dưới cùng: Tổng giá trị đơn, CTA chính **Thanh toán VNPay**, **Đánh giá trải nghiệm** (`ReviewBottomSheet`), **Đặt lại phòng này** (`rebookBooking`), và **Hủy đơn đặt** kèm hộp thoại dự kiến phí hủy / hoàn tiền theo chính sách thực tế.
- **Màn hình Chi tiết Tour & Combo (`TripOrderDetailScreen.kt`):**
  - Đồng bộ Design System TravelMate: Header `56dp` ("Chi tiết Tour & Combo"), mã `tripCode` sao chép được, ảnh Hero Tour, điểm tập trung + nút dẫn đường AR tới điểm đón Tour.
  - Danh sách các chặng lưu trú nhấn để mở `StaySegmentDetailSheet` (ModalBottomSheet) xem chi tiết phòng, trạng thái tiếp nhận từ Partner và nút dẫn đường AR tới từng khách sạn.
  - 4 Accordion mặc định thu gọn: **Lịch trình đã chốt**, **Liên hệ & Hành khách**, **Chi tiết giá và giao dịch**, **Chính sách hủy & Hỗ trợ** + `ReviewBottomSheet` đồng bộ.
- **Màn hình Kết quả Thanh toán & Deep Link (`PaymentResultScreen.kt`, `AndroidManifest.xml`, `MainActivity.kt`, `BookingScreen.kt`, `TourBookingScreen.kt`):**
  - Hỗ trợ 5 trạng thái (`Đang đối soát / Polling`, `Thành công APPROVED`, `Thất bại FAILED / Mã lỗi 71`, `Đã hủy CANCELLED`, `Hết hạn / Chờ hoàn tiền EXPIRED & REFUND_PENDING`).
  - Xử lý quay lại qua deep link `travelmate://payment-result?...` (`launchMode="singleTop"`) lẫn tự động kiểm tra qua `ON_RESUME` khi khách quay lại từ trình duyệt Chrome.

---

## 2. Kết quả kiểm thử đã chạy sau chỉnh sửa

| Hạng mục kiểm thử | Lệnh / Nguồn | Kết quả thực tế |
|---|---|---|
| Backend Unit & MockMvc VNPay / Booking / PaymentController | `.\mvnw.cmd test "-Dtest=VnpayServiceAndPaymentVerificationTest,PaymentServiceTest,PaymentControllerTest,BookingCalculationTest,BookingPageControllerTest,ReviewServiceTest"` | **PASS 68/68** (0 Failures, 0 Errors, 0 Skipped) |
| Backend TripOrder Controller Integration | `.\mvnw.cmd test "-Dtest=TripOrderApiControllerTest"` | **PASS 3/3** (bao gồm Java RMI + SOLD_OUT + VNPay URL) |
| Customer App Kotlin & JVM Unit Tests | `.\gradlew.bat testDebugUnitTest compileDebugKotlin --console=plain` | **BUILD SUCCESSFUL** — **114/114 tests PASS** across 27 suites (`OrderManagementPolicyTest`: 9/9 PASS), đa kích thước `@Preview` (`320dp`, `360dp`, `393dp`/`fontScale 1.3f`, `412dp`) |
| Cô lập module AR (`com.travelmate.arnav`) | Kiểm tra import chéo sang `com.travelmate.android` | **PASS** — `0` tham chiếu chéo |
| Partner App tương thích Kotlin/Tests | `.\gradlew.bat testDebugUnitTest compileDebugKotlin --console=plain` (với `ANDROID_HOME` từ `travelmate-android/local.properties`) | **BUILD SUCCESSFUL** (không phát sinh lỗi) |
| Live API Tailscale (`100.64.214.6:8080`) & Local (`127.0.0.1:8080`) | JAR mới đang chạy (`PID 1768`, RMI `127.0.0.1:1098/1099`) | **PASS** — Customer `/bookings?includeTripStays=false` trả `41` đơn lẻ (tách khỏi `BK-TMNDFAM-5BC0A5` của `TripOrder #176`), `/bookings/479` & `/trip-orders/176` đủ dữ liệu; Partner trả `82` đơn đồng bộ `tripCode`; Admin Web `/admin/bookings/479` & `/admin/trip-orders/176` HTTP `200` |
| Cài APK lên POCO X7 Pro | — | **NOT RUN** (giữ đúng yêu cầu chưa cài APK lên điện thoại) |
| `TourReviewServiceTest` (test tích hợp sẵn có) | Chạy cùng đợt 1 | **1 FAILURE** (HTTP 400 ở `POST /api/v1/trip-orders` trên DB live; không sửa mã test cũ ngoài phạm vi) |
| `TourStage5And7And8LifecycleIntegrationTest` | Không chạy lại | **NOT RUN** (tránh tạo thêm dữ liệu thử nghiệm vào tài khoản `user@travelmate.vn` trên MySQL live) |

---

## 3. Ghi chú dữ liệu hiển thị (User `user@travelmate.vn`)
- MySQL hiện còn lưu `80` dòng Booking (`41` độc lập + `39` thuộc `TripOrder`) và `39` dòng `TripOrder` (trong đó có `38` Booking và `36` `TripOrder` sinh ra từ các lần chạy test tích hợp trước đó như `KS Hủy Lịch *`, `KS Expiry *`, `TOUR-ADMCAN*`, `TOUR-EXP*`).
- Khách hàng trong Customer App được lọc hiển thị sạch qua `OrderManagementPolicy` để chỉ thấy đơn thực (`BK-TLP-STD-000479`, `TRP-DL3N2D-642CB8`, v.v.) mà không xóa dữ liệu lịch sử khỏi MySQL, Partner App hay Admin Web.
