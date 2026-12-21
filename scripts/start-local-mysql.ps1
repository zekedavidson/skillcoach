# Convenience for this workspace's portable verification installation; no Windows service is installed.
. "$PSScriptRoot\env.ps1"
Set-Location -LiteralPath $ProjectRoot
$installRoot = Join-Path $ProjectRoot '.tools\mysql\mysql-8.0.41-winx64'
$dataRoot = Join-Path $ProjectRoot '.tools\mysql-data'
if (-not (Test-Path -LiteralPath (Join-Path $installRoot 'bin\mysqld.exe')) -or -not (Test-Path -LiteralPath $dataRoot)) {
    throw 'Portable verification MySQL is not available. Use your installed MySQL 8 server instead.'
}
& (Join-Path $installRoot 'bin\mysqld.exe') --no-defaults "--basedir=$installRoot" "--datadir=$dataRoot" --bind-address=127.0.0.1 --port=3307 --mysqlx=0 --skip-log-bin --console
