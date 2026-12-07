# QA4 Passport Delivery & DB-Down Cache Survival Verification
# Usage: .\scripts\qa4_db_down_cache_test.ps1

param([string]$BaseUrl = "http://localhost:8080")

$ErrorActionPreference = "Stop"
Write-Host "=== QA4 Public Passport Delivery & DB-Down Cache Test ===" -ForegroundColor Cyan

# 1. Warm cache & check response size / latency / ETag
$sw = [System.Diagnostics.Stopwatch]::StartNew()
$warm = Invoke-WebRequest -Uri "$BaseUrl/passports/DPP-NORDIC-2026-001" -UseBasicParsing
$sw.Stop()
$sizeKb = [math]::Round($warm.RawContentLength / 1024, 2)
Write-Host "Warm Request: HTTP $($warm.StatusCode) | $($sw.ElapsedMilliseconds) ms | Size: $sizeKb KB | ETag: $($warm.Headers['ETag']) | Cache: $($warm.Headers['X-ThreadTrace-Cache'])"

# 2. Stop PostgreSQL container to simulate total database outage
Write-Host "Stopping PostgreSQL container (docker compose stop postgres)..." -ForegroundColor Yellow
docker compose stop postgres | Out-Null
Start-Sleep -Seconds 2

try {
    $sw2 = [System.Diagnostics.Stopwatch]::StartNew()
    $downRes = Invoke-WebRequest -Uri "$BaseUrl/passports/DPP-NORDIC-2026-001" -UseBasicParsing
    $sw2.Stop()
    Write-Host "DB-DOWN Request: HTTP $($downRes.StatusCode) | $($sw2.ElapsedMilliseconds) ms | Cache: $($downRes.Headers['X-ThreadTrace-Cache'])" -ForegroundColor Green

    if ($downRes.StatusCode -ne 200 -or $sw2.ElapsedMilliseconds -ge 2000) {
        Write-Host "FAIL: QA4 target violated during DB outage!" -ForegroundColor Red
        exit 1
    }
    Write-Host "=== QA4 PASSED (Served from Redis cache in $($sw2.ElapsedMilliseconds) ms while PostgreSQL was DOWN!) ===" -ForegroundColor Green
} finally {
    Write-Host "Restarting PostgreSQL container..." -ForegroundColor Yellow
    docker compose start postgres | Out-Null
}
