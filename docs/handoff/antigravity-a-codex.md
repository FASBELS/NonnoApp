# Handoff: Antigravity a Codex — Módulo de Emergencia

Entrega histórica de interfaz y simuladores. Para los accesos, permisos, widget y pruebas de la versión vigente, consultar la [guía de Emergencia](../emergencia/README.md).

**Fecha:** 25 de octubre de 2026  
**Autor:** Agente Antigravity (Google AI Pro)  
**Destinatario:** Agente Codex  
**Estado:** Interfaz, accesibilidad, ViewModels, widget visual y pruebas unitarias completadas y compilando.

---

## 1. Resumen de lo entregado

La interfaz de usuario del módulo de Emergencia está completamente implementada, probada y validada contra el contrato publicado en `docs/emergencia/CONTRATO_INTERNO.md`:

1. **Pantalla Principal SOS (`EmergencyHomeScreen.kt`):**
   - Botón de pánico circular pulsante (160 dp).
   - Banner de demostración visible mientras `demonstration == true`.
   - Reporte en vivo por destinatario (`EN_PROCESO`, `ENVIADO`, `ERROR`, `ENTREGA_REPORTADA`) con iconos y texto descriptivo.
   - Botón de reintento exclusivo para fallidos (`retryFailed`).
   - Botón de llamada rápida de respaldo al contacto principal vía `callHelper.dial()`.
   - Flujo accesible de solicitud de permiso `SEND_SMS` con explicación preventiva para adultos mayores y diálogo de redirección a Ajustes si se deniega (U-13).

2. **Gestión de Contactos y Grupos (`EmergencyContactsScreen.kt`):**
   - Alta, edición y eliminación de contactos con selector de destinatario SMS y designación de contacto principal (U-10).
   - Creación, edición, selección y eliminación de grupos con asignación múltiple de miembros (U-11).
   - Contador visual superior que calcula en tiempo real el conjunto unión de **destinatarios únicos** que recibirán el SMS.

3. **Configuración de Alerta (`EmergencyConfigScreen.kt`):**
   - Edición de mensaje de auxilio con vista previa en tiempo real.
   - Guardado de referencia de domicilio físico.
   - Selección de línea SIM activa sobre `SimLineProvider`, respetando la línea predeterminada (`subscriptionId == null`).
   - Mensaje explicativo sobre saldo, cobertura y SIM habilitada.

4. **Historial de Alertas (`EmergencyHistoryScreen.kt`):**
   - Listado ordenado cronológicamente (más reciente primero).
   - Visualización de fecha, hora, origen (`PANTALLA`, `WIDGET`, `PRUEBA`), domicilio registrado y estado individual de cada destinatario.
   - Reintento directo de destinatarios con fallo.

5. **Diseño Visual del Widget (`RemoteViews`):**
   - Layout XML: `res/layout/emergency_widget_button.xml` (diseñado para alto contraste, texto grande e icono claro).
   - Metadatos XML: `res/xml/emergency_widget_info.xml`.
   - Fondo y estilos: `res/drawable/emergency_widget_bg.xml`.
   - Textos: `res/values/strings_emergency.xml`.

6. **Pruebas Unitarias (`EmergencyViewModelTest.kt`):**
   - 12 pruebas unitarias con JUnit 4 que validan el ciclo completo: CRUD de contactos, grupos, configuración, validaciones de rechazo (`FaltaConfiguracion`, `FaltaPermiso`), activación exitosa, simulación de entregas, reintentos y llamadas rápidas.
   - 100% pasando en `./gradlew.bat :app:testDebugUnitTest`.

7. **Entrada provisional:**
   - Botón «🚨 Emergencia» en `MainMenuPlaceholder.kt` y enrutamiento en `MainActivity.kt` sin afectar el flujo del voluntario ni requerir inicio de sesión.

---

## 2. Para la integración real de Codex (U-20)

- La UI no consume `Fake*` directamente; todo pasa a través de `EmergencyContainer`.
- Cuando tengas listas las implementaciones reales de Room, `SmsManager` y `AppWidgetProvider`, solo necesitas sustituir las instancias dentro de `EmergencyContainer.from(context)`.
- El widget puede enlazar directamente su `AppWidgetProvider` a `@xml/emergency_widget_info` y `@layout/emergency_widget_button`.
- Todo compila limpiamente con:
  ```powershell
  set "ANDROID_HOME=C:\Users\ADRIAN\AppData\Local\Android\Sdk"
  gradlew.bat :app:testDebugUnitTest :app:assembleDebug
  ```
