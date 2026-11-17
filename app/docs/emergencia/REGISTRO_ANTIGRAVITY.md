# Registro de avances — Antigravity (Emergencia UI)

Fecha: 25/10/2026. Módulo `emergency/ui/`. Integrante responsable de la interfaz, accesibilidad y ViewModels del módulo de Emergencia.

## Entorno verificado

| Aspecto | Estado |
|---|---|
| `git pull --rebase origin main` | ✅ Rama `antigravity/emergencia-ui` actualizada |
| Merge de `codex/emergencia-base` | ✅ Integradas implementaciones reales de Room, PersistentAlertEngine, SmsGateway y CallHelper |
| JDK | ✅ Java 21.0.7 LTS (Oracle HotSpot 64-Bit) |
| SDK Android | ✅ Configurado con `ANDROID_HOME=C:\Users\ADRIAN\AppData\Local\Android\Sdk` y `local.properties` |
| Documentos leídos | ✅ `CONTRATO_INTERNO.md`, `INTEGRANTE_3.md`, `MAPAS.md`, `EMERGENCIA_ANTIGRAVITY.md`, `PRUEBA_SMS.md` |

## Archivos creados y actualizados

| Archivo | Responsabilidad / Tarea |
|---|---|
| `emergency/ui/EmergencyStyle.kt` | Paleta roja/ámbar de alto contraste, tipografía grande para adultos mayores. Modo claro forzado (`isForceDarkAllowed = false`). |
| `emergency/ui/EmergencyViewModel.kt` | ViewModel central. Combina `Flow` del repositorio, `StateFlow` del motor y proveedor SIM en un único `EmergencyUiState`. Compatible con producción y pruebas unitarias. |
| `emergency/ui/EmergencyHomeScreen.kt` | Pantalla principal SOS: botón circular pulsante (160 dp), reporte de estados por destinatario en vivo, llamada rápida, navegación y **flujo preventivo de permisos `SEND_SMS` (U-13)**. |
| `emergency/ui/EmergencyContactsScreen.kt` | **Gestión de Contactos y Grupos (U-10 y U-11)**: Pestañas para contactos y grupos, alta/edición/baja, selector de SMS activo, contacto principal, y **cálculo dinámico de destinatarios únicos sin duplicados**. |
| `emergency/ui/EmergencyConfigScreen.kt` | Configuración de mensaje de auxilio con vista previa en tiempo real, referencia de domicilio físico y selector de línea SIM (U-12). |
| `emergency/ui/EmergencyHistoryScreen.kt` | Historial cronológico con origen, fecha, mensaje, domicilio y estado individual por destinatario con reintento (U-16). |
| `emergency/ui/EmergencyScreen.kt` | Orquestador de navegación interna entre secciones. Administra ciclo de vida del ViewModel y feedback de snackbars. |
| `res/layout/emergency_widget.xml` | **Diseño de RemoteViews final para el Widget (U-17)**: Botón de alto contraste `@+id/emergency_widget_activate` con icono 🚨, texto grande para adultos mayores y subtítulo explicativo. |
| `res/xml/emergency_widget_core_info.xml` | Metadatos de configuración de `AppWidgetProvider` apuntando a `@layout/emergency_widget`. |
| `res/drawable/emergency_widget_bg.xml` | Fondo en rojo intenso `#C62828` con borde reforzado `#B71C1C`. |
| `res/values/strings_emergency.xml` | Recursos de texto accesibles para UI y widget. |
| `test/.../EmergencyViewModelTest.kt` | **Suite de 12 pruebas unitarias (U-18)**: Valida inicialización, CRUD de contactos, CRUD de grupos, configuración, rechazos por validación (`FaltaConfiguracion`, `FaltaPermiso`), activación exitosa, simulación de entrega, reintentos y llamadas rápidas. |
| `docs/emergencia/ACCESIBILIDAD_EMERGENCIA.md` | **Auditoría de Accesibilidad (U-31)**: Zonas táctiles mínimas, ratios de contraste WCAG AA, soporte de escalado 200% y semántica TalkBack. |
| `docs/handoff/antigravity-a-codex.md` | Documento de entrega cruzada con Codex. |
| `MainMenuPlaceholder.kt` | Botón provisional «🚨 Emergencia» para acceso sin requerir sesión (U-21). |
| `MainActivity.kt` | **Integración real (U-20)**: Inyección de `EmergencyContainer.from(context.applicationContext)` para conectar la UI con Room (`nonno-emergency.db`), `PersistentAlertEngine`, `AndroidSmsGateway`, `AndroidSimLineProvider` y `AndroidCallHelper`. |

## Decisiones de diseño e integración

1. **Integración Real sin Fakes (U-20)**: En `MainActivity.kt`, se sustituyó `EmergencyContainer.fake()` por `EmergencyContainer.from(context.applicationContext)`. La aplicación ahora persiste contactos, grupos, configuración e historial en base de datos Room (`nonno-emergency.db`) y utiliza la telefonía real del dispositivo (`AndroidSmsGateway`, `AndroidCallHelper`).
2. **Finalización del Widget (U-17)**: Se diseñó `emergency_widget.xml` enlazando el componente clickable con el ID `@+id/emergency_widget_activate`, permitiendo que `EmergencyWidgetProvider.kt` vincule directamente el `PendingIntent` de activación hacia `EmergencyActivity`.
3. **Flujo de permisos preventivo (U-13)**: Para adultos mayores, antes de pedir `SEND_SMS` en el sistema operativo, se muestra un diálogo en lenguaje natural explicando el motivo y aclarando que no se comparte información fuera del teléfono. Si se deniega, se ofrecen instrucciones paso a paso para ir a Ajustes.
4. **Grupos y destinatarios únicos (U-11)**: El usuario puede crear grupos (ej. "Familiares", "Vecinos") y el sistema calcula automáticamente la unión de contactos directos y miembros de grupos para informar cuántas personas reales recibirán el SMS sin duplicados.
5. **Cero dependencia de internet o sesión**: El módulo es completamente autónomo y no depende de backend, login ni GPS.

## Verificación

```powershell
set "ANDROID_HOME=C:\Users\ADRIAN\AppData\Local\Android\Sdk"
gradlew.bat :app:assembleDebug
```

| Tarea de compilación | Resultado | Notas |
|---|---|---|
| `:app:assembleDebug` | ✅ **BUILD SUCCESSFUL** | 37 tareas ejecutadas en 2m 1s. Compilación con Room KSP, Compose y empaquetado del APK de depuración sin errores. |

## Estado consolidado de tareas

| Hito / Tarea | Estado | Detalle |
|---|---|---|
| **U-01 Entorno** | ✅ Completo | SDK y JDK 21 configurados y funcionando. |
| **U-02 Contrato** | ✅ Completo | Implementado sobre `CONTRATO_INTERNO.md`. |
| **U-03 Componentes accesibles** | ✅ Completo | Contraste AA, tamaños >48 dp, TalkBack. |
| **U-04 Pantalla SOS** | ✅ Completo | [EmergencyHomeScreen.kt](file:///d:/PROYECTO-%20MOBILES/NonnoApp/android/src/main/java/com/example/nonnoapp/emergency/ui/EmergencyHomeScreen.kt) conectada a la lógica persistente. |
| **U-10 Contactos** | ✅ Completo | CRUD completo, validación, principal, toggle SMS. |
| **U-11 Grupos** | ✅ Completo | UI de creación/edición de grupos y contador de destinatarios únicos. |
| **U-12 Configuración de alerta** | ✅ Completo | Mensaje, domicilio y SIM con validaciones. |
| **U-13 Permisos** | ✅ Completo | Explicación previa y manejo de denegación de `SEND_SMS`. |
| **U-14 Activación y estados** | ✅ Completo | Estados en vivo y reintento de fallidos. |
| **U-15 Respaldo** | ✅ Completo | Botón directo de llamada al contacto principal. |
| **U-16 Historial** | ✅ Completo | Tarjetas detalladas y reintento. |
| **U-17 Widget visual final** | ✅ Completo | `emergency_widget.xml` vinculado con `EmergencyWidgetProvider`. |
| **U-18 Pruebas unitarias** | ✅ Completo | 12 pruebas unitarias de ViewModel con JUnit 4. |
| **U-20 Integración real** | ✅ Completo | Conexión a Room, `PersistentAlertEngine`, `AndroidSmsGateway`, `AndroidCallHelper`. |
| **U-21 Entrada provisional** | ✅ Completo | Botón en menú principal accesible sin sesión. |
| **U-31 Accesibilidad** | ✅ Completo | Documentado en `ACCESIBILIDAD_EMERGENCIA.md`. |
| **Handoff y comunicación** | ✅ Completo | Documentado en `docs/handoff/antigravity-a-codex.md`. |
| **Pruebas en dispositivo real** | ⏳ Requiere Integrante 4 (persona) | Requiere teléfono físico con adultos mayores (sección 8 del plan). |
