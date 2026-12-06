# MyWords V1 launcher for Windows PowerShell (same steps as run-v1.sh).
# Usage (from the MyWords folder):
#   .\run-v1.ps1                 ILMU text and voice if config.txt is filled in, otherwise offline
#   .\run-v1.ps1 -Offline        no AI at all
#   .\run-v1.ps1 -Talk           also turn on Talk (needs $env:GEMINI_API_KEY in this window)
#   .\run-v1.ps1 -Port 18130     use another port
# If Windows blocks the script, run once: Set-ExecutionPolicy -Scope Process Bypass
param(
    [switch]$Offline,
    [switch]$Talk,
    [int]$Port = 18120
)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

# Online only when config.txt exists and its key line was filled in.
$online = $false
if (-not $Offline -and (Test-Path config.txt)) {
    $keyLine = Select-String -Path config.txt -Pattern '^\s*AI_API_KEY\s*=\s*(.+)$' | Select-Object -First 1
    if ($keyLine -and $keyLine.Matches[0].Groups[1].Value -notmatch '^REPLACE_') { $online = $true }
    else { Write-Host 'config.txt has no API key yet, so MyWords starts offline.' }
}
if ($Talk -and -not $env:GEMINI_API_KEY) {
    Write-Host 'Talk needs a Gemini key first:  $env:GEMINI_API_KEY="your key"  then run this script again.'
    exit 1
}

Write-Host 'Compiling...'
New-Item -ItemType Directory -Force out\v1 | Out-Null
$sources = (Get-ChildItem -Recurse src -Filter *.java).FullName
javac --release 17 -encoding UTF-8 -d out\v1 $sources
if ($LASTEXITCODE -ne 0) { Write-Host 'Compilation failed. Fix the errors above first.'; exit 1 }
Copy-Item src\mywords\hybrid\phrases.psv out\v1\mywords\hybrid\ -Force

$flags = @(
    "-Dmywords.v1=true",
    "-Dmywords.hybrid.online=$($online.ToString().ToLower())",
    "-Dmywords.refinement.enabled=true",
    "-Dmywords.gemini.demo.approved=$(([bool]$Talk).ToString().ToLower())",
    "-Dmywords.v1.trace=false"
)
Write-Host "Starting MyWords (AI online: $online, Talk: $([bool]$Talk))..."
java @flags -cp out\v1 mywords.web.BrowserMain --no-open $Port
