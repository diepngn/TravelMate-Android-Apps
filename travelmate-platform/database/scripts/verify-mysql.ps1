param(
    [string]$DbHost = "127.0.0.1",
    [int]$Port = 3306,
    [string]$Database = "travelmate_db"
)

$ErrorActionPreference = "Stop"

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$dbRoot = Split-Path -Parent $scriptDir
$repoRoot = Split-Path -Parent $dbRoot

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
    throw "Không tìm thấy mysql.exe."
}

$prevPwd = $env:MYSQL_PWD
try {
    $env:MYSQL_PWD = $dbPass
    Write-Output "=== MySQL Server & Database ==="
    & $mysql -h $DbHost -P $Port -u $dbUser -D $Database -e "SELECT VERSION() AS mysql_version, DATABASE() AS active_db, COUNT(*) AS total_tables FROM information_schema.tables WHERE table_schema = '$Database';"
    Write-Output "=== Core Entity Row Counts ==="
    $query = @"
SELECT 'users' AS table_name, COUNT(*) AS row_count FROM users
UNION ALL SELECT 'accommodations', COUNT(*) FROM accommodations
UNION ALL SELECT 'rooms', COUNT(*) FROM rooms
UNION ALL SELECT 'room_child_age_rules', COUNT(*) FROM room_child_age_rules
UNION ALL SELECT 'bookings', COUNT(*) FROM bookings
UNION ALL SELECT 'payments', COUNT(*) FROM payments
UNION ALL SELECT 'tours', COUNT(*) FROM tours
UNION ALL SELECT 'tour_departures', COUNT(*) FROM tour_departures
UNION ALL SELECT 'trip_orders', COUNT(*) FROM trip_orders
UNION ALL SELECT 'vouchers', COUNT(*) FROM vouchers
UNION ALL SELECT 'reviews', COUNT(*) FROM reviews
UNION ALL SELECT 'travel_posts', COUNT(*) FROM travel_posts
UNION ALL SELECT 'partner_settlements', COUNT(*) FROM partner_settlements;
"@
    & $mysql -h $DbHost -P $Port -u $dbUser -D $Database -e $query
} finally {
    $env:MYSQL_PWD = $prevPwd
}
