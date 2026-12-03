#!/usr/bin/env bash
set -euo pipefail
DUMP_FILE="${1:?Usage: restore-drill.sh <dump-file>}"
TEMP="cadence_restore_drill_pg"
cleanup() { docker rm -f "$TEMP" >/dev/null 2>&1 || true; }
trap cleanup EXIT
cleanup
docker run -d --name "$TEMP" -e POSTGRES_DB=cadence_drill -e POSTGRES_USER=cadence -e POSTGRES_PASSWORD=drill-only-password postgres:17-alpine >/dev/null
for _ in $(seq 1 30); do
  docker exec "$TEMP" pg_isready -U cadence -d cadence_drill >/dev/null 2>&1 && break
  sleep 1
done
docker cp "$DUMP_FILE" "$TEMP:/tmp/restore.dump"
docker exec "$TEMP" pg_restore -U cadence -d cadence_drill --no-owner --no-acl /tmp/restore.dump
docker exec "$TEMP" psql -U cadence -d cadence_drill -c "SELECT (SELECT count(*) FROM flyway_schema_history WHERE success = true) AS migrations_ok, (SELECT count(*) FROM app_user) AS users, (SELECT count(*) FROM workspace) AS workspaces;"
echo "Restore drill PASSED cleanly."
