# SQL de PostgreSQL

Esta carpeta conserva una copia exacta de las migraciones del backend:

1. `V1__requests.sql`: tabla `requests`, restricciones e índices iniciales.
2. `V2__request_events.sql`: eventos persistidos e índices adicionales.
3. `V3__request_text_constraints.sql`: ajustes de tipos y validaciones de texto.

Las versiones que ejecuta Flyway están en `backend/src/main/resources/db/migration/`; esas son la fuente de verdad. Si cambia una migración nueva, copie el mismo archivo aquí y compruebe que ambos coincidan. No modifique versiones ya aplicadas: añada una nueva migración `V4__...sql` en ambos lugares.

Para iniciar el backend, use Flyway mediante `./gradlew.bat :backend:run`; no aplique estos archivos manualmente sobre la base de la aplicación, porque Flyway necesita registrar su historial. Estos SQL describen el **esquema**, no contienen datos. Para respaldar y restaurar datos use los scripts de `backend/deploy/`.
