#!/usr/bin/env bash
set -euo pipefail

if [[ $# -ne 1 || ! -f "$1" ]]; then
    echo "Use: $0 <backup.dump>" >&2
    exit 2
fi

backup_file="$(cd "$(dirname "$1")" && pwd)/$(basename "$1")"
deploy_dir="$(cd "$(dirname "$0")" && pwd)"
cd "$deploy_dir"
database="nonno_restore_$(date -u +%Y%m%d%H%M%S)"
trap 'docker compose --env-file .env -f compose.yaml exec -T postgres dropdb -U nonno --if-exists "$database"' ERR
docker compose --env-file .env -f compose.yaml exec -T postgres \
    sh -c 'createdb -U "$POSTGRES_USER" "$1"' sh "$database"
docker compose --env-file .env -f compose.yaml exec -T postgres \
    sh -c 'pg_restore -U "$POSTGRES_USER" -d "$1" --no-owner --no-privileges' sh "$database" < "$backup_file"
docker compose --env-file .env -f compose.yaml exec -T postgres \
    sh -c 'psql -U "$POSTGRES_USER" -d "$1" -At -c "SELECT count(*) FROM requests"' sh "$database"
trap - ERR
echo "Restored into $database. Drop it after review: docker compose --env-file .env -f compose.yaml exec postgres dropdb -U nonno $database"
