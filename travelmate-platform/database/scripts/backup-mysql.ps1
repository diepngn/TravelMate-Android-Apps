param(
    [string]$DbHost = "127.0.0.1",
    [int]$Port = 3306,
    [string]$Database = "travelmate_db",
    [string]$OutputPath = "",
    [switch]$UpdateSchema,
    [switch]$SanitizeForGit
)

$ErrorActionPreference = "Stop"

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$dbRoot = Split-Path -Parent $scriptDir
$platformRoot = Split-Path -Parent $dbRoot
$workspaceRoot = Split-Path -Parent $platformRoot

# Xác định thư mục backups/mysql ngoài Git (ưu tiên C:\TravelMate_DACN\backups\mysql)
if ($workspaceRoot -and (
    (Test-Path (Join-Path $workspaceRoot "README_WORKSPACE.md")) -or
    (Test-Path (Join-Path $workspaceRoot "workspace-scripts")) -or
    (Test-Path (Join-Path $workspaceRoot "backups"))
)) {
    $localBackupDir = Join-Path $workspaceRoot "backups\mysql"
} else {
    $localBackupDir = Join-Path $platformRoot "backups\mysql"
}

$dbUser = if ($env:DB_USERNAME) { $env:DB_USERNAME } else { "root" }
$dbPass = if ($env:DB_PASSWORD) { $env:DB_PASSWORD } else { "" }

$envCandidates = @(
    (Join-Path $platformRoot "travelmate\.env.local"),
    (Join-Path $platformRoot "travelmate\.env"),
    (Join-Path $platformRoot ".env.local"),
    (Join-Path $platformRoot ".env")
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
    if ($UpdateSchema) {
        $schemaDir = Join-Path $dbRoot "schema"
        New-Item -ItemType Directory -Force -Path $schemaDir | Out-Null
        $OutputPath = Join-Path $schemaDir "${Database}.sql"
        $SanitizeForGit = $true
    } else {
        New-Item -ItemType Directory -Force -Path $localBackupDir | Out-Null
        $stamp = Get-Date -Format "yyyyMMdd_HHmmss"
        $OutputPath = Join-Path $localBackupDir "${Database}_backup_${stamp}.sql"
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
        throw "File SQL tạo ra rỗng hoặc không hợp lệ."
    }

    if ($SanitizeForGit) {
        $utf8NoBom = New-Object System.Text.UTF8Encoding($false)
        $sqlText = [System.IO.File]::ReadAllText($tempOutput, $utf8NoBom)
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
