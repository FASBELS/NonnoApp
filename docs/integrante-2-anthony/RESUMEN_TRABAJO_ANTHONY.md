# Resumen de Anthony e integración del equipo

Actualizado: 29 de octubre de 2026.

Este documento describe el módulo de Anthony (Integrante 2), su estado en el repositorio y las tareas que cada compañero debe realizar para conectarlo. La implementación local está avanzada, pero la aplicación todavía no ofrece un flujo de extremo a extremo con autenticación real, API integrada y voluntarios conectados.

## Responsabilidad de Anthony

Anthony es responsable de la experiencia del adulto mayor: creación y consulta de solicitudes, grabación y reproducción de audio, ubicación con consentimiento, persistencia local, sincronización con el servidor, agenda personal y recordatorios por alarma/voz. También preparó `:files-service`, una biblioteca Ktor para archivos privados que Andre debe incorporar al servidor.

Tecnologías principales: Kotlin, Jetpack Compose, MVVM, Coroutines/Flow, Room, Retrofit, WorkManager, AlarmManager, TextToSpeech y Ktor. Se mantienen los paquetes existentes del proyecto, `applicationId` y SDK mínimo 24.

## Lo implementado

- Pantalla inicial del adulto mayor con categorías de ayuda, accesos a Agenda y textos/controles amplios.
- Formulario para grabar o escribir una solicitud. Permite reproducir y volver a grabar; valida categoría, contenido, duración del audio, consentimiento y ubicación. La ubicación se obtiene del dispositivo tras conceder permiso. Ya no se pide punto de referencia manual.
- Persistencia de solicitudes en Room; almacenamiento privado de los audios locales y validación de sus metadatos.
- Pantallas para solicitudes guardadas, activas, historial y detalle. Se diferencia el guardado local de la confirmación del servidor.
- Agenda personal separada del listado de solicitudes. Permite crear, editar y eliminar recordatorios locales con fecha, hora, alarmas y lectura por voz; contempla permisos de notificación/alarmas y recuperación después del reinicio.
- Motor de sincronización idempotente con WorkManager, reintentos y clasificación de errores. El contrato está preparado, pero el transporte y API definitivos deben alinearse con Andre.
- `:files-service` contiene rutas autenticadas, almacenamiento privado, límites de tamaño/tipo y adaptador de persistencia. Es una biblioteca y no está montada aún en el backend.
- Tema claro accesible, categorías con sus colores originales y detalles gráficos de las referencias (ondas celestes, sol, hojas y nubes) en el fondo de las pantallas del adulto mayor. Se corrigió el margen duplicado de navegación inferior y se mejoró el contraste del avatar.
- La validación del formulario aparece junto al campo correspondiente; se quitó el aviso duplicado que aparecía encima de «Enviar solicitud».
- Se conserva una entrada de demostración solo en `src/debug`; usa datos locales y no equivale a cuenta real ni comunicación con voluntarios.

## Estructura principal

| Ruta | Contenido / responsabilidad |
|---|---|
| `app/src/main/java/com/example/nonnoapp/feature/adultomayor/presentation/` | `AdultoMayorRoute`, pantallas Compose, tema y `AdultoMayorBackdrop` |
| `.../domain/` | Solicitud, estados, interfaces de repositorio y validación |
| `.../data/` | Room, repositorio local y adaptación de persistencia |
| `.../data/remote/` | API Retrofit y DTO Android |
| `.../data/sync/` | WorkManager, sincronizador, contratos y almacenamiento de estado |
| `.../audio/` | Grabación, reproducción y voz asistente |
| `.../recordatorios/` | Modelo, repositorio, alarmas, receptor y servicio TTS |
| `.../integration/AdultoMayorRuntime.kt` | Composición del repositorio, sincronizador, agenda y dependencias provistas por el anfitrión |
| `files-service/` | Biblioteca Ktor de archivos privados, migración y guía de montaje |
| `app/src/debug/` | Entrada y dependencias de demostración local, excluidas de release |

## Estado de integración

El merge de `origin/main` permite compilar módulos del equipo, pero todavía hay diferencias de contrato y puntos de entrada que deben resolverse antes de una integración funcional:

- El cliente Android de Anthony consume rutas `/v1/solicitudes`; el backend de Andre implementa `/v1/requests`.
- El cliente prevé consulta por `operationId` e idempotencia; el backend necesita acordar e implementar ese contrato de recuperación.
- El backend usa `location`, JWT y operaciones `PUT` para estados; el cliente actual modela coordenadas y tiene operación de estado `PATCH`. Alinear DTO, fecha, categorías, errores y transiciones de estado, además del verbo HTTP.
- El contrato del backend no contempla todavía la carga y lectura de la nota de voz de Anthony. Hay que incorporar `:files-service` y acordar cómo se relaciona el archivo con una solicitud.
- La autenticación de la app sigue provisional; falta que Fabio provea sesión real y punto de entrada autenticado al adulto mayor.
- Calificación, eventos en vivo y emergencia pertenecen a los módulos de Juan y Adrian y deben conectarse por interfaces acordadas, evitando dependencias circulares o duplicadas.

Las rutas Retrofit actuales son una propuesta de integración, no evidencia de API ya conectada. La confirmación local de una solicitud no significa que un voluntario la haya recibido. La actividad de demostración usa almacenamiento local.

## Tabla de trabajo para integrar los módulos

Cada integrante integra y valida su área. Anthony no debe absorber la integración completa del equipo. Las tareas compartidas se hacen mediante el contrato y revisión conjunta indicada.

| Integrante | Debe entregar / integrar | Trabajo conjunto y orden | Criterio verificable |
|---|---|---|---|
| **1 — Fabio** | Proveedor de sesión autenticada (usuario, rol, JWT vigente y cierre de sesión), URL/configuración del backend y composición de dependencias; integrar el destino del adulto mayor en la navegación autenticada. Inyectar `AdultoMayorRuntime`/repositorio y agenda con propietario por usuario. | Con Anthony: definir la interfaz de sesión, el alcance de `AdultoMayorRuntime` y ciclo de vida del ViewModel. Con Andre: confirmar claims/expiración y tratamiento `401`. | Tras iniciar sesión como adulto mayor, abre la pantalla real; solicitudes y agenda pertenecen a esa cuenta; salir cierra trabajos y agenda del usuario. La entrada debug sigue siendo solo de desarrollo. |
| **2 — Anthony** | Mantener solicitudes locales, validaciones, audio, agenda/recordatorios y sincronización Android. Adaptar `SolicitudesApi`, DTO y mapeos al contrato final acordado. Conectar callbacks del módulo de Juan y emergencia de Adrian cuando publiquen sus interfaces. Entregar pruebas/documentación de su módulo. | Con Andre: cerrar rutas, campos, estados, idempotencia y archivos antes de activar sync real. Con Fabio: sesión, propietario, navegación y cierre. Con Juan: formato de cambios/calificación. Con Adrian: no compartir tablas/DAO sin migración coordinada. | Solicitud de texto o audio se guarda localmente; con sesión y red se envía una sola vez, se reconcilia tras reintento y muestra estados remotos reales. Recordatorios permanecen locales al usuario. |
| **3 — Juan** | Integrar el flujo de calificación del adulto mayor para solicitudes finalizadas y consumo de cambios de solicitud/notificaciones que exponga su módulo; definir eventos de Android sin duplicar el cliente de sincronización de Anthony. | Con Anthony: acordar interfaz/callback para cambios y calificar con identificador de solicitud/voluntario. Con Andre: conectar su endpoint `/v1/requests/{id}/rating`, eventos WebSocket y push según contrato. | Solo se puede calificar una solicitud propia finalizada; el cambio remoto actualiza las pantallas y se recupera por REST tras reconexión. |
| **4 — Adrian** | Integrar emergencia SMS y contactos como flujo local independiente; ofrecer el punto de navegación compartido desde la app autenticada, respetando que la emergencia pueda operar sin sesión o internet una vez configurada. | Con Fabio: añadir entrada en navegación y tratamiento de rol/permisos. Con Anthony: coordinar solo esquemas/migraciones de Room que realmente deban coexistir; no acoplar recordatorios a emergencia. | Desde la app se puede configurar y ejecutar el flujo de emergencia en teléfono real, sin afectar solicitudes o agenda al cerrar sesión. |
| **5 — Andre** | Definir e implementar contrato REST final de solicitudes en backend, autorización JWT, persistencia PostgreSQL, transición de estados, idempotencia por operación y manejo de ubicación. Integrar biblioteca `:files-service` o acordar solución equivalente para audio/fotos. | Con Anthony: revisar conjuntamente DTO, errores, paginación, upload/descarga y recuperación de una respuesta perdida. Con Juan: aceptación, calificación, eventos y autorización por rol. Con Fabio: claims y sesión. | Pruebas de API demuestran creación idempotente, aislamiento por propietario, estados autorizados y carga/descarga de audio privado. Android puede operar contra el backend sin adaptadores falsos. |

### Secuencia de integración recomendada

1. **Contrato conjunto:** Anthony y Andre publican ejemplos de solicitudes/respuestas, estados, errores, ubicación, audio, JWT y clave `operationId`. Fabio confirma cómo se obtiene y renueva el token.
2. **Conexión de sesión:** Fabio inyecta usuario/sesión y configura el `AdultoMayorRuntime`; se prueba primero lectura autenticada y una solicitud simple.
3. **API y persistencia:** Andre completa endpoints/migraciones; Anthony adapta DTO y repositorios y prueba guardar local, sincronizar, reintentar y reconciliar sin duplicar.
4. **Archivos:** Andre monta `:files-service` con PostgreSQL/almacenamiento persistente; Anthony valida carga, referencia de audio y lectura autorizada de extremo a extremo.
5. **Módulos laterales:** Juan integra cambios/calificación y Adrian enlaza la emergencia con la navegación; cada uno conserva propiedad y pruebas de su módulo.
6. **Integración de equipo:** ejecutar compilación, pruebas unitarias y pruebas Android con backend disponible; probar además sesión vencida, sin red, permisos denegados, texto grande y un dispositivo físico.

Cada compañero debe trabajar en una rama, mantener sus cambios dentro de su responsabilidad, abrir un PR pequeño y documentar cómo probar su módulo. Los contratos compartidos se acuerdan antes de modificar simultáneamente DTO, navegación o migraciones.

## Pruebas y límites conocidos

Las compilaciones Kotlin recientes finalizaron correctamente, incluida la decoración de fondo y ajustes visuales actuales. El usuario instala y revisa el APK en un Xiaomi Redmi 13; la comprobación visual final de cada último cambio es manual. No se afirma que la API esté desplegada o conectada ni que recordatorios, TTS, accesibilidad y permisos hayan sido verificados exhaustivamente en todos los teléfonos.

Las pruebas instrumentadas necesitan un emulador o dispositivo conectado. `No connected devices` significa que Gradle no encontró dispositivo y no identifica un test fallido. La compilación correcta tampoco demuestra por sí sola la integración con el backend.

Para compilar e instalar desde PowerShell, con JDK 21 configurado y el teléfono conectado/desbloqueado:

```powershell
.\gradlew.bat :app:installDebug --max-workers=2 "-Porg.gradle.java.installations.paths=$env:JAVA_HOME" "-Porg.gradle.java.installations.auto-detect=false"
```

Las rutas de SDK/JDK son locales y no deben guardarse como configuración personal en Git. La demostración debug no representa un flujo productivo.
