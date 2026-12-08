<#
.SYNOPSIS
    Starts a free, zero-install Cloudflare Quick Tunnel (via Docker) for ThreadTrace
    and automatically updates THREADTRACE_PUBLIC_BASE_URL so every generated QR code
    works from ANY mobile phone on 4G/5G or external Wi-Fi!

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File .\scripts\start_public_qr_tunnel.ps1
#>

$ErrorActionPreference = "Continue"

Write-Host "=== ThreadTrace Public Mobile QR Tunnel (Cloudflare Quick Tunnel) ===" -ForegroundColor Cyan

# Ensure core stack is running
docker compose up -d | Out-Null

# Remove any old tunnel container
docker rm -f threadtrace-tunnel 2>$null | Out-Null

Write-Host "Starting Cloudflare Quick Tunnel container..." -ForegroundColor Yellow
docker run -d `
    --name threadtrace-tunnel `
    --network threadtrace_default `
    cloudflare/cloudflared:latest `
    tunnel --no-autoupdate --url http://threadtrace-app:8080 | Out-Null

# Poll container logs for the generated trycloudflare.com URL
$publicUrl = $null
for ($i = 0; $i -lt 30; $i++) {
    Start-Sleep -Seconds 1
    $logs = docker logs threadtrace-tunnel 2>&1 | Out-String
    if ($logs -match '(https://[a-z0-9-]+\.trycloudflare\.com)') {
        $publicUrl = $Matches[1]
        break
    }
}

if (-not $publicUrl) {
    Write-Host "ERROR: Could not obtain Cloudflare Tunnel URL within 30s. Check 'docker logs threadtrace-tunnel'." -ForegroundColor Red
    exit 1
}

Write-Host "Public HTTPS Tunnel Active: $publicUrl" -ForegroundColor Green
Write-Host "Updating ThreadTrace QR base URL and restarting app container..." -ForegroundColor Yellow

$env:THREADTRACE_PUBLIC_BASE_URL = $publicUrl
docker compose up -d --no-deps --force-recreate app | Out-Null

# Wait until app is ready
for ($i = 0; $i -lt 30; $i++) {
    Start-Sleep -Seconds 1
    try {
        $health = Invoke-RestMethod -Uri "http://localhost:8080/actuator/health" -TimeoutSec 2
        if ($health.status -eq "UP") { break }
    } catch {}
}

Write-Host ""
Write-Host "==================================================================" -ForegroundColor Green
Write-Host " READY FOR LIVE MOBILE QR SCANNING (ANY 4G / 5G / WI-FI NETWORK)!" -ForegroundColor Green
Write-Host "==================================================================" -ForegroundColor Green
Write-Host " Public Dashboard : $publicUrl/"
Write-Host " Public Passport  : $publicUrl/passports/DPP-NORDIC-2026-001"
Write-Host " Local Dashboard  : http://localhost:8080/"
Write-Host ""
Write-Host " Refresh your browser (Ctrl+Shift+R) and scan ANY QR code with your phone!" -ForegroundColor Cyan
Write-Host " To stop the tunnel later: docker rm -f threadtrace-tunnel" -ForegroundColor DarkGray
