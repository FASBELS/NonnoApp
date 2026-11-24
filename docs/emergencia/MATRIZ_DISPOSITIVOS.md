# Matriz de validación de Emergencia en teléfonos físicos

## Flujo híbrido y dos widgets

Registrar este recorrido con la APK actual, dos teléfonos Android y un backend de pruebas con Twilio y FCM. Usar cuentas y teléfonos de prueba. Los resultados históricos de abajo corresponden a una APK anterior.

| Caso | Comprobación en los dos teléfonos | Resultado |
|---|---|---|
| E01 | El voluntario inicia el vínculo. El código llega al adulto mayor. Un código incorrecto o vencido se rechaza. | Pendiente |
| E02 | El adulto mayor elige al contacto principal y guarda mensaje y domicilio. El segundo inicio de sesión recupera los cambios. | Pendiente |
| E03 | El contacto recibe una alarma con sonido, vibración y ambos. Repetir con pantalla bloqueada, app en segundo plano y No molestar. | Pendiente |
| E04 | Con Wi-Fi y datos apagados y la SIM activa, el widget envía el SMS a los contactos sincronizados. Repetir con el backend fuera de servicio. | Pendiente |
| E05 | Con un contacto desconectado, el SMS se usa para los destinatarios sin acuse conocido. | Pendiente |
| E06 | El widget llama al contacto principal con permiso. La otra acción abre Servicios e intenta esa llamada. Seleccionar un servicio debe abrir el marcador. | Pendiente |
| E07 | Revocar el vínculo, sincronizar ambos teléfonos y confirmar que el contacto desaparece. | Pendiente |
| E08 | Cerrar y reabrir la app en ambas cuentas. Repetir sin internet. | Pendiente |

Para E06, confirmar una llamada solo con un número de prueba. Para los servicios oficiales basta con revisar el número en el marcador.

La verificación local del 23/11/2026 aplicó V1–V10 en PostgreSQL 17 y conservó una identidad al actualizar de V9 a V10. Pasaron 42 comprobaciones del backend con transportes simulados y siete pruebas instrumentadas en Android 16. El recorrido del adulto mayor también pasó con Wi-Fi y datos apagados. El backend local siguió disponible por ADB para cargar la cuenta y los datos de prueba. La entrega por SIM, FCM y Twilio se registra en la tabla de teléfonos físicos.

## Evidencia anterior

El usuario confirmó que el SOS funcionó en una prueba anterior entre dos celulares. El [registro de Codex](REGISTRO_CODEX.md) conserva esa confirmación sin modelo, Android, operador ni APK identificados. Los resultados de la APK identificada se registran abajo.

## APK de la entrega

Completar tras instalar el archivo que se entregará. Copiar esta tabla por equipo o por configuración de SIM. Anotar los resultados observados y vincular evidencia sin incluir números de teléfono, direcciones ni mensajes personales.

| Fecha | Marca y modelo | Android / launcher | Operador y SIM | Instalador | Versión / commit / SHA-256 de la APK |
|---|---|---|---|---|---|
| 21/11/2026 | Motorola edge 60 fusion | Android 16 (API 36) / Motorola Launcher | Entel, una SIM activa | Instalador de paquetes de Android | 1.0 (1) / `6743c39` (`cebfccc` contiene el mismo código Android) / `537F4E46A85679E8A87BD77C0E855E38F6DC42BF2D89F1F03E77E1F6F2244B25` |

Seguir los pasos y criterios de [PRUEBA_SMS.md](PRUEBA_SMS.md). Usar **Aprobado**, **Falló**, **Bloqueado** o **Pendiente**. Registrar por separado el estado mostrado por NONNO y la recepción confirmada por el destinatario.

| Caso | Comprobación | Resultado | Observación o evidencia |
|---|---|---|---|
| P01 | Denegación, revocación y acceso a Ajustes | Aprobado | Tras revocar el permiso, se rechazó la solicitud del sistema. NONNO mostró «Permiso de SMS denegado» y el botón abrió su ficha en Ajustes. La primera denegación dejó como última alerta la de las 11:54. |
| P02 | Concesión preventiva de SMS sin activar un aviso | Aprobado | Concedido desde «Permiso y línea de mensajes». Android y NONNO mostraron el permiso concedido. El historial no agregó un aviso. |
| S01 | Envío sin Wi-Fi ni datos móviles, con señal celular | Aprobado | 11:54. Wi-Fi y datos de la SIM desactivados, modo avión apagado y servicio celular activo. Un destinatario. NONNO mostró «Enviado» y luego el reporte de entrega del operador. El usuario confirmó por separado la recepción en el otro teléfono. |
| S02 | Número repetido en grupos seleccionados | Aprobado | 12:15. Con el mismo contacto en dos grupos seleccionados, la preparación y el historial mostraron un solo destinatario. El operador reportó la entrega. En la captura del receptor aparece un solo SMS de prueba después del mensaje largo de las 12:12, lo que coincide con la secuencia del historial. Se eliminó el grupo temporal. |
| S03 | Mensaje de varias partes | Aprobado | 12:12. NONNO registró un destinatario y la entrega de un texto de prueba de 230 caracteres más la referencia. La captura del receptor muestra el texto completo, incluida la marca final y la referencia, en una sola burbuja. Se restauró el mensaje original. |
| F01 | Fallo real, bloqueo previo al envío o espera vencida | Bloqueado | Al intentar aislar la red, el teléfono seguía informando servicio celular en la SIM activa. Se restauraron los ajustes y se canceló el ensayo antes de pulsar SOS. |
| F02 | Reintento selectivo tras un fallo parcial | Pendiente | Lógica aprobada en el Motorola con dos destinatarios ficticios y transporte simulado. Tras un resultado favorable y un error, el botón reintentó solo al fallido por la misma línea. Los contadores quedaron en 1 y 2 respectivamente. Queda pendiente la comprobación con dos receptores y un fallo parcial real del operador. |
| D01 | Selección explícita con dos SIM y línea retirada | Bloqueado | La comprobación detectó una sola SIM activa. |
| D02 | Línea predeterminada con permiso para listar SIM denegado | Aprobado | NONNO mostró el uso de la línea predeterminada con `READ_PHONE_STATE` denegado. El SOS confirmado a las 11:54 se envió con la única SIM activa. |
| W01 | Instalación del widget, bloqueo por configuración y flujo de permiso | Aprobado | Widget añadido desde Motorola Launcher. Con el grupo desmarcado, abrió la sección para corregir destinatarios. Tras restaurar el grupo y revocar SMS, mostró la explicación y permitió cancelar. Al conceder desde un nuevo toque inició el aviso de las 12:08, registrado «Desde la app». |
| W02 | Envío desde widget, origen en historial y bloqueo de doble activación | Aprobado | Un toque a las 12:00 abrió Emergencia y registró el aviso «Desde el widget». El operador reportó la entrega y la captura del receptor coincide por orden. En el mismo Motorola, se ejecutó dos veces la acción enlazada al widget mientras el transporte simulado mantenía la primera alerta en curso. La segunda se rechazó, sin sumar otra alerta ni despachos. |
| L01 | Marcador del contacto principal y de servicios de emergencia | Aprobado | El marcador precargó el contacto de prueba y los números 105, 106, 115 y 116. Se verificó la coincidencia del número del contacto sin registrarlo, se restauró la selección anterior y no se confirmaron llamadas. |
| H01 | Persistencia y reapertura sin reenvío automático | Aprobado | Tras cerrar el proceso y abrir NONNO, se verificaron contacto habilitado, grupo seleccionado, mensaje, domicilio e historial. En la prueba controlada en el Motorola se detuvo el proceso con una alerta pendiente. Al abrirlo de nuevo se recuperó la misma alerta de Room y se registraron cero despachos nuevos. |
