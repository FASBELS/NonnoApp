# SQL de PostgreSQL

Esta carpeta conserva una copia exacta de las migraciones del backend:

1. `V1__requests.sql`: tabla `requests`, restricciones e índices iniciales.
2. `V2__request_events.sql`: eventos persistidos e índices adicionales.
3. `V3__request_text_constraints.sql`: ajustes de tipos y validaciones de texto.
4. `V4__users_and_profiles.sql`: cuentas, perfiles, consentimiento, sesiones y claves foráneas de solicitudes.
5. `V5__private_media.sql`: archivos privados, fotos y notas de voz.
6. `V6__discovery_feedback_and_reports.sql`: ubicación temporal, descartes, calificaciones y reportes.
7. `V7__push_notifications.sql`: dispositivos, cola e intentos de notificación.
8. `V8__connected_requests_and_files.sql`: referencia/consentimiento de solicitudes, idempotencia de archivos y notificación de finalización.
9. `V9__emergency_links_and_alerts.sql` incorpora vínculos, códigos temporales, contacto principal, alertas y acuses.
10. `V10__emergency_settings.sql` guarda el mensaje y la referencia del respaldo SMS por cuenta.

Las versiones de `backend/src/main/resources/db/migration/` son la fuente de verdad para Gradle. Docker monta esta carpeta `sql/` y ejecuta su copia mediante Flyway antes de iniciar Ktor. Mantenga ambas copias idénticas. El siguiente cambio de esquema debe usar V11 o una versión posterior.

Para iniciar toda la pila local, compile con `./gradlew.bat :backend:installDist` y ejecute `docker compose -f backend/compose.yaml up -d --build --wait`. No aplique estos archivos manualmente sobre la base de la aplicación: Flyway necesita registrar su historial. Estos SQL describen el **esquema**, no contienen datos. Para respaldar y restaurar datos use los scripts de `backend/deploy/`.
