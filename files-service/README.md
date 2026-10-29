# Archivos privados de NONNO

Biblioteca Kotlin/Ktor del Integrante 2. Contrato, instalación, límites y responsabilidades del anfitrión: [guía de la segunda mitad](../docs/integrante-2-anthony/SEGUNDA_MITAD.md#4-servicio-privado-de-archivos-de-anthony).

No contiene un servidor autónomo ni credenciales. El backend anfitrión aporta Ktor, el JWT validado (subject = identificador del usuario), PostgreSQL y un volumen privado persistente. El adaptador Exposed y la migración SQL están incluidos.

Registrar la biblioteca desde el futuro módulo backend con `implementation(project(":files-service"))`; instalar JSON Gson en su negociación de contenido y montar las rutas autenticadas:

```kotlin
val repository = ExposedFileRepository(database)
val storage = PrivateFileStorage(privateVolumePath)
val service = PrivateFileService(repository, storage, allowedReader = requestFileAuthorization)
routing { privateFileRoutes(service, authProvider = "auth-jwt") }
```

`database`, `privateVolumePath` y `requestFileAuthorization` son dependencias del anfitrión. El último es un callback suspendido que comprueba si un lector puede acceder al archivo vinculado; omitirlo deniega por defecto a cualquier tercero. No usar un callback que simplemente devuelva `true`.

Pruebas del módulo:

```powershell
.\gradlew.bat :files-service:test
```

Incluyen autorización JWT de las rutas, validación de contenido/tamaño/duración, aislamiento por propietario, idempotencia y repositorio Exposed con base de prueba H2. Las pruebas no levantan servicios públicos ni requieren secretos de producción.
