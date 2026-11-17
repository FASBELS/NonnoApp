#!/usr/bin/env bash
set -euo pipefail
umask 077

deploy_dir="$(cd "$(dirname "$0")" && pwd)"
cd "$deploy_dir"
mkdir -p backups
backup_file="backups/nonno_$(date -u +%Y%m%dT%H%M%SZ).dump"
trap 'rm -f "$backup_file"' ERR
docker compose --env-file .env -f compose.yaml exec -T postgres \
    sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc' > "$backup_file"
chmod 600 "$backup_file"
trap - ERR
echo "$backup_file"
