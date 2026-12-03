param(
    [string]$EnvFile = (Join-Path (Resolve-Path (Join-Path $PSScriptRoot '..')).Path '.env.prod')
)

$ErrorActionPreference = 'Stop'
$Root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path

function Read-PlainSecret([string]$Prompt) {
    $sec = Read-Host $Prompt -AsSecureString
    $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec)
    try { return [Runtime.InteropServices.Marshal]::PtrToStringAuto($ptr) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
}

function Set-EnvKey([string]$Path, [string]$Key, [string]$Value) {
    $lines = if (Test-Path $Path) { @(Get-Content $Path) } else { @() }
    $found = $false
    $updated = foreach ($line in $lines) {
        if ($line -match "^$([regex]::Escape($Key))=") { $found = $true; "$Key=$Value" } else { $line }
    }
    if (-not $found) { $updated += "$Key=$Value" }
    Set-Content -Path $Path -Value $updated -Encoding utf8
}

if (-not (Test-Path $EnvFile)) {
    Copy-Item (Join-Path $Root '.env.example') $EnvFile
    Write-Host "Created $EnvFile from .env.example." -ForegroundColor Yellow
}

Write-Host "Cadence Environment & Credentials Wizard ($EnvFile)" -ForegroundColor Cyan
$domain = (Read-Host "Public domain or host (e.g. app.yourdomain.com, leave blank for localhost)").Trim()
if ($domain) {
    $origin = "https://$domain"
    Set-EnvKey $EnvFile 'CADENCE_DOMAIN' $domain
    Set-EnvKey $EnvFile 'APP_PUBLIC_URL' $origin
    Set-EnvKey $EnvFile 'APP_API_URL' $origin
    Set-EnvKey $EnvFile 'CORS_ALLOWED_ORIGINS' $origin
    Set-EnvKey $EnvFile 'COOKIE_SECURE' 'true'
    Set-EnvKey $EnvFile 'SPRING_PROFILES_ACTIVE' 'prod'
    python (Join-Path $Root 'scripts\set_public_origin.py') --origin $origin
}

$dbPass = (Read-PlainSecret "PostgreSQL DB_PASSWORD (leave blank to keep existing)").Trim()
if ($dbPass) { Set-EnvKey $EnvFile 'DB_PASSWORD' $dbPass }

$adminEmail = (Read-Host "Bootstrap Admin Email (leave blank to skip)").Trim()
if ($adminEmail) {
    Set-EnvKey $EnvFile 'BOOTSTRAP_ADMIN_EMAIL' $adminEmail
    $adminPass = (Read-PlainSecret "Bootstrap Admin Password (12+ chars, hidden)").Trim()
    if ($adminPass) { Set-EnvKey $EnvFile 'BOOTSTRAP_ADMIN_PASSWORD' $adminPass }
}

$mailHost = (Read-Host "SMTP Host (e.g. smtp.resend.com / email-smtp.ap-south-1.amazonaws.com, leave blank to skip)").Trim()
if ($mailHost) {
    $mailPort = (Read-Host "SMTP Port [587]").Trim(); if (-not $mailPort) { $mailPort = '587' }
    $mailFrom = (Read-Host "From email (e.g. no-reply@yourdomain.com)").Trim()
    $mailUser = (Read-Host "SMTP Username").Trim()
    $mailPass = (Read-PlainSecret "SMTP Password (hidden)").Trim()
    Set-EnvKey $EnvFile 'MAIL_ENABLED' 'true'
    Set-EnvKey $EnvFile 'MAIL_HOST' $mailHost
    Set-EnvKey $EnvFile 'MAIL_PORT' $mailPort
    if ($mailFrom) { Set-EnvKey $EnvFile 'MAIL_FROM' $mailFrom }
    if ($mailUser) { Set-EnvKey $EnvFile 'MAIL_USERNAME' $mailUser }
    if ($mailPass) { Set-EnvKey $EnvFile 'MAIL_PASSWORD' $mailPass }
    Set-EnvKey $EnvFile 'MAIL_AUTH' 'true'
    Set-EnvKey $EnvFile 'MAIL_STARTTLS' 'true'
}

# Ensure strong random secrets exist if unset/placeholder.
$existingContent = Get-Content $EnvFile -Raw
if ($existingContent -notmatch 'RATE_LIMIT_HASH_SECRET=(?!replace-with|GENERATE_LOCAL_SECRET)\S{32,}') {
    $b = New-Object byte[] 32; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b)
    Set-EnvKey $EnvFile 'RATE_LIMIT_HASH_SECRET' (([BitConverter]::ToString($b) -replace '-', '').ToLower())
}
if ($existingContent -notmatch 'MFA_ENCRYPTION_KEY=(?!GENERATE_LOCAL_SECRET)\S{32,}') {
    $b = New-Object byte[] 32; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b)
    Set-EnvKey $EnvFile 'MFA_ENCRYPTION_KEY' ([Convert]::ToBase64String($b))
}

$setupRzp = (Read-Host "Configure Razorpay keys and auto-create all 6 INR plans now? (y/N)").Trim().ToLower()
if ($setupRzp -eq 'y' -or $setupRzp -eq 'yes') {
    & (Join-Path $PSScriptRoot 'setup-razorpay.ps1') -EnvFile $EnvFile
}

Write-Host "Configuration complete in $EnvFile." -ForegroundColor Green
