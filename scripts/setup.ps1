param([switch]$SkipPython)
. "$PSScriptRoot\env.ps1"
Set-Location -LiteralPath $ProjectRoot
if (-not (Test-Path -LiteralPath '.env')) {
    Copy-Item -LiteralPath '.env.example' -Destination '.env'
    function New-Key {
        $bytes = New-Object byte[] 32
        $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
        try { $rng.GetBytes($bytes); [Convert]::ToBase64String($bytes) } finally { $rng.Dispose() }
    }
    $text = [IO.File]::ReadAllText((Join-Path $ProjectRoot '.env'))
    $text = $text.Replace('JWT_SECRET=', 'JWT_SECRET=' + (New-Key)).Replace('AES_KEY=', 'AES_KEY=' + (New-Key))
    [IO.File]::WriteAllText((Join-Path $ProjectRoot '.env'), $text)
    Write-Host 'Created .env with independent random keys. Set your MySQL credentials in it.'
}
Import-ProjectEnv
Set-ProjectTools
if (-not $SkipPython) {
    if (-not (Test-Path -LiteralPath 'ml-service\.venv\Scripts\python.exe')) {
        $portable = Join-Path $ProjectRoot '.tools\python\cpython-3.11.11-windows-x86_64-none\python.exe'
        if (Test-Path -LiteralPath $portable) { & $portable -m venv ml-service/.venv }
        else { py -3.11 -m venv ml-service/.venv }
        if ($LASTEXITCODE -ne 0) { throw 'Python 3.11 virtual environment creation failed.' }
    }
    & '.\ml-service\.venv\Scripts\python.exe' -m ensurepip --upgrade
    if ($LASTEXITCODE -ne 0) { throw 'pip initialization failed.' }
    & '.\ml-service\.venv\Scripts\python.exe' -m pip install -r ml-service/requirements.txt -r evaluation/requirements.txt
    if ($LASTEXITCODE -ne 0) { throw 'Dependency installation failed.' }
}
Write-Host 'Next: scripts/database.ps1, then run.ps1. See README.md.'
