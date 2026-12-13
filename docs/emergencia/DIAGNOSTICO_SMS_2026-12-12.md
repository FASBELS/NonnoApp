# Verificación de SMS del 12 de diciembre de 2026

Base de trabajo `main` en `d421eea` (1.3.4), con cambios locales de transporte y recepción. El Xiaomi mantenía instalada la versión 1.3.3. Se usó la compilación de prueba `com.example.nonnoapp.smsqa` para preservar los datos, la firma y la sesión originales.

## Qué comprueba cada señal

| Señal | Alcance |
|---|---|
| Retorno de SmsManager | La llamada terminó. Todavía falta el resultado de Android. |
| SENT con código -1 | Android informó éxito para esa parte. |
| SMS saliente con estado 32 | El informe de entrega sigue pendiente. Puede ocurrir aunque el destinatario ya tenga el mensaje. |
| DELIVERY con estado positivo | El operador comunicó la entrega. No acredita lectura. |
| Acuse del backend | NONNO publicó la notificación por internet. La confirmación humana de asistencia es independiente. |

## Pruebas

- Se comprobaron las rutas de salud del servidor configurado en el APK instalado. Ambas respondieron HTTP 200. La consulta de contactos sin credenciales respondió 401. No se crearon alertas de producción.
- En PostgreSQL temporal se verificaron la exclusión de destinatarios con acuse, la protección de alertas duplicadas y el permiso de volver a alertar al minuto. La consulta del voluntario conserva la alerta anterior.
- En Android 17 emulado, con datos y Wi-Fi apagados, se comprobó la salida del widget por la SIM emulada, la recepción del resultado de Android y la presencia de las tres líneas en Mensajes. Se inyectó un SMS de prueba de un contacto vinculado y se verificó la notificación de alarma.
- En el Xiaomi se usó el adaptador Android de NONNO con dos números autorizados de la misma SIM Entel. Se solicitó un control de 53 caracteres y la alerta original de 72 caracteres por destino. Las cuatro solicitudes se hicieron con Wi-Fi y datos desactivados. Cada una ocupó una sola parte. Android registró cuatro resultados SENT positivos. Los dos últimos llegaron después de restaurar la conectividad. El usuario confirmó la recepción de los dos textos. La base de SMS seguía indicando 32 en los cuatro registros.

## Fallo reproducido en el Xiaomi con Android 17

La segunda prueba utilizó la ruta de pantalla `sendAlert` con un vínculo de prueba aislado y el mensaje configurado. Se verificó que el texto y la referencia coincidieran con la alerta original. Wi-Fi y datos estuvieron desactivados hasta las 21:43:22. El voluntario informó que no llegó.

| Hora de Lima | Evidencia del mismo registro de telefonía |
|---|---|
| 21:41:49.109 | NONNO solicitó un SMS de una parte. |
| 21:41:49.195 | Google Mensajes recibió `onMessageUpgradeRequested` y eligió SMS. |
| 21:41:49.959 | NONNO recibió SENT con RESULT_OK. |
| 21:41:50.171 | Google Mensajes inició su propio envío de 72 caracteres. |
| 21:42:16.052 | Mensajes registró `resultCode=111`, `errorCode=2162` y luego `MANUAL_RETRY`. |
| 21:44:08.272 | Tras restaurar la conectividad, Mensajes registró el mismo error al reintentar el mismo registro. |

Android 17 permite que [la aplicación de mensajería predeterminada asuma el envío](https://developer.android.com/reference/android/service/messaging/AlternativeMessageTransportService). El código [RESULT_RIL_MODEM_ERR](https://developer.android.com/reference/android/telephony/SmsManager#RESULT_RIL_MODEM_ERR) identifica un error de la interfaz del módem. No hay evidencia suficiente para asignar una causa específica al 2162. La segunda respuesta llegó a Mensajes y no al receptor de NONNO. Un reintento automático basado en el tiempo podría duplicar mensajes que sí llegaron.

## Interpretación

La prueba no demuestra que el contenido previo fuese bloqueado, que el operador siempre devuelva acuses o que la API multipart fuese la causa original. La ruta automática de NONNO utiliza SMS y no requiere cambiar RCS. El borrador manual abre la app de Mensajes y el usuario elige el transporte disponible. El estado de la red al recibir debe comprobarse por separado en cada teléfono.

Para repetir con consentimiento, sincronizar primero el vínculo y el texto, desactivar Wi-Fi y datos sin activar modo avión, mantener la SIM registrada y verificar la bandeja de Mensajes antes de reconectar. Registrar hora, estado por contacto y trazas de `adb logcat -v time -s NonnoSms`. No incluir teléfonos, domicilio ni texto privado en el registro.
