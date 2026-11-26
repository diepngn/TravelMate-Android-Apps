# 🚀 TravelMate Mobile Ecosystem — Customer & Partner Apps

[![Platform](https://img.shields.io/badge/Platform-Android-green.svg)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0+-purple.svg)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-Material3-blue.svg)](https://developer.android.com/jetpack/compose)
[![Backend](https://img.shields.io/badge/Backend-Spring_Boot_3-brightgreen.svg)](https://spring.io/)
[![Concurrency](https://img.shields.io/badge/Concurrency-Java_RMI_%2B_Serialization-orange.svg)](https://docs.oracle.com/javase/8/docs/technotes/guides/rmi/)

> Hệ sinh thái 2 ứng dụng di động độc lập dành cho **Khách du lịch (TravelMate Customer App)** và **Chủ cơ sở lưu trú (TravelMate Partner App)**, được xây dựng hoàn toàn bằng **Jetpack Compose**, **Material Design 3**, kết nối hệ thống **Spring Boot REST API** và cơ chế đồng thời **Java RMI Server** ngăn chặn tranh chấp phòng.

---

## 📱 Kiến trúc Hệ sinh thái (Ecosystem Architecture)

Tương tự như mô hình ứng dụng của các tập đoàn công nghệ lớn (như Grab phân tách Grab Khách & Grab Merchant), dự án **TravelMate** phân tách rõ rệt 2 ứng dụng chuyên biệt để tối ưu hóa trải nghiệm người dùng và luồng nghiệp vụ:

```
                      ┌───────────────────────────────────────────────┐
                      │            TravelMate Backend                 │
                      │  - Spring Boot REST API (Port 8080)           │
                      │  - Java RMI Registry Server (Port 1099)       │
                      │  - MySQL / JPA Database                       │
                      └──────────────▲─────────────────▲──────────────┘
                                     │                 │
              HTTP / REST (JWT Auth) │                 │ HTTP / REST (JWT Auth)
                                     │                 │
           ┌─────────────────────────┴────┐       ┌────┴──────────────────────────┐
           │   TravelMate (Customer App)  │       │ TravelMate Partner (Hotel App)│
           │  (Dành cho khách du lịch)    │       │  (Dành cho chủ cơ sở lưu trú) │
           ├──────────────────────────────┤       ├───────────────────────────────┤
           │ • Khám phá điểm đến & tour   │       │ • Bảng điều khiển kinh doanh  │
           │ • Tìm kiếm & lọc khách sạn   │       │ • Quản lý cơ sở & phòng nghỉ  │
           │ • Đặt phòng & thanh toán     │       │ • Chi tiết đơn đặt phòng      │
           │ • Bắt lỗi RMI Hết phòng (409)│       │ • Quản lý ví & doanh thu      │
           │ • Trợ lý du lịch AI Chatbot  │       │ • Thông tin đối tác & hỗ trợ  │
           └──────────────────────────────┘       └───────────────────────────────┘
```

---

## ✨ 1. TravelMate (Customer App) — `travelmate-android`

Ứng dụng dành cho du khách với giao diện hiện đại, trực quan, hỗ trợ lập kế hoạch và đặt phòng nhanh chóng:

- **Khám phá du lịch (Home & Travel):** Banner đề xuất điểm đến hot, danh mục du lịch sinh thái, biển đảo, văn hóa, gợi ý các tour và khách sạn hàng đầu.
- **Tìm kiếm & Đặt phòng thông minh:** Xem chi tiết cơ sở lưu trú, tiện ích, hình ảnh, đánh giá sao, bảng giá theo loại phòng.
- **Xử lý tranh chấp phòng thời gian thực (Java RMI Concurrency):**
  - Khi 2 khách hàng cùng đặt 1 phòng cuối cùng trong cùng mili-giây, RMI Server khóa luồng FIFO xử lý.
  - Người gửi trước nhận kết quả xác nhận bước tiếp đến thanh toán.
  - Người gửi sau nhận ngay thông báo lỗi HTTP 409 `Đã hết phòng! Phòng này vừa được khách hàng khác hoàn tất đặt` ngay tại giao diện.
- **Trợ lý AI Chatbot:** Tư vấn lịch trình du lịch, gợi ý địa điểm ăn uống, giải đáp thắc mắc thông minh.
- **Quản lý lịch sử chuyến đi:** Xem danh sách đơn đặt phòng, trạng thái thanh toán, mã đặt phòng.

---

## 🏨 2. TravelMate Partner (Partner App) — `travelmate-partner`

Ứng dụng chuyên nghiệp dành riêng cho chủ khách sạn, homestay, resort quản lý vận hành cơ sở lưu trú:

- **Bảng điều khiển kinh doanh (Dashboard):**
  - Thẻ chào đón đối tác với phong cách hiện đại.
  - 4 chỉ số KPI quan trọng: Tổng doanh thu, Số cơ sở hoạt động, Tổng đơn đặt, Đơn chờ duyệt.
  - Quick Actions: Thêm phòng, Xem lịch đặt, Đối soát tài chính.
- **Quản lý Cơ sở lưu trú & Phòng (Properties):**
  - Danh sách khách sạn kèm hình ảnh, địa chỉ, trạng thái mở bán (`ACTIVE`).
  - Trang chi tiết khách sạn: Danh sách các loại phòng, giá theo đêm, sức chứa, số phòng trống, nút bật/tắt nhận khách.
- **Quản lý Đơn đặt phòng (Bookings):**
  - Thiết kế thẻ đơn hàng tinh gọn: Mã đơn, tên phòng, ngày check-in/out, giá tiền và trạng thái.
  - **Bottom Sheet Chi tiết (Mượt mà):** Nhấn vào thẻ mở ngay bảng chi tiết hiển thị đầy đủ tên khách, số điện thoại, email, yêu cầu đặc biệt, mã giao dịch, ngày tạo.
  - Bộ lọc trạng thái: Tất cả / Chờ duyệt / Đã xác nhận / Hoàn thành / Đã hủy.
- **Tài chính & Doanh thu (Finance):**
  - Thẻ số dư ví khả dụng, doanh thu tháng này, tổng tiền đã rút.
  - Biểu đồ cột trực quan phân tích doanh thu 6 tháng gần nhất.
  - Lịch sử đối soát chi tiết từng đơn hàng, tiền phòng, phí sàn và số thực nhận.
  - Chức năng gửi yêu cầu Rút tiền về tài khoản ngân hàng.
- **Hiệu ứng đồ họa cao cấp (Jetpack Compose Animations):**
  - Shimmer Loading Skeleton khi tải dữ liệu.
  - AnimatedContent & AnimatedVisibility chuyển đổi trạng thái mượt mà.
  - Bo góc hiện đại, đổ bóng đa tầng (elevation shadow) và màu sắc chuyên nghiệp.

---

## 🛠️ Công nghệ sử dụng (Tech Stack)

| Thành phần | Công nghệ / Thư viện |
| :--- | :--- |
| **Ngôn ngữ** | Kotlin 2.0+ (100% Kotlin) |
| **Giao diện (UI)** | Jetpack Compose, Material 3, Material Icons Extended |
| **Bất đồng bộ (Async)** | Kotlin Coroutines, StateFlow, ViewModel Lifecycle |
| **Mạng (Network)** | Retrofit 2, OkHttp 3, Gson Converter |
| **Backend** | Spring Boot 3, Spring Security (JWT), Spring Data JPA |
| **Xử lý tranh chấp** | Java Remote Method Invocation (RMI) + Java Serialization |
| **Hệ điều hành hỗ trợ** | Android 8.0 (API 26) đến Android 15 (API 35) |

---

## 📂 Cấu trúc Thư mục (Directory Structure)

```
TravelMate-Android-Apps/
├── travelmate-android/                     # Ứng dụng Khách hàng
│   ├── app/
│   │   ├── src/main/
│   │   │   ├── AndroidManifest.xml
│   │   │   └── java/com/travelmate/android/
│   │   │       ├── data/local/             # SessionManager, SharedPreferences
│   │   │       ├── data/model/             # Data classes & API response models
│   │   │       ├── data/remote/            # ApiClient, TravelMateApi (Retrofit)
│   │   │       ├── ui/components/          # Reusable Compose components
│   │   │       ├── ui/screens/             # Home, Booking, Detail, Profile, AI
│   │   │       ├── ui/theme/               # Color, Typography, Shape
│   │   │       └── MainActivity.kt
│   │   └── build.gradle.kts
│   └── settings.gradle.kts
│
├── travelmate-partner/                     # Ứng dụng Đối tác / Khách sạn
│   ├── app/
│   │   ├── src/main/
│   │   │   ├── AndroidManifest.xml
│   │   │   └── java/com/travelmate/partner/
│   │   │       ├── data/local/             # SessionManager, Token storage
│   │   │       ├── data/model/             # Partner models (Stats, Finance, Booking)
│   │   │       ├── data/remote/            # ApiClient, PartnerApi (Retrofit)
│   │   │       ├── ui/components/          # Shimmer, Cards, BottomSheet, StatusBadges
│   │   │       ├── ui/screens/             # Dashboard, Properties, Bookings, Finance
│   │   │       ├── ui/theme/               # Emerald Partner Theme
│   │   │       └── MainActivity.kt
│   │   └── build.gradle.kts
│   └── settings.gradle.kts
│
└── README.md                               # Tài liệu hướng dẫn toàn diện
```

---

## 🔑 Tài khoản Thử nghiệm (Demo Credentials)

### 1. Dành cho Khách hàng (`travelmate-android`):
- **Email:** `user@travelmate.vn`
- **Mật khẩu:** `user123`

### 2. Dành cho Đối tác (`travelmate-partner`):
| Khách sạn / Cơ sở | Email đăng nhập | Mật khẩu |
| :--- | :--- | :--- |
| Khách sạn Mường Thanh Luxury | `partner@travelmate.vn` | `partner123` |
| Vinpearl Resort Nha Trang | `partner2@travelmate.vn` | `partner123` |
| Pullman Danang Beach Resort | `partner3@travelmate.vn` | `partner123` |
| InterContinental Hanoi Landmark | `partner4@travelmate.vn` | `partner123` |

---

## 🚀 Hướng dẫn Cài đặt & Chạy ứng dụng (Getting Started)

### Yêu cầu tiên quyết:
- **Android Studio:** Jellyfish / Koala / Ladybug hoặc mới hơn.
- **JDK:** Java 17 hoặc Java 21.
- **Backend Spring Boot:** Đang chạy tại cổng `8080` (RMI Registry cổng `1099`).

### Chạy trên Điện thoại thật qua cáp USB:
1. Bật **Tùy chọn cho nhà phát triển (Developer Options)** và **Gỡ lỗi qua USB (USB Debugging)** trên điện thoại.
2. Cắm cáp USB và mở terminal chuyển hướng cổng mạng:
   ```bash
   adb reverse tcp:8080 tcp:8080
   ```
3. Mở Android Studio, chọn thư mục `travelmate-android` hoặc `travelmate-partner`.
4. Nhấn **Run 'app'** (`Shift + F10`) để cài đặt và trải nghiệm!

---

## 👨‍💻 Tác giả (Author)

- **Sinh viên thực hiện:** Nguyễn Văn Điệp
- **GitHub:** [@diepnguyen5947-prog](https://github.com/diepnguyen5947-prog)
- **Đồ án:** TravelMate — Nền tảng Du lịch & Lưu trú thông minh
