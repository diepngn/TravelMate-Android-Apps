# TravelMate MySQL Database (`travelmate_db`)

Hệ thống **TravelMate** chỉ sử dụng **duy nhất MySQL 8** làm cơ sở dữ liệu chính cho toàn bộ hệ sinh thái (`travelmate` Spring Boot, `travelmate-web` React, `travelmate-android` Customer App, `travelmate-partner` Partner App).

---

## Cấu trúc thư mục `database/`

```text
database/
├── TravelMate.sql               # 1 FILE SQL ĐẦY ĐỦ DUY NHẤT (35 bảng + full data chuẩn đã chuyển sang /media/...)
├── scripts/
│   ├── backup-mysql.ps1         # Sao lưu nội bộ ra backups/mysql/ hoặc cập nhật TravelMate.sql (-UpdateSchema)
│   ├── restore-mysql.ps1        # Khôi phục 1 lệnh từ database/TravelMate.sql (hoặc file backup chỉ định)
│   └── verify-mysql.ps1         # Kiểm tra phiên bản MySQL, số bảng, số dòng và tính toàn vẹn đường dẫn /media/
└── README.md
```

> Lưu ý: Các file SQL lịch sử (`schema/`, `seeds/`, `legacy/`, `checks/`) đã được dọn khỏi Git và lưu trữ tham khảo tại `C:\TravelMate_DACN\backups\mysql\archive_sql_legacy\` (ngoài Git).

---

## Cách sử dụng

### 1. Thành viên mới clone GitHub về khởi tạo CSDL (chỉ 1 file duy nhất)
```powershell
.\travelmate-platform\database\scripts\restore-mysql.ps1
```
Hoặc mở **MySQL Workbench** → **File → Open SQL Script…** → chọn `travelmate-platform/database/TravelMate.sql` → **Execute (⚡)**.

### 2. Sao lưu nội bộ trên máy cá nhân (lưu ra `backups/mysql/`, không lên Git)
```powershell
.\travelmate-platform\database\scripts\backup-mysql.ps1
```

### 3. Cập nhật lại file SQL chuẩn `database/TravelMate.sql` (tự động ẩn thông tin cá nhân & bỏ bảng tạm)
```powershell
.\travelmate-platform\database\scripts\backup-mysql.ps1 -UpdateSchema
```

### 4. Kiểm tra nhanh trạng thái & tính toàn vẹn MySQL
```powershell
.\travelmate-platform\database\scripts\verify-mysql.ps1
```
