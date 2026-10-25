# Preparación del VPS

Estos archivos preparan el despliegue del backend del integrante 5. No hay VPS ni dominio asignados; aún no se ha publicado el servicio. La aplicación y la API siguen escritas en Kotlin. Docker, Nginx y los scripts solo administran su ejecución.

## Antes del despliegue

1. Crear un VPS Linux con Docker Engine y Compose, apuntar un dominio al VPS y habilitar TCP 80/443. Mantener PostgreSQL sin puerto público: `compose.yaml` lo conecta solo a la red interna.
2. Obtener un certificado TLS válido para el dominio antes de iniciar Nginx. Colocar `fullchain.pem` y `privkey.pem` **como archivos reales** en un directorio legible por Docker; no montar solo enlaces simbólicos de Let's Encrypt que apunten fuera del directorio.
3. Copiar `env.example` a `.env` en esta carpeta y sustituir cada valor. El archivo `.env` está ignorado por Git. Generar contraseñas y secreto JWT independientes de los usados en desarrollo. El emisor y la audiencia deben coincidir con el contrato del integrante 1.
4. Compilar la distribución con JDK 21 desde la raíz del repositorio: `./gradlew :backend:test :backend:installDist`. Revisar las pruebas antes de transferir `backend/build/install/backend` y esta carpeta al VPS.

## Arranque y comprobación

Desde `backend/deploy` en el VPS:

```bash
docker compose --env-file .env -f compose.yaml config --quiet
docker compose --env-file .env -f compose.yaml up -d --build --wait
curl -fsS https://TU_DOMINIO/health/live
curl -fsS https://TU_DOMINIO/health/ready
```

Flyway aplica las migraciones al iniciar. Un fallo de base o una migración inválida detiene el backend; revisar `docker compose logs backend` sin copiar secretos a incidencias. Nginx termina TLS y transmite WebSocket. El servicio Ktor no publica puertos directamente en el host.

## Respaldo y restauración

Ejecutar `bash backup.sh` para generar un `pg_dump` comprimido en `backups/` con permisos restringidos. Copiarlo a almacenamiento externo cifrado y definir retención acorde con el piloto. Ejecutar `bash restore-check.sh backups/archivo.dump` para restaurar en una **base nueva** y comprobar que la tabla `requests` se consulta. El script imprime el nombre de esa base para poder revisarla y eliminarla después.

Para una restauración de producción: detener el backend, conservar una copia de la base actual, restaurar el archivo en una base nueva, validar datos y migraciones, cambiar la URL del backend a esa base y levantarlo de nuevo. No restaurar sobre la base activa. Ensayar este procedimiento antes del piloto y registrar fecha, tamaño del respaldo y resultado de la consulta de salud.

## Pendiente de datos externos

Se necesitan dominio, acceso al VPS, certificado y el contrato JWT final para un despliegue real. El servicio de FCM, el almacenamiento privado y las rutas de usuarios pertenecen a otros integrantes y se conectarán por sus contratos. No presentar este archivo como evidencia de HTTPS o restauración en un VPS hasta ejecutar y documentar esas pruebas allí.
