param(
    [string]$DbHost = "127.0.0.1",
    [int]$Port = 3306,
    [string]$Database = "travelmate_db",
    [string]$OutputPath = "",
    [switch]$Timestamped,
    [switch]$SanitizeForGit
)

$ErrorActionPreference = "Stop"

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$dbRoot = Split-Path -Parent $scriptDir
$repoRoot = Split-Path -Parent $dbRoot
$backupDir = Join-Path $dbRoot "backups"
New-Item -ItemType Directory -Force -Path $backupDir | Out-Null

# Đọc thông tin kết nối MySQL từ travelmate/.env.local hoặc biến môi trường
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

$mysqldumpCmd = Get-Command mysqldump -ErrorAction SilentlyContinue
$mysqldump = if ($mysqldumpCmd) {
    $mysqldumpCmd.Source
} else {
    Get-ChildItem "C:\Program Files\MySQL" -Filter "mysqldump.exe" -Recurse -ErrorAction SilentlyContinue |
        Sort-Object FullName -Descending |
        Select-Object -First 1 -ExpandProperty FullName
}

if (-not $mysqldump -or -not (Test-Path $mysqldump)) {
    throw "Không tìm thấy mysqldump.exe. Hãy cài đặt MySQL Server 8.x hoặc thêm thư mục bin của MySQL vào PATH."
}

if ([string]::IsNullOrWhiteSpace($OutputPath)) {
    if ($Timestamped) {
        $stamp = Get-Date -Format "yyyyMMdd_HHmmss"
        $OutputPath = Join-Path $backupDir "${Database}_backup_${stamp}.sql"
    } else {
        $OutputPath = Join-Path $backupDir "${Database}_backup.sql"
    }
}

$tempOutput = "${OutputPath}.tmp"
$prevPwd = $env:MYSQL_PWD
try {
    $env:MYSQL_PWD = $dbPass
    $dumpArgs = @(
        "-h", $DbHost,
        "-P", "$Port",
        "-u", $dbUser,
        "--single-transaction",
        "--routines",
        "--triggers",
        "--events",
        "--hex-blob",
        "--default-character-set=utf8mb4",
        "--set-gtid-purged=OFF",
        "--add-drop-database",
        "--ignore-table=${Database}.tour_accommodation_links_backup_20261212",
        "--databases", $Database,
        "--result-file=$tempOutput"
    )

    & $mysqldump @dumpArgs
    if ($LASTEXITCODE -ne 0) {
        throw "mysqldump thất bại với mã lỗi $LASTEXITCODE."
    }

    if (-not (Test-Path $tempOutput) -or (Get-Item $tempOutput).Length -lt 1024) {
        throw "File backup tạo ra rỗng hoặc không hợp lệ."
    }

    if ($SanitizeForGit) {
        $utf8NoBom = New-Object System.Text.UTF8Encoding($false)
        $sqlText = [System.IO.File]::ReadAllText($tempOutput, $utf8NoBom)
        # Ẩn địa chỉ Gmail cá nhân / test khi đẩy lên GitHub công khai, giữ nguyên khóa ngoại & đơn hàng
        $sqlText = $sqlText.Replace("diepnguyen5947@gmail.com", "google.demo@travelmate.vn")
        $sqlText = $sqlText.Replace("huong.ngo@gmail.com", "huong.ngo@travelmate.vn")
        $sqlText = [System.Text.RegularExpressions.Regex]::Replace(
            $sqlText,
            "https://lh3\.googleusercontent\.com/[^']+",
            "/assets/images/avatar-default.png"
        )
        [System.IO.File]::WriteAllText($tempOutput, $sqlText, $utf8NoBom)
    }

    Move-Item -Force -Path $tempOutput -Destination $OutputPath
    $fileInfo = Get-Item $OutputPath
    Write-Output "BACKUP_OK: $($fileInfo.FullName) ($([Math]::Round($fileInfo.Length / 1KB, 1)) KB)"
} finally {
    $env:MYSQL_PWD = $prevPwd
    if (Test-Path $tempOutput) { Remove-Item $tempOutput -Force -ErrorAction SilentlyContinue }
}
