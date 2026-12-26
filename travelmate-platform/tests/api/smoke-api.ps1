param(
    [string]$BaseUrl = "http://127.0.0.1:8080"
)

$ErrorActionPreference = "Stop"

$endpoints = @(
    "/api/v1/auth/google/config",
    "/api/v1/home",
    "/api/v1/accommodations",
    "/api/v1/tours",
    "/api/v1/vouchers"
)

foreach ($ep in $endpoints) {
    $res = Invoke-RestMethod -Uri "$BaseUrl$ep" -TimeoutSec 8
    if (-not $res.success) {
        throw "API $ep trả về success=false"
    }
    Write-Output "[PASS] GET $ep"
}
Write-Output "ALL_API_SMOKE_TESTS_PASSED"
