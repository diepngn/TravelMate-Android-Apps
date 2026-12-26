$ErrorActionPreference = "Stop"

$wsRoot = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
Write-Output "=== TravelMate Workspace Setup ($wsRoot) ==="

$runtimeDirs = @(
    (Join-Path $wsRoot "runtime\uploads\accommodations"),
    (Join-Path $wsRoot "runtime\uploads\rooms"),
    (Join-Path $wsRoot "runtime\uploads\avatars"),
    (Join-Path $wsRoot "runtime\uploads\vouchers"),
    (Join-Path $wsRoot "runtime\uploads\tours"),
    (Join-Path $wsRoot "runtime\logs"),
    (Join-Path $wsRoot "backups\mysql")
)
foreach ($d in $runtimeDirs) {
    New-Item -ItemType Directory -Force -Path $d | Out-Null
}
Write-Output "[OK] Đã khởi tạo runtime/uploads/*, runtime/logs và backups/mysql."

$envExample = Join-Path $wsRoot "travelmate-platform\.env.example"
$envLocal   = Join-Path $wsRoot "travelmate-platform\travelmate\.env.local"
if (-not (Test-Path $envLocal) -and (Test-Path $envExample)) {
    Copy-Item $envExample $envLocal
    Write-Warning "Đã tạo file mẫu $envLocal từ .env.example — hãy điền DB_PASSWORD và các khóa API trước khi chạy."
} else {
    Write-Output "[OK] Cấu hình môi trường Backend đã sẵn sàng: $envLocal"
}

$javaCmd = Get-Command java -ErrorAction SilentlyContinue
if ($javaCmd) { Write-Output "[OK] Java: $($javaCmd.Source)" } else { Write-Warning "Chưa thấy java trên PATH (mvnw sẽ dùng JAVA_HOME nếu có)." }

$mysqlSvc = Get-Service MySQL* -ErrorAction SilentlyContinue | Select-Object -First 1
if ($mysqlSvc) { Write-Output "[OK] Dịch vụ MySQL: $($mysqlSvc.Name) ($($mysqlSvc.Status))" }

Write-Output "Hoàn tất setup. Dùng .\workspace-scripts\start-dev.ps1 để chạy hệ thống."
