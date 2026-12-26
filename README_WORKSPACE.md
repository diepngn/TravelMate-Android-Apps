# TravelMate Workspace (`C:\TravelMate_DACN`)

Không gian làm việc chính thức của đồ án **TravelMate** (1 Git Monorepo duy nhất, nhánh `travelmatev2`), bao gồm Backend Spring Boot, Web SPA React, Customer Android App, Partner Android App, CSDL MySQL 8 tập trung và kho lưu trữ media `storage/`.

---

## Cấu trúc tổng thể

```text
C:\TravelMate_DACN\                  # Single Git Monorepo (branch travelmatev2)
├── travelmate-platform/             # Backend + Web + MySQL + Contracts + Docs
│   ├── travelmate/                  # Spring Boot 3.5 + Java 21 + RMI + JWT + OAuth2 + VNPAY + Groq + ORS
│   ├── travelmate-web/              # React + Vite SPA
│   ├── database/                    # Bộ CSDL MySQL duy nhất
│   │   ├── TravelMate.sql           # 1 FILE SQL ĐẦY ĐỦ DUY NHẤT (35 bảng + full data, đã chuyển sang /media/...)
│   │   ├── scripts/                 # backup-mysql.ps1, restore-mysql.ps1, verify-mysql.ps1
│   │   └── README.md
│   ├── contracts/openapi.yaml       # Hợp đồng REST API v1 dùng chung
│   ├── tests/                       # Kiểm thử API (api/), E2E (e2e/) và hiệu năng RMI (performance/)
│   ├── infrastructure/              # Cấu hình Docker MySQL, Nginx reverse proxy & Firewall scripts
│   └── docs/                        # Tài liệu kỹ thuật (architecture, requirements, database, diagrams, security, deployment)
│
├── travelmate-mobile/               # Ứng dụng Android gốc Kotlin + Jetpack Compose
│   ├── travelmate-android/          # Customer App (com.travelmate.android — Đặt phòng, Tour, AR Navigation, Chatbot)
│   └── travelmate-partner/          # Partner App (com.travelmate.partner — Cơ sở, Phòng, Đơn đặt, Ví & Quyết toán)
│
├── storage/                         # Kho lưu trữ Media & Tệp tập trung (MediaController phục vụ /media/**)
│   ├── public/                      # Mở công khai (/media/{category}/{demo|uploads}/{file})
│   │   ├── accommodations/          # demo/ (31 ảnh mẫu - trong Git) + uploads/ (phát sinh - ngoài Git)
│   │   ├── rooms/                   # demo/ (28 ảnh mẫu - trong Git) + uploads/ (ngoài Git)
│   │   ├── destinations/            # demo/ (26 ảnh mẫu - trong Git) + uploads/ (ngoài Git)
│   │   ├── travel-posts/            # demo/ (25 ảnh mẫu - trong Git) + uploads/ (ngoài Git)
│   │   ├── amenities/               # demo/ (20 ảnh mẫu - trong Git) + uploads/ (ngoài Git)
│   │   ├── banners/                 # demo/ (4 ảnh mẫu - trong Git) + uploads/ (ngoài Git)
│   │   ├── vouchers/                # demo/ (3 ảnh mẫu - trong Git) + uploads/ (ngoài Git)
│   │   └── tours/                   # demo/ + uploads/ (ngoài Git)
│   ├── private/                     # Riêng tư, ngoài Git hoàn toàn (/media/private/{bucket}/{file})
│   │   ├── avatars/                 # Yêu cầu đăng nhập (.authenticated())
│   │   ├── partner-documents/       # Yêu cầu ROLE_PARTNER hoặc ROLE_ADMIN
│   │   └── attachments/             # Yêu cầu ROLE_PARTNER hoặc ROLE_ADMIN
│   ├── temp/                        # Tệp tạm xử lý upload/resize (ngoài Git)
│   └── LICENSES.md                  # Danh mục nguồn gốc 137 ảnh mẫu đã khử trùng SHA-256
│
├── workspace-scripts/               # Bộ lệnh vận hành đồng bộ toàn hệ thống
│   ├── setup.ps1                    # Khởi tạo thư mục storage/*, runtime/logs, backups/* & kiểm tra .env.local
│   ├── start-dev.ps1                # Bật MySQL + Tailscale + ADB Reverse + chạy Spring Boot Backend
│   ├── stop-dev.ps1                 # Dừng sạch tiến trình Backend cổng 8080
│   └── verify-system.ps1            # Kiểm tra toàn diện MySQL, Storage, phân quyền /media/** và API
│
├── .github/workflows/ci.yml         # CI monorepo (SQL + Storage + Backend + React + 2 Android Apps)
├── .env.example                     # Mẫu biến môi trường dùng chung (TRAVELMATE_STORAGE_DIR, DB, OAuth, VNPAY, ORS)
│
├── runtime/                         # Dữ liệu phát sinh khi chạy (ngoài Git)
│   └── logs/                        # Nhật ký vận hành (travelmate.log)
│
├── backups/                         # Bản sao lưu nội bộ máy cá nhân (ngoài Git)
│   ├── mysql/                       # Các bản dump & archive_sql_legacy/
│   └── media/                       # Bản sao lưu kho ảnh trước khi tái cấu trúc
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
   - File `travelmate-platform/database/TravelMate.sql` là **1 file SQL đầy đủ duy nhất** (35 bảng + full data đã ẩn thông tin cá nhân) để đẩy lên GitHub cho thành viên nhóm import 1 lần là chạy.
   - Bản sao lưu cục bộ hàng ngày và bộ SQL legacy lưu tại `C:\TravelMate_DACN\backups\mysql\` (không đẩy lên Git).
2. **Kho lưu trữ Media tập trung `storage/`**:
   - Toàn bộ `137` ảnh mẫu duy nhất (đã chống trùng SHA-256) nằm trong `storage/public/*/demo/`, được commit lên Git để clone về chạy ngay không lỗi ảnh.
   - Ảnh upload mới (`storage/public/*/uploads/`) và tệp riêng tư (`storage/private/{avatars,partner-documents,attachments}/`) chỉ nằm trên máy chủ/máy cá nhân, được `.gitignore` loại trừ khỏi Git.
   - MySQL chỉ lưu **đường dẫn tương đối** (`/media/<category>/{demo|uploads}/<file>` hoặc `/media/private/<bucket>/<file>`).

---

## Lệnh khởi chạy nhanh (PowerShell)

```powershell
cd C:\TravelMate_DACN

# 1. Kiểm tra & thiết lập lần đầu
.\workspace-scripts\setup.ps1

# 2. Khởi chạy toàn bộ dịch vụ Backend (cổng 8080)
.\workspace-scripts\start-dev.ps1

# 3. Kiểm tra sức khỏe hệ thống (ở cửa sổ PowerShell khác)
.\workspace-scripts\verify-system.ps1

# 4. Dừng hệ thống khi kết thúc
.\workspace-scripts\stop-dev.ps1
```
