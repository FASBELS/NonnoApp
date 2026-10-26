# Registro de Codex — Emergencia

## 25/10/2026 — Entorno y contrato prioritario

- Ejecutado `git pull --rebase origin main` en la copia inicial y en el worktree aislado; ambos ya estaban actualizados en `90aa5e7`.
- Worktree: `C:/Users/ADRIAN/.codex/worktrees/emergencia-base/NonnoApp`. Rama: `codex/emergencia-base`. No se integran cambios en `main`.
- Leídos `docs/INTEGRANTE_3.md`, `docs/MAPAS.md`, `README.md`, la sección del Integrante 4 del plan y los documentos `EMERGENCIA_CODEX.md` / `EMERGENCIA_ANTIGRAVITY.md` de `D:/PROYECTO- MOBILES/`. No existen todavía requisitos del entregable ni handoff entrante en esta revisión.
- Verificado JDK completo Oracle 21.0.7: `java`, `javac` y `jlink.exe` presentes; `JAVA_HOME=C:/Program Files/Java/jdk-21`. `gradlew.bat --version` ejecutado correctamente: Gradle 9.6.0, launcher Java 21.0.7 y daemon configurado para Java 21.
- `ANDROID_HOME` no está definido. No se encontró un SDK en las ubicaciones habituales ni en la búsqueda del perfil local. No se inventó una ruta ni se modificaron variables globales.
- Intentada compilación base `gradlew.bat :app:assembleDebug --offline`: falló antes de compilar porque AGP 9.4.1 no está en la caché local. Compilación Android NO verificada; para continuar hará falta configurar el SDK y resolver las dependencias compartidas del proyecto.
- Entregado `CONTRATO_INTERNO.md` con firmas exactas de dominio, ejemplos, estados, resultados de validación, permisos y semántica de reintentos. Código bajo `emergency/`, junto a `volunteer/` y `maps/`.
- Añadidos `FakeEmergencyRepository`, `FakeAlertEngine`, `FakeSimLineProvider`, `FakeCallHelper` y `EmergencyContainer.from(context)` / `fake()`. Son simulaciones en memoria, sin Room, SMS, llamadas ni solicitudes Android de permisos. Las líneas/permisos se simulan explícitamente; los resultados no avanzan automáticamente.
- Catálogo oficial vacío hasta disponer del Entregable 2. Contrato de llamada futura mediante `ACTION_DIAL`.
- Se respeta la prioridad de entregar el contrato antes de implementación real. Room, SmsManager, receptores, actividad de prueba y widget siguen pendientes. No hay prueba de SMS en teléfono real.
- Avances registrados exclusivamente en este archivo por instrucción del usuario; no se escriben CHANGELOG, INTEGRANTE_4 ni archivos de handoff.
- Publicación completada: commit `bf5e50e` enviado a `origin/codex/emergencia-base`; contrato disponible en `https://github.com/FASBELS/NonnoApp/blob/codex/emergencia-base/docs/emergencia/CONTRATO_INTERNO.md`. `git diff --cached --check` pasó antes del commit. No se afirma que los mocks hayan compilado ni se hayan probado en Android.
- Siguiente paso bloqueado por E-01 de `EMERGENCIA_CODEX.md`: «Sin SDK, detente y avisa». Para el siguiente hito deben existir SDK/ANDROID_HOME válidos y una compilación base correcta. Se detiene aquí la implementación real, después de publicar el contrato prioritario pedido por el usuario.

## 25/10/2026 — Fase 2: persistencia y adaptadores reales

- Reanudado por autorización del usuario. Releídos los documentos de emergencia y comprobada la ausencia de handoff entrante. `git pull --rebase origin main` sin cambios pendientes de integrar.
- SDK localizado en `C:/Users/ADRIAN/AppData/Local/Android/Sdk`, plataforma `android-37.0` y build-tools `36.0.0`. El proceso de herramientas no heredó ANDROID_HOME; se configura explícitamente junto con JAVA_HOME en cada compilación. La compilación base `:app:assembleDebug` terminó correctamente.
- Room 2.8.5 + KSP 2.3.12 configurados sin kapt ni cambios a las versiones compartidas AGP 9.4.1 / Kotlin 2.2.10. Se generaron EmergencyDatabase_Impl, EmergencyDao_Impl y `app/schemas/com.example.nonnoapp.emergency.data.EmergencyDatabase/1.json`; la APK con los adaptadores nuevos compiló. Compatibilidad del procesador verificada mediante ejecución de KSP y compilación, no solo configuración.
- Los cambios de dependencias se separan en un commit `chore(shared)`; entidades, DAO, repositorio Room y esquema van en un commit propio de persistencia.
- Base independiente con contactos, grupos, membresías, configuración, alertas, destinatarios, segmentos y reserva activa. Sin migración destructiva. Apertura en noBackupFilesDir para conservar estos datos solo en el dispositivo y excluirlos del respaldo automático.
- Motor persistente sobre SmsGateway inyectable: deduplicación de celulares peruanos/números internacionales, domicilio guardado, multipartes, tokens por intento, reserva transaccional, reportes por parte y reintento manual solo a fallidos. Timeout de resultados de envío de 120 segundos, recuperado al abrir/activar y mientras vive el proceso; no se reenvía automáticamente un envío de resultado desconocido.
- Adaptadores de SIM/SmsManager, receptor privado y ACTION_DIAL implementados. Catálogo oficial vacío hasta recibir el Entregable 2. Widget con PendingIntent inmutable a actividad privada; callbacks SMS explícitos y mutables para los extras PDU del sistema.
- El descriptor `emergency_widget_core_info.xml` es el mínimo operativo para registrar el proveedor; usa layout estándar Android. No se modifican recursos visuales de Antigravity. El proveedor reconoce el futuro layout `emergency_widget` y el control TextView `emergency_widget_activate`.
- Actividad mínima de prueba local con permisos, configuración de prueba, activación, resultados, reintento y respaldo por marcador. No se modifica navegación/menú de otros integrantes.
- Primera pasada Lint encontró dos llamadas isValidSubscriptionId de API 29; sustituidas por comprobaciones compatibles con API 24. Pruebas automatizadas de fase 2 y Lint final en ejecución; aún no se declara su aprobación.
- ADB no detecta dispositivos conectados. No se envían SMS reales durante verificaciones; la prueba de operador, múltiples SIM y host de widget físico queda para una persona.
