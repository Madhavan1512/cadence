param(
    [Parameter(Mandatory = $true)][string]$DumpFile,
    [string]$DbUser = 'cadence',
    [string]$DbName = 'cadence_restore_drill'
)

$ErrorActionPreference = 'Stop'
if (-not (Test-Path $DumpFile)) { throw "Dump file not found: $DumpFile" }
$tempContainer = 'cadence_restore_drill_pg'

try {
    docker rm -f $tempContainer 2>$null | Out-Null
    Write-Host "Starting disposable PostgreSQL 17 container '$tempContainer' for restore drill..." -ForegroundColor Cyan
    docker run -d --name $tempContainer -e POSTGRES_DB=$DbName -e POSTGRES_USER=$DbUser -e POSTGRES_PASSWORD=drill-only-password postgres:17-alpine | Out-Null
    for ($i = 0; $i -lt 30; $i++) {
        docker exec $tempContainer pg_isready -U $DbUser -d $DbName 2>$null | Out-Null
        if ($LASTEXITCODE -eq 0) { break }
        Start-Sleep -Seconds 1
    }

    docker cp $DumpFile "${tempContainer}:/tmp/restore.dump"
    docker exec $tempContainer pg_restore -U $DbUser -d $DbName --no-owner --no-acl /tmp/restore.dump
    if ($LASTEXITCODE -ne 0) { throw "pg_restore failed with exit code $LASTEXITCODE" }

    Write-Host "Verifying restored schema and counts:" -ForegroundColor Cyan
    docker exec $tempContainer psql -U $DbUser -d $DbName -c "SELECT (SELECT count(*) FROM flyway_schema_history WHERE success = true) AS migrations_ok, (SELECT count(*) FROM app_user) AS users, (SELECT count(*) FROM workspace) AS workspaces, (SELECT count(*) FROM subscription) AS subscriptions;"
    if ($LASTEXITCODE -ne 0) { throw "Verification query failed" }
    Write-Host "Restore drill PASSED cleanly." -ForegroundColor Green
} finally {
    docker rm -f $tempContainer 2>$null | Out-Null
}
