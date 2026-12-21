param([switch]$SkipBuild, [ValidateRange(1024,65535)][int]$Port=8080)
. "$PSScriptRoot\scripts\env.ps1"
Set-Location -LiteralPath $ProjectRoot
Import-ProjectEnv
Set-ProjectTools
foreach ($name in @('JWT_SECRET','AES_KEY')) {
    if (-not [Environment]::GetEnvironmentVariable($name)) { throw "$name is missing from .env." }
}
$pythonExe = Join-Path $ProjectRoot 'ml-service\.venv\Scripts\python.exe'
if (-not (Test-Path -LiteralPath $pythonExe)) { throw 'Run scripts/setup.ps1 first.' }
if (-not $SkipBuild) {
    $mavenOptions = @('-f','backend/pom.xml','package')
    if (Test-Path -LiteralPath (Join-Path $ProjectRoot '.tools\m2')) { $mavenOptions += "-Dmaven.repo.local=$ProjectRoot/.tools/m2" }
    & mvn @mavenOptions
    if ($LASTEXITCODE -ne 0) { throw 'Backend build failed.' }
}
$jar = Join-Path $ProjectRoot 'backend\target\skillcoach-1.0.0.jar'
if (-not (Test-Path -LiteralPath $jar)) { throw 'Build the backend first.' }
New-Item -ItemType Directory -Force -Path 'storage\logs' | Out-Null
$mlProcess = $null
$javaProcess = $null
try {
    $mlProcess = Start-Process -FilePath $pythonExe -ArgumentList @('-m','uvicorn','app.main:app','--host','127.0.0.1','--port','8000') -WorkingDirectory (Join-Path $ProjectRoot 'ml-service') -WindowStyle Hidden -PassThru -RedirectStandardOutput 'storage\logs\ml.log' -RedirectStandardError 'storage\logs\ml-error.log'
    $javaProcess = Start-Process -FilePath 'java' -ArgumentList @('-jar', ('"' + $jar + '"'), "--server.port=$Port") -WorkingDirectory $ProjectRoot -WindowStyle Hidden -PassThru -RedirectStandardOutput 'storage\logs\backend.log' -RedirectStandardError 'storage\logs\backend-error.log'
    Write-Host "Starting SkillCoach at http://127.0.0.1:$Port. First ML startup downloads model weights."
    Write-Host 'Logs: storage/logs. Press Ctrl+C to stop both services.'
    while (-not $mlProcess.HasExited -and -not $javaProcess.HasExited) { Start-Sleep -Seconds 1 }
    throw 'A service stopped. Inspect storage/logs for details.'
} finally {
    foreach ($process in @($mlProcess,$javaProcess)) { if ($null -ne $process -and -not $process.HasExited) { Stop-Process -Id $process.Id -ErrorAction SilentlyContinue } }
}
