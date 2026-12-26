$ErrorActionPreference = "Stop"

$wsRoot = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
Write-Output "=== TravelMate Workspace Setup ($wsRoot) ==="

$storageDirs = @(
    "storage\public\accommodations\demo",
    "storage\public\accommodations\uploads",
    "storage\public\rooms\demo",
    "storage\public\rooms\uploads",
    "storage\public\tours\demo",
    "storage\public\tours\uploads",
    "storage\public\destinations\demo",
    "storage\public\destinations\uploads",
    "storage\public\vouchers\demo",
    "storage\public\vouchers\uploads",
    "storage\public\amenities\demo",
    "storage\public\amenities\uploads",
    "storage\public\banners\demo",
    "storage\public\banners\uploads",
    "storage\public\travel-posts\demo",
    "storage\public\travel-posts\uploads",
    "storage\private\avatars",
    "storage\private\partner-documents",
    "storage\private\attachments",
    "storage\temp",
    "runtime\logs",
    "backups\mysql",
    "backups\media"
)
foreach ($rel in $storageDirs) {
    New-Item -ItemType Directory -Force -Path (Join-Path $wsRoot $rel) | Out-Null
}
Write-Output "[OK] Đã khởi tạo cấu trúc storage/{public,private,temp}, runtime/logs và backups/{mysql,media}."

$envExample = Join-Path $wsRoot ".env.example"
$envLocal   = Join-Path $wsRoot "travelmate-platform\travelmate\.env.local"
if (-not (Test-Path $envLocal) -and (Test-Path $envExample)) {
    Copy-Item $envExample $envLocal
    Write-Warning "Đã tạo file mẫu $envLocal từ .env.example — hãy điền DB_PASSWORD và các khóa API trước khi chạy."
} else {
    Write-Output "[OK] Cấu hình môi trường Backend đã sẵn sàng: $envLocal"
}

$sqlFile = Join-Path $wsRoot "travelmate-platform\database\TravelMate.sql"
if (Test-Path $sqlFile) {
    Write-Output "[OK] File SQL chuẩn: $sqlFile"
} else {
    Write-Warning "Chưa thấy file SQL chuẩn: $sqlFile"
}

$javaCmd = Get-Command java -ErrorAction SilentlyContinue
if ($javaCmd) { Write-Output "[OK] Java: $($javaCmd.Source)" } else { Write-Warning "Chưa thấy java trên PATH (mvnw sẽ dùng JAVA_HOME nếu có)." }

$mysqlSvc = Get-Service MySQL* -ErrorAction SilentlyContinue | Select-Object -First 1
if ($mysqlSvc) { Write-Output "[OK] Dịch vụ MySQL: $($mysqlSvc.Name) ($($mysqlSvc.Status))" }

Write-Output "Hoàn tất setup. Dùng .\workspace-scripts\start-dev.ps1 để chạy hệ thống."
