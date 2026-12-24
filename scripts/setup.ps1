# One-time setup on Windows. Run from anywhere:  .\scripts\setup.ps1
param([string]$MysqlExe = "")

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot

foreach ($tool in "java", "node", "npm") {
    if (-not (Get-Command $tool -ErrorAction SilentlyContinue)) { throw "'$tool' is not installed or not on PATH. See README.md." }
}
if (-not $MysqlExe) {
    $found = Get-Command mysql -ErrorAction SilentlyContinue
    if ($found) { $MysqlExe = $found.Source }
    else {
        $MysqlExe = Get-ChildItem "C:\Program Files\MySQL\*\bin\mysql.exe" -ErrorAction SilentlyContinue |
            Select-Object -Last 1 -ExpandProperty FullName
    }
}
if (-not $MysqlExe) { throw "MySQL 8 not found. Install it, or run: .\scripts\setup.ps1 -MysqlExe 'C:\path\to\mysql.exe'" }

$envFile = Join-Path $root "backend\.env"
if (-not (Test-Path $envFile)) {
    do {
        $password = Read-Host "Choose a password for the web login 'admin' (8+ letters/digits)"
    } until ($password -match '^[A-Za-z0-9@_.\-]{8,}$')
    $text = [IO.File]::ReadAllText((Join-Path $root "backend\.env.example"))
    $text = [regex]::Replace($text, '(?m)^APP_PASSWORD=[^\r\n]*', { "APP_PASSWORD=$password" })
    [IO.File]::WriteAllText($envFile, $text, (New-Object Text.UTF8Encoding $false))
}

& (Join-Path $root "database\init-db.ps1") -MysqlExe $MysqlExe

Push-Location (Join-Path $root "frontend")
try { npm ci --no-audit --no-fund; if ($LASTEXITCODE -ne 0) { throw "npm failed" } }
finally { Pop-Location }

Write-Host "`nSetup complete. Now run:  .\scripts\start.ps1" -ForegroundColor Green
