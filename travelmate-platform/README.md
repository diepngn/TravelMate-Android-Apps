# TravelMate Platform (`travelmate-platform`)

Kho lưu trữ chính (Git Repository 1) chứa **Backend Spring Boot**, **Frontend Web (React + Vite)**, **Bộ cơ sở dữ liệu MySQL 8 tập trung** và **Hợp đồng API / Tài liệu kỹ thuật**.

---

## Kiến trúc thư mục

- `travelmate/` — Backend Spring Boot 3.5 (Java 21, REST API v1, Thymeleaf Admin & Customer Portal, MySQL JPA, Java RMI Lock, JWT + Google OAuth2, VNPAY Sandbox, Groq AI Chatbot, OpenRouteService Proxy).
- `travelmate-web/` — Ứng dụng Web SPA (React + Vite).
- `database/` — Bộ cơ sở dữ liệu MySQL 8 duy nhất:
  - `schema/travelmate_db.sql`: **1 file SQL đầy đủ duy nhất** (35 bảng + full data đã ẩn email cá nhân) dùng cho thành viên mới import 1 lần.
  - `seeds/`, `legacy/`, `checks/`, `scripts/`.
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
   *(Hoặc mở `database/schema/travelmate_db.sql` trong MySQL Workbench và nhấn Execute).*
2. **Tạo file cấu hình cục bộ**:
   Sao chép `.env.example` thành `travelmate/.env.local` và điền `DB_PASSWORD` cùng các khóa API cần thiết.
3. **Chạy Backend Spring Boot** (cổng `8080`):
   ```powershell
   cd travelmate
   .\run-dev-utf8.cmd
   ```
