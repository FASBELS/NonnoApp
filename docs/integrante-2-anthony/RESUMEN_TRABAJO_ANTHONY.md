# Resumen del trabajo de Anthony — Integrante 2

Actualizado el 29 de octubre de 2026. Este documento reúne la evolución, implementación, decisiones y pendientes del módulo del adulto mayor de NONNO. Describe lo implementado en el repositorio, no una integración de producción ya terminada.

## Responsabilidad y tecnologías

Anthony desarrolla la experiencia del adulto mayor: solicitudes de ayuda, audio y ubicación, agenda personal y recordatorios, almacenamiento y sincronización de solicitudes, y biblioteca de archivos privados para el backend. La implementación utiliza Kotlin, Jetpack Compose, MVVM, Coroutines/Flow, Room, Retrofit, WorkManager y servicios Android. El módulo de archivos utiliza Kotlin/JVM, Ktor, Exposed y un adaptador PostgreSQL. Se conserva la estructura Android existente, `applicationId` y SDK mínimo 24; `java.time` utiliza desugaring.

## Evolución y decisiones

1. Se dividió el proyecto entre cinco integrantes y se asignó a Anthony el integrante 2. El trabajo se diseñó para avanzar en paralelo mediante contratos y sustituciones de prueba, sin esperar a la implementación completa de los compañeros.
2. Se construyó una primera versión con pantalla de inicio basada en la referencia, categorías de ayuda, formulario, revisión, agenda de solicitudes, almacenamiento local y audio. Se documentaron validaciones y pruebas iniciales.
3. Se agregaron sincronización, ubicación, voz, integración con otros módulos y la biblioteca Ktor de archivos privados. La demostración y el transporte falso se limitaron al entorno debug y sus datos se mantuvieron separados.
4. Tras revisar las imágenes de referencia, se separó la agenda personal del listado de solicitudes. Se implementaron recordatorios propios con fecha, hora, alarma y lectura hablada. Las opciones visibles de pruebas, «Leer pantalla» y «Leer avisos» se retiraron del flujo habitual.
5. Se simplificó el formulario: grabar o escribir, y después enviar desde la misma pantalla. Se eliminó la pantalla de revisión y el campo de referencia manual. La casilla autoriza obtener ubicación; sin permiso o coordenadas válidas no se envía. Después de grabar se ocultan «Eliminar audio» y «Escribir solicitud», manteniendo escuchar y volver a grabar.
6. Se fijó el modo claro; se ajustaron tarjetas, márgenes, tamaños de controles, contraste y distribución. La casilla de ubicación se separó de su texto, y Enviar/Volver quedaron al pie. Se agregó una oreja accionable e instrucciones para escuchar el audio. Verde identifica guardar/enviar/finalizar y éxito; rojo cancelar/eliminar/descartar; azul navegación y acciones informativas. El color se acompaña de texto.
7. Para las pruebas manuales se pasó a VS Code y un Xiaomi Redmi 13 físico. Se resolvió el JDK incompleto seleccionado por la extensión de VS Code usando un JDK completo y la selección explícita de instalaciones de Gradle. Se habilitó instalación por USB en el teléfono; el usuario confirmó la instalación del APK y la visualización de cambios.

## Flujo actual de solicitudes

Desde inicio se elige Alimentos, Medicinas, Pago de servicios, Compañía u Otro. Se puede escribir antes de grabar, o grabar hasta 60 segundos. La grabación puede detenerse, cancelarse, reproducirse y volver a grabarse; una nota debe durar entre 1 y 60 segundos. En la tarjeta terminada, la oreja y el botón de reproducción ejecutan la misma acción.

El consentimiento de ubicación se marca en el formulario. Se solicita permiso del sistema y se obtiene ubicación mediante Fused Location; si falla, se informa y permite reintentar. Desmarcar la autorización retira las coordenadas del borrador. El validador exige categoría, texto suficiente o audio válido, autorización y coordenadas válidas en el flujo actual. El texto tiene límite de 1.000 caracteres. La solicitud nueva usa referencia vacía y coordenadas: el backend real debe aceptar este contrato. Los registros antiguos con referencia se conservan.

Al pulsar Enviar se guarda localmente y, cuando se configure el transporte real, se programa sincronización. El mensaje de guardado no debe interpretarse como recepción por un voluntario: la confirmación remota se muestra por separado. Desde Agenda → Solicitudes se consultan activas e historial, detalles, estados y acciones permitidas. Los estados terminales y confirmaciones evitan presentar una cancelación o finalización remota como realizada sin respuesta del servidor.

## Agenda personal y alarmas

Agenda abre dos accesos: «Mi agenda» para recordatorios y «Solicitudes» para pedidos de ayuda. Los recordatorios tienen título, fecha y hora, alta, edición y eliminación con confirmación. Se validan título, longitud máxima de 100 caracteres, hora existente y fecha futura. Eliminar cancela la alarma; editar la reprograma.

`AgendaDatabase` guarda los recordatorios localmente, separados de las solicitudes y aislados por usuario. `AlarmManager` programa eventos únicos; tras reinicio y cambios de hora o zona se recupera la programación. Una alarma vencida genera una notificación; con permiso de alarmas exactas se intenta leer título, fecha y hora en español mediante TTS y un servicio visible, con opción de detener o volver a escuchar. Sin permiso de alarmas exactas puede retrasarse y la lectura se inicia desde la notificación. Sin notificaciones no se garantiza el aviso. El dispositivo, volumen, motor TTS, modo silencio y restricciones del fabricante influyen en la experiencia. La primera versión no incluye repetición diaria.

La agenda y su sesión activa se excluyen de las copias automáticas configuradas. Al cambiar o cerrar sesión se cancelan alarmas del usuario anterior y se detiene su lectura. Fabio debe integrar el ciclo de sesión y apertura de agenda desde la notificación.

## Arquitectura y archivos principales

- `app/src/main/java/com/example/nonnoapp/feature/adultomayor/presentation/`: `AdultoMayorRoute`, pantallas, ViewModel y tema visual.
- `domain/`: modelos, estados, contrato del repositorio y validaciones.
- `audio/`: grabación y reproducción privadas; también permanecen adaptadores de TTS y dictado, aunque los controles generales de lectura/dictado no forman parte del flujo visible actual.
- `integration/`: composición `AdultoMayorRuntime`, obtención de ubicación y callbacks para módulos de compañeros.
- `data/`: Room, repositorio local y adaptador de sincronización. `NonnoDatabase` versión 2 incluye migración 1 → 2 sin borrado destructivo y conserva solicitudes y referencias de audio.
- `data/sync/`: motor de sincronización, almacenamiento y Worker. `data/remote/`: DTO y API Retrofit, gestión de errores y descarga de audio.
- `recordatorios/`: base de agenda, repositorio, programación, receptor y servicio de voz. Sus datos no son solicitudes ni dependen del backend de solicitudes.
- `app/src/debug/`: actividad y dependencias locales para ejecutar el flujo actual con el usuario de desarrollo José. La autenticación y navegación reales del equipo siguen pendientes; el launcher de release debe integrarse con ellas.
- `app/src/test/` y `app/src/androidTest/`: pruebas unitarias e instrumentadas. `app/schemas/` contiene esquemas Room exportados.
- `app/src/main/res/drawable/` y `values/`: iconos vectoriales, incluida la oreja y el micrófono, textos y tema. Las referencias originales están en `docs/referencias/integrante-2-anthony/`.

## Sincronización y datos

La solicitud se guarda primero en Room y mantiene un `operationId` estable. El Worker utiliza red disponible y reintentos con espera progresiva. Antes de crear consulta por operación para recuperar una respuesta perdida; el audio se carga primero usando una clave idempotente, y se conserva su identificador remoto. El motor procesa lotes, comprueba propietario y respuesta, distingue fallos temporales de sesión/validación y protege contra duplicados y estados antiguos. Los tokens no se colocan en los datos del Worker. Al cerrar sesión se cancela el trabajo; tras recuperar sesión el anfitrión debe reanudarlo.

Las rutas previstas y consumidas son `GET /v1/solicitudes/por-operacion/{operationId}`, `POST /v1/solicitudes`, `GET /v1/solicitudes/mias`, `PATCH /v1/solicitudes/{id}/estado`, `POST /v1/files/AUDIO`, `POST /v1/files/PHOTO` y `GET /v1/files/{id}`. Son contratos de integración propuestos: Andre debe implementarlos o acordar adaptaciones. La identidad del propietario debe derivarse del JWT; se requiere idempotencia por operación y validación de coordenadas con referencia vacía.

## Biblioteca de archivos privados

`:files-service` es una biblioteca Ktor para incorporar al servidor de Andre; no inicia un servidor independiente ni contiene credenciales reales. Incluye rutas autenticadas con JWT, `ExposedFileRepository`, migración SQL y almacenamiento privado. Admite fotos JPEG/PNG verificadas de hasta 4.096 píxeles por dimensión y audio MP4 con pista de sonido, duración de 1–60 segundos y sin pista de vídeo; límite 5 MiB. Usa UUID, hash, control de propietario y clave de idempotencia; repetir contenido produce el mismo recurso y reutilizar la clave con contenido distinto produce conflicto. La lectura de terceros requiere autorización explícita. La vinculación la hace el servicio anfitrión y la limpieza de archivos huérfanos requiere programación con antigüedad mínima de 24 horas.

La integración, dependencias y configuración están en `files-service/README.md`. La prueba H2 no sustituye PostgreSQL, TLS, almacenamiento persistente ni autorización real en el servidor.

## Integración con el equipo

| Integrante | Entrega necesaria para el trabajo de Anthony                                                                                                                                                                                           |
| ---------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Fabio      | Usuario autenticado, JWT persistente, navegación y `Application` que provea sincronización; inyectar `AdultoMayorRuntime.repository` y `recordatorios` en el ViewModel; reanudar/cerrar sesión y conectar la notificación a la agenda. |
| Juan       | Cambios de solicitudes mediante el flujo/callback acordado y pantalla de calificación; no duplicar WebSocket ni FCM.                                                                                                                   |
| Adrian     | Acceso al módulo de emergencia y coordinación de entidades/DAO y migraciones; no borrar configuración de emergencia al limpiar datos comunitarios.                                                                                     |
| Andre      | API real de solicitudes, JWT, PostgreSQL y backend Ktor; acordar DTO, estados, idempotencia, permisos y archivos privados.                                                                                                             |

Los callbacks de emergencia, calificación y cambios están preparados, pero dependen de los módulos reales. No se afirma conexión a voluntarios ni despliegue en producción.

## Comprobaciones y límites

El 27 de octubre se registró una ejecución histórica con 47 pruebas unitarias Android, 13 del servicio de archivos y 10 instrumentadas en Pixel 9, además de compilación correcta. Esas cifras corresponden al código de esa fecha, no certifican los cambios posteriores. El rediseño posterior se compiló y registró 54 pruebas unitarias antes de los últimos ajustes de ubicación y diseño; esos ajustes se compilaron posteriormente, pero no se acreditó una nueva ejecución instrumentada completa. El usuario instaló y abrió versiones debug en su Redmi 13 y aportó comentarios visuales; no se registró una validación completa de alarmas, TTS, accesibilidad o backend real.

Para probar: abrir categoría, grabar/escuchar o escribir, autorizar ubicación y enviar; verificar que queda pendiente si no existe backend. Abrir Mi agenda, crear/editar/eliminar un recordatorio y comprobar notificación y voz con permisos concedidos. Revisar fuente grande, TalkBack y modo oscuro del sistema. Para repetir las pruebas automáticas:

```powershell
.\gradlew.bat :app:testDebugUnitTest :files-service:test
.\gradlew.bat :app:connectedDebugAndroidTest
```

Las instrumentadas necesitan un teléfono o emulador disponible. `No connected devices` significa que no hubo dispositivo, y no identifica una prueba fallida. En el emulador se observaron problemas de arranque/System UI que impidieron algunas ejecuciones; no se cuentan como aprobadas. `BUILD SUCCESSFUL` en compilación no prueba por sí solo la interfaz o el audio.

Para actualizar la instalación debug desde PowerShell, con el celular conectado y desbloqueado:

```powershell
.\gradlew.bat :app:installDebug --max-workers=2 "-Porg.gradle.java.installations.paths=$env:JAVA_HOME" "-Porg.gradle.java.installations.auto-detect=false"
```

Si Xiaomi rechaza la instalación, revisar Depuración USB e «Instalar vía USB» en opciones de desarrollador y aceptar la confirmación del teléfono. El APK debug es para desarrollo. Las capturas de `evidencias/` son históricas y pueden no reflejar el último diseño; algunas pueden mostrar avisos del emulador.

## Merge de `origin/main` — 29 de octubre de 2026

Se combinaron las dependencias Android, los permisos y módulos `:backend` y `:files-service`; se preservó la navegación de bienvenida/autenticación del equipo como entrada principal y la actividad debug del adulto mayor como acceso independiente. Se conservaron el servicio de recordatorios, la seguridad de red debug y las configuraciones de Room. Se corrigieron definiciones duplicadas de OkHttp y Exposed en el catálogo. La actividad de Anthony no está todavía integrada en la navegación de la cuenta real.

Al inspeccionar el código incorporado se detectó que el backend expone `/v1/requests` y operaciones PUT de cancelación/finalización, mientras que el cliente de Anthony consume `/v1/solicitudes` y PATCH. El backend usa un objeto `location`, identifica al actor mediante JWT y tiene un modelo de descripción; hay que acordar también el manejo de audio y la recuperación idempotente antes de activar sincronización real. Cambiar solo las rutas no resuelve estas diferencias.

Reparto para la siguiente integración: Anthony adapta su cliente, mapeo y flujo local al contrato acordado; Andre define e implementa con él el contrato de solicitudes, audio, idempotencia y autorización; Fabio integra sesión, usuario y navegación; Juan conecta los eventos y calificación; Adrian coordina emergencia y persistencia compartida. La biblioteca `:files-service` se conserva separada: su incorporación real al backend debe acordarse y probarse, no se asume que ya esté montada.
