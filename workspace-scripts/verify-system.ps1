$ErrorActionPreference = "Stop"

$wsRoot = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
Write-Output "=== KIỂM TRA TOÀN HỆ THỐNG TRAVELMATE ($wsRoot) ==="

# 1. Kiểm tra thư mục Runtime & Backups ngoài Git
foreach ($rel in @("runtime\uploads", "runtime\logs", "backups\mysql", "travelmate-platform\database\schema\travelmate_db.sql")) {
    $full = Join-Path $wsRoot $rel
    if (Test-Path $full) {
        Write-Output "[PASS] Tồn tại: $rel"
    } else {
        Write-Output "[FAIL] Thiếu: $rel"
    }
}

# 2. Kiểm tra CSDL MySQL 8
$verifyDb = Join-Path $wsRoot "travelmate-platform\database\scripts\verify-mysql.ps1"
if (Test-Path $verifyDb) {
    & $verifyDb
}

# 3. Kiểm tra Backend cổng 8080
$listen8080 = Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue
if ($listen8080) {
    try {
        $cfg = Invoke-RestMethod -Uri "http://127.0.0.1:8080/api/v1/auth/google/config" -TimeoutSec 5
        Write-Output "[PASS] Backend HTTP 8080 UP (Google OAuth enabled=$($cfg.data.enabled))"
    } catch {
        Write-Output "[WARN] Cổng 8080 đang mở nhưng gọi API thất bại: $($_.Exception.Message)"
    }
} else {
    Write-Output "[INFO] Backend cổng 8080 hiện chưa bật (chạy .\workspace-scripts\start-dev.ps1 để bật)."
}
