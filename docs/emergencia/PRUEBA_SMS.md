# Validar Emergencia en teléfonos físicos

Usar la misma APK que se entregará y registrar los resultados observados en la [matriz de dispositivos](MATRIZ_DISPOSITIVOS.md). Se necesita un Android con SIM activa, cobertura y saldo o plan, y al menos un contacto que haya aceptado recibir SMS de prueba. Solo el teléfono que envía necesita configurar NONNO. El receptor confirma el mensaje desde su app de SMS habitual.

## Instalar la APK e identificarla

Usar el archivo final que indique el equipo. Para generar una APK debug del código elegido, ejecutar desde la raíz con un JDK 21 completo y el SDK configurado:

```powershell
git rev-parse --short HEAD
.\gradlew.bat :app:assembleDebug
Get-FileHash .\app\build\outputs\apk\debug\app-debug.apk -Algorithm SHA256
```

Conectar el teléfono, autorizar la depuración USB e instalar ese archivo. Si se conecta más de un dispositivo, seleccionar el de prueba en ADB con `-s ID_DEL_DISPOSITIVO`.

```powershell
adb devices -l
adb install -r .\app\build\outputs\apk\debug\app-debug.apk
```

Anotar equipo, Android, operador, SIM, instalador, commit y hash. En la bienvenida de NONNO, abrir **Emergencia** sin iniciar sesión. La prueba local no necesita iniciar el servidor.

## Preparar datos de prueba

1. En **Personas y grupos → Personas de confianza**, crear un contacto autorizado y verificar que diga **SMS activo**. Si aparece **Activar SMS**, tocar esa opción. En **Grupos de aviso**, incluirlo en un grupo y comprobar que indique **Grupo seleccionado**.
2. En **Mensaje y domicilio → Mi mensaje de ayuda** y **Mi domicilio**, guardar un texto que empiece por «PRUEBA NONNO» y una referencia ficticia. Guardar no envía mensajes.
3. Abrir **Comprobar mi preparación** y verificar destinatarios, mensaje y domicilio. Para los casos de denegación, iniciar con el permiso SMS revocado.

## Ejecutar y registrar los casos

| Caso | Procedimiento y resultado esperado |
|---|---|
| P01 · Denegación y revocación | Con los datos listos, pulsar **Pedir ayuda** y rechazar `SEND_SMS`. Comprobar el aviso y el acceso a Ajustes. No debe recibirse un SMS ni aparecer una activación nueva en **Avisos anteriores**. Repetir tras revocar el permiso en Ajustes. Si Android deja de mostrar el diálogo, volver a concederlo desde **Ajustes → Aplicaciones → NONNO → Permisos → SMS**. |
| P02 · Concesión preventiva | Ir a **Mensaje y domicilio → Permiso y línea de mensajes → Activar permiso SMS** y concederlo. Revisar **Comprobar mi preparación**. Conceder desde configuración no debe enviar. La confirmación dentro del diálogo de un SOS sí puede iniciar el envío. |
| S01 · Sin Wi-Fi ni datos móviles | Mantener la SIM activa, apagar Wi-Fi y datos móviles y verificar que el teléfono conserva señal celular con el modo avión desactivado. Pulsar **Pedir ayuda** una vez. Verificar el resultado en NONNO y pedir al receptor que confirme el texto y la referencia ficticia. **Enviado** refleja el resultado de envío. **Entrega reportada** requiere un reporte del operador. Registrar la recepción comprobada por separado. |
| S02 · Duplicados | Incluir a la misma persona en dos grupos seleccionados. Si se añade un segundo registro del mismo número, introducir uno en formato local y otro con `+51`. Verificar un número único y un solo SMS recibido por activación. |
| S03 · Mensaje largo | Guardar un texto largo con tildes o emojis para forzar varias partes. Comprobar en NONNO un solo resultado por destinatario y pedir que el receptor confirme el mensaje completo. |
| F01 · Fallo de envío | Provocar una pérdida de servicio celular controlada en el teléfono emisor. Registrar si la app detecta una línea no disponible antes de activar, si aparece **Error** por destinatario o si vence la espera de respuesta. Si solo se observa el bloqueo previo, registrar **Bloqueado** para el fallo de envío. Si faltan resultados de envío tras 120 segundos, consultar al receptor antes de reintentar para evitar duplicados. |
| F02 · Reintento parcial | En un ensayo que produzca al menos un **Error** y un resultado favorable, recuperar las condiciones de envío. En el resultado de la alerta o en **Avisos anteriores**, pulsar **Reintentar envíos fallidos**. Solo deben repetirse los envíos marcados con **Error**, con la línea original. Pedir a ambos receptores que confirmen los mensajes observados. Si el operador no permitió provocar un fallo parcial, dejar pendiente este caso. |
| D01 · Dos SIM | Con dos líneas activas y contactos avisados, ir a **Permiso y línea de mensajes → Permitir elegir SIM (opcional)**. Conceder `READ_PHONE_STATE`, seleccionar y guardar una SIM distinta de la predeterminada del sistema. Enviar un SOS y verificar con el receptor qué número originó el SMS. Desactivar la SIM seleccionada y comprobar que la app avisa que la línea falta, sin enviar por la otra. |
| D02 · Línea predeterminada | Con `READ_PHONE_STATE` denegado, guardar **Usar línea predeterminada del sistema** y comprobar el envío desde la línea que Android tiene configurada para SMS. `SEND_SMS` debe estar concedido. |
| W01 · Añadir el widget y verificar el permiso | Mantener pulsado un espacio vacío del inicio de Android, abrir **Widgets**, buscar **NONNO** y añadir **SOS / Enviar alerta SMS**. Tocar una vez con configuración incompleta y verificar que abre Emergencia y muestra cómo prepararla, sin enviar. Repetir con datos completos y permiso SMS revocado. Verificar la explicación y cancelar para comprobar que tampoco se envía. En un nuevo toque, conceder el permiso desde ese aviso y verificar el envío. El historial debe indicar **Desde la app**. Registrar el launcher. |
| W02 · Widget listo | Con datos, permiso y línea listos, tocar una vez el widget. Debe abrir Emergencia e iniciar un aviso sin un segundo toque. Comprobar el origen **Desde el widget** en **Avisos anteriores** y confirmar recepción. Si hay un envío pendiente, la reserva debe impedir iniciar otro desde la pantalla o el widget. Rotar o reabrir la actividad no debe repetir el aviso anterior. |
| L01 · Marcador | Pulsar la opción de llamada al contacto principal y abrir cada acceso de **Servicios de emergencia**. Comprobar que el marcador muestra el teléfono del contacto o 105, 106, 115, 116, según corresponda. Volver a NONNO sin confirmar llamadas de prueba a números oficiales. |
| H01 · Persistencia | Cerrar y volver a abrir NONNO. Revisar contactos, grupos, mensaje, domicilio e historial. Si se puede reproducir un cierre con un aviso pendiente, comprobar que al volver no se envía otro SMS automáticamente. |

Restaurar los ajustes de red, SIM y permisos que se hayan cambiado durante la prueba. Registrar los bloqueos y los casos que no se pudieron observar.
