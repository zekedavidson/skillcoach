param([string]$MySql='mysql', [string]$HostName='127.0.0.1', [int]$Port=3306, [string]$UserName='root', [switch]$Explain)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$sql = if ($Explain) { Get-Content -LiteralPath (Join-Path $root 'database\explain.sql') -Raw } else {
    "CREATE DATABASE IF NOT EXISTS skillcoach CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci; USE skillcoach;`n" +
    ((@('schema.sql','seed.sql','views.sql') | ForEach-Object { Get-Content -LiteralPath (Join-Path $root "database\$_") -Raw }) -join "`n")
}
if ($Explain) {
    New-Item -ItemType Directory -Force -Path (Join-Path $root 'evaluation\results') | Out-Null
    $sql | & $MySql -h $HostName -P $Port -u $UserName -p --default-character-set=utf8mb4 --database=skillcoach 2>&1 | Tee-Object -FilePath (Join-Path $root 'evaluation\results\explain.txt')
} else {
    $sql | & $MySql -h $HostName -P $Port -u $UserName -p --default-character-set=utf8mb4
}
if ($LASTEXITCODE -ne 0) { throw 'MySQL import or EXPLAIN failed. Check the server and credentials.' }
