# Desplegar NONNO en un VPS

El proyecto completo está en `NonnoApp`. En el VPS se ejecutan la API Ktor, su servicio integrado de archivos, PostgreSQL y Nginx. La aplicación Compose se instala en Android y se conecta a la API mediante HTTPS.

## Generar el paquete

Desde PowerShell, dentro de `NonnoApp`:

```powershell
.\scripts\package-vps.ps1
```

El script compila `:backend:installDist` y genera `local/releases/nonno-vps-<fecha>-<identificador>.zip`. Incluye una carpeta `NonnoApp` con la distribución del servidor, las ocho migraciones y los archivos de despliegue. No incluye credenciales, certificados, respaldos, datos locales, pruebas ni archivos de Android.

El paquete contiene el código ejecutable del backend y la biblioteca de archivos. El VPS necesita Docker Engine y Compose; Android Studio, el SDK de Android y Gradle se utilizan únicamente en el equipo de desarrollo.

## Preparar el VPS

1. Transfiere el ZIP a un VPS Linux y extráelo en un directorio propio, por ejemplo `/opt/nonno`. Conserva la estructura `NonnoApp/backend/build/install/backend`, `NonnoApp/backend/deploy` y `NonnoApp/sql`.
2. Apunta el dominio de la API al VPS. Los puertos públicos utilizados por esta configuración son 80 y 443.
3. Coloca un certificado válido para el dominio en `/opt/nonno/certs`, con archivos reales `fullchain.pem` y `privkey.pem`. Incluye los destinos de los enlaces simbólicos si el certificado fue emitido con Let's Encrypt.
4. Dentro de `NonnoApp/backend/deploy`, copia `env.example` a `.env`. Configura `NONNO_DB_PASSWORD` y `NONNO_JWT_SECRET` con valores propios del VPS y ajusta `NONNO_CERT_DIR` al directorio del certificado. Conserva estos valores al actualizar un servidor con datos existentes.

## Arrancar

Desde `NonnoApp/backend/deploy` en el VPS:

```bash
cp env.example .env
# Completa .env antes de ejecutar los siguientes comandos.
docker compose --env-file .env -f compose.yaml config --quiet
docker compose --env-file .env -f compose.yaml up -d --build --wait
curl -fsS https://TU_DOMINIO/health/ready
```

Copia `env.example` solamente durante la primera instalación. En las actualizaciones conserva el `.env` existente.

Compose inicia PostgreSQL, aplica las migraciones pendientes y espera a que Ktor esté listo antes de iniciar Nginx. PostgreSQL y Ktor utilizan la red interna; Nginx publica HTTPS y transmite WebSocket. Los datos, los archivos privados y la caché de direcciones se guardan en volúmenes persistentes.

## Conectar Android

En el equipo de desarrollo, desde `NonnoApp`, compila con la dirección definitiva de la API:

```powershell
.\gradlew.bat :app:assembleRelease "-Pnonno.apiUrl=https://api.tu-dominio.com/"
```

Configura la firma de release para distribuir la APK. La dirección de producción debe usar HTTPS. La conexión al VPS utiliza internet y sustituye el enlace local de `adb reverse`.

## Operación

- Actualización: genera otro paquete, sustituye la distribución y los archivos de despliegue conservando `.env`, y repite `docker compose --env-file .env -f compose.yaml up -d --build --wait`.
- Registros: `docker compose --env-file .env -f compose.yaml logs --tail 100 backend migrate nginx`.
- Respaldo de PostgreSQL: `bash backup.sh`. Para un respaldo completo incluye también el volumen de archivos privados.
- Restauración de comprobación: `bash restore-check.sh backups/archivo.dump`; crea una base independiente para revisar los datos restaurados.

El despliegue público necesita un VPS, dominio y certificado concretos. FCM requiere además su configuración externa. Esta guía y el paquete preparan el despliegue; el servicio todavía no se ha publicado en un VPS.
