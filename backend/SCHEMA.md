# Esquema PostgreSQL del integrante 5

Flyway aplica `V1__requests.sql`, `V2__request_events.sql` y `V3__request_text_constraints.sql` en orden. No se editan migraciones aplicadas; cualquier cambio posterior usa una nueva versión.

## `requests`

Una fila por solicitud confirmada por el servidor. `id` es UUID opaco; `owner_id` identifica al adulto mayor y `volunteer_id` al voluntario asignado. Estos UUID aún no tienen clave foránea porque la tabla de usuarios pertenece al integrante 1. `(owner_id, operation_id)` es único: el cliente conserva `operation_id` para repetir un envío sin crear duplicados. `payload_hash` detecta un reintento con datos distintos.

`status` admite `PENDIENTE`, `ACEPTADA`, `FINALIZADA` y `CANCELADA`. Las restricciones exigen voluntario para estados aceptado/finalizado y ubicación dentro de latitud/longitud válidas. Categoría y descripción son `TEXT` con límites de longitud comprobados; los cambios de estado válidos se controlan en el servicio y mediante actualizaciones condicionales. Las fechas son `TIMESTAMPTZ`; las coordenadas son `DOUBLE PRECISION`. La ubicación exacta solo se consulta por dueño o voluntario asignado.

Índices: clave primaria `id`, unicidad de operación, listado del dueño por fecha, solicitudes pendientes por fecha y tareas del voluntario por actualización. No hay índice geográfico todavía: la búsqueda cercana es responsabilidad del integrante 3 y requiere acordar precisión/consentimiento.

## `request_events`

Registro durable de cambios confirmados. `sequence` es `BIGINT GENERATED ALWAYS AS IDENTITY` y sirve como cursor creciente; `id` es UUID para deduplicar mensajes. `request_id` referencia `requests(id)`, con índice para recuperar el historial. `status` y `occurred_at` conservan el cambio observado. La visibilidad se obtiene mediante la solicitud relacionada, evitando duplicar dueño y voluntario en cada evento.

El WebSocket entrega eventos persistidos con `sequence` mayor al cursor enviado por el cliente. El dueño recibe el historial de su solicitud; el voluntario asignado recibe los cambios desde `ACEPTADA`, sin el evento previo de creación. Ante desconexión, el cliente consulta REST para conocer el estado definitivo. La tabla interna `flyway_schema_history` solo guarda las migraciones aplicadas.

Antes de insertar un evento, el repositorio toma bloqueos de transacción por participante. Así, dos cambios concurrentes visibles para la misma persona no pueden confirmar fuera del orden de `sequence` y dejar un hueco irrecuperable en su cursor.
