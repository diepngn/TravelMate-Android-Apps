param(
    [string]$DbHost = "127.0.0.1",
    [int]$Port = 3306,
    [string]$Database = "travelmate_db",
    [string]$BackupFile = "",
    [switch]$Force
)

$ErrorActionPreference = "Stop"

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$dbRoot = Split-Path -Parent $scriptDir
$repoRoot = Split-Path -Parent $dbRoot

if ([string]::IsNullOrWhiteSpace($BackupFile)) {
    $BackupFile = Join-Path $dbRoot "backups\${Database}_backup.sql"
}
if (-not (Test-Path $BackupFile)) {
    throw "Không tìm thấy file backup: $BackupFile"
}

if (-not $Force) {
    Write-Warning "Thao tác này sẽ ghi đè toàn bộ CSDL '$Database' bằng file: $BackupFile"
    $confirm = Read-Host "Nhập YES để tiếp tục khôi phục"
    if ($confirm -ne "YES") {
        Write-Output "Đã hủy thao tác khôi phục."
        exit 0
    }
}

$dbUser = if ($env:DB_USERNAME) { $env:DB_USERNAME } else { "root" }
$dbPass = if ($env:DB_PASSWORD) { $env:DB_PASSWORD } else { "" }

$envCandidates = @(
    (Join-Path $repoRoot "travelmate\.env.local"),
    (Join-Path $repoRoot "travelmate\.env"),
    (Join-Path $repoRoot ".env.local"),
    (Join-Path $repoRoot ".env")
)
foreach ($envFile in $envCandidates) {
    if (Test-Path $envFile) {
        foreach ($line in Get-Content $envFile) {
            if ($line -match '^\s*#') { continue }
            if (-not $env:DB_USERNAME -and $line -match '^\s*DB_USERNAME\s*=\s*(.+)$') {
                $dbUser = $Matches[1].Trim().Trim('"').Trim("'")
            }
            if (-not $env:DB_PASSWORD -and $line -match '^\s*DB_PASSWORD\s*=\s*(.+)$') {
                $dbPass = $Matches[1].Trim().Trim('"').Trim("'")
            }
        }
        break
    }
}

$mysqlCmd = Get-Command mysql -ErrorAction SilentlyContinue
$mysql = if ($mysqlCmd) {
    $mysqlCmd.Source
} else {
    Get-ChildItem "C:\Program Files\MySQL" -Filter "mysql.exe" -Recurse -ErrorAction SilentlyContinue |
        Sort-Object FullName -Descending |
        Select-Object -First 1 -ExpandProperty FullName
}

if (-not $mysql -or -not (Test-Path $mysql)) {
    throw "Không tìm thấy mysql.exe. Hãy cài đặt MySQL Server 8.x hoặc thêm thư mục bin của MySQL vào PATH."
}

$prevPwd = $env:MYSQL_PWD
try {
    $env:MYSQL_PWD = $dbPass
    $cmdLine = "`"$mysql`" -h $DbHost -P $Port -u $dbUser --default-character-set=utf8mb4 < `"$BackupFile`""
    cmd.exe /c $cmdLine
    if ($LASTEXITCODE -ne 0) {
        throw "Khôi phục MySQL thất bại với mã lỗi $LASTEXITCODE."
    }
    Write-Output "RESTORE_OK: Đã khôi phục $Database từ $BackupFile"
} finally {
    $env:MYSQL_PWD = $prevPwd
}
