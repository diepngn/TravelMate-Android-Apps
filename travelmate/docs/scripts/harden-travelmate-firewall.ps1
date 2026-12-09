<#
.SYNOPSIS
    TravelMate Stage 10 Windows Firewall Hardening Script (Safe Preview by default).
.DESCRIPTION
    1) Verifies existing user backup (C:\TravelMate_Backup\TravelMate-Firewall-Backup.wfw) and exports a fresh pre-apply backup.
       Halts immediately if backup verification/export fails.
    2) Targets ONLY the exact audited TravelMate/Tailscale/MySQL/JDK21 inbound Allow rules by unique Rule Name (never wildcard Program disables).
       Does NOT touch Android Studio JBR, NetBeans JDK, Node.js, or Tailscale-Process (WireGuard UDP).
    3) Allows ONLY IPv4 Tailscale phone (100.102.145.39) -> Windows Tailscale IP (100.64.214.6) TCP 8080 on Tailscale interface.
    4) Explicitly blocks MySQL (3306, 33060), Java RMI Registry (1099), Java RMI Object (1098), and Spring DevTools (35729)
       over both IPv4 & IPv6 on Tailscale, Wi-Fi, and Ethernet 2 while keeping 127.0.0.1 loopback and USB adb reverse working.
.EXAMPLE
    .\harden-travelmate-firewall.ps1
    (Preview mode — prints full rule table and planned actions without modifying Firewall)
.EXAMPLE
    .\harden-travelmate-firewall.ps1 -Apply
    (Requires PowerShell Run as Administrator — verifies/creates backup then applies rules)
#>
[CmdletBinding()]
param(
    [switch]$Apply,
    [string]$BackupFile = "C:\TravelMate_Backup\TravelMate-Firewall-Backup.wfw",
    [string]$TailscalePcIp = "100.64.214.6",
    [string]$TailscalePhoneIp = "100.102.145.39",
    [int]$BackendPort = 8080,
    [string[]]$ProtectedPorts = @("3306", "33060", "1099", "1098", "35729"),
    [string[]]$ExternalInterfaces = @("Tailscale", "Wi-Fi", "Ethernet 2")
)

$ErrorActionPreference = 'Stop'

Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host " TravelMate Stage 10 - Windows Firewall Audit & Hardening" -ForegroundColor Cyan
Write-Host " Mode: $(if ($Apply) { 'APPLY (Administrator)' } else { 'PREVIEW ONLY (No changes)' })" -ForegroundColor Yellow
Write-Host "==========================================================" -ForegroundColor Cyan

# Exact unique Rule Names audited on this workstation (never wildcard disable all java/openjdk rules)
$ExactRuleNamesToDisable = @(
    # Tailscale auto-created blanket inbound rules (IPv4 100.64.214.6 & IPv6 fd7a:115c:a1e0::f94a:d607, LocalPort Any)
    "{892B22D4-ACBE-4627-951F-931B3B8CC864}",
    "{2B1C28E5-5388-4057-9665-A416D675A6F8}",
    # Blanket TCP 3306 & 33060 rules on Any profile / Any interface
    "{C3C8D1EC-C9FB-4002-B2B2-4A920F5C0441}",
    "{DDCF2687-0064-4DD7-AC50-DE3DC3E334FE}",
    # Active MySQL Server 8.4 Public inbound Allow rules (LocalPort Any)
    "TCP Query User{3A9453A9-B1C1-4B79-9070-E0CC61BFE433}C:\program files\mysql\mysql server 8.4\bin\mysqld.exe",
    "UDP Query User{E99816B9-3731-4A23-83D1-779C2CA79B30}C:\program files\mysql\mysql server 8.4\bin\mysqld.exe",
    # Laragon MySQL Public inbound Allow rules (LocalPort Any)
    "TCP Query User{58E64A1A-B331-456E-B508-9EA4D9D97318}C:\laragon\bin\mysql\mysql-8.4.3-winx64\bin\mysqld.exe",
    "UDP Query User{F6BCB4EA-23AA-412A-A32E-510C9C68BA24}C:\laragon\bin\mysql\mysql-8.4.3-winx64\bin\mysqld.exe",
    # Exact Eclipse Adoptium JDK 21 Public inbound Allow rules (LocalPort Any - exposes 1099/35729/RMI)
    "TCP Query User{6C5235A1-1401-4076-B616-AFFD3EF84D58}C:\users\diepn\.gradle\jdks\eclipse_adoptium-21-amd64-windows.2\bin\java.exe",
    "UDP Query User{3A8BD3FA-F156-459D-A4E6-CEA41315CF25}C:\users\diepn\.gradle\jdks\eclipse_adoptium-21-amd64-windows.2\bin\java.exe"
)

function Show-RuleDetails([Microsoft.Management.Infrastructure.CimInstance[]]$Rules) {
    foreach ($r in $Rules) {
        $pf = $r | Get-NetFirewallPortFilter
        $af = $r | Get-NetFirewallAddressFilter
        $inf = $r | Get-NetFirewallInterfaceFilter
        $app = $r | Get-NetFirewallApplicationFilter
        [PSCustomObject]@{
            Name           = $r.Name
            DisplayName    = $r.DisplayName
            Enabled        = $r.Enabled
            Program        = ($app.Program -join ',')
            Direction      = $r.Direction
            Action         = $r.Action
            Profile        = $r.Profile
            Protocol       = $pf.Protocol
            LocalPort      = ($pf.LocalPort -join ',')
            LocalAddress   = ($af.LocalAddress -join ',')
            RemoteAddress  = ($af.RemoteAddress -join ',')
            InterfaceAlias = ($inf.InterfaceAlias -join ',')
        }
    }
}

Write-Host "`n[1/4] Kiem tra File Sao luu Firewall: $BackupFile" -ForegroundColor Cyan
if (-not (Test-Path $BackupFile)) {
    Write-Error "KHONG TIM THAY file sao luu $BackupFile. Dung thuc thi de bao dam an toan!"
    exit 1
}
$backupItem = Get-Item $BackupFile
if ($backupItem.Length -le 0) {
    Write-Error "File sao luu $BackupFile rong (0 bytes). Dung thuc thi!"
    exit 1
}
Write-Host "  OK: Tim thay backup ($($backupItem.Length) bytes, $($backupItem.LastWriteTime))" -ForegroundColor Green

Write-Host "`n[2/4] Danh sach Exact Rule se bi VO HIEU HOA (khong anh huong Tailscale-Process, Android Studio JBR, NetBeans, Node.js):" -ForegroundColor Cyan
$matchedRules = @()
foreach ($ruleName in $ExactRuleNamesToDisable) {
    $found = Get-NetFirewallRule -Name $ruleName -ErrorAction SilentlyContinue
    if ($found) {
        $matchedRules += $found
    }
}
if ($matchedRules.Count -gt 0) {
    Show-RuleDetails $matchedRules | Format-List Name, DisplayName, Enabled, Program, Direction, Action, Profile, Protocol, LocalPort, LocalAddress, RemoteAddress, InterfaceAlias
} else {
    Write-Host "  Khong co rule nao trong danh sach can tat (co the da tat truoc do)." -ForegroundColor Gray
}

# Scan fast only rules whose DisplayName/Program touches relevant TravelMate/Tailscale/Java/MySQL surfaces
Write-Host "[2b] Kiem tra nhanh cac rule Inbound Allow khac lien quan Tailscale/MySQL/Java/8080/3306/1099:" -ForegroundColor Cyan
$extraRisks = @()
$candidateAllow = Get-NetFirewallRule -Enabled True -Direction Inbound -Action Allow | Where-Object {
    $_.DisplayName -match 'Tailscale|MySQL|TravelMate|Java|JDK|OpenJDK|3306|8080|1099|35729|RMI'
}
foreach ($r in $candidateAllow) {
    if ($ExactRuleNamesToDisable -contains $r.Name) { continue }
    $pf = $r | Get-NetFirewallPortFilter
    $app = $r | Get-NetFirewallApplicationFilter
    $lp = ($pf.LocalPort -join ',')
    $prog = ($app.Program -join ',')
    if ($r.DisplayName -match 'Tailscale-In|MySQL|TravelMate' -or
        ($lp -match '\b(8080|3306|33060|1099|1098|35729)\b') -or
        ($prog -match 'eclipse_adoptium-21|mysqld\.exe')) {
        $extraRisks += $r
    }
}
if ($extraRisks.Count -gt 0) {
    Show-RuleDetails $extraRisks | Format-List Name, DisplayName, Program, Direction, Action, Profile, Protocol, LocalPort, LocalAddress, RemoteAddress, InterfaceAlias
} else {
    Write-Host "  Khong phat hien rule mo rong bo sung nao (OpenJDK Android Studio/NetBeans, Node.js va Tailscale-Process duoc giu nguyen)." -ForegroundColor Green
}

Write-Host "`n[3/4] Ke hoach tao Rule moi (IPv4 Tailscale 8080 + Explicit Block IPv4/IPv6 cho 3306/33060/1099/1098/35729):" -ForegroundColor Cyan
Write-Host "  + ALLOW: DisplayName='TravelMate Backend 8080 (Tailscale POCO X7 Pro Only)' | In TCP LocalPort=$BackendPort | Local=$TailscalePcIp | Remote=$TailscalePhoneIp | Interface=Tailscale | Profile=Any"
foreach ($p in $ProtectedPorts) {
    Write-Host "  + BLOCK: DisplayName='TravelMate Block Inbound TCP $p' | In TCP LocalPort=$p | Interface=$($ExternalInterfaces -join ',') | Local/Remote=Any (IPv4+IPv6) | Profile=Any"
}

if (-not $Apply) {
    Write-Host "`n[PREVIEW HOAN TAT] Chua co thay doi nao duoc ghi vao Windows Firewall." -ForegroundColor Yellow
    Write-Host "De ap dung that, hay mo PowerShell voi quyen Administrator va chay:" -ForegroundColor Yellow
    Write-Host "  Set-ExecutionPolicy -Scope Process Bypass -Force" -ForegroundColor White
    Write-Host "  `"$PSCommandPath`" -Apply" -ForegroundColor White
    exit 0
}

# Verify Administrator before mutating Firewall
$isAdmin = ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)
if (-not $isAdmin) {
    Write-Error "LOI: Can mo PowerShell bang 'Run as Administrator' khi dung co -Apply!"
    exit 1
}

# Export a fresh pre-apply snapshot next to user's backup and STOP if export fails
$stamp = Get-Date -Format "yyyyMMdd-HHmmss"
$preApplyBackup = Join-Path (Split-Path $BackupFile -Parent) "TravelMate-Firewall-PreApply-$stamp.wfw"
Write-Host "`n[4/4] Xuat them ban sao luu tuc thoi truoc khi ap dung: $preApplyBackup" -ForegroundColor Cyan
netsh advfirewall export "$preApplyBackup" | Out-Null
if ($LASTEXITCODE -ne 0 -or -not (Test-Path $preApplyBackup) -or (Get-Item $preApplyBackup).Length -le 0) {
    Write-Error "SAO LUU THAT BAI ($preApplyBackup). Dung thuc thi ngay lap tuc!"
    exit 1
}
Write-Host "  OK: Da sao luu Pre-Apply thanh cong." -ForegroundColor Green

# 1. Disable exact overly broad rules
foreach ($r in $matchedRules) {
    if ($r.Enabled -eq 'True') {
        Disable-NetFirewallRule -Name $r.Name
        Write-Host "  Disabled rule: $($r.DisplayName) [$($r.Name)]" -ForegroundColor DarkYellow
    }
}

# 2. Create idempotent TravelMate narrow Allow rule on Tailscale interface only
$allowName = "TravelMate-Backend-8080-Tailscale-Phone"
Get-NetFirewallRule -Name $allowName -ErrorAction SilentlyContinue | Remove-NetFirewallRule -ErrorAction SilentlyContinue
New-NetFirewallRule `
    -Name $allowName `
    -DisplayName "TravelMate Backend 8080 (Tailscale POCO X7 Pro Only)" `
    -Direction Inbound `
    -Protocol TCP `
    -LocalPort $BackendPort `
    -LocalAddress $TailscalePcIp `
    -RemoteAddress $TailscalePhoneIp `
    -InterfaceAlias "Tailscale" `
    -Action Allow `
    -Profile Any | Out-Null
Write-Host "  Created ALLOW: $allowName ($TailscalePhoneIp -> ${TailscalePcIp}:$BackendPort on Tailscale)" -ForegroundColor Green

# 3. Create idempotent explicit Inbound Block rules (covers IPv4 & IPv6) on non-loopback adapters
foreach ($p in $ProtectedPorts) {
    $blockName = "TravelMate-Block-Inbound-$p"
    Get-NetFirewallRule -Name $blockName -ErrorAction SilentlyContinue | Remove-NetFirewallRule -ErrorAction SilentlyContinue
    New-NetFirewallRule `
        -Name $blockName `
        -DisplayName "TravelMate Block Inbound TCP $p" `
        -Direction Inbound `
        -Protocol TCP `
        -LocalPort $p `
        -InterfaceAlias $ExternalInterfaces `
        -Action Block `
        -Profile Any | Out-Null
    Write-Host "  Created BLOCK: $blockName (TCP $p on $($ExternalInterfaces -join ', '))" -ForegroundColor Green
}

Write-Host "`n[XONG] Da cap nhat Firewall an toan. USB adb reverse va 127.0.0.1 loopback khong bi anh huong." -ForegroundColor Green
Write-Host "Khoi phuc khi can: netsh advfirewall import `"$BackupFile`"" -ForegroundColor Gray
