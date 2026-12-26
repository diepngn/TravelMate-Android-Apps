$ErrorActionPreference = "Stop"

$listeners = Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue |
    Select-Object -ExpandProperty OwningProcess -Unique

if (-not $listeners) {
    Write-Output "Không có tiến trình nào đang lắng nghe trên cổng 8080."
    exit 0
}

foreach ($procId in $listeners) {
    Stop-Process -Id $procId -Force -ErrorAction SilentlyContinue
    Write-Output "Đã dừng tiến trình Backend trên cổng 8080 (PID=$procId)."
}
