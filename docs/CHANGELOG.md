# Historial de cambios

## 2026-10-25 — Integración local de autenticación y voluntariado

- Se combinaron las dependencias de navegación, MapLibre y búsqueda sin retirar las de ninguno de los bloques.
- Se conservó la bienvenida como inicio y se añadió un acceso explícito a la demostración del voluntario, con su menú provisional, proveedor de mapas y navegación de regreso. Este acceso no inicia sesión.
- Se conservaron las entradas de Fabio y del integrante 3 en este historial.
- La autenticación real y la integración por roles siguen pendientes.

## 2026-10-25 — Pantallas de autenticación Android — Fabio

### Implementado

- Pantalla de bienvenida con logo NONNO.
- Pantalla de inicio de sesión con validación de correo y contraseña.
- Pantalla de registro con selección de adulto mayor o voluntario.
- Validaciones de nombre, correo, teléfono, contraseña, confirmación y consentimiento.
- Tarjetas ilustradas para seleccionar el rol.
- Navegación entre bienvenida, inicio de sesión y registro.
- Componentes compartidos de fondo decorativo, logo e iconos.
- Colores y tipografía comunes para las pantallas de autenticación.
- Incorporación de Navigation Compose al catálogo de dependencias.

### Reorganización

- Se trasladaron Color.kt, Theme.kt y Type.kt desde ui/theme a core/ui/theme.
- Se actualizaron los paquetes y las referencias del tema.

### Verificación

- Compilación Kotlin de Android completada correctamente.
- Comprobación manual de las pantallas y los avisos temporales en el emulador.

### Pendiente

- Conectar registro e inicio de sesión con la API.
- Implementar autenticación y creación de cuentas reales.
- Completar el contenido de privacidad y su integración con consentimientos.

## 2026-10-25 — Primer avance del integrante 3

### Backend: búsqueda, descartes y calificaciones

- Se implementó búsqueda cercana por radio y categoría, con paginación y consentimiento de ubicación. Las posiciones aproximadas protegen la descripción, identidad y coordenadas exactas antes de aceptar una solicitud.
- Se añadieron descartes personales idempotentes, sin cancelar solicitudes ni afectar a otros voluntarios, y calificaciones de servicios finalizados: solo puede calificar el adulto mayor propietario, una vez, con puntuación de 1 a 5 y comentario opcional.
- Se reutilizó el esquema existente sin modificar migraciones aplicadas. Se conservaron autenticación JWT, detalle privado y aceptación atómica del backend de solicitudes.

### Android: módulo del voluntario y navegación

- Se añadieron repositorio, ViewModel y flujos de búsqueda, filtros, lista, detalle, aceptación, descarte y tareas asignadas, con estados de carga, error y lista vacía y manejo de conflictos al aceptar.
- El módulo utiliza solicitudes ficticias identificadas como demostración. El cliente REST HTTPS queda preparado para recibir una sesión real; mapa, GPS y búsqueda de direcciones utilizan servicios reales.
- El inicio muestra un menú principal provisional con el botón «Probar módulo del voluntario» y regreso al menú. El mapa queda dentro del módulo para su posterior integración en la navegación definitiva.

### Mapas, ubicación y direcciones

- Se integró MapLibre Native con OpenStreetMap, atribución visible y enlazada, identificación propia y caché HTTP, sin claves de Google Maps ni configuración de facturación.
- Se añadió ubicación actual puntual con permisos precisos o aproximados y manejo de permisos denegados o posición no disponible, sin seguimiento en segundo plano. Los marcadores conservan posiciones aproximadas hasta la aceptación autorizada.
- Se sustituyeron los campos de coordenadas por un selector de pantalla completa con pin central: permite mover el mapa, usar la ubicación actual, confirmar o cancelar sin cambiar la zona anterior.
- El buscador Nominatim funciona por botón y presenta una lista de resultados. Elegir una dirección centra el mapa y permite ajustar el pin antes de confirmar, sin autocompletado ni consultas al mover el mapa.
- Se creó un gateway común con consultas espaciadas, caché persistente, identificación, proveedor configurable y manejo de fallos. La ruta principal exige autenticación; el servidor de prueba escucha únicamente en localhost.
- Se separó MapLibre mediante contratos neutrales de cámara, puntos, marcadores y eventos e inyección desde MainActivity. Un futuro proveedor Google Maps podrá añadirse conservando las pantallas y el selector.

### Diseño y comportamiento de las pantallas

- Se adaptó la estética a las capturas Canva: blanco y celeste, títulos azul marino, botones azules y detalles pastel. Se añadieron cabecera ilustrada, ondas, sol, hojas y emblema, conservando NONNO y fijando el estilo claro. Se retiró la franja decorativa sobre la navegación inferior.
- El mapa incorpora un panel deslizable de solicitudes que sube casi hasta el borde superior y oculta la cabecera. Al bajarlo reaparecen cabecera y mapa; la navegación inferior y la atribución permanecen visibles.
- Lista y Mis tareas utilizan una pantalla independiente con desplazamiento normal, detalle propio y regreso explícito al mapa. Atrás respeta los niveles y el mapa vuelve con el panel bajo.
- Se separaron estilos, ilustraciones, lista, contenido del mapa y menú provisional en archivos propios para facilitar cambios de diseño e integración.

### Ejecución local, verificación y documentación

- Se configuraron SDK Android y JDK 21 completo, evitando el JRE de VS Code sin las herramientas necesarias. Se compiló e instaló la APK de depuración en el celular mediante ADB.
- Se añadió probar-buscador.cmd para instalar la app, configurar la conexión USB y arrancar el gateway local. HTTP se permite únicamente en localhost para debug; este modo requiere PC, USB e internet.
- La verificación final Android completó compilación, siete pruebas unitarias y Lint. El backend inicial pasó 19 pruebas con PostgreSQL temporal; tras añadir el buscador pasaron 21 pruebas y se omitieron cuatro de integración por no disponer de PostgreSQL en esa ejecución. Se comprobó una consulta real de direcciones en Arequipa.
- Se actualizaron README, guías del backend, plan compartido, docs/INTEGRANTE_3.md y docs/MAPAS.md con contratos, privacidad, instrucciones de prueba y cambio futuro del proveedor. Docker conserva la caché del buscador.

### Pendientes de integración

- Conectar sesión, roles y navegación definitiva del integrante 1 y archivos/audio del integrante 2. La demostración aún no representa un flujo completo con usuarios reales.
- Añadir el formulario Android de calificación, integrar el selector en el formulario del adulto mayor y conectar FCM, WebSocket Android y recordatorios según los responsables del equipo.
- Publicar backend y gateway con HTTPS para utilizarlos sin PC ni USB y completar la validación manual de interfaz, gestos, GPS y permisos en dispositivos. Se mantiene MapLibre; Google Maps queda como alternativa futura.

## 2026-10-24 — Limpieza de la plantilla Android

- La pantalla inicial muestra el nombre del proyecto desde `strings.xml`; se retiró el saludo genérico de Android.
- Se eliminaron dos pruebas de ejemplo que no verificaban comportamiento de NONNO y comentarios de plantilla sin uso en el tema Compose.
- Se revisaron los archivos Kotlin actuales de `app/` y `backend/` en busca de código sin uso, marcadores pendientes y validaciones ausentes. La aplicación Android continúa siendo una base de Compose; sus funcionalidades planificadas aún deben implementarse.
- La compilación Android no pudo comprobarse en este equipo porque no hay SDK Android configurado; la revisión de estos cambios fue estática.

## 2026-10-24 — Esquema comunitario completo y migración Docker

- Se revisaron los dos entregables PDF referenciados por el plan. `V4` añade usuarios, perfiles por rol, consentimiento y sesiones, y enlaza las solicitudes existentes mediante claves foráneas sin borrar sus datos. Las cuentas heredadas quedan `MIGRATED` y sin credenciales de inicio de sesión.
- `V5` prepara archivos privados del VPS, fotos de perfil y notas de voz con límites de tamaño y formato. Las relaciones compuestas impiden asociar archivos de otra persona o de otro tipo. La base admite descripción vacía para un futuro flujo solo con audio; la API textual actual continúa validando texto.
- `V6` añade ubicación temporal e intereses del voluntario, descartes personales, la vista de ubicación aproximada `request_discovery`, calificaciones limitadas a servicios finalizados y reportes de incidentes. `V7` añade dispositivos FCM, trabajos de notificación deduplicables e intentos de entrega.
- PostgreSQL contiene 18 tablas de aplicación y una vista. Los contactos, grupos, configuración, activaciones y resultados de SMS siguen siendo datos locales Android, conforme al requisito de operar sin internet. El esquema completo, relaciones y límites de integración están en `backend/SCHEMA.md`.
- Las siete migraciones se copiaron a `sql/`. Los Compose de desarrollo y despliegue mantienen PostgreSQL y Ktor en contenedores; `migrate` aplica automáticamente los SQL montados antes de iniciar la API, incluso con un volumen existente. Ktor vuelve a validar Flyway al arrancar.
- Se actualizaron los tokens locales de prueba para crear cuentas y perfiles compatibles con las nuevas claves foráneas. Las 15 pruebas del backend pasan con PostgreSQL de prueba y comprueban migraciones, roles, propiedad de archivos, calificaciones, notificaciones y sincronía entre los SQL de Flyway y Docker.
- Se probó Docker sobre el volumen existente y sobre una base vacía: en ambos casos `migrate` terminó antes que Ktor; la base nueva recibió siete migraciones y 18 tablas. También se verificó por HTTP una creación (`201`), su reintento (`200`) y cancelación. Las rutas de identidad, archivos, búsqueda, calificaciones y FCM todavía requieren sus servicios de aplicación.

## 2026-10-24 — Copia del esquema SQL

- Se añadió `sql/` en la raíz con copias idénticas de `V1__requests.sql`, `V2__request_events.sql` y `V3__request_text_constraints.sql` para consulta y resguardo.
- La guía `sql/README.md` identifica las migraciones de `backend/src/main/resources/db/migration/` como fuente de verdad. Esta copia solo contiene el esquema; los respaldos de datos se hacen con `backend/deploy/backup.sh`.
- No cambió la estructura de PostgreSQL ni se añadió una migración nueva.

## 2026-10-24 — Base del backend de solicitudes (integrante 5)

### Organización y arranque

- Se añadió `backend/` como módulo Kotlin/JVM independiente del APK Android y se registró en `settings.gradle.kts`. Las versiones de sus dependencias se incorporaron al catálogo Gradle compartido.
- Se configuró Ktor con rutas, servicio de dominio y repositorio PostgreSQL. Hikari administra las conexiones y Flyway valida y aplica migraciones antes de que el servidor reciba solicitudes.
- `GET /health/live` indica que el proceso responde; `GET /health/ready` comprueba PostgreSQL. El host local predeterminado es `127.0.0.1` y los secretos se reciben por variables de entorno.

### Esquema PostgreSQL

- `V1__requests.sql` creó `requests` con UUID de solicitud, dueño y operación, categoría, descripción, coordenadas, estado, voluntario opcional y fechas con zona horaria. La restricción única `(owner_id, operation_id)` sostiene los reintentos idempotentes; otras restricciones verifican estados, asignación y coordenadas. Los índices atienden listados propios y solicitudes pendientes.
- `V2__request_events.sql` añadió `request_events`, ligado por clave foránea a `requests`, con secuencia creciente, UUID de evento, estado y fecha. Se añadieron índices para historial por solicitud y tareas asignadas al voluntario.
- `V3__request_text_constraints.sql` convirtió campos de texto de longitud fija a `TEXT` con verificaciones explícitas de formato y tamaño. Se conservaron las migraciones ya aplicadas, sin reescribir `V1`.
- No existen todavía tablas de usuarios, archivos, ubicación de búsqueda o calificaciones: sus responsables deben definirlas. Los UUID de participantes aún no pueden tener claves foráneas hacia usuarios.

### API y reglas de negocio

- `POST /v1/requests` crea solicitudes de adultos mayores. Un reintento con el mismo identificador de operación y contenido devuelve la misma solicitud (`200`); la reutilización con otro contenido devuelve `409`.
- `GET /v1/requests` pagina solicitudes propias o asignadas; `GET /v1/requests/{id}` protege descripción y ubicación exacta frente a terceros. Los cambios de estado están disponibles en `PUT /accept`, `/cancel` y `/finish` sobre cada solicitud.
- El servicio valida rol, categoría, descripción, coordenadas, paginación y transiciones. La aceptación usa una actualización condicional en PostgreSQL: dos voluntarios concurrentes no pueden quedarse con la misma solicitud.
- La API exige JWT HS256 con emisor, audiencia, expiración, `sub` UUID y rol. El generador `devToken` está en las fuentes de prueba y sirve solo para ejecución local; la identidad definitiva depende del integrante 1.
- Los errores conocidos tienen códigos y estados HTTP estables. La API no acepta que el cliente indique dueño o voluntario en el JSON de creación.

### Eventos y despliegue

- Cada cambio inserta un evento en la misma transacción que actualiza la solicitud. El WebSocket autenticado `/v1/requests/events?after=<sequence>` lee eventos confirmados y permite reanudar la lectura. Se aplican reglas de visibilidad por participante; los bloqueos de transacción ordenan los eventos que comparte un usuario. Un cursor inválido cierra la conexión. El estado final se consulta por REST.
- `backend/deploy/` prepara el contenedor JVM, PostgreSQL persistente, Nginx con TLS, variables de entorno, salud y scripts de respaldo/restauración. No se ha desplegado en un VPS porque aún faltan servidor, dominio, certificado y contrato JWT final.

### Verificación y límites

- Las pruebas JUnit 5 cubren configuración, salud, validaciones, autorización, privacidad, reintentos, estados, concurrencia, migraciones, eventos y WebSocket con PostgreSQL de prueba. Las pruebas de integración crean y eliminan un esquema temporal.
- Se compiló y ejecutó el backend localmente. Se comprobó una creación real, su reintento sin duplicado y una cancelación; la salud respondió `200`. Se validó la configuración Compose y la sintaxis de los scripts, y se ensayó una restauración local en otra base. La medición de 30 lecturas secuenciales locales dio percentil 95 de 106 ms; no representa una prueba de carga ni acredita el objetivo del VPS.
- La app Android sigue siendo la plantilla inicial de Compose. No se ha verificado su compilación en este entorno porque falta el SDK Android. Las interfaces, el SMS, las notas de voz, la búsqueda, las calificaciones y FCM requieren los bloques de los integrantes correspondientes.

### Documentación

- Se creó el README de la raíz para explicar estructura, arranque, pruebas y estado real del proyecto. Los detalles de API y base permanecen en `backend/README.md` y `backend/SCHEMA.md`.
- `docs/` conserva el plan del equipo y este historial. Se retiró el contrato Markdown anterior de `docs/` y su contenido vigente quedó resumido en la guía del backend. Se eliminó el duplicado del plan que estaba en la raíz.
