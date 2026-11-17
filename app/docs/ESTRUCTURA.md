# Estructura del código

## Raíz del proyecto

Abre `NonnoApp/app` en Android Studio y ejecuta Gradle, Docker y los scripts desde esa carpeta. La raíz del repositorio conserva únicamente `app`, `.git` y `.gitignore`.

```text
app/
  android/                      Módulo Android :app
  backend/                      API REST Ktor
  files-service/                Servicio compartido de archivos
  sql/                          Migraciones utilizadas por Docker
  scripts/                      Operaciones de respaldo y restauración
  docs/                         Documentación
  gradle/                       Wrapper y catálogo de dependencias
  local/                        Datos y respaldos locales excluidos de Git
  .env                          Configuración local excluida de Git
  settings.gradle.kts           Módulos y ubicación física de Android
  compose.yaml                  Arranque de los servicios locales
```

La carpeta física de Android es `android`; el nombre Gradle continúa siendo `:app`. Los comandos `:app:assembleDebug` y `:backend:installDist` se mantienen.

## Android

El código principal está en `android/src/main/java/com/example/nonnoapp/`.

```text
MainActivity.kt                  Entrada de la aplicación Compose
NonnoApplication.kt              Dependencias y sesión de la aplicación
app/navigation/                 Navegación y composición de módulos
core/
  database/                     Base compartida y migraciones Room
  maps/                         Contrato y proveedores de mapas
  network/                      Transporte REST, API, eventos y mensajería
  session/                      Persistencia cifrada de la sesión
  ui/                           Componentes y tema compartidos
features/
  auth/presentation/            Bienvenida, acceso y registro
  elder/
    audio/                      Grabación y reproducción
    data/                       Persistencia, API y sincronización
    domain/                     Modelos, contratos y validaciones
    integration/                Dependencias del módulo
    presentation/               Pantallas Compose y ViewModel
    reminders/                  Agenda y programación de recordatorios
  emergency/
    data/                       Persistencia y motor de alertas
    domain/                     Modelos, contratos y reglas
    presentation/               Pantallas Compose y ViewModel
    telephony/                  Adaptadores de llamadas y SMS
  volunteer/
    data/                       Implementaciones HTTP
    domain/                     Modelos y contrato del repositorio
    location/                   Ubicación del dispositivo
    presentation/               Pantallas Compose y ViewModel
```

Las entradas registradas con Android conservan sus paquetes originales: `EmergencyActivity`, `EmergencyWidgetProvider`, `SmsResultReceiver`, `RecordatorioReceiver`, `RecordatorioVozService` y `SincronizarSolicitudesWorker`. Sus nombres pueden estar guardados en widgets, alarmas, notificaciones o trabajos pendientes. La lógica que utilizan está organizada en `features`.

`src/debug` contiene únicamente la configuración necesaria para conectar con la API local. Las pruebas y los simuladores no forman parte del código principal.

## Backend

El código está en `backend/src/main/kotlin/pe/nonno/backend/`.

| Paquete | Responsabilidad |
|---|---|
| `Application.kt` | Arranque del servidor y conexión de dependencias. |
| `api` | Modelos de entrada, salida y errores. |
| `config` | Configuración del servidor y JWT. |
| `identity` | Cuentas, contraseñas, sesiones y autorización. |
| `requests` | Solicitudes, estados y persistencia. |
| `requests.api` | Rutas REST, adaptador del adulto mayor y eventos. |
| `volunteers` | Búsqueda, asignación, descartes y calificaciones. |
| `files` | Adaptador de archivos al esquema PostgreSQL compartido. |
| `notifications` | Registro de dispositivos y cola de entrega. |
| `geocoding` | Búsqueda de direcciones y caché del proveedor. |

`files-service/src/main` contiene el servicio compartido de archivos privados. Las migraciones aplicadas se mantienen sin cambios en `backend/src/main/resources/db/migration` y `sql`.

## Nombres y formato

- `Activity`, `Service`, `Receiver` y `Worker` identifican componentes Android reales.
- `Screen`, `Route`, `Dialog` y `ViewModel` describen la función de cada componente Compose.
- Los modelos y contratos pertenecen a `domain`; las implementaciones de almacenamiento y HTTP, a `data`.
- `VolunteerRoute` conecta el ViewModel, el ciclo de vida y las dependencias. `VolunteerScreen` recibe estado y acciones para dibujar la interfaz.
- Las pantallas del voluntario dependen de contratos, sin conversiones a repositorios HTTP. La navegación proporciona búsqueda de direcciones, audio y consulta de consentimiento.
- `RestClient` comparte autenticación, cabeceras JSON y cierre de respuestas entre cuentas, solicitudes del voluntario y búsqueda de direcciones. Retrofit conserva la transferencia de audio y la sincronización del adulto mayor.
- Los repositorios traducen los estados HTTP a errores del dominio. El ViewModel del voluntario decide cómo actualizar la pantalla sin conocer códigos HTTP.
- Las clases usan `UpperCamelCase`; funciones y propiedades, `lowerCamelCase`; paquetes, minúsculas.
- Kotlin utiliza cuatro espacios, líneas de hasta 100 caracteres y formato uniforme con ktfmt.
- Los comentarios explican únicamente una restricción o decisión que el código no hace evidente.

## Archivos locales y validación

Los respaldos están en `local/backups` y las credenciales del entorno de desarrollo en `local/development-accounts.json`; ambas rutas están excluidas de Git. `.env`, `.secrets` y `local.properties` mantienen su configuración local y tampoco se versionan.

Se ejecutaron 113 pruebas Android/JVM, 28 de backend/PostgreSQL, 13 del servicio de archivos y 30 instrumentadas. Tras validar la reorganización se retiraron los directorios de pruebas, sus dependencias, simuladores y resultados generados.

Las migraciones, los esquemas de Room y los valores históricos de las enumeraciones persistidas se conservan para poder abrir los datos existentes.
