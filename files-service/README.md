# Archivos privados de NONNO

Biblioteca Ktor del integrante 2, integrada en el backend por el integrante 5. Las rutas `/v1/files/AUDIO`, `/v1/files/PHOTO` y `/v1/files/{id}` usan el proveedor `nonno-jwt` y el volumen privado Docker.

El backend utiliza `PostgresFileRepository` sobre el esquema V5/V8, con metadatos UUID/TIMESTAMPTZ y permisos de lectura por dueño o participante autorizado. La biblioteca conserva `ExposedFileRepository` para usos independientes y pruebas H2; ese esquema no se aplica sobre la base compartida.

La migración independiente está en `src/main/resources/standalone-migrations/V001__private_files.sql`. Se separó del directorio de Flyway para que no colisione con V1 del backend. Las migraciones compartidas están en `backend/src/main/resources/db/migration/` y `sql/`.

Uso, pruebas reales de PostgreSQL, asociación de audio, respaldo y configuración: [guía del integrante 5](../docs/INTEGRANTE_5.md). Las comprobaciones de contenido, tamaño y duración existentes se conservan.

```powershell
.\gradlew.bat :files-service:test :backend:test
```
