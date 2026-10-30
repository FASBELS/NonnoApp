# Resumen de trabajo de Anthony e integración del equipo

Actualizado: 29 de octubre de 2026.

Este documento registra el estado local de la rama `ramaAn`, el trabajo del Integrante 2 (Anthony), la integración del módulo de emergencia de Adrian y las tareas que faltan para unir los cinco módulos. El merge permite compilar y probar módulos en la misma aplicación; no significa que ya haya una experiencia de extremo a extremo con cuentas, solicitudes remotas, voluntarios, eventos y emergencia conectados.

## Responsabilidad de Anthony

Anthony (Integrante 2) desarrolla la experiencia del adulto mayor: solicitudes de ayuda con texto o audio, ubicación con consentimiento, almacenamiento local y sincronización, consulta de solicitudes y agenda personal con recordatorios. También preparó `:files-service`, biblioteca Ktor para almacenar archivos privados que Andre debe montar o adaptar en el backend.

Tecnologías: Kotlin, Jetpack Compose, MVVM, Coroutines/Flow, Room, Retrofit, WorkManager, AlarmManager, TextToSpeech, Android Audio APIs y Ktor. Se conservan los paquetes y configuración Android existentes, `applicationId` y SDK mínimo 24.

## Trabajo implementado por Anthony

- Inicio del adulto mayor con categorías de apoyo, navegación a Agenda y controles grandes.
- Solicitud por grabación o escritura. La grabación permite escuchar y volver a grabar. Hay validaciones de contenido/duración, categoría, consentimiento y coordenadas. La app obtiene ubicación tras el consentimiento y el permiso del sistema; no pide punto de referencia manual.
- Persistencia local Room de solicitudes y archivos de audio privados. Solicitudes guardadas, activas, historial, detalle y estados distinguen guardado local de confirmación del servidor.
- Sincronizador preparado con identificador de operación, reintentos y WorkManager. La conexión al contrato final de Andre está pendiente.
- Agenda independiente de solicitudes: recordatorios locales con título, fecha, hora, alta, edición, eliminación confirmada, alarmas y lectura por voz. Incluye gestión de permisos y restauración de alarmas.
- Tema claro de alto contraste, controles accesibles, categorías con sus colores, fondo ilustrado con ondas celestes/sol/hojas/nubes. Se corrigió el margen inferior duplicado, se dio contraste al avatar y se quitó el aviso duplicado sobre «Enviar solicitud».
- `:files-service` ofrece biblioteca Ktor para archivos privados con autorización, límites y almacenamiento. Aún debe integrarse al servidor real.
- La actividad debug del adulto mayor usa datos locales; no constituye autenticación ni comunicación real con voluntarios.

## Estructura del módulo de Anthony

| Ruta | Función |
|---|---|
| `app/src/main/java/com/example/nonnoapp/feature/adultomayor/presentation/` | Rutas/pantallas Compose, tema y fondo decorativo |
| `.../domain/` | Solicitud, estados, contratos de repositorio y validadores |
| `.../data/` | Room, repositorio local y adaptación de persistencia |
| `.../data/remote/` | Cliente Retrofit y DTO Android |
| `.../data/sync/` | Contratos, motor de sincronización, estado y WorkManager |
| `.../audio/` | Grabación y reproducción de audio, voz/dictado |
| `.../recordatorios/` | Agenda local, programación de alarmas, receptor y servicio TTS |
| `.../integration/AdultoMayorRuntime.kt` | Composición de repositorio/sincronizador/agenda con dependencias del anfitrión |
| `files-service/` | Biblioteca Ktor de archivos privados, persistencia y guía de montaje |
| `app/src/debug/` | Acceso y fixtures de demostración, excluidos de release |

## Merge de Adrian y corrección probada en el teléfono

El commit local `0298db4` combina `origin/main` con `ramaAn`. Se incorporaron las pantallas, ViewModel, persistencia Room, motor SMS, permisos, widget, pruebas y documentación del módulo de emergencia de Adrian. Se resolvieron conflictos de Gradle, el manifiesto, menú provisional, navegación y catálogo de versiones; se conservaron la entrada de demostración de Anthony y la entrada de emergencia.

Durante la prueba en el Xiaomi Redmi 13, el módulo de emergencia mostraba «Permiso SMS concedido» pero también «Este dispositivo no ofrece telefonía SMS» y rechazaba SOS. La ROM no reporta `FEATURE_TELEPHONY_MESSAGING`, y el proveedor de líneas terminaba ahí, antes de consultar la SIM. Anthony cambió en `emergency/telephony/AndroidSimLineProvider.kt` la comprobación a `FEATURE_TELEPHONY`, característica general que el teléfono sí reporta; el flujo posterior de `SubscriptionManager`, `SmsManager`, selección de línea, permisos y envío se mantuvo. Tras compilar y pasar las pruebas unitarias, Anthony instaló/probó el cambio en el teléfono y confirmó que SOS funciona.

El cambio de compatibilidad SMS está actualmente **sin commit**, encima del merge local. La documentación también refleja que solo el usuario confirmó la prueba física de este caso; no certifica todos los modelos/SIM ni escenarios de emergencia. El merge y la corrección no se han subido a GitHub después de la última publicación de `ramaAn`.

## Integración pendiente y responsabilidad por integrante

La siguiente tabla divide el trabajo para que cada integrante cierre su módulo y las conexiones compartidas se hagan entre sus dueños. Nadie debe asumir la integración completa del equipo por sí solo.

| Integrante | Su trabajo para cerrar/integrar | Coordinación necesaria | Criterio de aceptación |
|---|---|---|---|
| **1 — Fabio** | Conectar login/registro con una sesión real y JWT; configurar URL/cliente HTTP compartido; abrir la navegación de adulto mayor, voluntario y emergencia según rol; proveer contenedor/dependencias y aislar ViewModels/datos por usuario. Gestionar cierre de sesión y renovación/vencimiento del token. | Con Anthony: contrato del proveedor de sesión y creación/cierre de `AdultoMayorRuntime`. Con Juan/Adrian: puntos de entrada desde navegación autenticada. Con Andre: claims y respuestas de autorización. | Cada rol entra a su módulo con usuario real. Cerrar sesión retira datos privados/trabajos y no rompe la emergencia local que debe funcionar sin sesión. |
| **2 — Anthony** | Mantener solicitudes, audio/ubicación, Room, agenda y sincronización Android. Adaptar `SolicitudesApi`/DTO/mapeos al contrato final de Andre. Conectar callbacks de cambios/calificación de Juan. Mantener el ajuste de detección SMS probado y coordinar solo las dependencias/migraciones compartidas. | Con Andre: definir antes de adaptar, rutas/campos/estados/idempotencia/archivos. Con Fabio: sesión, propietario, navegación y ciclo de vida. Con Juan: interfaz de cambios y calificación. Con Adrian: evitar colisiones en esquema Room/manifiesto. | Texto o audio guarda localmente y se sincroniza una sola vez con el backend; reintentos recuperan el resultado, se muestran estados reales y la agenda local pertenece al usuario. Emergencia y recordatorios no comparten indebidamente estado. |
| **3 — Juan** | Completar el flujo Android de voluntario, calificación del adulto mayor para solicitudes finalizadas, notificaciones/eventos y reconexión con consulta REST. El módulo de voluntario ya está en el proyecto; falta validar su uso con sesión real y conectar cambios con Anthony. | Con Anthony: callback/Flow para cambios y contrato de calificación. Con Fabio: navegación/sesión. Con Andre: endpoints de calificación, búsquedas, asignación, WebSocket/FCM y autorización. | Un voluntario autenticado ve/acepta solicitudes disponibles; los cambios se reflejan en adulto mayor; solo el propietario califica una tarea finalizada; REST recupera cambios tras reconexión. |
| **4 — Adrian** | El módulo base de emergencia ya se incorporó desde `main`. Completar con Fabio su acceso desde la navegación final y comprobar el widget/flujo con la configuración de producción. Mantener SMS/contactos/configuración local independiente de sesión/red. Revisar con Anthony la convivencia de Room/manifiesto y conservar el arreglo de detección compatible con el Redmi. | Con Fabio: punto de entrada y permisos en navegación. Con Anthony: migraciones/esquemas, permisos y pruebas conjuntas; Adrian conserva la propiedad del código de emergencia. | Contactos/configuración sobreviven reinicio; SOS, resultados por destinatario y widget se verifican en un teléfono con SIM real; cerrar sesión o usar otras pantallas no altera la emergencia. |
| **5 — Andre** | Implementar y documentar contrato real de solicitudes en Ktor/PostgreSQL, JWT/roles, idempotencia, transiciones, ubicación y eventos persistidos. Montar `:files-service` o acordar e implementar el contrato de archivos de audio. | Con Anthony: sesión de API, DTO, rutas, fecha/paginación/errores, carga/descarga y reconciliación por `operationId`. Con Juan: aceptación/calificación/eventos. Con Fabio: tokens/claims. | Pruebas de integración verifican autorización/propiedad, creación idempotente, transiciones válidas, visibilidad apropiada y acceso a audio privado; Android real puede sincronizar contra el servidor. |

## Secuencia recomendada para trabajo conjunto

1. **Acordar contratos:** Fabio, Anthony, Juan y Andre revisan autenticación, solicitudes, categorías, fechas, errores, estados, idempotencia, archivos/eventos y datos mínimos. Se publica al menos un ejemplo JSON de cada operación.
2. **Conectar sesión/navegación:** Fabio conecta módulos ya existentes al usuario y rol real. La demostración debug se mantiene como acceso de prueba separado.
3. **Cerrar solicitudes:** Andre implementa API y persistencia; Anthony adapta Retrofit/Room/Worker y verifica pendientes, sincronizadas, reintentos y conflicto de estado.
4. **Conectar audio:** Andre monta almacenamiento autorizado; Anthony valida subir, vincular y escuchar una nota, incluidos error de red y sesión expirada.
5. **Conectar voluntario y emergencia:** Juan conecta estado/calificación/eventos; Adrian finaliza entrada de emergencia, permisos/widget y pruebas con teléfono. Cada uno modifica principalmente su propio módulo.
6. **Validar el conjunto:** cada dueño ejecuta pruebas unitarias y de su flujo; después el equipo ejecuta compilación, integración Android/API y pruebas manuales con red, sesión, permisos, texto grande y dispositivos físicos.
7. **Integrar cambios:** cada compañero publica en su rama/PR. Revisar y fusionar por partes; conflictos en navegación, catálogo Gradle, manifiesto o Room se resuelven con los responsables de esos archivos presentes. No desplegar hasta validar contrato y pruebas integradas.

## Verificación registrada y límites

- Después de combinar los módulos de emergencia y adulto mayor, `:app:assembleDebug` y `:app:testDebugUnitTest` finalizaron con `BUILD SUCCESSFUL`.
- Tras el ajuste de detección de telefonía SMS, `:app:testDebugUnitTest` volvió a finalizar con `BUILD SUCCESSFUL`.
- Anthony confirmó manualmente que SOS ya funciona en su Xiaomi Redmi 13 con una SIM activa. Esa prueba valida ese teléfono y escenario, no otras marcas, operadores, doble SIM, modo avión o ausencia de cobertura.
- Aún no se ha comprobado en un flujo completo una sesión real, backend desplegado, sincronización, carga remota de audio, cambios de voluntarios y calificaciones.
- Las pruebas instrumentadas requieren emulador/teléfono conectado. `No connected devices` quiere decir que Gradle no encontró dispositivo; no es un fallo de una prueba.

Para volver a generar e instalar el APK debug desde PowerShell, con JDK 21 y el teléfono conectado/desbloqueado:

```powershell
.\gradlew.bat :app:installDebug --max-workers=2 "-Porg.gradle.java.installations.paths=$env:JAVA_HOME" "-Porg.gradle.java.installations.auto-detect=false"
```

No se deben versionar rutas personales del JDK/SDK ni tokens. El APK debug es para validación del equipo.
