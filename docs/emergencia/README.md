# Emergencia local de NONNO

El módulo permite avisar por SMS a contactos configurados en el teléfono y abrir el marcador para llamadas de respaldo. La interfaz usa Room, el motor persistente y los adaptadores Android mediante `EmergencyContainer.from(context)`. Funciona sin sesión, sin Wi-Fi y sin datos móviles. El envío requiere servicio celular, SIM habilitada y saldo o plan compatible.

## Configurar antes de una emergencia

1. Abrir **Emergencia** desde la bienvenida de NONNO sin iniciar sesión. También está disponible en el inicio del adulto mayor.
2. Entrar a **Personas y grupos → Personas de confianza** y crear contactos con nombre y teléfono. Se aceptan celulares peruanos de nueve dígitos que empiezan en 9 y números internacionales con prefijo `+` o `00`.
3. Habilitar los contactos que deben recibir SMS. En **Personas y grupos → Grupos de aviso**, añadirlos a un grupo y seleccionar ese grupo. Solo reciben la alerta los contactos habilitados que pertenecen a algún grupo seleccionado. El contador muestra números únicos.
4. Elegir un contacto principal para la llamada de respaldo. Esta elección no habilita SMS por sí sola.
5. En **Mensaje y domicilio**, guardar **Mi mensaje de ayuda** y **Mi domicilio**. La referencia se escribe aquí y es independiente de **Mi casa**, que se usa en las solicitudes del adulto mayor. El SMS usa los datos guardados y no solicita GPS.
6. En **Mensaje y domicilio → Permiso y línea de mensajes**, tocar **Activar permiso SMS** para conceder `SEND_SMS` sin enviar un aviso. Si Android deja de mostrar su diálogo, abrir **Ajustes → Permisos → SMS**. Después de volver de Ajustes, pulsar **Pedir ayuda** para iniciar un aviso cuando corresponda.
7. En la misma pantalla, mantener la línea SMS predeterminada de Android o pulsar **Permitir elegir SIM (opcional)** para conceder `READ_PHONE_STATE`, elegir una SIM y guardar. Sin ese permiso se puede usar la línea predeterminada si está disponible. Una SIM guardada que ya no está disponible no se sustituye por otra.

**Comprobar mi preparación** revisa destinatarios, mensaje, domicilio, permiso y línea disponible. Consultar la lista no envía mensajes ni comprueba cobertura, saldo o recepción.

## Activar y revisar resultados

Pulsar **Pedir ayuda (SOS)** inicia la alerta a todos los destinatarios elegibles, sin esperar respuesta de uno para avisar a otro. Si se concede el permiso desde el diálogo de un SOS en curso, la app vuelve a intentar iniciar ese aviso. El motor deduplica por número normalizado y divide mensajes largos mediante SmsManager.

- **En proceso:** se esperan los resultados de envío de sus partes.
- **Enviado:** el resultado de envío fue favorable; no acredita lectura ni asistencia.
- **Error:** falló una parte, la entrega reportó fallo o no llegó resultado de envío a tiempo.
- **Entrega reportada:** el operador informó recepción. No confirma que alguien esté ayudando.

La reserva activa se guarda en Room y bloquea otra activación mientras se procesa la primera, incluso al usar pantalla y widget a la vez. Al reabrir no se reenvían automáticamente intentos interrumpidos.

**Reintentar envíos fallidos** conserva la copia de destinatarios y la línea de la activación original y solo vuelve a enviar a quienes figuran con **Error**. Si faltan resultados de envío tras 120 segundos, la app marca **Error** con un aviso de resultado desconocido. Comprobar con el contacto antes de reintentar, porque el SMS podría haber salido. Los reintentos son manuales.

**Avisos anteriores** muestra el historial local con fecha, origen y resultados. Cada activación conserva también una copia del mensaje, domicilio y destinatarios. Editar contactos después no cambia esa copia.

## Llamadas de respaldo

La pantalla incluye al contacto principal y cuatro accesos oficiales: PNP **105**, SAMU **106**, Defensa Civil **115** y Bomberos **116**, definidos en [REQUISITOS_ENTREGABLE.md](REQUISITOS_ENTREGABLE.md) y contrastados con la [Plataforma del Estado Peruano](https://www.gob.pe/547-telefonos-de-emergencia).

Todos usan `ACTION_DIAL`: se abre el marcador con el número y la persona confirma manualmente la llamada. La app no llama automáticamente, no requiere CALL_PHONE y no envía SMS a esos números oficiales. No realizar llamadas de prueba a los servicios de emergencia.

## Widget

Añadir el widget de **NONNO** desde la pantalla de inicio de Android. Tocar **Enviar alerta SMS** abre directamente Emergencia e intenta iniciar un aviso. Con la configuración, permiso y línea listos, empieza el envío sin otro toque y el historial indica **Desde el widget**. Si faltan datos o línea, la app dirige a la sección correspondiente. Si falta el permiso, Emergencia muestra una explicación. Concederlo desde ese diálogo puede iniciar el envío de inmediato y el historial indica **Desde la app**. Para preparar el permiso sin enviar, usar **Permiso y línea de mensajes**.

El diseño usa `emergency_widget.xml` y un `PendingIntent` explícito e inmutable a `EmergencyActivity`, que no está exportada. Recrear la actividad conserva la petición consumida para evitar reenviar por rotación.

## Datos y sesión

Room guarda una base independiente `nonno-emergency.db` dentro de `noBackupFilesDir`, sin respaldo automático ni sincronización con servidor. Salir del módulo o cerrar una sesión no debe borrar sus contactos, configuración ni historial. Borrar datos de Android o desinstalar sí los elimina.

La ruta `emergency` de `AppNavigation` queda fuera del requisito de sesión. El registro, el ingreso y las solicitudes comunitarias usan la API. El módulo de Emergencia usa sus propios datos locales.

La base de Emergencia sigue separada de la base Room compartida. La comprobación E-31 de una eventual consolidación requiere probar la migración de estos datos, incluido el historial y la reserva activa.

## Compilar e instalar

Desde PowerShell en la raíz del worktree, con las rutas locales válidas:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:installDebug
```

APK generado: `app/build/outputs/apk/debug/app-debug.apk`. Requiere Android API 24 o posterior. Para la prueba física, conectar/autorizar el teléfono e instalar esa APK; la instalación puede requerir conceder el permiso SMS según el instalador y Android.

## Estado de la validación

`.\gradlew.bat :app:lintDebug` permite verificar el código sin instalar la app. Las suites JVM e instrumentadas y los simuladores de Emergencia se retiraron durante la reorganización. Sus ejecuciones anteriores están descritas en el [registro](REGISTRO_CODEX.md).

Para validar la APK de la entrega en teléfonos físicos, seguir [PRUEBA_SMS.md](PRUEBA_SMS.md) y registrar resultados observados en [MATRIZ_DISPOSITIVOS.md](MATRIZ_DISPOSITIVOS.md).
