# Modelo de datos de NONNO

Actualización V8: se conservan las 18 tablas. `requests` añade `reference` y `location_consent`; `private_files` añade operación idempotente y extensión opcional sin reemplazar los metadatos existentes; los trabajos de notificación admiten finalización. Las ocho migraciones se mantienen idénticas en `sql/` y los recursos del backend. El adaptador del servicio de archivos usa este esquema compartido, no su SQL independiente. [Integración y validación local](../docs/INTEGRANTE_5.md).

Este esquema traduce los requisitos de los dos entregables enlazados en `docs/PLAN_IMPLEMENTACION_EQUIPO.md`. PostgreSQL almacena la comunidad conectada; el envío de SMS y sus contactos se guardan solo en Android para funcionar sin internet. Flyway ejecuta `V1` a `V7` en orden. `sql/` conserva copias idénticas; Docker las monta para migrar automáticamente.

## Tablas del servidor

| Área | Tablas | Datos y reglas principales |
|---|---|---|
| Identidad | `users`, `elder_profiles`, `volunteer_profiles` | Cuenta, rol, nombre visible, credenciales con hash y datos propios de cada rol. Las claves compuestas impiden asignar el perfil del rol contrario. La declaración del voluntario no representa una verificación oficial. |
| Privacidad y sesión | `user_consents`, `auth_sessions` | Historial de consentimiento para datos y ubicación; hash de token de renovación, vencimiento y revocación. No se almacenan tokens de sesión en claro. |
| Solicitudes | `requests`, `request_events` | Dueño, operación idempotente, texto, coordenadas exactas, estado, voluntario, fechas y eventos confirmados. Dueño y asignado tienen claves foráneas a los perfiles correspondientes. |
| Archivos privados | `private_files`, `profile_photos`, `request_voice_notes` | Referencia a archivo del VPS, propietario, tipo, tamaño, formato y checksum. Las claves compuestas impiden asociar un archivo de otra persona o del tipo equivocado. El contenido no se guarda en PostgreSQL. |
| Descubrimiento | `volunteer_locations`, `volunteer_interests`, `request_dismissals` | Ubicación temporal del voluntario, categorías de interés y descartes personales que no cancelan la solicitud. |
| Calificaciones | `ratings` | Una calificación por solicitud finalizada y vinculada a sus participantes. La tabla histórica `incident_reports` permanece por compatibilidad con migraciones ya aplicadas, pero la aplicación no ofrece un flujo para usarla. |
| Avisos | `notification_devices`, `notification_jobs`, `notification_attempts` | Dispositivos FCM, cola con clave de deduplicación e intentos de entrega. El token FCM se diseña como valor cifrado más hash para búsqueda. |

`request_discovery` es una vista de solicitudes pendientes con coordenadas redondeadas a dos decimales. Omite descripción, ubicación exacta y datos personales. El servicio de búsqueda del integrante 3 aplica autorización por rol, consentimiento vigente, radio aproximado, categoría y descartes. Disponibilidad e intereses del perfil siguen pendientes de integración. `flyway_schema_history` es la tabla interna de migraciones.

## Relaciones y decisiones de diseño

- Los identificadores expuestos a clientes son UUID. `notification_attempts` usa `BIGINT GENERATED ALWAYS AS IDENTITY` porque es un registro interno. Las fechas son `TIMESTAMPTZ`; el radio de servicio es `NUMERIC` y las coordenadas `DOUBLE PRECISION` con límites.
- `requests(owner_id, operation_id)` es único. La aceptación y los eventos conservan las transacciones existentes. Los estados admitidos siguen siendo `PENDIENTE`, `ACEPTADA`, `FINALIZADA` y `CANCELADA`.
- `V4` crea cuentas `MIGRATED` sin credenciales para conservar las solicitudes que existían antes de la tabla `users`. No deben habilitar inicio de sesión hasta que el integrante de identidad implemente el alta real. El generador de JWT local crea este tipo de cuenta solo para pruebas.
- `V5` permite una descripción vacía en la base para una futura solicitud solo con nota de voz. La API textual actual aún exige descripción; el flujo de audio deberá validar que exista texto o una nota válida antes de confirmar la solicitud.
- `ratings` comprueba en la base que la solicitud esté finalizada y que dueño y voluntario coincidan. Los índices cubren claves foráneas y consultas previstas; no se añade PostGIS al prototipo.
- La búsqueda, los descartes y las calificaciones tienen servicios implementados; consulta `docs/INTEGRANTE_3.md`. La gestión de consentimientos, archivos y FCM conserva estructura persistente. La migración V6 no se modifica para respetar el historial de Flyway.

## Datos que permanecen en Android

Los PDF asignan `GrupoContacto`, `ContactoEmergencia`, `ConfiguracionAlerta`, `AlertaLocal` y `ResultadoDestinatario` a Room en el dispositivo. Incluyen grupos seleccionados, contacto principal, mensaje y SIM, activación, estado por destinatario y reintentos. No hay tablas PostgreSQL equivalentes: enviarlos al VPS rompería la independencia de internet y duplicaría información sensible. La solicitud comunitaria pendiente de sincronización también vive en Room hasta que Ktor confirma `requests` con su `operation_id`.

## Migraciones y restauración

No edite `V1` a `V7` una vez aplicadas. Agregue `V8__...sql` en `backend/src/main/resources/db/migration/` y copie el mismo archivo a `sql/`. Docker ejecuta el servicio `migrate` antes de iniciar el backend y el backend vuelve a validar las migraciones al arrancar. Estas migraciones crean estructura, no restauran datos: para datos reales utilice `backend/deploy/backup.sh` y `restore-check.sh`.
