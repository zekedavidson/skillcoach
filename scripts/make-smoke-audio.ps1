param([string]$OutputPath)
$ErrorActionPreference = 'Stop'
if (-not $OutputPath) { $OutputPath = Join-Path (Split-Path -Parent $PSScriptRoot) 'storage\smoke\smoke.wav' }
$OutputPath = [IO.Path]::GetFullPath($OutputPath)
New-Item -ItemType Directory -Force -Path (Split-Path -Parent $OutputPath) | Out-Null
Add-Type -AssemblyName System.Speech
$speech = New-Object System.Speech.Synthesis.SpeechSynthesizer
$text = 'A variable is a named storage location with a declared type. Declaration specifies the type and name. Initialization assigns the first value, for example an integer count initialized to zero.'
try {
    $speech.Rate = -1
    $speech.SetOutputToWaveFile($OutputPath)
    $speech.Speak($text)
} finally { $speech.Dispose() }
[IO.File]::WriteAllText([IO.Path]::ChangeExtension($OutputPath,'.txt'), $text)
Write-Host "Created synthetic speech smoke fixture at $OutputPath. This is not a human research recording."
