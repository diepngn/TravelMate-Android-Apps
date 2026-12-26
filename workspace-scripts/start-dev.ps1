param(
    [switch]$Background
)

$ErrorActionPreference = "Stop"

$wsRoot     = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
$beDir      = Join-Path $wsRoot "travelmate-platform\travelmate"
$storageDir = (Join-Path $wsRoot "storage").Replace('\', '/')
$logFile    = (Join-Path $wsRoot "runtime\logs\travelmate.log").Replace('\', '/')

foreach ($rel in @(
    "storage\public",
    "storage\private\avatars",
    "storage\private\partner-documents",
    "storage\private\attachments",
    "storage\temp",
    "runtime\logs"
)) {
    New-Item -ItemType Directory -Force -Path (Join-Path $wsRoot $rel) | Out-Null
}

# 1. Kiểm tra MySQL & Tailscale
foreach ($svcName in @("MySQL84", "Tailscale")) {
    $svc = Get-Service -Name $svcName -ErrorAction SilentlyContinue
    if ($svc -and $svc.Status -ne "Running") {
        Write-Output "Đang khởi động dịch vụ $svcName..."
        try { Start-Service -Name $svcName } catch { Write-Warning "Không tự bật được $svcName (cần quyền Administrator nếu dịch vụ đang tắt)." }
    }
}

# 2. Giải phóng cổng 8080 nếu còn tiến trình cũ
Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue |
    Select-Object -ExpandProperty OwningProcess -Unique |
    ForEach-Object {
        Write-Output "Đang dừng tiến trình cũ trên cổng 8080 (PID=$_)..."
        Stop-Process -Id $_ -Force -ErrorAction SilentlyContinue
    }

# 3. Tự động bật adb reverse tcp:8080 nếu có điện thoại cắm USB
$adb = Join-Path $env:LOCALAPPDATA "Android\Sdk\platform-tools\adb.exe"
if (Test-Path $adb) {
    $devs = & $adb devices 2>$null
    $serial = ($devs | Where-Object { $_ -match "^(\S+)\s+device$" } | ForEach-Object { $Matches[1] } | Select-Object -First 1)
    if ($serial) {
        & $adb -s $serial reverse tcp:8080 tcp:8080 | Out-Null
        Write-Output "[OK] Đã bật adb reverse tcp:8080 cho thiết bị $serial"
    }
}

$env:TRAVELMATE_STORAGE_DIR = $storageDir
$env:TRAVELMATE_LOG_FILE    = $logFile

Write-Output "=== Khởi chạy TravelMate Backend từ $beDir ==="
Write-Output "Media Storage  : $storageDir"
Write-Output "Runtime Log    : $logFile"

Set-Location $beDir
if ($Background) {
    Start-Process -FilePath "cmd.exe" -ArgumentList "/c", "run-dev-utf8.cmd" -WorkingDirectory $beDir -WindowStyle Minimized
    Write-Output "Đã khởi chạy Backend ở chế độ nền."
} else {
    .\run-dev-utf8.cmd
}
