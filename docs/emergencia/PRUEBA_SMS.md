# Prueba de SMS local

La compilación y las pruebas con transporte falso no acreditan el envío de un operador. La prueba real la realiza una persona con SIM activa, cobertura, saldo/plan y un contacto que haya aceptado recibir el mensaje. Registrar sus resultados en MATRIZ_DISPOSITIVOS.md.

## Preparación

Desde PowerShell en la raíz, con un JDK 21 completo:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:installDebug
```

La actividad de prueba no está exportada. Se abre desde el widget NONNO del launcher (añadirlo manteniendo pulsado el inicio), o desde una ruta interna del equipo de UI con `Intent(context, EmergencyActivity::class.java)`. No se modifica el menú general. El primer toque al widget intentará activar: si faltan permisos/configuración, la actividad muestra cómo resolverlos y no envía.

1. Abrir la actividad. Usar «Configurar prueba local», indicar el contacto autorizado, un texto inequívoco de prueba y una referencia ficticia de domicilio. Guardar no envía. También se avisará a otros contactos/grupos seleccionados previamente; revisar esa configuración antes de activar.
2. Conceder SEND_SMS con «Permitir envío SMS». Denegar debe producir un mensaje útil, sin envío ni historial nuevo. READ_PHONE_STATE es opcional; sin él se usa únicamente la línea predeterminada del sistema.
3. Desactivar Wi-Fi y datos móviles conservando la radio celular (no usar modo avión para la prueba de éxito).
4. Pulsar «Activar alerta SMS» una vez. Confirmar recepción con el destinatario por un medio externo a la app. ENVIADO acredita el resultado de envío; ENTREGA_REPORTADA requiere un reporte de recepción del operador y puede no llegar.
5. Probar mensaje largo con tildes/emoji para obtener varias partes. Verificar un único destinatario lógico y resultado agregado.
6. Repetir el mismo número con prefijo +51, espacios y presencia en varios grupos desde la UI: debe recibir una sola alerta.
7. Activar desde widget y pantalla mientras hay un envío pendiente: la segunda activación debe indicar alerta ya activa.
8. Probar fallo de red/permiso, sin repetir mensajes exitosos. Reintentar solo fallidos. Si aparece resultado desconocido tras 120 segundos, comprobar primero con el contacto: un reintento puede duplicar un envío que sí salió.
9. Con dos SIM, elegir explícitamente una suscripción desde la configuración UI y comprobar la línea utilizada. Si se elimina esa SIM, no debe cambiar silenciosamente a otra.
10. Pulsar «Llamar al contacto principal»: debe abrir el marcador con el número y esperar que la persona pulse llamar. No se prueban números oficiales hasta disponer del Entregable 2.
11. Cerrar/reabrir la app con un envío pendiente: contactos, configuración, historial y reserva deben mantenerse. Nunca se reenvía automáticamente un intento interrumpido.

## Emulador sin SMS real

Usar `EmergencyContainer.fake()` para UI o `EmergencyContainer.local(context, FakeSmsGateway(), fakeLines)` para el motor persistente con transporte simulado. Inyectar `EstadoLineas` con permiso y línea predeterminada disponibles en `FakeSimLineProvider`; no se conceden permisos reales ni se llama SmsManager. El motor persistente admite reportes explícitos por token/parte mediante `report(SmsReport(...))`.

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
.\gradlew.bat :app:connectedDebugAndroidTest
```

La segunda orden necesita un emulador o teléfono autorizado. La prueba instrumentada usa SQLite y reportes simulados; no envía SMS ni llama.
