# TravelMate Platform (`travelmate-platform`)

Mô-đun nền tảng web & backend trong Monorepo **TravelMate**, chứa **Backend Spring Boot**, **Frontend Web (React + Vite)**, **Bộ cơ sở dữ liệu MySQL 8 tập trung** và **Hợp đồng API / Tài liệu kỹ thuật**.

---

## Kiến trúc thư mục

- `travelmate/` — Backend Spring Boot 3.5 (Java 21, REST API v1, Thymeleaf Admin & Customer Portal, MySQL JPA, Java RMI Lock, `MediaController`, JWT + Google OAuth2, VNPAY Sandbox, Groq AI Chatbot, OpenRouteService Proxy).
- `travelmate-web/` — Ứng dụng Web SPA (React 19 + Vite 8).
- `database/` — Bộ cơ sở dữ liệu MySQL 8 duy nhất:
  - `TravelMate.sql`: **1 file SQL đầy đủ duy nhất** (35 bảng + full data chuẩn `/media/...` đã ẩn email cá nhân) dùng cho thành viên mới import 1 lần.
  - `scripts/`: `backup-mysql.ps1`, `restore-mysql.ps1`, `verify-mysql.ps1`.
- `contracts/openapi.yaml` — Hợp đồng API dùng chung giữa Web, Customer App và Partner App.
- `tests/` — Kiểm thử tích hợp API (`api/`), kịch bản E2E (`e2e/`) và đồng thời RMI (`performance/`).
- `infrastructure/` — Cấu hình Docker MySQL, Nginx reverse proxy và script bảo mật Windows Firewall.
- `docs/` — Tài liệu kiến trúc, yêu cầu, sơ đồ UML/PlantUML, bảo mật và triển khai.

---

## Hướng dẫn cài đặt cho thành viên nhóm

1. **Khởi tạo CSDL MySQL 8** (chỉ import đúng 1 file):
   ```powershell
   .\database\scripts\restore-mysql.ps1
   ```
   *(Hoặc mở `database/TravelMate.sql` trong MySQL Workbench và nhấn Execute).*
2. **Tạo file cấu hình cục bộ**:
   Sao chép `.env.example` ở thư mục gốc repo thành `travelmate-platform/travelmate/.env.local` và điền `DB_PASSWORD`, `TRAVELMATE_STORAGE_DIR=C:/TravelMate_DACN/storage` cùng các khóa API cần thiết.
3. **Chạy Backend Spring Boot** (cổng `8080`):
   ```powershell
   cd C:\TravelMate_DACN
   .\workspace-scripts\start-dev.ps1
   ```
