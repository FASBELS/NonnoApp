# Integración local — integrante 5 (iT0XHL)

Autor: **iT0XHL**. Fecha: **2026-10-30**. Rama de trabajo: **dev-andre**. Arranque rápido desde cero: [EJECUTAR_PROYECTO.md](../EJECUTAR_PROYECTO.md).

## Alcance acordado

Android, Ktor y PostgreSQL Docker funcionando localmente. El usuario confirmó que todavía no tiene VPS, dominio ni Firebase: quedan configurables, sin atribuirles validación externa. La emergencia SMS conserva su almacenamiento y funcionamiento local; esta entrega no certifica cobertura o envío SMS físico.

## Qué se conectó

Validación final: **160 pruebas aprobadas sin fallos ni omisiones** (96 unitarias Android, 28 backend/PostgreSQL, 13 de archivos y 23 instrumentadas en emulador Android 16). Compilación debug y release, Lint debug y Lint vital release correctos; release se genera sin firmar. Se conservó el cambio local del usuario a AGP 9.5.0 y se verificó con esa versión. Persisten advertencias no bloqueantes.

Evidencias de esta versión:

- [Resultados y checksums de APK](evidencias/integrante-5-pruebas.json).
- [Llamadas HTTP, WebSocket, audio y buscador](evidencias/integrante-5-local.json).
- [Correlación con solicitud y eventos SQL](evidencias/integrante-5-persistencia.json).
- [Restauración aislada y checksums de archivos](evidencias/integrante-5-restore.json).
- [Bienvenida instalada en el emulador](evidencias/integrante-5-bienvenida.png).

La última comprobación local incluyó 30 muestras HTTP fuera de autenticación, con p95 de 1.345 ms y máximo de 1.593 ms, incluyendo el proveedor de direcciones. Es una prueba de humo local y no certifica capacidad bajo carga o latencia de un VPS. La restauración conservó 16 cuentas de prueba, 8 solicitudes y los dos archivos privados verificados; los entornos temporales de prueba se eliminaron.

La regresión `UpgradeIntegrationTest` comprueba V7→V8 con solicitudes y archivos preexistentes, conservando sus datos y los checksums de las migraciones aplicadas. Se tomó también un respaldo local antes de actualizar el stack. PostgreSQL y Ktor quedaron saludables y la APK debug final instalada en el emulador de integración.

| Área | Implementación y conservación |
|---|---|
| Identidad | Registro de ambos roles, login, perfil, consentimiento y logout con revocación persistida. PBKDF2-HMAC-SHA256 con sal aleatoria y 600.000 iteraciones; JWT HS256 de una hora con sesión UUID comprobada en PostgreSQL. |
| Android productivo | Los formularios existentes llaman a la API; el rol abre el módulo adulto o voluntario. `NonnoApplication` construye clientes/runtime y ofrece sesiones persistentes cifradas con Android Keystore; quedan fuera del backup. Las demostraciones siguen disponibles. |
| Solicitudes | `/v1/requests` conserva su contrato y añade metadatos opcionales y recuperación por operación. El adaptador `/v1/solicitudes` acepta el contrato existente del adulto, convirtiendo categoría, fechas y paginación. Ambos usan el mismo servicio y repositorio. |
| Base de datos | V1–V7 no se editan. V8 agrega referencia/consentimiento, operación y extensión de archivos, y tipo de evento finalizado en notificaciones. Ninguna tabla de datos existente se elimina o recrea. |
| Audio/fotos privados | `:files-service` se monta con el proveedor JWT del backend y un adaptador al esquema V5/V8. Su SQL independiente se mueve fuera de `db/migration` para evitar que Flyway lo descubra junto con V1. Se conserva el `storage_key` existente. |
| Propiedad de audio | El servidor valida dueño, tipo y estado, bloquea el archivo durante la asociación y crea `request_voice_notes` en la misma transacción que la solicitud. Dueño y asignado pueden descargar; terceros reciben 404. |
| Sincronización | Room y WorkManager usan propietario y sesión reales. Se recupera el resultado por operación después de una respuesta perdida; las claves estables también se usan al subir audio. |
| Voluntarios | Repositorio HTTP en la ruta autenticada; ubicación con consentimiento, búsqueda aproximada, aceptar/descartar, tareas asignadas y calificación de servicio finalizado. La selección geográfica se conserva temporalmente para avisos cercanos. |
| Eventos | WebSocket autenticado con cursor; verifica también revocación de sesión durante la conexión. Android reconecta y consulta REST, compartiendo cambios con ambos módulos. |
| Avisos | Solicitud, evento y trabajos de notificación se confirman juntos. Dispositivos con token cifrado, cola deduplicada, intentos y transporte opcional FCM HTTP v1. Sin Firebase, los trabajos quedan pendientes y REST/WebSocket funcionan. |
| Trazas | `X-Request-ID` recibido o generado y devuelto; logs con método, ruta y estado, sin tokens, contraseñas, cuerpos ni consultas. La evidencia HTTP contiene esos mismos identificadores. |
| Operación | Docker desde raíz, volumen PostgreSQL existente y volumen privado nuevo, salud, respaldo consistente y restauración comprobada con una base y backend separados. |

## Probar desde la raíz

Requiere Docker Desktop y JDK 21; Android requiere el SDK configurado. Las credenciales locales están en `.env`, ignorado por Git. En otra copia del repo: copiar `.env.example` a `.env` y completar contraseña de BD y secreto JWT de al menos 32 caracteres.

```powershell
.\gradlew.bat :backend:installDist :app:assembleDebug
docker compose up -d --build --wait
docker compose ps -a
Invoke-WebRequest http://127.0.0.1:8088/health/ready
adb reverse tcp:8088 tcp:8088
.\gradlew.bat :app:installDebug
```

La APK debug usa `http://127.0.0.1:8088/`; `adb reverse` conecta el teléfono/emulador a Docker sin publicar PostgreSQL en la red. Registrar una cuenta desde el formulario o usar las cuentas de la prueba local en `tmp/local-test-accounts.json` (contraseñas fuera de Git). Crear un adulto y un voluntario, conceder los consentimientos y usar la misma zona de búsqueda.

Para otro servidor, compilar con `-Pnonno.apiUrl=https://TU_SERVIDOR/`. Release exige HTTPS; el HTTP de desarrollo se limita a 127.0.0.1. No hay una URL pública ficticia por defecto. La clave de firma de release sigue siendo un recurso externo del propietario de la app.

```powershell
python scripts/verify-local.py
# Con una nota M4A real de 1 a 60 segundos:
python scripts/verify-local.py --audio ruta/nota.m4a
# Comprobación opcional del proveedor externo de direcciones:
python scripts/verify-local.py --audio ruta/nota.m4a --geocoding
```

El script usa solo la biblioteca estándar de Python. Crea cuentas y solicitudes identificadas como pruebas, comprueba respuestas HTTP, aceptación concurrente, idempotencia, permisos, estados, calificaciones, WebSocket y recuperación por cursor. Con audio verifica bytes por SHA-256, acceso del asignado y rechazo de terceros. Guarda evidencia sin credenciales en `docs/evidencias/integrante-5-local.json`.

## Pruebas automatizadas

```powershell
# Cargar .env únicamente en el proceso, sin imprimir secretos:
Get-Content .env | ForEach-Object {
    $pair = $_ -split '=', 2
    if ($pair.Length -eq 2) {
        [Environment]::SetEnvironmentVariable($pair[0], $pair[1], 'Process')
    }
}
$env:NONNO_TEST_DB_URL = 'jdbc:postgresql://127.0.0.1:5432/nonno'
$env:NONNO_TEST_DB_PASSWORD = $env:NONNO_DB_PASSWORD
.\gradlew.bat :backend:test :files-service:test :app:testDebugUnitTest :app:lintDebug
# Solo en un emulador/dispositivo de pruebas conectado:
adb reverse tcp:8088 tcp:8088
.\gradlew.bat :app:connectedDebugAndroidTest
```

Las integraciones del backend crean esquemas temporales y los eliminan al finalizar; no borran tablas de la base activa. `ConnectedPlatformIntegrationTest` añade identidad real, archivos sobre PostgreSQL, contrato adulto, búsqueda privada, avisos, transporte simulado y revocación. El emisor simulado verifica la integración del dispatcher, no una entrega real por Firebase.

`CommunityConnectionAndroidTest` verifica el formulario de login, navegación y logout reales; además prueba la sincronización Room→API→PostgreSQL con un identificador de operación estable. Estas pruebas necesitan el stack local activo y crean cuentas de prueba.

## Respaldo y restauración local

```powershell
python scripts/local-backup.py
# Repetir la comprobación de un respaldo existente:
python scripts/local-backup.py --restore tmp/backups/CARPETA
```

El script detiene únicamente Ktor mientras toma una copia consistente de PostgreSQL y del volumen privado, y lo inicia en `finally`. Conserva dump, bytes y manifiesto con checksums en `tmp/backups/` (ignorado). Restaura en una base nueva, comprueba recuentos y SHA-256, y arranca otra instancia de la misma imagen contra la copia. No publica puertos de esa instancia ni reemplaza la base activa. La instancia y base de ensayo se eliminan al finalizar; el respaldo se conserva.

El resultado comprobable está en `docs/evidencias/integrante-5-restore.json`. Para uso prolongado, copiar respaldos a almacenamiento externo y definir retención; esta prueba local no certifica todavía un respaldo de VPS.

## Configuración futura de Firebase y VPS

Firebase está desactivado mientras no exista configuración real. No se incluyen claves ni cuentas de servicio de ejemplo operativas.

1. Guardar la cuenta de servicio real en `.secrets/firebase-service-account.json` (directorio ignorado y montado de solo lectura).
2. Configurar en `.env`: `NONNO_FCM_SERVICE_ACCOUNT=/run/nonno-secrets/firebase-service-account.json` y una clave estable independiente `NONNO_PUSH_ENCRYPTION_KEY` para los tokens de dispositivos. No rotarla sin migrar/revocar esos tokens.
3. En Android, pasar `-Pnonno.firebaseAppId=...`, `-Pnonno.firebaseApiKey=...`, `-Pnonno.firebaseProjectId=...` y `-Pnonno.firebaseSenderId=...` del proyecto real. Se generan los recursos de inicialización, sin depender de un `google-services.json` versionado.
4. Conceder notificaciones en Android y comprobar un dispositivo real. Se registra el token después de iniciar sesión y se actualiza al renovarse. FCM complementa REST/WebSocket.
5. Para VPS usar `backend/deploy/compose.yaml`, dominio y certificados reales, secret/env separados y volumen privado persistente. Verificar HTTPS/WebSocket, salud y restauración allí antes de declarar despliegue público terminado.

La revisión humana del integrante 4 sobre el bloque 5 y la firma/instalación final en teléfonos del equipo siguen siendo actividades del equipo; no se fabrican aprobaciones ni evidencias físicas.

## Referencias de implementación

- [OWASP: almacenamiento de contraseñas](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html).
- [Ktor: identificadores de llamadas](https://ktor.io/docs/server-call-id.html).
- [Firebase: autorización y envío HTTP v1](https://firebase.google.com/docs/cloud-messaging/send/v1-api).
