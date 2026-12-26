# TravelMate Mobile (`travelmate-mobile`)

Thư mục ứng dụng di động Android gốc viết bằng **Kotlin + Jetpack Compose** trong Monorepo **TravelMate**:

1. **`travelmate-android/`** — **TravelMate Customer App** (`com.travelmate.android`):
   - Đặt phòng lưu trú & Đặt Tour / Combo lưu trú (áp dụng chính sách giá trẻ em dưới 16 tuổi).
   - Đăng nhập Email / Google Sign-In (`Google Identity Services`) + tự động vào Trang chủ sau video khởi động.
   - Tải ảnh công khai (`/media/<category>/{demo,uploads}/...`) và ảnh đại diện riêng tư (`/media/private/avatars/...` có `Authorization: Bearer`) qua Coil `ImageLoader`.
   - AI AR Navigation (`ARCore Geospatial` + `OpenRouteService` Map-Aligned Route Ribbon) & AI Chatbot.
   - Thanh toán VNPAY Sandbox qua Deep Link `travelmate://payment-result`.
2. **`travelmate-partner/`** — **TravelMate Partner App** (`com.travelmate.partner`):
   - Quản lý cơ sở lưu trú, loại phòng, upload hình ảnh (Backend lưu tập trung vào `storage/public/{accommodations,rooms}/uploads/`).
   - Quản lý đơn đặt, tồn kho phòng, ví đối tác, yêu cầu rút tiền & đối soát quyết toán.
   - Đăng nhập Partner Email / Google Sign-In + tự động vào Dashboard sau video khởi động.

---

## Cách mở trong Android Studio
- Mở riêng từng project **`C:\TravelMate_DACN\travelmate-mobile\travelmate-android`** hoặc **`C:\TravelMate_DACN\travelmate-mobile\travelmate-partner`** trong Android Studio để Gradle nhận diện đúng SDK và cấu hình `local.properties`.
