# Backend de NONNO

La integración vigente, contratos de identidad/archivos, trazas y pruebas locales se documentan en [INTEGRANTE_5.md](../docs/INTEGRANTE_5.md). El arranque desde raíz usa `docker compose up -d --build --wait` después de `:backend:installDist`.

API Ktor en Kotlin/JVM. PostgreSQL contiene el esquema comunitario completo descrito en `backend/SCHEMA.md`; esta guía distingue las rutas que ya funcionan de las estructuras previstas para las próximas integraciones. No requiere Android Studio.

## Arranque local

Requiere JDK 21 y Docker Compose o PostgreSQL 17. Desde la raíz del repositorio, en PowerShell:

```powershell
$env:JAVA_HOME = 'C:\ruta\a\jdk-21'
$env:NONNO_DB_PASSWORD = Read-Host 'Clave local de PostgreSQL'
$env:NONNO_JWT_SECRET = Read-Host 'Secreto JWT de al menos 32 caracteres'
./gradlew.bat :backend:installDist
docker compose -f backend/compose.yaml up -d --build --wait
```

Compose inicia PostgreSQL, ejecuta `migrate` con los SQL montados desde `sql/` y solo después inicia el contenedor Ktor. La base local es `jdbc:postgresql://127.0.0.1:5432/nonno`, usuario `nonno`. `NONNO_DB_PASSWORD` y `NONNO_JWT_SECRET` son obligatorias. Si el volumen ya existe, use la contraseña con la que fue creado: cambiar la variable no cambia esa contraseña. Para ejecutar Ktor fuera de Docker, inicie solo la base con `docker compose -f backend/compose.yaml up -d postgres`, configure `NONNO_PORT=8088` y ejecute `./gradlew.bat :backend:run`; Flyway usa las migraciones empaquetadas. `NONNO_MIGRATION_LOCATION` permite elegir la carpeta de migraciones; Docker usa `/opt/nonno/sql`.

Compruebe `http://127.0.0.1:8088/health/live` (`ok`) y `/health/ready` (`ready`), ajustando el puerto si usa otro.

## Probar solicitudes

Inicie el stack Docker desde la raíz. Para probar con cuentas reales y evidencias completas, ejecute `python scripts/verify-local.py`; las credenciales quedan en `tmp/local-test-accounts.json`, fuera de Git. Para sus propias cuentas, use `POST /v1/auth/register` o `POST /v1/auth/login`, y guarde los campos `token` de cada respuesta en `$elderToken` y `$volunteerToken`. El registro requiere `role` (ELDER/VOLUNTEER), `fullName`, `email`, `password` (8–128 caracteres) y `dataConsentAccepted=true`.


```powershell
$body = @{
  operationId = [guid]::NewGuid().ToString()
  category = 'compras'
  description = 'Necesito ayuda con alimentos'
  location = @{ latitude = -12.0464; longitude = -77.0428 }
} | ConvertTo-Json -Depth 3
$headers = @{ Authorization = "Bearer $elderToken" }
$request = Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:8088/v1/requests' -Headers $headers -ContentType 'application/json; charset=utf-8' -Body ([Text.Encoding]::UTF8.GetBytes($body))
$request
Invoke-RestMethod -Uri "http://127.0.0.1:8088/v1/requests/$($request.id)" -Headers $headers
```

Repita el `POST` con el mismo `$body`: devuelve la misma solicitud sin duplicarla. Para aceptar, use `PUT /v1/requests/{id}/accept` con `$volunteerToken`; para finalizar o cancelar, use el token del dueño. `GET /v1/requests?limit=20&offset=0` lista las solicitudes propias o asignadas. El WebSocket autenticado `/v1/requests/events?after=0` entrega cambios persistidos por cursor; REST sigue siendo la fuente de verdad.

## Contrato de solicitudes

Todas las rutas `/v1/requests` exigen `Authorization: Bearer <JWT>` firmado con HS256. El token debe incluir `sub` como UUID, `role` (`ELDER` o `VOLUNTEER`), emisor, audiencia y expiración. El servidor obtiene el dueño y el voluntario del token; no acepta esos identificadores en el cuerpo de creación. La identidad real emite además `jti`; el servidor comprueba esa sesión en PostgreSQL y rechaza sesiones revocadas.

| Método y ruta | Acción | Rol |
|---|---|---|
| `POST /v1/requests` | Crear (`201`) o repetir (`200`) | Adulto mayor |
| `GET /v1/requests?limit=20&offset=0` | Listar solicitudes propias o asignadas | Ambos |
| `GET /v1/requests/{id}` | Consultar detalle privado | Dueño o asignado |
| `PUT /v1/requests/{id}/accept` | Aceptar una pendiente | Voluntario |
| `PUT /v1/requests/{id}/cancel` | Cancelar una pendiente o aceptada | Dueño |
| `PUT /v1/requests/{id}/finish` | Finalizar una aceptada | Dueño |
| `GET /v1/requests/events?after=0` | Recibir eventos por WebSocket | Ambos |

La creación requiere `operationId` UUID, `category` (1–40 caracteres), `description` (1–2000) y `location` con latitud/longitud. También acepta `reference`, `locationConsent` y `audioId`; con una nota propia válida el texto puede estar vacío. Repetir el mismo `operationId` y contenido devuelve la misma solicitud; reutilizarlo con contenido distinto produce `409`. Un solo voluntario puede aceptar cada solicitud. Los errores usan `code` y `message`: `400` entrada inválida, `401` sesión inválida, `403` rol incorrecto, `404` solicitud ajena o inexistente y `409` conflicto. Los eventos incluyen `sequence`, `eventId`, `type`, `requestId`, `status` y `occurredAt`; un cursor inválido cierra el WebSocket.

## Migraciones

Cada cambio de esquema requiere un nuevo `V...__...sql`; no edites versiones aplicadas. Ejecuta los comandos desde `NonnoApp`.

Las migraciones de `backend/src/main/resources/db/migration/` y `sql/` deben permanecer idénticas. Flyway aplica las versiones pendientes y las valida al arrancar el backend. Las versiones V9 y V10 incorporan los vínculos, las alertas y la configuración de emergencia. La [guía de Emergencias](../docs/emergencia/README.md) indica cómo configurar FCM y la verificación SMS.

En una medición local del 24/10/2026, 30 consultas secuenciales autenticadas a `GET /v1/requests?limit=20&offset=0` sobre `127.0.0.1`, con Ktor y PostgreSQL en Docker, dieron percentil 95 de 106 ms y máximo de 360 ms. Es una comprobación de humo con un solo cliente, no una prueba de carga ni una garantía del objetivo de 2 segundos en VPS.

## Integración conectada

El avance del integrante 3 añade búsqueda cercana, descartes personales y calificaciones. Consulta [sus contratos, ejemplos, privacidad y dependencias](../docs/INTEGRANTE_3.md). La búsqueda requiere consentimiento de ubicación vigente; los tokens locales no lo crean automáticamente.

El servidor ya verifica JWT con `sub` UUID, `role` (`ELDER` o `VOLUNTEER`), emisor, audiencia y expiración. La identidad montada emite esos claims y añade jti con sesión comprobada y revocable. Los archivos privados están montados; FCM requiere las credenciales externas documentadas en INTEGRANTE_5.md. No hay VPS ni dominio configurados; `backend/deploy/` contiene la preparación para ese paso.

## Gateway de direcciones

`POST /v1/places/search` recibe `{"query":"Plaza de Armas, Arequipa"}` y devuelve `{items:[{name,latitude,longitude}],attribution}`. La API principal exige JWT de cualquiera de los roles. Centraliza Nominatim con caché persistente y límite compartido entre usuarios. Solo debe desplegarse una instancia de este gateway para la aplicación. `NONNO_GEOCODING_PROVIDER_URL` permite cambiar el proveedor compatible sin actualizar Android.

La búsqueda se ejecuta en el backend principal, en el puerto 8088 del entorno local. La aplicación utiliza su sesión para consultar direcciones; el servidor independiente del puerto 8090 fue retirado.

## Verificación de correo y cancelación de ayuda

Configura `SMTP_USER` con el Gmail de Nonno y `SMTP_PASSWORD` con su contraseña de aplicación de 16 caracteres. Usa únicamente el entorno del servidor. El envío utiliza smtp.gmail.com por TLS en el puerto 465. En Docker Compose puedes definir ambas variables en el archivo de entorno que se pasa a Compose. Reinicia el backend y aplica la migración V16 antes de actualizar la aplicación. Sin estas variables, el envío devuelve 503 y el registro queda bloqueado. Las cuentas existentes conservan el acceso.

1. Solicita el código con `POST /v1/auth/email-code` y el campo `email`. El código dura diez minutos, permite cinco intentos y puede reenviarse después de un minuto.
2. Incluye `verificationCode` en `POST /v1/auth/register` o al cambiar el correo mediante `PATCH /v1/me`. El error 422 indica que se necesita un código válido.
3. El voluntario asignado puede usar `PUT /v1/requests/{id}/release` desde **Mis tareas**. Se conserva la fecha de creación y se renueva el plazo de dos horas. La solicitud vuelve a las búsquedas que coincidan con la ubicación, los permisos y los filtros.
4. El adulto mayor recibe el aviso `VOLUNTEER_CANCELLED` mediante FCM si está configurado y el dispositivo permite notificaciones. La aplicación también avisa al detectar el cambio de aceptada a pendiente al sincronizar.

Para probar sin enviar correos reales, ejecuta `:backend:verifyEmergency` con una base PostgreSQL local desechable terminada en `_qa` y las variables `NONNO_QA_JDBC`, `NONNO_QA_USER` y `NONNO_QA_PASSWORD`.
