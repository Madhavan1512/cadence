param(
    [string]$Container = 'cadence_saas_foundation_v0160-postgres-1',
    [string]$DbUser = 'cadence',
    [string]$DbName = 'cadence',
    [string]$OutDir = (Join-Path (Resolve-Path (Join-Path $PSScriptRoot '..')).Path 'backups')
)

$ErrorActionPreference = 'Stop'
if (-not (Test-Path $OutDir)) { New-Item -ItemType Directory -Path $OutDir | Out-Null }
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$outFile = Join-Path $OutDir "cadence-$stamp.dump"

Write-Host "Creating compressed PostgreSQL backup from container '$Container'..." -ForegroundColor Cyan
cmd.exe /d /c "docker exec $Container pg_dump -U $DbUser -d $DbName -Fc --no-owner --no-acl > `"$outFile`""
if ($LASTEXITCODE -ne 0 -or -not (Test-Path $outFile) -or (Get-Item $outFile).Length -eq 0) {
    throw "Backup file creation failed: $outFile"
}
Write-Host "Backup saved: $outFile ($((Get-Item $outFile).Length) bytes)" -ForegroundColor Green
$outFile
