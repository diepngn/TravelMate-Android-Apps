# TravelMate Workspace (`C:\TravelMate_DACN`)

Không gian làm việc chính thức của đồ án **TravelMate** (Backend Spring Boot, Customer/Admin Web, Customer Android App, Partner Android App, CSDL MySQL 8 và kho lưu trữ dữ liệu phát sinh).

---

## Cấu trúc tổng thể

```text
C:\TravelMate_DACN\
├── travelmate-platform/             # Git Repository 1 (Backend + Web + MySQL + Contracts + Docs)
│   ├── travelmate/                  # Spring Boot 3.5 + Java 21 + RMI + JWT + OAuth2 + VNPAY + Groq + ORS
│   ├── travelmate-web/              # React + Vite SPA
│   ├── database/                    # Bộ CSDL MySQL duy nhất
│   │   ├── schema/travelmate_db.sql # 1 FILE SQL ĐẦY ĐỦ (35 bảng + full data để clone/import 1 lần)
│   │   ├── seeds/                   # Script dữ liệu bổ trợ
│   │   ├── legacy/                  # Lưu trữ lịch sử V01..V06
│   │   ├── checks/                  # Truy vấn đối soát toàn vẹn
│   │   └── scripts/                 # backup-mysql.ps1, restore-mysql.ps1, verify-mysql.ps1
│   ├── contracts/openapi.yaml       # Hợp đồng REST API v1 dùng chung
│   ├── tests/                       # Kịch bản kiểm thử toàn hệ thống (api, e2e, performance)
│   ├── infrastructure/              # Cấu hình Docker MySQL, Nginx reverse proxy & Firewall scripts
│   ├── docs/                        # Tài liệu kỹ thuật (architecture, requirements, database, diagrams, security, deployment)
│   └── .github/workflows/           # CI kiểm tra build Backend & Web
│
├── travelmate-mobile/               # Git Repository 2 (Ứng dụng Android gốc Kotlin + Jetpack Compose)
│   ├── travelmate-android/          # Customer App (com.travelmate.android — Đặt phòng, Tour, AR Navigation, Chatbot)
│   └── travelmate-partner/          # Partner App (com.travelmate.partner — Cơ sở, Phòng, Đơn đặt, Ví & Quyết toán)
│
├── workspace-scripts/               # Bộ lệnh vận hành đồng bộ toàn hệ thống
│   ├── setup.ps1                    # Khởi tạo thư mục runtime/backups & kiểm tra môi trường
│   ├── start-dev.ps1                # Bật MySQL + Tailscale + ADB Reverse + chạy Spring Boot Backend
│   ├── stop-dev.ps1                 # Dừng sạch tiến trình Backend cổng 8080
│   └── verify-system.ps1            # Kiểm tra toàn diện MySQL (35 bảng), Storage, API và ADB
│
├── runtime/                         # Dữ liệu phát sinh khi chạy (KHÔNG đẩy lên Git)
│   ├── uploads/                     # Toàn bộ ảnh mới do User/Partner upload (/uploads/** -> accommodations, rooms, avatars, vouchers, tours)
│   └── logs/                        # Nhật ký vận hành (travelmate.log)
│
├── backups/                         # Bản sao lưu nội bộ máy cá nhân (KHÔNG đẩy lên Git)
│   └── mysql/                       # Các bản dump travelmate_db_backup_YYYYMMDD_HHMMSS.sql
│
└── academic/                        # Hồ sơ bảo vệ đồ án HUTECH
    ├── reports/                     # Báo cáo Word/PDF chính thức
    ├── presentations/               # Kịch bản demo & danh mục kiểm tra ngày bảo vệ
    ├── evidence/                    # Biên bản kiểm thử QA, E2E, VNPAY, AR Navigation
    └── research/                    # Tài liệu nghiên cứu ARCore Geospatial & OpenRouteService
```

---

## Nguyên tắc Quản lý Dữ liệu & Hình ảnh

1. **Chỉ dùng 1 CSDL chính là MySQL 8 (`travelmate_db`)**:
   - File `travelmate-platform/database/schema/travelmate_db.sql` là **1 file SQL đầy đủ duy nhất** (35 bảng + full data đã ẩn thông tin cá nhân) để đẩy lên GitHub cho thành viên nhóm import 1 lần là chạy.
   - Bản sao lưu cục bộ hàng ngày lưu tại `C:\TravelMate_DACN\backups\mysql\` (không đẩy lên Git).
2. **Quản lý hình ảnh tách biệt mã nguồn**:
   - **Ảnh mới upload** (Partner đăng ảnh cơ sở/phòng, Customer đổi avatar, Admin tải ảnh voucher) được `FileStorageService` tự động lưu ra ngoài Git tại `C:\TravelMate_DACN\runtime\uploads\` và phục vụ qua đường dẫn tương đối `/uploads/**`.
   - **Ảnh danh mục mẫu** (`/assets/images/**`) nằm sẵn trong `travelmate/src/main/resources/static/assets/images/` giúp clone về chạy ngay không sợ lỗi link chết.
   - **Ảnh từ link URL Internet (`https://...`)** được lưu chuỗi URL trực tiếp trong MySQL; cả Web và 2 App Android đều tự nhận diện và hiển thị.

---

## Lệnh khởi chạy nhanh (PowerShell)

```powershell
cd C:\TravelMate_DACN

# 1. Kiểm tra & thiết lập lần đầu
.\workspace-scripts\setup.ps1

# 2. Khởi chạy toàn bộ dịch vụ Backend (cổng 8080)
.\workspace-scripts\start-dev.ps1

# 3. Kiểm tra sức khỏe hệ thống ( ở cửa sổ PowerShell khác )
.\workspace-scripts\verify-system.ps1

# 4. Dừng hệ thống khi kết thúc
.\workspace-scripts\stop-dev.ps1
```
