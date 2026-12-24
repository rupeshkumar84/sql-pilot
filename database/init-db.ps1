# Creates database + users, tables and sample data using the MySQL command-line client.
# Usage (PowerShell, from the project root):   .\database\init-db.ps1
# Optional:  .\database\init-db.ps1 -MysqlExe "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -User root

param(
    [string]$MysqlExe = "mysql",
    [string]$User = "root"
)

$ErrorActionPreference = "Stop"
$here = Split-Path -Parent $MyInvocation.MyCommand.Path

if (-not (Get-Command $MysqlExe -ErrorAction SilentlyContinue) -and -not (Test-Path $MysqlExe)) {
    Write-Host "mysql.exe not found. Pass its path:  .\database\init-db.ps1 -MysqlExe 'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe'" -ForegroundColor Red
    exit 1
}

$securePwd = Read-Host "Enter MySQL '$User' password" -AsSecureString
$pwd = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePwd))
$env:MYSQL_PWD = $pwd   # avoids the "password on command line" warning

try {
    foreach ($f in "01_create_database.sql", "02_schema.sql", "03_seed_data.sql") {
        Write-Host "Running $f ..." -ForegroundColor Cyan
        $path = Join-Path $here $f
        # cmd.exe handles the "<" redirect reliably for large files
        cmd /c "`"$MysqlExe`" --default-character-set=utf8mb4 -u $User < `"$path`""
        if ($LASTEXITCODE -ne 0) { throw "$f failed (exit code $LASTEXITCODE)" }
    }
    Write-Host "`nDatabase nl2sql_db is ready. Row counts:" -ForegroundColor Green
    cmd /c "`"$MysqlExe`" -u $User -e `"SELECT 'departments' t, COUNT(*) n FROM nl2sql_db.departments UNION ALL SELECT 'faculty', COUNT(*) FROM nl2sql_db.faculty UNION ALL SELECT 'students', COUNT(*) FROM nl2sql_db.students UNION ALL SELECT 'subjects', COUNT(*) FROM nl2sql_db.subjects UNION ALL SELECT 'marks', COUNT(*) FROM nl2sql_db.marks UNION ALL SELECT 'fee_payments', COUNT(*) FROM nl2sql_db.fee_payments;`""
}
finally {
    Remove-Item Env:\MYSQL_PWD -ErrorAction SilentlyContinue
}
