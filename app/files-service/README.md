# Archivos privados de NONNO

Biblioteca Ktor integrada en el backend. Las rutas `/v1/files/AUDIO`, `/v1/files/PHOTO` y `/v1/files/{id}` usan la sesión JWT y el volumen privado Docker.

El backend implementa `FileRepository` mediante `pe.nonno.backend.files.PostgresFileRepository`, sobre el esquema compartido V5/V8. La biblioteca contiene el contrato, las reglas de contenido, el almacenamiento y las rutas HTTP; los bytes permanecen fuera de PostgreSQL.

Las migraciones de producción están en `backend/src/main/resources/db/migration` y `sql`. El adaptador H2 y las pruebas se retiraron después de validar la reorganización.

[Modelo de datos](../backend/SCHEMA.md) · [Estructura](../docs/ESTRUCTURA.md)
