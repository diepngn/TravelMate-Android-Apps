$ErrorActionPreference = "Stop"

$wsRoot = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
Write-Output "=== KIỂM TRA TOÀN HỆ THỐNG TRAVELMATE ($wsRoot) ==="

# 1. Kiểm tra thư mục Storage, Runtime & Backups
foreach ($rel in @(
    "storage\public",
    "storage\private",
    "storage\temp",
    "runtime\logs",
    "backups\mysql",
    "backups\media",
    "travelmate-platform\database\TravelMate.sql"
)) {
    $full = Join-Path $wsRoot $rel
    if (Test-Path $full) {
        Write-Output "[PASS] Tồn tại: $rel"
    } else {
        Write-Output "[FAIL] Thiếu: $rel"
    }
}

if (Test-Path (Join-Path $wsRoot "runtime\uploads")) {
    Write-Output "[WARN] Vẫn còn thư mục cũ runtime\uploads — hãy chuyển về storage\."
} else {
    Write-Output "[PASS] Không còn runtime\uploads cũ."
}

# 2. Kiểm tra CSDL MySQL 8
$verifyDb = Join-Path $wsRoot "travelmate-platform\database\scripts\verify-mysql.ps1"
if (Test-Path $verifyDb) {
    & $verifyDb
}

# 3. Kiểm tra Backend cổng 8080 & phân quyền /media/**
$listen8080 = Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue
if ($listen8080) {
    try {
        $cfg = Invoke-RestMethod -Uri "http://127.0.0.1:8080/api/v1/auth/google/config" -TimeoutSec 5
        Write-Output "[PASS] Backend HTTP 8080 UP (Google OAuth enabled=$($cfg.data.enabled))"

        $publicMedia = Invoke-WebRequest -Uri "http://127.0.0.1:8080/media/accommodations/demo/resort.jpg" -UseBasicParsing -TimeoutSec 5
        Write-Output "[PASS] GET /media/accommodations/demo/resort.jpg -> HTTP $($publicMedia.StatusCode)"

        try {
            Invoke-WebRequest -Uri "http://127.0.0.1:8080/media/private/avatars/probe.jpg" -UseBasicParsing -TimeoutSec 5 | Out-Null
            Write-Output "[FAIL] GET /media/private/avatars/... lẽ ra phải chặn 401 khi chưa đăng nhập!"
        } catch {
            $code = [int]$_.Exception.Response.StatusCode
            if ($code -eq 401 -or $code -eq 403) {
                Write-Output "[PASS] GET /media/private/avatars/... chặn truy cập trái phép -> HTTP $code"
            } else {
                Write-Output "[WARN] GET /media/private/avatars/... trả về HTTP $code"
            }
        }
    } catch {
        Write-Output "[WARN] Cổng 8080 đang mở nhưng gọi API thất bại: $($_.Exception.Message)"
    }
} else {
    Write-Output "[INFO] Backend cổng 8080 hiện chưa bật (chạy .\workspace-scripts\start-dev.ps1 để bật)."
}
