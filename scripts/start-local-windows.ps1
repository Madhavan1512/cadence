$ErrorActionPreference = 'Stop'
$Root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$EnvFile = Join-Path $Root '.env.local'
$EnvExample = Join-Path $Root '.env.local.example'

Write-Host "Cadence local development launcher" -ForegroundColor Cyan
Write-Host "Project: $Root"

foreach ($cmd in @('docker', 'mvn', 'py')) {
    if (-not (Get-Command $cmd -ErrorAction SilentlyContinue)) {
        throw "Required command '$cmd' was not found. Install Docker Desktop, Maven 3.9+, and Python 3.10+, then reopen PowerShell."
    }
}
$javaOutput = (& cmd.exe /d /c 'java -XshowSettings:properties -version 2>&1' | Out-String)
$javaExit = $LASTEXITCODE
if ($javaExit -ne 0 -or $javaOutput -notmatch 'java\.specification\.version\s*=\s*21') {
    throw "Java 21 is required. Detected: $javaOutput"
}
$compose = & docker compose version 2>&1 | Out-String
if ($LASTEXITCODE -ne 0) { throw 'Docker Compose is unavailable. Start/update Docker Desktop and try again.' }

if (-not (Test-Path $EnvFile)) {
    Copy-Item $EnvExample $EnvFile
    Write-Host 'Created .env.local from the local template.' -ForegroundColor Yellow
}

# Load simple KEY=value entries into this process so Spring Boot receives them.
Get-Content $EnvFile | ForEach-Object {
    $line = $_.Trim()
    if (-not $line -or $line.StartsWith('#')) { return }
    $pair = $line -split '=', 2
    if ($pair.Count -eq 2) {
        $key = $pair[0].Trim()
        $value = $pair[1].Trim()
        if ($value.StartsWith('"') -and $value.EndsWith('"')) { $value = $value.Substring(1, $value.Length - 2) }
        [Environment]::SetEnvironmentVariable($key, $value, 'Process')
    }
}

function Set-EnvFileValue([string]$Key, [string]$Value) {
    $lines = Get-Content $EnvFile
    $found = $false
    $updated = foreach ($line in $lines) {
        if ($line -match "^$([regex]::Escape($Key))=") { $found = $true; "$Key=$Value" } else { $line }
    }
    if (-not $found) { $updated += "$Key=$Value" }
    Set-Content -Path $EnvFile -Value $updated -Encoding utf8
    [Environment]::SetEnvironmentVariable($Key, $Value, 'Process')
}

if ($env:RATE_LIMIT_HASH_SECRET -eq 'GENERATE_LOCAL_SECRET' -or -not $env:RATE_LIMIT_HASH_SECRET) {
    $bytes = New-Object byte[] 32
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    $rng.GetBytes($bytes)
    $rng.Dispose()
    Set-EnvFileValue 'RATE_LIMIT_HASH_SECRET' (([BitConverter]::ToString($bytes) -replace '-', '').ToLower())
}
if ($env:MFA_ENCRYPTION_KEY -eq 'GENERATE_LOCAL_SECRET' -or -not $env:MFA_ENCRYPTION_KEY) {
    $bytes = New-Object byte[] 32
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    $rng.GetBytes($bytes)
    $rng.Dispose()
    Set-EnvFileValue 'MFA_ENCRYPTION_KEY' ([Convert]::ToBase64String($bytes))
}

Write-Host 'Starting PostgreSQL and local Mailpit inbox...' -ForegroundColor Cyan
Push-Location $Root
try {
    & docker compose --env-file $EnvFile up -d postgres mailpit
    if ($LASTEXITCODE -ne 0) { throw 'PostgreSQL or Mailpit failed to start. Check Docker Desktop and the Compose output.' }
} finally { Pop-Location }

$backend = Join-Path $Root 'backend'
$frontend = Join-Path $Root 'frontend\public'
$backendCommand = "Set-Location '$backend'; Write-Host 'Cadence API: http://localhost:8081' -ForegroundColor Cyan; mvn spring-boot:run"
$frontendCommand = "Set-Location '$frontend'; Write-Host 'Cadence website: http://localhost:8080' -ForegroundColor Cyan; py -m http.server 8080 --bind 127.0.0.1"
Start-Process powershell.exe -ArgumentList @('-NoExit', '-ExecutionPolicy', 'Bypass', '-Command', $backendCommand)
Start-Sleep -Seconds 2
Start-Process powershell.exe -ArgumentList @('-NoExit', '-ExecutionPolicy', 'Bypass', '-Command', $frontendCommand)

Write-Host 'Waiting for the API to start (up to 120 seconds)...' -ForegroundColor Cyan
$healthy = $false
for ($i = 0; $i -lt 60; $i++) {
    Start-Sleep -Seconds 2
    try {
        $health = Invoke-RestMethod -Uri 'http://localhost:8081/api/health' -TimeoutSec 2
        if ($health.status -eq 'ok') { $healthy = $true; break }
    } catch { }
}
Start-Process 'http://localhost:8080/index.html'
if ($healthy) {
    Write-Host 'Cadence API is healthy. Open the website and test registration/login.' -ForegroundColor Green
    Write-Host 'Email verification and password-reset messages are delivered to the local Mailpit inbox.' -ForegroundColor Yellow
} else {
    Write-Warning 'The website preview has been opened, but the API did not become healthy. Inspect the backend PowerShell window for Maven, Java, database, migration or configuration errors.'
}
Start-Process 'http://localhost:8025'
Write-Host 'Local mail inbox: http://localhost:8025' -ForegroundColor Cyan
Write-Host 'To stop: press Ctrl+C in the frontend and backend windows, then run: docker compose --env-file .env.local down' -ForegroundColor Cyan
