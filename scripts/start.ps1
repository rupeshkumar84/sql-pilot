# Builds and starts SQL PILOT (backend in a new window, frontend in this one).
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot

$mvn = (Get-Command mvn -ErrorAction SilentlyContinue).Source
if (-not $mvn) {
    $mvn = Get-ChildItem "$HOME\.maven\*\bin\mvn.cmd" -ErrorAction SilentlyContinue | Select-Object -Last 1 -ExpandProperty FullName
}
if (-not $mvn) { throw "Apache Maven not found. Run: winget install Apache.Maven  (then open a new terminal)" }

if (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue) {
    Write-Host "Port 8080 is already in use - assuming the backend is running." -ForegroundColor Yellow
} else {
    Start-Process powershell -WorkingDirectory (Join-Path $root "backend") -ArgumentList "-NoExit", "-Command", "& '$mvn' spring-boot:run"
}

Set-Location (Join-Path $root "frontend")
Write-Host "Open http://localhost:5173" -ForegroundColor Green
npm run dev
