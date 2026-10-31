# NONNO

Para arrancar desde cero y ejecutar en el emulador o celular: [EJECUTAR_PROYECTO.md](EJECUTAR_PROYECTO.md).

La integración local de identidad, solicitudes, voz, sincronización, voluntarios y eventos está en [la guía del integrante 5](docs/INTEGRANTE_5.md), junto con las pruebas HTTP, trazas, respaldo/restauración y configuración opcional de Firebase/VPS. Los formularios reales y las demostraciones conservan entradas separadas.

NONNO es un proyecto de ayuda comunitaria para adultos mayores: Android permite solicitar apoyo y atender solicitudes mientras la API persiste estados y eventos. La bienvenida conecta registro e inicio de sesión con los módulos reales por rol; conserva las demostraciones y el acceso a emergencia local por SMS sin sesión. El backend local corre en Docker con PostgreSQL, identidad, solicitudes, archivos privados, búsqueda, descartes, calificaciones y eventos.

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

Desde la raíz se puede usar `docker compose` directamente: `compose.yaml` reutiliza
el entorno de desarrollo de `backend/compose.yaml`. Copia `.env.example` a `.env`
y completa una contraseña de base de datos y un secreto JWT de al menos 32
caracteres. Después ejecuta `./gradlew.bat :backend:installDist` y
`docker compose up -d --build --wait`. Comprueba
`http://127.0.0.1:8088/health/ready` y usa `docker compose ps` o
`docker compose logs backend migrate` para revisar el arranque.
`docker compose stop` detiene el entorno conservando sus datos. La base de NONNO
usa el volumen `nonno_nonno_postgres`; no necesita bases de otros proyectos.
Las credenciales locales de `.env` quedan fuera de Git.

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

## Probar el mapa y el buscador en un celular

Desde CMD, con el celular autorizado por USB, ejecutar `probar-buscador.cmd`. El script instala la app y mantiene abierto el gateway local de Nominatim para buscar direcciones. La PC necesita internet y el celular debe seguir conectado por USB. En el menú provisional, abrir «Probar módulo del voluntario» para ver solicitudes ficticias sobre un mapa real. Los [detalles y condiciones de uso](docs/INTEGRANTE_3.md) explican el flujo y la integración de producción.

## Estado actual

La API ofrece identidad real, archivos privados, creación idempotente, aceptación atómica, estados, WebSocket, búsqueda aproximada, descartes y calificaciones. Android conecta ambos roles, Room/WorkManager y notas de voz al mismo PostgreSQL Docker; las demostraciones siguen identificadas. Se conservan 18 tablas de dominio y se añade V8 sin editar las migraciones aplicadas. FCM tiene transporte y recepción configurables; el usuario mantiene el alcance local, sin proyecto Firebase ni VPS/dominio. La guía del integrante 5 distingue las comprobaciones realizadas de los recursos externos pendientes. Emergencia, contactos y resultados SMS continúan en Room.
