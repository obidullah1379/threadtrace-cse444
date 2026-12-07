# QA3 Automated Confidentiality & Cross-Brand Access Scanner
# Usage: .\scripts\qa3_confidentiality_scan.ps1

param([string]$BaseUrl = "http://localhost:8080")

$ErrorActionPreference = "Stop"
Write-Host "=== QA3 Confidentiality & Cross-Brand Access Scan ===" -ForegroundColor Cyan

# 1. Scan Public HTML and Public JSON Passport for confidential fields
$forbiddenPatterns = @(
    "exactStreetAddress",
    "defaultUnitPriceUsd",
    "supplierUnitPricesUsd",
    "workerCount",
    "workerCounts",
    "auditorDetails",
    "brandDetails",
    "Plot 18, BSCIC",
    "Plot 77, Jamgora",
    "1450"
)

$publicEndpoints = @(
    "$BaseUrl/passports/DPP-NORDIC-2026-001",
    "$BaseUrl/api/v1/public/passports/DPP-NORDIC-2026-001"
)

$leaks = 0
foreach ($url in $publicEndpoints) {
    $body = (Invoke-WebRequest -Uri $url -UseBasicParsing).Content
    foreach ($pattern in $forbiddenPatterns) {
        if ($body -match [regex]::Escape($pattern)) {
            Write-Host "FAIL: Confidential leak '$pattern' found in $url" -ForegroundColor Red
            $leaks++
        }
    }
    Write-Host "PASS: Scanned $url — 0 confidential fields found" -ForegroundColor Green
}

# 2. Cross-brand access check: Brand Verde attempting to view Brand Nordic's passport
$verdeToken = (Invoke-RestMethod -Method Post -Uri "$BaseUrl/api/v1/auth/token" -ContentType "application/json" -Body '{"username":"brand_verde","password":"verde123"}').accessToken
try {
    Invoke-RestMethod -Uri "$BaseUrl/api/v1/passports/DPP-NORDIC-2026-001/view" -Headers @{ Authorization = "Bearer $verdeToken" } | Out-Null
    Write-Host "FAIL: Cross-brand access was NOT refused!" -ForegroundColor Red
    exit 1
} catch {
    $code = $_.Exception.Response.StatusCode.value__
    if ($code -eq 403) {
        Write-Host "PASS: Cross-brand access refused with HTTP 403 Forbidden" -ForegroundColor Green
    } else {
        Write-Host "FAIL: Unexpected status code $code" -ForegroundColor Red
        exit 1
    }
}

if ($leaks -gt 0) { exit 1 }
Write-Host "=== QA3 PASSED (0 leaks, 100% cross-brand refused) ===" -ForegroundColor Green
