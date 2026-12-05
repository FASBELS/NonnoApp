#!/usr/bin/env bash
set -Eeuo pipefail
umask 077

cd "$(dirname "$0")"
mkdir -p backups
stamp="$(date -u +%Y%m%dT%H%M%SZ)"
db_backup="backups/nonno_${stamp}.dump"
files_backup="backups/nonno-private-files_${stamp}.tar.gz"

docker compose --env-file .env exec -T postgres \
    sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc' > "$db_backup"
docker run --rm \
    -v nonno_aws_private_files:/source:ro \
    -v "$(pwd)/backups:/backup" \
    alpine:3.22 \
    sh -c 'tar -czf "$1" -C /source .' \
    sh "/backup/$(basename "$files_backup")"
sudo chown "$(id -u):$(id -g)" "$files_backup"
chmod 600 "$db_backup" "$files_backup"
printf 'Base de datos: %s\nArchivos privados: %s\n' "$db_backup" "$files_backup"
printf 'Ambos backups contienen datos sensibles; cifralos antes de transferirlos o almacenarlos.\n'
