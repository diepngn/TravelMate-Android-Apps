# TravelMate Database Package (MySQL 8 Only)

Toàn bộ tài nguyên cơ sở dữ liệu của hệ thống **TravelMate** được gom tập trung tại thư mục `database/` này.  
Hệ thống sử dụng **duy nhất 1 hệ quản trị CSDL chính là MySQL 8 (`travelmate_db`)**, dùng chung cho cả:
- Backend Spring Boot (`travelmate`)
- Customer Web & Admin Web (`travelmate-web` / Thymeleaf)
- Customer Android App (`com.travelmate.android`)
- Partner Android App (`com.travelmate.partner`)

---

## Cấu trúc thư mục

```text
database/
├── schema/
│   └── travelmate_db.sql                             # Schema + dữ liệu khởi tạo gốc (Base V01)
├── migrations/
│   ├── V02__ar_navigation_coordinates.sql            # Cột tọa độ WGS84 cho AR Navigation
│   ├── V03__tour_ecosystem_schema_and_snapshots.sql  # Hệ sinh thái Tour, Lịch khởi hành, TripOrder
│   ├── V04__account_profile_preferences_and_deletion.sql # Hồ sơ, sở thích du lịch, token_version
│   ├── V05__unique_tour_accommodation_link_and_cleanup.sql # Chống trùng khách sạn theo chặng Tour
│   └── V06__child_pricing_policy_and_snapshots.sql   # Chính sách giá trẻ em & snapshot đơn hàng
├── seeds/
│   ├── fix_seed_amenities.sql                        # Bổ sung 32 tiện nghi mẫu cho các phòng
│   └── demo_booking_filter_seed.sql                  # Bộ dữ liệu booking phục vụ bộ lọc Admin/Partner
├── checks/
│   ├── travelmate_db_health_checks.sql               # Truy vấn kiểm tra toàn vẹn CSDL sau import
│   └── demo_booking_filter_checks.sql                # Truy vấn đối chiếu bộ lọc đơn đặt
├── scripts/
│   ├── backup-mysql.ps1                              # Sao lưu toàn bộ travelmate_db -> 1 file SQL
│   ├── restore-mysql.ps1                             # Khôi phục toàn bộ travelmate_db từ file backup
│   └── verify-mysql.ps1                              # Kiểm tra phiên bản MySQL, số bảng & số bản ghi
├── backups/
│   └── travelmate_db_backup.sql                      # 1 file backup đầy đủ mới nhất (schema + data)
└── README.md
```

---

## Hướng dẫn sử dụng nhanh (PowerShell)

Các script tự động đọc `DB_USERNAME` / `DB_PASSWORD` từ `travelmate/.env.local` (hoặc biến môi trường), không in mật khẩu ra màn hình.

### 1. Tạo / cập nhật 1 file backup chuẩn mới nhất
```powershell
.\database\scripts\backup-mysql.ps1 -SanitizeForGit
```
- Mặc định ghi ra đúng 1 file chuẩn: `database/backups/travelmate_db_backup.sql` (bao gồm `CREATE DATABASE`, toàn bộ **35 bảng nghiệp vụ** — đã bỏ qua bảng tạm `tour_accommodation_links_backup_20261212`, toàn bộ dữ liệu, routines, triggers, events, chuẩn `utf8mb4`).
- Tham số `-SanitizeForGit` tự động ẩn địa chỉ Gmail cá nhân khi xuất file đẩy lên GitHub công khai mà không làm mất dữ liệu hay lỗi khóa ngoại.
- Nếu muốn tạo thêm bản snapshot cục bộ có ngày giờ: `.\database\scripts\backup-mysql.ps1 -Timestamped`.

### 2. Khôi phục nhanh toàn bộ CSDL trên máy mới / máy demo
```powershell
.\database\scripts\restore-mysql.ps1
```
*(Script yêu cầu gõ `YES` để xác nhận trước khi ghi đè; dùng `-Force` chỉ khi chạy tự động).*

Hoặc import trực tiếp bằng MySQL Workbench:
1. Mở **MySQL Workbench** → kết nối tới `127.0.0.1:3306` (`root`).
2. Chọn **File → Open SQL Script...** → chọn `database/backups/travelmate_db_backup.sql`.
3. Nhấn **Execute (⚡)** để khôi phục trọn bộ `travelmate_db`.

### 3. Kiểm tra nhanh trạng thái MySQL & số bản ghi
```powershell
.\database\scripts\verify-mysql.ps1
```

---

## Quy ước vận hành
- **Chỉ dùng MySQL 8**: Không sử dụng H2, SQLite, PostgreSQL hay cơ sở dữ liệu cục bộ thứ hai.
- **Một nguồn dữ liệu duy nhất**: Mọi thay đổi schema mới được đặt trong `database/migrations/` theo thứ tự `V07__...sql`.
- **Bảo mật**: File `.env.local` và các bản dump có timestamp (`*_20*.sql`) đều được loại trừ trong `.gitignore`.
