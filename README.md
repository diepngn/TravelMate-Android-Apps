# 🚀 TravelMate Ecosystem — Backend, Web & Mobile Apps

[![Platform](https://img.shields.io/badge/Platform-Spring_Boot_%7C_React_%7C_Android-blue.svg)](https://github.com/diepnguyen5947-prog/TravelMate-Android-Apps)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0+-purple.svg)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-Material3-blue.svg)](https://developer.android.com/jetpack/compose)
[![Backend](https://img.shields.io/badge/Backend-Spring_Boot_3-brightgreen.svg)](https://spring.io/)
[![Frontend](https://img.shields.io/badge/Frontend-React_19_%2B_Vite-61DAFB.svg)](https://react.dev/)
[![Concurrency](https://img.shields.io/badge/Concurrency-Java_RMI_%2B_Serialization-orange.svg)](https://docs.oracle.com/javase/8/docs/technotes/guides/rmi/)

> Hệ sinh thái **TravelMate** hợp nhất trọn bộ Backend + Web + Mobile trong một repository: **Backend & Admin/Partner Portal (`travelmate`)**, **Customer Web React (`travelmate-web`)**, **Customer App Android (`travelmate-android`)**, và **Partner App Android (`travelmate-partner`)**.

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
TravelMate-Android-Apps/                     # Monorepo chính thức toàn hệ thống (Git root)
├── travelmate/                             # Backend Spring Boot, REST API v1, Java RMI, Admin & Partner Web
├── travelmate-web/                         # Customer Web Frontend (React + Vite)
├── travelmate-android/                     # Ứng dụng Khách hàng (Kotlin + Compose + module AR)
│   ├── app/
│   │   ├── src/main/
│   │   │   ├── AndroidManifest.xml
│   │   │   ├── res/                        # HUTECH robot drawable & raw travelmate_intro.mp4
│   │   │   └── java/com/travelmate/
│   │   │       ├── android/
│   │   │       │   ├── data/local/         # SessionManager, SharedPreferences
│   │   │       │   ├── data/model/         # DTOs & Selection/Departure Policies
│   │   │       │   ├── data/remote/        # ApiClient, TravelMateApi (Retrofit)
│   │   │       │   ├── ui/ar/              # ArDestinationPickerSheet, ArNavigationOverlay, RouteMapper
│   │   │       │   ├── ui/components/      # CommonComponents, Chatbot, IntroVideo, home/ (Hero, Search, Sheets)
│   │   │       │   ├── ui/screens/         # Home, Accommodations, Tours, Travel, Bookings, Profile
│   │   │       │   ├── ui/theme/           # Color tokens & Material3 Theme
│   │   │       │   ├── CustomerNavigationPolicy.kt
│   │   │       │   └── MainActivity.kt
│   │   │       └── arnav/                  # Module AR Navigation & Geospatial độc lập (0 import từ .android)
│   │   └── build.gradle.kts
│   └── settings.gradle.kts
│
├── travelmate-partner/                     # Ứng dụng Đối tác / Khách sạn
│   ├── app/
│   │   ├── src/main/
│   │   │   ├── AndroidManifest.xml
│   │   │   ├── res/                        # raw travelmate_intro.mp4
│   │   │   └── java/com/travelmate/partner/
│   │   │       ├── data/local/             # SessionManager, Token storage
│   │   │       ├── data/model/             # Partner models (Stats, Finance, Booking)
│   │   │       ├── data/remote/            # ApiClient, PartnerApi (Retrofit)
│   │   │       ├── ui/components/          # Shimmer, Cards, BottomSheet, StartupIntroVideoOverlay
│   │   │       ├── ui/screens/             # Dashboard, Properties, Bookings, Finance
│   │   │       ├── ui/theme/               # Emerald Partner Theme
│   │   │       └── MainActivity.kt
│   │   └── build.gradle.kts
│   └── settings.gradle.kts
│
├── AGENTS.md                               # Quy chuẩn phát triển toàn hệ thống
├── README_DEMO.md                          # Hướng dẫn chạy Backend & Web Demo
└── README.md                               # Tài liệu tổng quan monorepo (App + Web)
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
3. Mở Android Studio, chọn đúng thư mục trong workspace chính thức:
   - Customer App: `C:\Users\diepn\AndroidStudioProjects\TravelMate-Android-Apps\travelmate-android`
   - Partner App: `C:\Users\diepn\AndroidStudioProjects\TravelMate-Android-Apps\travelmate-partner`
   - *(Không mở các bản sao rời cũ ở `C:\Users\diepn\AndroidStudioProjects\travelmate-android` hoặc `travelmate-partner` vì chúng không gắn Git và không chứa mã nguồn mới nhất).*
4. Nhấn **Run 'app'** (`Shift + F10`) để cài đặt và trải nghiệm!

---

## 📐 Quy chuẩn Phát triển UI/UX & Workspace Chính thức

### 1. Repository hợp nhất toàn hệ thống
- **GitHub chung (`origin`):** `https://github.com/diepnguyen5947-prog/TravelMate-Android-Apps` (gồm cả `travelmate`, `travelmate-web`, `travelmate-android`, `travelmate-partner`).
- **Thư mục cục bộ:** `C:\Users\diepn\AndroidStudioProjects\TravelMate-Android-Apps` (Monorepo đầy đủ) và `C:\Users\diepn\Downloads\TravelMate_DACN` (Backend & Web).

### 2. Quy tắc UI/UX bắt buộc cho mọi lần cập nhật tiếp theo (Customer App, Partner App & Web)
1. **Hạn chế chữ & Progressive Disclosure**: Màn hình chính/card tóm tắt chỉ giữ thông tin cốt lõi; ưu tiên Accordion, Bottom Sheet, Expandable Card và màn chi tiết khi người dùng nhấn; không lặp lại nội dung và không xóa dữ liệu nghiệp vụ do Admin nhập.
2. **Không dùng dấu chấm đầu dòng trong UI sản phẩm**: Không bắt đầu chuỗi `Text` UI bằng ký tự bullet (`•`, `*`, `- `), không ghép nhiều thông tin rời rạc thành một dòng dài; thay bằng icon, Timeline, Divider hoặc hàng Label–Value (giữ nguyên nội dung văn bản gốc do Admin nhập).
3. **Kiểm soát xuống dòng**: Label ngắn 1 dòng, tiêu đề card tối đa 2 dòng; không để đơn vị tiền tệ (`đ`/`VND`) hay một từ rơi xuống dòng riêng; không ghép giá người lớn và trẻ em cùng hàng; chủ động responsive cho màn hẹp (`320dp`) và font scale lớn mà không giảm chữ quá nhỏ.
4. **Đồng nhất kích thước**: Nhóm Chip, Badge, Button, Filter, Category, Departure Card phải đồng bộ chiều cao, padding, font size, border radius, căn lề và khoảng cách.
5. **Không tạo giao diện rườm rà**: Tránh lồng nhiều Card trong Card, quá nhiều viền/màu nền, double inset gây khoảng trắng thừa phía trên, shadow nặng hoặc tiêu đề phụ thừa.
6. **Phân cấp thị giác**: Tuân thủ luồng `Hình ảnh → Tiêu đề → Thông tin chính → Giá → Thao tác`.
7. **Clean Code & Design System thống nhất**: Chỉ sửa workspace chính thức; tái cấu trúc component thay vì tạo bản sao `V1/V2/V3`; dọn sạch code UI/import/callback cũ sau khi thay thế; tách logic thuần ra `*Policy` có unit test; dùng đúng hệ màu trong `TravelMateTheme.kt` (`#168BFF`, `#086BB8`, `#0F3D75`, `#EAF4FF`, `#F5F7FA`, `#FFFFFF`, `#142438`, `#64748B`, `#E2E8F0`, `#C76508`, `#168447`, `#DC2626`) và đồng bộ quy tắc nghiệp vụ với Web TravelMate (Người lớn `Từ 18 tuổi`, Trẻ em `Từ 0-17 tuổi`).
8. **Điều hướng Tài khoản & Biểu mẫu chuẩn**: Không lạm dụng Popup lớn cho chính sách, kho voucher hoặc hỗ trợ khách hàng; sử dụng màn hình riêng + Bottom Sheet chỉnh sửa ngắn từng trường; không dùng emoji thay thế icon hệ thống; không cắt chữ cảnh báo/lỗi; và cấu hình URL phát triển qua `local.properties` / `BuildConfig` thay vì để cài đặt Server trong giao diện khách hàng.

---

## 👨‍💻 Tác giả (Author)

- **Sinh viên thực hiện:** Nguyễn Văn Điệp
- **GitHub:** [@diepnguyen5947-prog](https://github.com/diepnguyen5947-prog)
- **Đồ án:** TravelMate — Nền tảng Du lịch & Lưu trú thông minh
