param(
    [string]$EnvFile = (Join-Path (Resolve-Path (Join-Path $PSScriptRoot '..')).Path '.env.local'),
    [switch]$IncludeStudent
)

$ErrorActionPreference = 'Stop'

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

Write-Host "Cadence Razorpay Plan & Env Provisioning" -ForegroundColor Cyan
Write-Host "Target env file: $EnvFile"

if (-not (Test-Path $EnvFile)) {
    $example = Join-Path (Resolve-Path (Join-Path $PSScriptRoot '..')).Path '.env.example'
    Copy-Item $example $EnvFile
    Write-Host "Created $EnvFile from .env.example." -ForegroundColor Yellow
}

$keyId = (Read-Host "Enter Razorpay Key ID (rzp_test_... or rzp_live_...)").Trim()
if (-not $keyId) { throw "Razorpay Key ID is required." }
$keySecret = (Read-PlainSecret "Enter Razorpay Key Secret (input hidden)").Trim()
if (-not $keySecret) { throw "Razorpay Key Secret is required." }

$webhookSecret = (Read-PlainSecret "Enter Razorpay Webhook Secret (leave blank to auto-generate)").Trim()
if (-not $webhookSecret) {
    $bytes = New-Object byte[] 32
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    $rng.GetBytes($bytes)
    $rng.Dispose()
    $webhookSecret = ([BitConverter]::ToString($bytes) -replace '-', '').ToLower()
    Write-Host "Generated Razorpay Webhook Secret (copy this into Razorpay Dashboard -> Webhooks):" -ForegroundColor Yellow
    Write-Host $webhookSecret -ForegroundColor Green
}

$pair = [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes("${keyId}:${keySecret}"))
$headers = @{ Authorization = "Basic $pair"; 'Content-Type' = 'application/json' }

Write-Host "Checking existing Razorpay plans..." -ForegroundColor Cyan
$existingResp = Invoke-RestMethod -Uri 'https://api.razorpay.com/v1/plans?count=100' -Method Get -Headers $headers
$existingItems = @($existingResp.items)

$requiredPlans = @(
    @{ EnvKey = 'RAZORPAY_PLAN_ESSENTIAL_MONTHLY'; Name = 'Cadence Essential Monthly'; Amount = 24900; Period = 'monthly'; Interval = 1 },
    @{ EnvKey = 'RAZORPAY_PLAN_ESSENTIAL_ANNUAL';  Name = 'Cadence Essential Annual';  Amount = 199900; Period = 'yearly'; Interval = 1 },
    @{ EnvKey = 'RAZORPAY_PLAN_PLUS_MONTHLY';      Name = 'Cadence Plus Monthly';      Amount = 39900; Period = 'monthly'; Interval = 1 },
    @{ EnvKey = 'RAZORPAY_PLAN_PLUS_ANNUAL';       Name = 'Cadence Plus Annual';       Amount = 319900; Period = 'yearly'; Interval = 1 },
    @{ EnvKey = 'RAZORPAY_PLAN_PRO_MONTHLY';       Name = 'Cadence Pro Monthly';       Amount = 69900; Period = 'monthly'; Interval = 1 },
    @{ EnvKey = 'RAZORPAY_PLAN_PRO_ANNUAL';        Name = 'Cadence Pro Annual';        Amount = 559900; Period = 'yearly'; Interval = 1 }
)
if ($IncludeStudent) {
    $requiredPlans += @{ EnvKey = 'RAZORPAY_PLAN_STUDENT_ESSENTIAL_ANNUAL'; Name = 'Cadence Student Annual'; Amount = 149900; Period = 'yearly'; Interval = 1 }
}

Set-EnvKey $EnvFile 'RAZORPAY_KEY_ID' $keyId
Set-EnvKey $EnvFile 'RAZORPAY_KEY_SECRET' $keySecret
Set-EnvKey $EnvFile 'RAZORPAY_WEBHOOK_SECRET' $webhookSecret
Set-EnvKey $EnvFile 'BILLING_CHECKOUT_ENABLED' 'true'

foreach ($spec in $requiredPlans) {
    $match = $existingItems | Where-Object {
        $_.period -eq $spec.Period -and
        [int]$_.interval -eq $spec.Interval -and
        $_.item.currency -eq 'INR' -and
        [int64]$_.item.amount -eq $spec.Amount -and
        $_.item.name -eq $spec.Name
    } | Select-Object -First 1

    if ($match) {
        $planId = $match.id
        Write-Host "Reusing existing plan $($spec.Name): $planId" -ForegroundColor Gray
    } else {
        $body = @{
            period   = $spec.Period
            interval = $spec.Interval
            item     = @{
                name        = $spec.Name
                amount      = $spec.Amount
                currency    = 'INR'
                description = "$($spec.Name) subscription"
            }
        } | ConvertTo-Json -Depth 5
        $created = Invoke-RestMethod -Uri 'https://api.razorpay.com/v1/plans' -Method Post -Headers $headers -Body $body
        $planId = $created.id
        Write-Host "Created plan $($spec.Name): $planId" -ForegroundColor Green
    }
    Set-EnvKey $EnvFile $spec.EnvKey $planId
}

Write-Host "Razorpay setup complete in $EnvFile (BILLING_CHECKOUT_ENABLED=true)." -ForegroundColor Green
Write-Host "Next: configure your Razorpay webhook URL (<origin>/api/webhooks/razorpay) with the webhook secret, then restart Cadence and check /admin.html -> Audit & readiness." -ForegroundColor Cyan
