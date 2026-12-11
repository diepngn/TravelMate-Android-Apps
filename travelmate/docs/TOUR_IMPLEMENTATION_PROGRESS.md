# TOUR_IMPLEMENTATION_PROGRESS.md — Tiến độ Hoàn thiện & Đồng bộ Module Tour (Giai đoạn 0–10)

Cập nhật: 2026-12-09

| Giai đoạn | Hạng mục | Trạng thái | Kết quả xác minh chính |
| :---: | :--- | :---: | :--- |
| **0** | Kiểm kê toàn bộ hệ thống & phân loại 5 nhóm | **Hoàn tất** | [TOUR_SYSTEM_AUDIT.md](file:///c:/Users/diepn/Downloads/TravelMate_DACN/travelmate/docs/TOUR_SYSTEM_AUDIT.md) |
| **1** | Chuẩn hóa Entity, Danh mục, Đa điểm đến, Cờ `stayIncludedInTourPrice`, Snapshot bất biến, Migration SQL | **Hoàn tất** | `TourCategory`, `tour_destinations`, [03_tour_ecosystem_schema_and_snapshots.sql](file:///c:/Users/diepn/Downloads/TravelMate_DACN/travelmate/docs/sql/03_tour_ecosystem_schema_and_snapshots.sql), `TourEcosystemStage1IntegrationTest` PASS |
| **2** | Admin Web Quản trị Tour, Lịch trình, Khởi hành, Chặng, Đơn tổng, Đánh giá, Doanh thu 3 luồng | **Hoàn tất** | 5 trang Thymeleaf mới + cập nhật `dashboard`, `bookings`, `booking-detail`, `vouchers`, `revenue`, `admin-sidebar`; `AdminTourWebControllerTest` PASS |
| **3 & 4** | Customer Android App — API/DTO + Luồng Tour đa chặng lưu trú dùng chung tồn kho phòng + Voucher + VNPay + Đơn lịch sử + Điều hướng 5 tab (`Trang chủ \| Lưu trú \| Tour \| Cẩm nang \| Đơn đặt`) & Profile tại header | **Hoàn tất** | `CustomerNavigationPolicy.kt`, `MainActivity.kt`, `HomeScreen.kt`, `ProfileScreen.kt`, `ToursScreen.kt`, `AccommodationsScreen.kt`, `TravelScreen.kt`, `TourDetailScreen`, `TourBookingScreen`, `TripOrderDetailScreen`, `MyBookingsScreen`, `AccommodationDetailScreen`; `50/50` unit test + `assembleDebug` PASS |
| **5** | TripOrder, Java RMI Loopback (`127.0.0.1:1099`/`1098`), Pessimistic Lock, Idempotency & Hết hạn giữ chỗ | **Hoàn tất** | `RmiTripBookingConcurrencyIntegrationTest` & `TourStage5And7And8LifecycleIntegrationTest` PASS |
| **6** | Partner Android App — Nhận diện đơn Tour, Tab `Từ Tour`, Chặn thu trùng 70%, Check-in/Check-out, Tab Tour liên kết | **Hoàn tất** | `PartnerModels.kt`, `PartnerApi.kt`, `PartnerComponents.kt`, `PartnerBookingsScreen.kt`, `PropertiesScreen.kt`; `assembleDebug` PASS |
| **7** | VNPay Return/IPN chữ ký `HMAC-SHA512`, chống trùng callback, chặn thanh toán trễ sau hạn giữ chỗ, Voucher theo phạm vi | **Hoàn tất** | `PaymentService.confirmUnifiedTripOrderPayment` + `PaymentController`; `PaymentServiceTest` + `TourStage5And7And8LifecycleIntegrationTest` PASS |
| **8** | Đồng bộ trạng thái 3 hệ thống + Hoàn tiền hủy lịch khởi hành + Doanh thu 3 luồng tách bạch (`@Transactional`) | **Hoàn tất** | `BookingService.markCompletedByPartner` -> `TripOrder.COMPLETED`; `RevenueService` `@Transactional(readOnly = true)` |
| **9** | AI Chatbot gợi ý Tour từ DB thật + AR Navigation `TOUR_MEETING_POINT` & Route Ribbon giữ nguyên | **Hoàn tất** | `ChatbotTourIntegrationTest`, `NavigationRouteServiceTest`, `CommonComponents.kt`, `TourDetailScreen.kt`, `TripOrderDetailScreen.kt` PASS |
| **10** | Kiểm thử toàn hệ thống Maven (`361/361`), Customer Android (`61/61`), Sửa lỗi đồng bộ giá & tồn kho Tour/Lưu trú/Partner, Cài đặt POCO X7 Pro + HTTP Live + Tailscale | **Hoàn tất** | `./mvnw.cmd package` (`361/361`), `gradlew testDebugUnitTest` (`61/61`), Customer & Partner APK cài trên `VCJRSCAAGI896X7T`, API live `127.0.0.1:8080` & `100.64.214.6:8080` OK |

## Tóm tắt File Thêm / Sửa Chính

- **Backend (`c:\Users\diepn\Downloads\TravelMate_DACN\travelmate`)**:
  - Entities & Repos: `TourCategory.java`, `TourCategoryRepository.java`, `Tour.java`, `TourStaySegment.java`, `TripOrder.java`, `TourBooking.java`, `Booking.java`, `BookingRepository.java`, `TourBookingRepository.java`, `TourReviewRepository.java`, `TripOrderRepository.java`.
  - Services & Controllers: `TourService.java`, `TourLinkService.java`, `TripBookingService.java`, `TourReviewService.java`, `BookingService.java`, `AccommodationService.java`, `AccommodationApiController.java`, `PaymentService.java`, `RevenueService.java`, `SettlementService.java`, `NotificationService.java`, `VoucherService.java`, `TourDataInitializer.java`, `TourApiController.java`, `TripOrderApiController.java`, `AdminTourApiController.java`, `PartnerApiController.java`, `PartnerDtos.java`, `AdminPageController.java`, `PaymentController.java`.
  - Admin Templates: `tours.html`, `tour-detail.html`, `trip-orders.html`, `trip-order-detail.html`, `tour-reviews.html`, cập nhật `dashboard.html`, `bookings.html`, `booking-detail.html`, `revenue.html`, `vouchers.html`, `admin-sidebar.html`.
  - Tests mới/cập nhật: `TourEcosystemStage1IntegrationTest.java`, `AdminTourWebControllerTest.java`, `TourStage5And7And8LifecycleIntegrationTest.java`, `TourRoomSyncAndInventoryIntegrationTest.java`, `TourDepartureAvailabilityIntegrationTest.java`, `RmiTripBookingConcurrencyIntegrationTest.java`, `TourApiControllerTest.java`, `TripOrderApiControllerTest.java`, `TripOrderPaymentVoucherCancelTest.java`, `ChatbotTourIntegrationTest.java`, `UserPortalFlowTemplateTest.java`.
- **Customer Android (`C:\Users\diepn\AndroidStudioProjects\TravelMate-Android-Apps\travelmate-android`)**:
  - Phân hệ Tour & Lưu trú: `ApiModels.kt`, `TourBookingSelectionPolicy.kt` (mới), `TourBookingSelectionPolicyTest.kt` (mới), `TourDepartureSelectionPolicy.kt`, `TravelMateApi.kt`, `ToursScreen.kt`, `TourDetailScreen.kt`, `TourBookingScreen.kt`, `TripOrderDetailScreen.kt`, `AccommodationDetailScreen.kt`, `MyBookingsScreen.kt`, `CommonComponents.kt`, `TourTripOrderModelsTest.kt`.
  - Điều hướng 5 tab & Truy cập Tài khoản tại Header: `CustomerNavigationPolicy.kt` (mới), `CustomerNavigationPolicyTest.kt` (mới), `MainActivity.kt`, `HomeScreen.kt`, `ProfileScreen.kt`, cập nhật `rememberSaveable` giữ bộ lọc tại `ToursScreen.kt`, `AccommodationsScreen.kt`, `TravelScreen.kt`.
- **Partner Android (`C:\Users\diepn\AndroidStudioProjects\TravelMate-Android-Apps\travelmate-partner`)**:
  - `PartnerModels.kt`, `PartnerApi.kt`, `PartnerComponents.kt`, `PartnerBookingsScreen.kt`, `PropertiesScreen.kt`, `PropertyDetailScreen.kt`.
- **Trạng thái Git & Lưu ý**:
  - Toàn bộ thay đổi đang ở nhánh `main` local (`TravelMate_DACN`, `TravelMate-Android-Apps`), chưa `commit`/`push` lên GitHub theo đúng yêu cầu.
  - Backend hiện có `POST /api/v1/auth/forgot-password` (quên mật khẩu) và `PUT /api/v1/profile` (cập nhật tên, tên ngắn, số điện thoại), chưa có endpoint riêng `/api/v1/auth/change-password` để đổi mật khẩu trực tiếp trong `ProfileScreen`.
