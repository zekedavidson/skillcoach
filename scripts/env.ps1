$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path -Parent $PSScriptRoot
function Import-ProjectEnv {
    $envFile = Join-Path $ProjectRoot '.env'
    if (-not (Test-Path -LiteralPath $envFile)) { throw 'Copy .env.example to .env or run scripts/setup.ps1 first.' }
    foreach ($line in Get-Content -LiteralPath $envFile) {
        if ($line.Trim() -and -not $line.TrimStart().StartsWith('#')) {
            $parts = $line.Split('=', 2)
            if ($parts.Count -ne 2 -or $parts[0].Trim() -notmatch '^[A-Z_][A-Z0-9_]*$') { throw 'Invalid .env entry.' }
            $value = $parts[1].Trim()
            if ($value.Length -ge 2 -and (($value.StartsWith('"') -and $value.EndsWith('"')) -or ($value.StartsWith("'") -and $value.EndsWith("'")))) { $value = $value.Substring(1, $value.Length-2) }
            [Environment]::SetEnvironmentVariable($parts[0].Trim(), $value, 'Process')
        }
    }
    foreach ($name in @('HF_HOME','AUDIO_STORAGE')) {
        $value = [Environment]::GetEnvironmentVariable($name)
        if ($value -and -not [IO.Path]::IsPathRooted($value)) {
            [Environment]::SetEnvironmentVariable($name,(Join-Path $ProjectRoot $value),'Process')
        }
    }
}
function Set-ProjectTools {
    $javaRoot = Join-Path $ProjectRoot '.tools\java'
    if (Test-Path -LiteralPath $javaRoot) {
        $env:JAVA_HOME = (Get-ChildItem -LiteralPath $javaRoot -Directory | Select-Object -First 1).FullName
        $env:Path = "$env:JAVA_HOME\bin;$env:Path"
    }
    $mavenBin = Join-Path $ProjectRoot '.tools\maven\apache-maven-3.9.9\bin'
    if (Test-Path -LiteralPath $mavenBin) { $env:Path = "$mavenBin;$env:Path" }
}
