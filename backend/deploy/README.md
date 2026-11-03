# Preparación del VPS

Estos archivos preparan el despliegue del backend del integrante 5. No hay VPS ni dominio asignados; aún no se ha publicado el servicio. La aplicación y la API siguen escritas en Kotlin. Docker, Nginx y los scripts solo administran su ejecución.

## Antes del despliegue

1. Crear un VPS Linux con Docker Engine y Compose, apuntar un dominio al VPS y habilitar TCP 80/443. Mantener PostgreSQL sin puerto público: `compose.yaml` lo conecta solo a la red interna.
2. Obtener un certificado TLS válido para el dominio antes de iniciar Nginx. Colocar `fullchain.pem` y `privkey.pem` **como archivos reales** en un directorio legible por Docker; no montar solo enlaces simbólicos de Let's Encrypt que apunten fuera del directorio.
3. Copiar `env.example` a `.env` en esta carpeta y sustituir cada valor. El archivo `.env` está ignorado por Git. Generar contraseñas y secreto JWT independientes de los usados en desarrollo. El emisor y la audiencia deben coincidir con el contrato del integrante 1.
4. Compilar la distribución con JDK 21 desde la raíz del repositorio: `./gradlew :backend:test :backend:installDist`. Transferir al VPS la misma estructura relativa de `backend/build/install/backend`, `backend/deploy/`, `sql/` y `.dockerignore`. El contexto de construcción de Docker es la raíz del repositorio.

## Arranque y comprobación

Desde `backend/deploy` en el VPS:

```bash
docker compose --env-file .env -f compose.yaml config --quiet
docker compose --env-file .env -f compose.yaml up -d --build --wait
curl -fsS https://TU_DOMINIO/health/live
curl -fsS https://TU_DOMINIO/health/ready
```

Compose mantiene PostgreSQL en un volumen, ejecuta el contenedor `migrate` con los SQL de `sql/` y espera a que termine correctamente antes de iniciar el contenedor Ktor. El backend vuelve a validar Flyway en cada arranque; las migraciones pendientes también se aplican sobre volúmenes existentes. Un fallo impide iniciar la API: revisar `docker compose logs migrate backend` sin copiar secretos a incidencias. Nginx espera a que la API responda en `/health/ready`, termina TLS y transmite WebSocket. Ni Ktor ni PostgreSQL publican puertos directamente en el host.

## Respaldo y restauración

Ejecutar `bash backup.sh` para generar un `pg_dump` comprimido en `backups/` con permisos restringidos. Copiarlo a almacenamiento externo cifrado y definir retención acorde con el piloto. Ejecutar `bash restore-check.sh backups/archivo.dump` para restaurar en una **base nueva** y comprobar que la tabla `requests` se consulta. El script imprime el nombre de esa base para poder revisarla y eliminarla después.

Para una restauración de producción: detener el backend, conservar una copia de la base actual, restaurar el archivo en una base nueva, validar datos y migraciones, cambiar la URL del backend a esa base y levantarlo de nuevo. No restaurar sobre la base activa. Ensayar este procedimiento antes del piloto y registrar fecha, tamaño del respaldo y resultado de la consulta de salud.

## Pendiente de datos externos

El usuario mantiene por ahora el alcance local. Identidad, almacenamiento privado y transporte FCM configurable ya están integrados; consulte `docs/INTEGRANTE_5.md`. Se necesitan dominio, acceso al VPS, certificado y configuración real de Firebase para habilitar y validar esos entornos externos. No presentar esta preparación como evidencia de HTTPS o restauración en un VPS.
