# TravelMate MySQL Database (`travelmate_db`)

Hệ thống **TravelMate** chỉ sử dụng **duy nhất MySQL 8** làm cơ sở dữ liệu chính cho toàn bộ hệ sinh thái (`travelmate` Spring Boot, `travelmate-web` React, `travelmate-android` Customer App, `travelmate-partner` Partner App).

---

## Cấu trúc thư mục `database/`

```text
database/
├── schema/
│   └── travelmate_db.sql                     # 1 FILE SQL ĐẦY ĐỦ DUY NHẤT (35 bảng + full data chuẩn để clone/import)
├── seeds/
│   ├── fix_seed_amenities.sql                # Script bổ trợ tiện nghi phòng (idempotent)
│   └── demo_booking_filter_seed.sql          # Script bổ trợ bộ lọc đơn đặt Admin/Partner
├── legacy/
│   ├── travelmate_db_v01_legacy.sql          # Bản SQL V01 lịch sử trước khi hợp nhất
│   └── V02..V06__*.sql                       # Các bản vá lịch sử (đã được gộp đủ vào schema/travelmate_db.sql)
├── checks/
│   ├── travelmate_db_health_checks.sql       # Truy vấn kiểm tra sức khỏe CSDL
│   └── demo_booking_filter_checks.sql        # Truy vấn đối chiếu bộ lọc đơn đặt
├── scripts/
│   ├── backup-mysql.ps1                      # Sao lưu nội bộ ra backups/mysql/ hoặc cập nhật schema/travelmate_db.sql
│   ├── restore-mysql.ps1                     # Khôi phục 1 lệnh từ schema/travelmate_db.sql (hoặc file backup chỉ định)
│   └── verify-mysql.ps1                      # Kiểm tra phiên bản MySQL, 35 bảng và số dòng dữ liệu
└── README.md
```

---

## Cách sử dụng

### 1. Thành viên mới clone GitHub về khởi tạo CSDL (chỉ 1 file duy nhất)
```powershell
.\database\scripts\restore-mysql.ps1
```
Hoặc mở **MySQL Workbench** → **File → Open SQL Script…** → chọn `database/schema/travelmate_db.sql` → **Execute (⚡)**.

### 2. Sao lưu nội bộ trên máy cá nhân (lưu ra `C:\TravelMate_DACN\backups\mysql\`, không lên Git)
```powershell
.\database\scripts\backup-mysql.ps1
```

### 3. Cập nhật lại file SQL chuẩn `database/schema/travelmate_db.sql` để push lên GitHub (tự động ẩn Gmail cá nhân & loại bỏ bảng tạm)
```powershell
.\database\scripts\backup-mysql.ps1 -UpdateSchema
```

### 4. Kiểm tra nhanh trạng thái MySQL
```powershell
.\database\scripts\verify-mysql.ps1
```
