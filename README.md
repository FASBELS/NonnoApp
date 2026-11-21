# NONNO

Aplicación de ayuda comunitaria para adultos mayores y voluntarios. Android utiliza Kotlin y Jetpack Compose; la API utiliza Ktor y PostgreSQL. La emergencia por SMS funciona desde el teléfono, sin sesión ni conexión al servidor.

## Empezar

[Ejecutar en tu equipo](EJECUTAR_PROYECTO.md) · [Estructura del código](docs/ESTRUCTURA.md) · [Desplegar en un VPS](backend/deploy/README.md) · [Mapas](docs/MAPAS.md) · [Modelo de datos](backend/SCHEMA.md) · [Emergencia y pruebas físicas](docs/emergencia/README.md)

## Carpetas

| Carpeta | Responsabilidad |
|---|---|
| `app/` | Aplicación Android, pantallas Compose y almacenamiento local. |
| `backend/` | Autenticación, solicitudes, voluntariado, eventos y notificaciones. |
| `files-service/` | Validación, almacenamiento y acceso a archivos privados. |
| `sql/` | Copia de las migraciones que utiliza Docker. |
| `scripts/` | Operaciones de respaldo y restauración. |
| `docs/` | Documentación técnica e historial del proyecto. |

## Ejecutar

Abre `NonnoApp` en Android Studio y ejecuta los comandos desde esa carpeta. El módulo Android `:app` está en `app/`; el backend y el servicio de archivos están en sus carpetas de la raíz.

Requiere JDK 21, Android SDK 37 y Docker Desktop. Conserva las claves locales en `.env`, que está excluido de Git.

```powershell
.\gradlew.bat :backend:installDist
docker compose up -d --build --wait
adb devices
adb -s ID_DEL_DISPOSITIVO reverse tcp:8088 tcp:8088
```

El backend debe responder `ready` en `http://127.0.0.1:8088/health/ready`. En Android Studio selecciona `app`, el dispositivo y **Run**. Repite `adb reverse` al reiniciar o cambiar de dispositivo.

## Comprobar

```powershell
.\gradlew.bat :app:assembleDebug :backend:installDist :app:lintDebug
```

La reorganización se validó con 184 pruebas y una verificación HTTP/WebSocket sobre Docker. Después se retiraron las suites, simuladores y dependencias de pruebas. Las compilaciones de Android y del servidor conservan todos los componentes de producción.

FCM requiere configuración externa. El entorno de desarrollo funciona con Docker local; el despliegue público, TLS y la firma de distribución tienen configuración independiente.

## Preparar el VPS

Desde `NonnoApp`, genera el paquete del servidor:

```powershell
.\scripts\package-vps.ps1
```

El ZIP se guarda en `local/releases` y contiene el backend compilado, las migraciones y la configuración Docker. Las claves y los datos locales permanecen fuera del paquete. El VPS necesita Docker y Compose; los pasos de configuración y arranque están en [la guía de despliegue](backend/deploy/README.md).
