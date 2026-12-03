#!/usr/bin/env bash
set -euo pipefail
CONTAINER="${1:-cadence-postgres-1}"
DB_USER="${DB_USER:-cadence}"
DB_NAME="${DB_NAME:-cadence}"
OUT_DIR="${OUT_DIR:-./backups}"
mkdir -p "$OUT_DIR"
OUT_FILE="$OUT_DIR/cadence-$(date +%Y%m%d-%H%M%S).dump"
docker exec "$CONTAINER" pg_dump -U "$DB_USER" -d "$DB_NAME" -Fc --no-owner --no-acl > "$OUT_FILE"
echo "Backup saved: $OUT_FILE ($(wc -c < "$OUT_FILE") bytes)"
