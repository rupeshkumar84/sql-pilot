# Creates the database, tables, sample data and the two accounts on a TiDB Cloud Starter cluster.
# Run it yourself in a terminal, from the project root:   .\database\setup-tidb.ps1
# Host and user are shown in TiDB Cloud under "Connect". It asks for the password (not saved).
# WARNING: it drops and re-creates the demo tables in nl2sql_db.

$ErrorActionPreference = "Stop"
$here = Split-Path -Parent $MyInvocation.MyCommand.Path

$mysql = (Get-Command mysql -ErrorAction SilentlyContinue).Source
if (-not $mysql) {
    $mysql = Get-ChildItem "$HOME\tools\mysql-*\bin\mysql.exe", "C:\Program Files\MySQL\*\bin\mysql.exe" -ErrorAction SilentlyContinue |
        Select-Object -First 1 -ExpandProperty FullName
}
if (-not $mysql) { throw "mysql.exe not found" }

$server = (Read-Host "TiDB host (like gateway01.xxxx.prod.aws.tidbcloud.com)").Trim()
$root = (Read-Host "TiDB user (like 3AbCdEfGh.root)").Trim()
if ($root -notmatch '^(.+)\.root$') { throw "The user must end with .root" }
$prefix = $Matches[1]
$secure = Read-Host "TiDB password" -AsSecureString

function New-Password {
    $chars = [char[]]'abcdefghijkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789'
    $bytes = New-Object byte[] 24
    [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
    "aA7" + (-join ($bytes | ForEach-Object { $chars[$_ % $chars.Length] }))
}
$appUser = "$prefix.app"
$readUser = "$prefix.reader"
$appPassword = New-Password
$readPassword = New-Password

$setup = @"
CREATE DATABASE IF NOT EXISTS nl2sql_db CHARACTER SET utf8mb4;
CREATE USER IF NOT EXISTS '$appUser'@'%' IDENTIFIED BY '$appPassword';
ALTER USER '$appUser'@'%' IDENTIFIED BY '$appPassword';
GRANT ALL PRIVILEGES ON nl2sql_db.* TO '$appUser'@'%';
CREATE USER IF NOT EXISTS '$readUser'@'%' IDENTIFIED BY '$readPassword';
ALTER USER '$readUser'@'%' IDENTIFIED BY '$readPassword';
"@
$schema = (Get-Content (Join-Path $here "02_schema.sql") -Raw).Replace("'nl2sql_readonly'@'localhost'", "'$readUser'@'%'")
$seed = Get-Content (Join-Path $here "03_seed_data.sql") -Raw -Encoding UTF8

$work = Join-Path ([IO.Path]::GetTempPath()) ("tidb-" + [guid]::NewGuid())
New-Item -ItemType Directory $work | Out-Null
try {
    $sqlFile = Join-Path $work "setup.sql"
    [IO.File]::WriteAllText($sqlFile, "$setup`n$schema`n$seed", (New-Object Text.UTF8Encoding $false))
    $ca = Join-Path $work "ca.pem"
    Invoke-WebRequest "https://letsencrypt.org/certs/isrgrootx1.pem" -OutFile $ca -UseBasicParsing
    $env:MYSQL_PWD = [Net.NetworkCredential]::new("", $secure).Password
    Write-Host "Creating tables and sample data ..." -ForegroundColor Cyan
    cmd /c "`"$mysql`" --default-character-set=utf8mb4 -h $server -P 4000 -u $root --ssl-mode=VERIFY_IDENTITY --ssl-ca=`"$ca`" < `"$sqlFile`""
    if ($LASTEXITCODE -ne 0) { throw "TiDB setup failed (exit code $LASTEXITCODE)" }
} finally {
    Remove-Item Env:\MYSQL_PWD -ErrorAction SilentlyContinue
    Remove-Item $work -Recurse -Force
}

$out = Join-Path $here "tidb-render.env"   # ignored by git (*.env)
@(
    "DB_URL=jdbc:mysql://${server}:4000/nl2sql_db?sslMode=VERIFY_IDENTITY&readOnlyPropagatesToServer=false&serverTimezone=UTC&characterEncoding=utf8"
    "DB_APP_USER=$appUser"
    "DB_APP_PASSWORD=$appPassword"
    "DB_READONLY_USER=$readUser"
    "DB_READONLY_PASSWORD=$readPassword"
) | Set-Content $out -Encoding ascii
Write-Host "Done. Copy the 5 values from $out into Render." -ForegroundColor Green
