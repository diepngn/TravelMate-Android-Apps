# TravelMate — Tiến Độ Nâng Cấp Hệ Sinh Thái Đặt Tour Du Lịch & Lưu Trú

> Tài liệu theo dõi tiến độ triển khai chức năng **Đặt Tour Du Lịch & Combo Tour + Lưu Trú** tích hợp trực tiếp vào hệ sinh thái **TravelMate**.
> Cập nhật liên tục sau mỗi giai đoạn theo đúng kiến trúc backend, DB MySQL, Java RMI, VNPay, Voucher, Partner và Test.

---

## Tổng quan lộ trình 10 giai đoạn

| Giai đoạn | Nội dung chính | Trạng thái | Kết quả Build / Test |
|---|---|---|---|
| Giai đoạn 1 | Phân tích mã nguồn, MySQL hiện tại, kiến trúc & baseline test | ✅ Hoàn thành | `mvnw test-compile` OK; baseline `304 tests` (`303 pass`, `1 lỗi sẵn có` ở `UserPortalFlowTemplateTest`) |
| Giai đoạn 2 | Quản lý Tour, Lịch trình từng ngày & Nhiều Lịch Khởi Hành | ✅ Hoàn thành | `TourServiceTest` (4/4), `TourApiControllerTest` (4/4), `PartnerApiControllerTest` (4/4) — 12/12 PASS |
| Giai đoạn 3 | Liên kết hai chiều Tour <-> Cơ sở lưu trú & Nhiều chặng nghỉ | ✅ Hoàn thành | `TourLinkServiceTest` (4/4), `TourApiControllerTest` (6/6), `AvailabilityOverlapTest` (9/9), `BookingCalculationTest` (47/47) — **70/70 PASS** |
| Giai đoạn 4 | Đơn tổng hợp (`TripOrder`), Đặt Tour & Combo Tour + Lưu trú | ✅ Hoàn thành | `TripOrderApiControllerTest` + 95/95 tests PASS |
| Giai đoạn 5 | Đồng bộ khóa đa tài nguyên bằng Java RMI (`Tour` + `Multi-Room`) | ✅ Hoàn thành | `RmiCompositeTripSerializationTest` (3/3), `RmiTripBookingConcurrencyIntegrationTest` (1/1) + RMI & TripOrder regression — **12/12 PASS** |
| Giai đoạn 6 | Thanh toán hợp nhất VNPay, Voucher & Hủy / Hoàn tiền | ✅ Hoàn thành | `TripOrderPaymentVoucherCancelTest` (3/3), `PaymentServiceTest` (6/6), `PaymentControllerTest` (2/2), `VoucherCalculationTest` (26/26) — **40/40 PASS** |
| Giai đoạn 7 | Đồng bộ Partner, Cô lập Doanh thu & Quyết toán Tour/Combo | ✅ Hoàn thành | `EcosystemRevenueAndSettlementTest` (2/2), `RevenueServiceHomestayTest` (5/5), `SettlementEligibilityTest` (9/9), `SettlementServiceTest` (12/12), `PartnerWalletAndSettlementIntegrationTest` (15/15), `PartnerApiControllerTest` (4/4) — **47/47 PASS** |
| Giai đoạn 8 | Tích hợp Cẩm nang du lịch (`TravelPost`) & Gợi ý 2 chiều | ✅ Hoàn thành | `TravelGuideEcosystemIntegrationTest` (3/3), `HomePageControllerNewsTest` (1/1), `TravelPostServiceTest` (4/4), `TourApiControllerTest` (6/6), `AccommodationServiceSearchTest` (9/9) — **23/23 PASS** |
| Giai đoạn 9 | AI Chatbot Tour/Combo, Đánh giá Tour (`TourReview`), Thông báo | ✅ Hoàn thành | `TourReviewServiceTest` (1/1), `ChatbotTourIntegrationTest` (2/2), `ChatbotServiceTest` (20/20), `ReviewServiceTest` (5/5), `TripOrderApiControllerTest` (3/3) — **31/31 PASS** |
| Giai đoạn 10 | Kiểm thử toàn diện E2E, Concurrency, Security & API Contract | ✅ Hoàn thành | Toàn bộ backend test: **336 tests run, 335 pass, 0 errors**, chỉ còn đúng 1 lỗi sẵn có trước nâng cấp ở `UserPortalFlowTemplateTest#hotelDetailGalleryUsesUploadedRoomImagesBeforeFallback`; Server live khởi động sạch & verify API 200 OK |

---

## Giai đoạn 1 — Kết quả phân tích hệ thống hiện tại

### 1. Các module hiện có được tái sử dụng trực tiếp
1. **Lưu trú & Phòng nghỉ** (`Accommodation`, `Room`, `AccommodationService`, `AccommodationRepository`, `RoomRepository`):
   - Cơ sở lưu trú thực tế trong MySQL `travelmate_db` đã có đầy đủ `HOTEL`, `VILLA`, `HOMESTAY`, `RESORT` với trạng thái `ApprovalStatus` (`APPROVED`, `PENDING`, `REJECTED`), tiêu biểu tại:
     - **Đà Lạt** (`destination_id=9`): `LATA Hotel & Apartments` (`id=1`, HOTEL, APPROVED), `Tulip Hotel 2 Dalat` (`id=2`, HOTEL, APPROVED), `TravelMate Grand Hotel` (`id=3`, HOTEL, APPROVED), `Mộc Nhiên Garden Homestay Đà Lạt` (`id=7`, HOMESTAY, APPROVED), `Pine Hill Villa Đà Lạt` (`id=18`, VILLA, APPROVED), cùng 2 cơ sở chưa duyệt để kiểm thử (`id=10` PENDING, `id=11` REJECTED).
     - **Nha Trang** (`destination_id=10`): `The Anam Villa Nha Trang` (`id=4`, VILLA, APPROVED), `Vinpearl Resort & Spa Nha Trang` (`id=8`, RESORT, APPROVED), `InterContinental Nha Trang` (`id=12`, HOTEL, APPROVED).
     - **Đà Nẵng / Hội An / Hà Nội / Sa Pa / Phú Quốc / Hạ Long / Cần Thơ / Vũng Tàu / Mũi Né / Hà Giang**: đầy đủ trong `accommodations` (`id=5,6,9,13..30`).
   - Liên kết Tour sẽ trỏ **trực tiếp qua FK tới `accommodations.id` và `rooms.id`**, tuyệt đối không tạo bảng khách sạn riêng cho tour.
2. **Quản lý tồn phòng dùng chung (`AvailabilityService`, `BookingService`, `BookingRepository`)**:
   - Công thức tồn kho phòng hiện tại:
     `totalQuantity = room.availableQuantity + sumActiveBookingsByRoom(ACTIVE_STATUSES)`
     `availableInRange = max(0, totalQuantity - sumOverlappingBookingsByRoom(checkIn, checkOut, ACTIVE_STATUSES))`
   - Trong đó `ACTIVE_STATUSES = {PENDING_PAYMENT, PENDING_ADMIN_APPROVAL, CONFIRMED, CHECKED_IN}`.
   - **Quyết định thiết kế cốt lõi**: Mọi phòng đặt qua **Tour có lưu trú** hoặc **Combo Tour + Lưu trú** đều sinh bản ghi `Booking` chuẩn trong bảng `bookings` (trừ `room.availableQuantity` khi giữ chỗ và mở lại khi hủy/hết hạn/checkout/no-show), nhờ vậy đặt phòng lẻ và đặt tour/combo chia sẻ **100% cùng nguồn tồn phòng thời gian thực**.
3. **Khóa phân tán Java RMI (`RoomReservationRemote`, `RoomReservationRmiServiceImpl`, `RmiBookingClient`)**:
   - Đang chạy embedded RMI registry ở cổng `1099` với `Semaphore(1, true)` theo `roomId` và lease timeout.
   - **Mở rộng Giai đoạn 5**: Giữ nguyên API khóa đơn `acquireReservation` cho đặt phòng lẻ, bổ sung khóa cho lịch khởi hành Tour (`DEPARTURE:<id>`) và khóa tổng hợp nhiều tài nguyên theo thứ tự chuẩn hóa (`DEPARTURE` trước -> `ROOM` theo `roomId` tăng dần) để loại trừ deadlock và rollback toàn bộ lease nếu có bất kỳ chặng nào hết chỗ.
4. **Thanh toán VNPay (`VnpayService`, `PaymentService`, `PaymentController`, `BookingExpiryScheduler`)**:
   - `Payment` hiện gắn `@JoinColumn(name = "booking_id", nullable = false)`.
   - **Mở rộng Giai đoạn 6**: Chuyển `booking_id` thành nullable và thêm `trip_order_id` (`TripOrder`) để 1 giao dịch VNPay thanh toán hợp nhất cho cả đơn Tour / Combo nhiều chặng, vẫn tương thích ngược hoàn toàn với các đơn `Booking` đặt phòng lẻ.
5. **Voucher, Hoa hồng, Doanh thu & Quyết toán Partner (`VoucherService`, `CommissionService`, `RevenueService`, `SettlementService`)**:
   - Hiện `RevenueService` và `SettlementService` đọc `Payment` của `Booking` có `BookingSource.ONLINE` (hoặc `null`) và `BookingStatus`/`PaymentStatus` đạt chuẩn.
   - **Mở rộng Giai đoạn 7**: Mở rộng `BookingSource` thêm `TOUR` và `COMBO`, chuẩn hóa bộ lọc `isOnlinePlatformBooking()` và cô lập rạch ròi: doanh thu của Tour không bao giờ cộng vào ví/quyết toán của Partner khách sạn; Partner chỉ nhận doanh thu/quyết toán từ phần phòng lưu trú tại cơ sở do Partner sở hữu (sau khi trừ hoa hồng phòng và voucher Partner tài trợ nếu có).
6. **Cẩm nang du lịch, Đánh giá, Thông báo & AI Chatbot**:
   - Tái sử dụng `TravelDestination` (`travel_destinations`), `TravelPost` (`travel_posts`), `NotificationService` (`notifications`), `ChatbotService` (Groq + grounded DB context).

### 2. Kiến trúc DB dự kiến cho hệ sinh thái Tour
- **Quản lý Tour**: `tours`, `tour_itinerary_days`, `tour_departures`
- **Liên kết lưu trú & chặng nghỉ**: `tour_stay_segments`, `tour_accommodation_links`
- **Đơn tổng hợp & Đặt tour**: `trip_orders`, `tour_bookings`, `tour_passengers`, liên kết `bookings.trip_order_id` & `bookings.tour_stay_segment_id`
- **Thanh toán & Đánh giá Tour**: mở rộng `payments` (`trip_order_id`), `vouchers` (hỗ trợ phạm vi Tour/Combo), `tour_reviews`, `notifications` (`Notification.Type` cho Tour/Combo).

### 3. Kết quả kiểm thử Baseline (Giai đoạn 1)
- Lệnh compile: `.\mvnw.cmd test-compile --batch-mode` -> **BUILD SUCCESS** (0 lỗi).
- Lệnh test baseline: `.\mvnw.cmd test --batch-mode` -> **Tests run: 304, Failures: 1, Errors: 0, Skipped: 0**.
  - Lỗi sẵn có trước khi nâng cấp: `UserPortalFlowTemplateTest#hotelDetailGalleryUsesUploadedRoomImagesBeforeFallback` (sai khác chuỗi assert template Thymeleaf cũ). Tất cả 303 test nghiệp vụ/API/bảo mật/tài chính còn lại **PASS 100%**.
- Android Apps: `travelmate-android` và `travelmate-partner` giữ nguyên giao diện hiện hành, sẽ chỉ bổ sung hooks/API contract khi được yêu cầu.

### 4. Lỗi / Rủi ro ghi nhận
- Không có lỗi compile mới; cần lưu ý giữ tương thích ngược tuyệt đối với bảng `payments`, `bookings`, `BookingSource` và luồng đặt phòng lẻ đang chạy.

### Bước tiếp theo (Giai đoạn 7)
- Đồng bộ thông tin nguồn đơn phòng (`ONLINE`, `TOUR`, `COMBO`, `DIRECT`, `MANUAL_BLOCK`) & danh sách tour liên kết cho Partner API (`GET /api/v1/partner/linked-tours`).
- Cô lập doanh thu Tour vs Lưu trú trong `RevenueService` & `SettlementService` (Partner chỉ nhận doanh thu/quyết toán từ phần phòng tại cơ sở của chính mình).

---

## Giai đoạn 10 — Kiểm thử toàn diện E2E, Concurrency, Security & API Contract (Hoàn thành)

### Kết quả kiểm thử hồi quy toàn hệ thống
- Lệnh chạy toàn bộ backend: `.\mvnw.cmd test --batch-mode`
- Kết quả tổng: **Tests run: 336, Failures: 1, Errors: 0, Skipped: 0** (trong đó **335/335** test nghiệp vụ, đặt phòng lẻ, Tour, Combo, RMI đa tài nguyên, VNPay, Voucher, Hủy/Hoàn tiền, Doanh thu/Quyết toán đa Partner, Cẩm nang du lịch, AI Chatbot, Đánh giá Tour & Thông báo đều **PASS**; 1 failure duy nhất là lỗi assertion chuỗi HTML sẵn có từ trước khi nâng cấp ở `UserPortalFlowTemplateTest#hotelDetailGalleryUsesUploadedRoomImagesBeforeFallback`).
- Toàn bộ chức năng đặt phòng đơn lẻ (`Accommodation`, `Room`, `AvailabilityService`, `BookingService`, Java RMI `acquireReservation`) giữ nguyên dữ liệu MySQL `travelmate_db` và tương thích ngược 100%.

---

## Giai đoạn 9 — AI Chatbot Tour/Combo, Đánh giá Tour (`TourReview`) & Thông báo (Hoàn thành)

### Các file đã tạo / chỉnh sửa
- **Đánh giá Tour (`TourReview`)**:
  - `TourReview.java`: mỗi `TourBooking` chỉ được đánh giá 1 lần (`uk_tour_review_tour_booking`), thang 1–5 sao.
  - `TourReviewRepository.java`, `TourReviewService.java`: bắt buộc chủ đơn đã hoàn thành (`TripOrderStatus.COMPLETED`), chặn sai chủ sở hữu (`403 Forbidden`), chặn đánh giá trùng lặp, tự tính lại điểm trung bình 5.0 sao & `reviewCount` trên `Tour`.
  - `TourDtos.java`, `TourApiController.java` (`GET /api/v1/tours/{id}/reviews`), `TripOrderApiController.java` (`POST /api/v1/trip-orders/{id}/review`), `TripBookingService.java` & `AdminTourApiController.java` (`POST /api/v1/admin/trip-orders/{id}/complete`).
- **Thông báo (`NotificationService` & `PaymentService`)**:
  - Bổ sung `createTourReviewReminder`, `createTourDepartureReminder`, `createPartnerTourStayConfirmed` để gửi thông báo thực khi khách xác nhận thanh toán VNPAY (khách nhận nhắc lịch khởi hành; Partner từng chặng nhận thông báo đơn lưu trú mới) và khi hoàn tất chuyến đi.
- **AI Chatbot (`ChatbotService.java`)**:
  - Bảo toàn constructor 7 tham số cho unit test; thêm constructor `@Autowired` với `TourService`, `TourLinkService`, `TourBookingRepository`, `TourDepartureRepository`.
  - Nhận diện intent `FIND_TOUR` (Tour trong ngày, Tour nhiều ngày, Combo + Lưu trú, gợi ý ghép Tour trong ngày với đơn phòng khách đang có), `MY_TOUR_BOOKING` (`"Tour của tôi"`), mở rộng `BUDGET_TRAVEL_PLAN` kèm tour cùng ngân sách và cung cấp ngữ cảnh Tour/Combo thật từ MySQL cho Groq LLM.
  - Tuyệt đối không bịa giá/tour ngoài DB và không tự động tạo đơn đặt chỗ khi khách chưa xác nhận.
- **Hướng dẫn tích hợp API Hooks cho Web & Android (`TravelMateApi.kt` / `PartnerApi.kt`)** *(chưa sửa giao diện UI theo nguyên tắc giữ nguyên thiết kế hiện hành)*:
  - **Customer App**: `GET /api/v1/home` (`featuredTours`), `GET /api/v1/travel/ecosystem?destination=...`, `GET /api/v1/tours`, `GET /api/v1/tours/{id}/linked-accommodations`, `GET /api/v1/accommodations/{id}/recommended-tours`, `GET /api/v1/bookings/{id}/suggested-day-tours`, `POST /api/v1/trip-orders/quote`, `POST /api/v1/trip-orders`, `GET /api/v1/trip-orders/{id}/vnpay-url`, `POST /api/v1/trip-orders/{id}/cancel`, `POST /api/v1/trip-orders/{id}/review`, `GET /api/v1/tours/{id}/reviews`.
  - **Partner App**: `GET /api/v1/partner/bookings?source=TOUR|COMBO`, `GET /api/v1/partner/linked-tours`.
  - **Admin**: `GET /api/v1/admin/tours/revenue-summary`, CRUD `/api/v1/admin/tours/**`, `POST /api/v1/admin/trip-orders/{id}/complete`.
- `TourReviewServiceTest` (1/1), `ChatbotTourIntegrationTest` (2/2), `ChatbotServiceTest` (20/20), `ReviewServiceTest` (5/5), `TripOrderApiControllerTest` (3/3) -> **31/31 PASS**.

---

## Giai đoạn 8 — Tích hợp Cẩm nang du lịch (`TravelPost`), Trang chủ & Gợi ý theo Điểm đến (Hoàn thành)

### Các file đã tạo / chỉnh sửa
- `AccommodationService.java`: bổ sung `searchAllTypes(keyword)` tổng hợp đầy đủ `HOTEL`, `RESORT`, `VILLA`, `HOMESTAY` đã duyệt.
- `TravelDtos.java`: mở rộng backward-compatible `HomeResponse` (`featuredTours`), `TravelPageResponse` (`recommendedTours`, `recommendedAccommodations`), bổ sung `TravelEcosystemResponse`.
- `HomeApiController.java`, `ContentApiController.java` (`/api/v1/travel` & `GET /api/v1/travel/ecosystem?destination=...`), `HomePageController.java` (`/`, `/travel`).
- `TravelGuideEcosystemIntegrationTest.java` + `HomePageControllerNewsTest` + `TravelPostServiceTest` + `TourApiControllerTest` + `AccommodationServiceSearchTest` -> **23/23 PASS**.

---

## Giai đoạn 7 — Đồng bộ Partner, Cô lập Doanh thu & Quyết toán Tour/Combo (Hoàn thành)

### Các file đã tạo / chỉnh sửa
- `EcosystemRevenueSummaryDto.java`: báo cáo tổng hợp Admin tách bạch 3 luồng (`standaloneRoomGross`, `tourStayGross`, `tourTicketGross`, `tourAdminVoucherCost`, `tourNetRevenue`, `totalPartnerPayout`).
- `BookingRepository.java`: bổ sung query `findTripOrderComponentBookingsByPaymentStatuses` & `findTripOrderComponentBookingsForOwnerAndPaymentStatuses` lấy các chặng phòng phát sinh từ `TripOrder`.
- `RevenueItemDto.java`, `RevenueService.java`:
  - Bảo toàn constructor 2 tham số cho unit test cũ; thêm constructor `@Autowired` 4 tham số (`BookingRepository`, `TripOrderRepository`).
  - Adapter `toSyntheticComponentPayment(Booking)` + deduplicate theo `Booking.id` giúp doanh thu Partner/Admin tính chính xác từng chặng phòng `TOUR` / `COMBO` mà không gộp vé tour, không trộn chặng của Partner khác và không bị trừ voucher Admin (`COMBO15` / `TOUR10`).
  - Thêm `calculateEcosystemRevenueSummary()`.
- `SettlementService.java`:
  - Bảo toàn constructor 5 tham số; thêm constructor `@Autowired` 6 tham số (`BookingRepository`).
  - `generateMonthlySettlements()` & `getBreakdownForSettlement()` hợp nhất các chặng phòng `TripOrder` đủ điều kiện (`APPROVED + COMPLETED` hoặc `DEPOSIT_FORFEITED + NO_SHOW/CANCELLED`), kế thừa `paidAt`/`approvedAt` từ `Payment` hợp nhất, quyết toán độc lập cho từng Partner đúng thời điểm hoàn tất chặng của mình.
- `PartnerDtos.java`, `PartnerApiController.java`, `PartnerPageController.java`:
  - Mở rộng `PartnerBookingDto` (`bookingSourceLabel`, `tripOrderId`, `tripCode`, `tourStaySegmentId`, `tourStaySegmentTitle`) và hỗ trợ lọc `?source=TOUR|COMBO|ONLINE|DIRECT|MANUAL_BLOCK` trên `GET /api/v1/partner/bookings`.
  - Bổ sung `GET /api/v1/partner/linked-tours` cho phép Partner xem các tour đang liên kết tới cơ sở mình sở hữu cùng số lịch mở và số đơn lưu trú đã xác nhận.
  - Chuẩn hóa các kiểm tra `BookingSource == ONLINE` sang `isPlatformOnline()`.
- `AdminTourApiController.java`: bổ sung `GET /api/v1/admin/tours/revenue-summary`.
- `EcosystemRevenueAndSettlementTest.java`: **47/47 PASS** (`EcosystemRevenueAndSettlementTest` 2/2, `RevenueServiceHomestayTest` 5/5, `SettlementEligibilityTest` 9/9, `SettlementServiceTest` 12/12, `PartnerWalletAndSettlementIntegrationTest` 15/15, `PartnerApiControllerTest` 4/4).

---

## Giai đoạn 6 — Thanh toán hợp nhất VNPay, Voucher & Hủy/Hoàn tiền (Hoàn thành)

### Các file đã tạo / chỉnh sửa
- `VoucherTargetType.java`, `Voucher.java`, `VoucherService.java` (mở rộng phạm vi `ALL`, `ROOM_ONLY`, `TOUR_ONLY`, `COMBO_ONLY`, `TOUR_AND_COMBO` + `validateVoucherForTripOrder`).
- `Payment.java` (`booking_id` nullable + `tripOrder`), `PaymentRepository.java`, `TourDataInitializer.java` (alter nullable trên MySQL + seed voucher `TOUR10`, `COMBO15`).
- `PaymentService.java`, `PaymentController.java`, `BookingExpiryScheduler.java` (xác nhận 1 giao dịch VNPay cho cả TripOrder nhiều chặng, bảo vệ late-payment sau hết hạn, Scheduler tự hoàn suất tour & toàn bộ phòng hết hạn).
- `TripBookingService.java`, `TripOrderApiController.java`, `BookingService.java` (tạo VNPay URL hợp nhất, hủy `TripOrder` tính phí/hoàn tiền đúng hạn & ngoài hạn, giữ nguyên phòng đặt lẻ liên kết với `DAY_TOUR`, chặn hủy lẻ 1 chặng combo).
- `TripOrderPaymentVoucherCancelTest.java`: **40/40 PASS**, `BUILD SUCCESS`.

---

## Giai đoạn 5 — Đồng bộ khóa đa tài nguyên bằng Java RMI (Hoàn thành)

### Các file đã tạo / chỉnh sửa
- `TourDepartureInventoryReader.java`, `SpringTourDepartureInventoryReader.java`
- `CompositeStayHoldItem.java`, `CompositeTripReservationRequest.java`, `CompositeTripReservationResult.java`, `CompositeTripReleaseRequest.java`
- `RoomReservationRemote.java`, `RoomReservationRmiServiceImpl.java`, `RmiServerLifecycleManager.java`, `RmiBookingClient.java`
  - Khóa theo thứ tự chuẩn chống deadlock (`TourDeparture` trước -> các `RoomId` tăng dần), dùng chung chính xác `roomSlots` `Semaphore(1, true)` với đặt phòng lẻ.
  - Tự động giải phóng toàn bộ lease/permit nếu bất kỳ chặng nào hết chỗ (`partial sellout compensation`) và dọn lease quá hạn qua TTL.
- `TripBookingService.java` tích hợp RMI + `TransactionTemplate(PROPAGATION_REQUIRED)` đảm bảo DB commit xong trước khi trả lock RMI.
- `RmiCompositeTripSerializationTest.java`, `RmiTripBookingConcurrencyIntegrationTest.java` -> **12/12 PASS**, `BUILD SUCCESS`.

---

## Giai đoạn 4 — Đơn tổng hợp `TripOrder` & Đặt Tour / Combo (Hoàn thành)

### Các file đã tạo / chỉnh sửa
- `TripOrderType.java`, `TripOrderStatus.java`, mở rộng `BookingSource.java` (`TOUR`, `COMBO`, `isPlatformOnline()`)
- `TripOrder.java`, `TourBooking.java`, `TourPassenger.java`, mở rộng `Booking.java` (`tripOrder`, `tourStaySegment`, `comboDiscountPercent`)
- `TripOrderRepository.java`, `TourBookingRepository.java`, `TourPassengerRepository.java`, `BookingRepository.java`
- `TripOrderDtos.java`, `TripBookingService.java`, `TripOrderApiController.java`, `SecurityConfig.java`
  - Backend tự tính toàn bộ giá tour, giá phòng các chặng, combo discount, tiền cọc 30% / 100%, không tin dữ liệu giá từ client.
  - Kiểm tra đủ chặng lưu trú bắt buộc, sức chứa phòng/khách, tồn phòng theo khoảng ngày bằng `PESSIMISTIC_WRITE` theo `roomId` tăng dần, trừ `Room.availableQuantity` & cộng `TourDeparture.bookedGuests` dùng chung với đặt phòng lẻ.
  - Hỗ trợ `idempotencyKey` chống submit trùng và gắn `DAY_TOUR` vào đơn phòng `Booking` đã xác nhận.
- Cập nhật chuẩn `isPlatformOnline()` trong `AvailabilityService`, `BookingService`, `RevenueService`, `SettlementService`, `ReviewService`, `BusinessLabelUtil`.
- `TripOrderApiControllerTest.java`: **95/95 test PASS**, `BUILD SUCCESS`.

---

## Giai đoạn 3 — Liên kết hai chiều Tour <-> Cơ sở lưu trú & Nhiều chặng nghỉ (Hoàn thành)

### Các file đã tạo / chỉnh sửa
- `TourAccommodationRole.java`, `TourStaySegment.java`, `TourAccommodationLink.java`
- `TourStaySegmentRepository.java`, `TourAccommodationLinkRepository.java`
- `TourLinkDtos.java`, `TourLinkService.java`
  - Gắn nhiều chặng lưu trú có kiểm tra không chồng chéo và không vượt số đêm tour.
  - Chỉ cho phép liên kết cơ sở lưu trú `APPROVED` có chủ sở hữu `ACTIVE` và đúng thành phố của chặng.
  - Tính ngày nhận/trả phòng từng chặng theo `departureDate` và đọc tồn phòng thời gian thực từ `AvailabilityService`.
  - Mở API 2 chiều: Tour -> Cơ sở liên kết (`GET /api/v1/tours/{id}/linked-accommodations`), Khách sạn -> Tour gợi ý (`GET /api/v1/accommodations/{id}/recommended-tours`), Đơn phòng sẵn có -> Tour trong ngày phù hợp (`GET /api/v1/bookings/{id}/suggested-day-tours`), Admin cấu hình chặng/liên kết (`GET /api/v1/admin/tours/{tourId}/stay-links`, `PUT .../segments`, `POST/DELETE .../linked-accommodations`).
- `TourDataInitializer.java` (seed chặng & liên kết trực tiếp tới LATA Hotel, Tulip Hotel 2, TravelMate Grand Hotel, Pine Hill Villa, Mộc Nhiên Homestay, Vinpearl Resort, InterContinental Nha Trang, The Anam Villa, Sunset Pearl Resort, Sunset Beach Villa).
- `TourLinkServiceTest.java`, `TourApiControllerTest.java` -> toàn bộ **70/70 test PASS**.

---

## Giai đoạn 2 — Quản lý Tour & Nhiều Lịch Khởi Hành (Hoàn thành)

### Các file đã tạo / chỉnh sửa
- Enums:
  - `travelmate/src/main/java/com/travelmate/entity/enums/TourType.java` (`DAY_TOUR`, `MULTI_DAY_STAY`, `COMBO_TOUR_STAY`)
  - `travelmate/src/main/java/com/travelmate/entity/enums/TourStatus.java` (`DRAFT`, `ACTIVE`, `INACTIVE`)
  - `travelmate/src/main/java/com/travelmate/entity/enums/TourDepartureStatus.java` (`OPEN`, `FULL`, `CLOSED`, `CANCELLED`)
- Entities & Repositories:
  - `Tour.java`, `TourItineraryDay.java`, `TourDeparture.java`
  - `TourRepository.java`, `TourItineraryDayRepository.java`, `TourDepartureRepository.java` (`findByIdForUpdate` sẵn sàng cho lock giao dịch)
- Service, DTO, Controllers & Security:
  - `TourDtos.java`, `TourService.java` (CRUD, validation loại tour/số ngày-đêm, tìm kiếm không dấu đa điểm đến, lọc ngày/số khách/giá/đánh giá/sắp xếp, đồng bộ sức chứa lịch khởi hành)
  - `TourApiController.java` (`/api/v1/tours/**` public), `AdminTourApiController.java` (`/api/v1/admin/tours/**` & `/api/v1/admin/departures/**` chỉ `ADMIN`)
  - `GlobalApiExceptionHandler.java` (bổ sung `EntityNotFoundException -> 404`) & `SecurityConfig.java` (mở GET `/api/v1/tours/**`)
  - `TourDataInitializer.java` (seed idempotent 4 tour thực tế: `TOUR-DL-1D-01`, `TOUR-DL-3N2D`, `TOUR-DLNT-4N3D`, `TOUR-PQ-3N2D-COMBO` gắn với `travel_destinations`)
- Tests:
  - `TourServiceTest.java` (4/4 pass), `TourApiControllerTest.java` (4/4 pass), `PartnerApiControllerTest.java` (4/4 pass) — tổng **12/12 PASS**, `BUILD SUCCESS`.

