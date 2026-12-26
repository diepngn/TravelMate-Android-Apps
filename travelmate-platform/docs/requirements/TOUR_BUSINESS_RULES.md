# TOUR_BUSINESS_RULES.md — Quy tắc Nghiệp vụ Hệ sinh thái Tour

Cập nhật: 2026-12-14

## 1. Hiển thị & Quản trị Tour

1. Chỉ Tour ở trạng thái `TourStatus.ACTIVE`, không phải mã dữ liệu test tạm (`TOUR-SLOT*`, `TOUR-EXP*`, `TOUR-ADMCAN*`, `TOUR-LC-*`) và có ít nhất 1 lịch khởi hành hợp lệ (`isCustomerVisibleDeparture`) mới xuất hiện trên màn hình tìm kiếm Customer App, Customer Web (`/`, `/tours`), gợi ý theo cơ sở lưu trú (`TourLinkService.getRecommendedToursForAccommodation`) và AI Chatbot.
2. Không xóa cứng Tour đã phát sinh đơn đặt chỗ (`TourBooking`); thực hiện chuyển `TourStatus.INACTIVE` (xóa mềm) để bảo toàn lịch sử.
3. Không giảm `maxCapacity` của lịch khởi hành xuống thấp hơn `bookedGuests` đang giữ/đã xác nhận, và khóa đổi `departureDate` khi `bookedGuests > 0`.
4. Trên màn hình Đơn đặt của Customer Web (`/my-bookings`), tab **Lưu trú** chỉ hiển thị đơn lưu trú độc lập (`b.getTripOrder() == null`) để tránh lặp đơn thành phần vốn đã quản lý thống nhất trong tab **Tour & Combo**.

## 2. Đặt chỗ, Giá, Chặng lưu trú & Tồn kho dùng chung

1. **Backend là nguồn quyết định giá duy nhất**: client chỉ gửi lựa chọn (`tourId`, `departureId`, `adults`, `children`, `staySelections`, `voucherCode`, `paymentOption`); toàn bộ tổng tiền, giảm giá, cọc 30% hay thanh toán 100% do `TripBookingService` tính và lưu bất biến.
2. **Không tính tiền phòng hai lần**: nếu `TourStaySegment.stayIncludedInTourPrice = true`, hệ thống vẫn trừ tồn kho `rooms.available_quantity` và tạo `Booking` cho Partner check-in/check-out nhưng tính tiền phòng riêng = `0đ`, `commission = 0đ`, `payout = 0đ` và đánh dấu `paidInTripOrder = true`/`stayIncludedInTourPrice = true` để Partner không thu lại tại quầy.
3. **Tồn kho phòng dùng chung**: mọi đơn phòng từ `TripOrder` và đơn đặt phòng lẻ trừ/hoàn trên cùng cột `rooms.available_quantity` với kiểm soát Pessimistic Lock + RMI Coordinator (`127.0.0.1:1099`/`1098`). Không thể bán phòng cuối cho cả 2 khách cùng lúc.
4. **Ràng buộc đối tác lưu trú**: chỉ liên kết và mở bán phòng thuộc cơ sở `APPROVED`, phòng `APPROVED` và `availableForBooking = true`, tổng sức chứa các phòng được chọn đủ cho `adults + children`. Partner không thể khóa phòng khi có đơn `TripOrder` đang giữ chỗ `PENDING_PAYMENT`, cũng không thể hạ `capacity` dưới số khách của các chặng `TripOrder` sắp tới.

## 3. Voucher, Thanh toán & Hoàn hủy

1. **Phạm vi Voucher (`VoucherTargetType`)**: áp dụng đúng phạm vi `ALL`, `TOUR_ONLY`, `ROOM_ONLY`, `COMBO_TOUR_STAY`; kiểm tra trạng thái hoạt động, thời hạn và `minOrderAmount` trước khi trừ tiền.
2. **Thời hạn giữ chỗ & Callback VNPAY**:
   - Mặc định giữ chỗ tạm `15` phút (`expire_at`). Hết hạn nhưng chưa thanh toán, `BookingExpiryScheduler` (mỗi 60s) giải phóng suất Tour và hoàn trả phòng đúng 1 lần.
   - Mọi callback `vnpay-ipn` và `vnpay-return` phải qua xác thực chữ ký `HMAC-SHA512` và đối chiếu `vnp_Amount`. Callback trùng lặp trả `RspCode = "02"` (idempotent). Callback thành công đến sau khi đơn đã hết hạn/hủy chuyển sang `PaymentStatus.REFUND_PENDING`, giải phóng chỗ và không xác nhận lại đơn.
3. **Chính sách hủy & hoàn tiền**:
   - Khách hủy trước mốc `freeCancelHoursBefore` snapshot (mặc định 72 giờ): hoàn 100%; sau mốc này: giữ lại phí theo chính sách đã chụp trên `TripOrder`. Không được hủy từng chặng phòng lẻ rời rạc bên trong `TripOrder` từ Customer App.
   - Admin hủy lịch khởi hành: chuyển toàn bộ đơn bị ảnh hưởng sang `CANCELLED` + `REFUND_PENDING` với `refundAmount = paidAmount` (100%), hoàn trả tồn kho phòng và thông báo Partner.

## 4. Chatbot AI & AR Navigation

1. AI Chatbot chỉ tư vấn giá và số suất dựa trên kết quả truy vấn DB thật (`TourService`), không bịa dữ liệu.
2. AR Navigation chỉ khởi tạo dẫn đường OpenRouteService khi `TourDeparture` hoặc `Accommodation` có tọa độ xác thực hợp lệ (`coordinateVerified = true`, khác `0,0`). Loại điểm đến chuẩn: `"TOUR_MEETING_POINT"` và `"ACCOMMODATION"`.
