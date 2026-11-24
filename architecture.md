# Arquitectura de NONNO

El entorno representado es el desarrollo local con Docker. El acceso es común a los dos roles. La telefonía funciona desde Android. Los escenarios describen el código de la revisión bdb6f44.

## Componentes

- **Adulto mayor**. Solicita apoyo. Rol ELDER.
- **Voluntario**. Busca y acepta. Rol VOLUNTEER.
- **Android**. Compose · ViewModel. Repositorios Kotlin.
- **Room**. SQLite local. Solicitudes · agenda.
- **API Ktor**. Rutas · servicios · JWT. REST / WebSocket.
- **PostgreSQL**. Exposed · JDBC. Flyway V1–V8.
- **Archivos privados**. files-service. Volumen Docker.
- **Emergencia**. Room · motor local. Desde bienvenida.
- **Telefonía celular**. SmsManager. Contactos y grupos.

## Acceso

1. **Introduce credenciales**. El acceso es común para adultos mayores y voluntarios. `Android`.
2. **Solicita una sesión**. Ktor entrega las credenciales al servicio de identidad. `POST /v1/auth/login`.
3. **Consulta la cuenta y crea sesión**. IdentityService verifica el hash de la contraseña y registra la sesión. `JDBC`.
4. **Devuelve el JWT**. SessionStore cifra la sesión con una clave de Android Keystore. `HTTP`.

## Adulto mayor · Solicitud

1. **Completa el formulario**. El adulto elige categoría y ubicación e incluye descripción o nota de voz. `Compose → ViewModel`.
2. **Guarda primero en el teléfono**. Room conserva la solicitud y su identificador de operación. `SolicitudDao`.
3. **Sincroniza cuando hay conexión**. WorkManager programa el envío. Si se adjuntó audio, el flujo lo carga primero en /v1/files/AUDIO. `POST /v1/solicitudes`.
4. **Valida y registra**. La clave única por propietario y operación permite reintentos sin duplicar solicitudes. `RequestService.create`.
5. **Confirma la solicitud**. Android obtiene el identificador del servidor. El estado comunitario puede seguir pendiente. `HTTP`.
6. **Conserva la confirmación**. Room refleja la confirmación y el identificador remoto. `SolicitudDao`.

## Voluntario · Mapa y aceptación

1. **Elige una zona**. La búsqueda usa un centro, un radio y una categoría opcional. `Android`.
2. **Consulta solicitudes cercanas**. Ktor verifica la sesión y aplica las reglas de búsqueda. `GET /v1/volunteer/nearby`.
3. **Filtra por distancia**. SQL usa puntos redondeados y filtra por radio, consentimiento y descartes. `JDBC · request_discovery`.
4. **Dibuja los resultados**. MapSurface dibuja los puntos con Google Maps si hay clave o MapLibre con OpenStreetMap. `JSON → VolunteerRequest → MapMarker`.
5. **Selecciona y acepta**. El voluntario confirma la selección. `Android`.
6. **Pide la asignación**. Ktor verifica el rol del voluntario. `PUT /v1/requests/{id}/accept`.
7. **Asigna y registra el evento**. La actualización condicionada a PENDIENTE evita una doble asignación. `Exposed · transacción`.
8. **Actualiza el estado**. El voluntario recibe la respuesta y la app del adulto puede enterarse por el canal de eventos. `REST / WebSocket`.

## Nota de voz

1. **Adjunta una grabación**. El formulario permite añadir una nota de voz. `Android`.
2. **Carga el archivo**. La carga usa la sesión JWT y precede a la creación remota de la solicitud. `POST /v1/files/AUDIO`.
3. **Guarda el audio**. La biblioteca integrada en Ktor valida el archivo y escribe sus bytes en el volumen privado. `files-service`.
4. **Registra referencias**. PostgreSQL conserva metadatos y, al crear la solicitud, el vínculo con el audio. `private_files · request_voice_notes`.
5. **Confirma el registro**. El cliente usa el ID de archivo al sincronizar la solicitud. `HTTP`.

## Emergencia · SMS

1. **Activa el aviso**. El módulo está disponible sin iniciar sesión. `Bienvenida o widget`.
2. **Prepara y registra la alerta**. Recupera la configuración, deduplica destinatarios y registra la alerta en la base local de emergencia. `Room de emergencia`.
3. **Envía los mensajes**. Requiere permisos, SIM activa y servicio celular. `Android SmsManager`.
4. **Recibe el resultado**. El dispositivo informa estados de envío y, cuando está disponible, entrega. El historial queda en Room. `SmsResultReceiver`.

Plantilla interactiva basada en [architecture-diagram-skill](https://github.com/konraddzbik/architecture-diagram-skill), licencia MIT.
