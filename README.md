# NONNO

NONNO es un proyecto de ayuda comunitaria para adultos mayores: una app Android permite solicitar apoyo y atender solicitudes, mientras una API mantiene los estados y eventos. El [plan del equipo](docs/PLAN_IMPLEMENTACION_EQUIPO.md) también contempla una función de emergencia local por SMS. El repositorio está en desarrollo; la app Android conserva por ahora su pantalla inicial de Compose y el backend de solicitudes ya funciona localmente.

## Estructura y tecnologías

| Ruta | Contenido |
|---|---|
| `app/` | Aplicación Android en Kotlin con Jetpack Compose. |
| `backend/` | Servidor Kotlin/JVM con Ktor, Exposed, Flyway y PostgreSQL. |
| `backend/src/main/resources/db/migration/` | Migraciones versionadas de todo el servidor. |
| `sql/` | Copia idéntica que Docker monta para ejecutar Flyway. |
| `backend/deploy/` | Preparación de Docker Compose, Nginx con TLS y respaldos. |
| `docs/` | Plan del equipo e historial de implementación. |

El código de la app y del servidor es Kotlin. SQL, Gradle Kotlin DSL y los archivos de infraestructura cumplen funciones complementarias; PostgreSQL solo se accede desde el servidor.

## Ejecutar el backend localmente

Se necesita JDK 21 y Docker Compose, o una instancia PostgreSQL 17 equivalente. Desde la raíz, en PowerShell:

```powershell
$env:JAVA_HOME = 'C:\ruta\a\jdk-21'
$env:NONNO_DB_PASSWORD = Read-Host 'Clave para PostgreSQL local'
$env:NONNO_JWT_SECRET = Read-Host 'Secreto JWT de al menos 32 caracteres'
./gradlew.bat :backend:installDist
docker compose -f backend/compose.yaml up -d --build --wait
```

Visita `http://127.0.0.1:8088/health/ready` para comprobar la conexión. Compose inicia PostgreSQL, ejecuta las siete migraciones desde `sql/` y después arranca Ktor. Usa el mismo secreto y clave de base en otra consola para generar JWT locales con `./gradlew.bat :backend:devToken --args=ELDER` y `--args=VOLUNTEER`. La [guía del backend](backend/README.md) contiene ejemplos HTTP, rutas, estados, variables de entorno y pruebas. Los tokens de prueba no sustituyen el inicio de sesión pendiente del integrante 1.

## Compilar y probar

```powershell
./gradlew.bat :backend:test :backend:build
./gradlew.bat :app:assembleDebug
```

Define `NONNO_TEST_DB_URL=jdbc:postgresql://127.0.0.1:5432/nonno` y la clave de prueba antes de ejecutar las pruebas de integración del backend; estas crean un esquema temporal. Para compilar Android se requiere el SDK configurado con `compileSdk 37`; Android Studio sirve para abrir el proyecto y usar las vistas previas de Compose. Para instalar en un dispositivo conectado: `./gradlew.bat :app:installDebug`.

## Estado actual

La API ya ofrece creación idempotente, consulta privada, aceptación atómica, cancelación, finalización y eventos WebSocket autenticados. PostgreSQL tiene las 18 tablas comunitarias previstas; consulta [el esquema](backend/SCHEMA.md). Las rutas de identidad real, archivos, búsqueda cercana, calificaciones y FCM todavía deben integrarse. Los contactos y resultados de SMS se diseñan para Room, no para el VPS. La configuración HTTPS está preparada, pero no hay VPS ni dominio desplegados. Los cambios realizados y sus verificaciones constan en [docs/CHANGELOG.md](docs/CHANGELOG.md).
