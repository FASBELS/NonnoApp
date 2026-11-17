# Emergencia local de NONNO

El módulo permite avisar por SMS a contactos configurados en el teléfono y abrir el marcador para llamadas de respaldo. La interfaz de Antigravity usa Room, el motor persistente y los adaptadores Android reales mediante `EmergencyContainer.from(context)`. El módulo no requiere sesión, internet, backend ni GPS. Necesita SIM habilitada, cobertura y saldo o plan compatible para enviar SMS.

## Configurar antes de una emergencia

1. Abrir NONNO → **Emergencia**, disponible directamente en la bienvenida sin autenticación. También se conserva el acceso desde el menú de pruebas.
2. Entrar a **Destinatarios** y crear contactos con nombre y teléfono. Se aceptan celulares peruanos de nueve dígitos que empiezan en 9 y números internacionales con prefijo `+` o `00`.
3. Habilitar los contactos que deben recibir SMS. En **Grupos**, añadirlos a un grupo y seleccionar ese grupo. Según el Entregable 2, un contacto solo recibe la alerta cuando está habilitado y pertenece a un grupo seleccionado. El contador muestra números únicos, no la suma de miembros repetidos.
4. Elegir un contacto principal para la llamada de respaldo. Esta elección no habilita SMS por sí sola.
5. En **Mensaje y domicilio**, guardar el texto de ayuda y una referencia de domicilio. No se espera GPS al activar.
6. Elegir la línea SMS predeterminada o permitir opcionalmente listar las SIM y seleccionar una. Si se deniega READ_PHONE_STATE, se mantiene la opción predeterminada; una SIM explícita retirada no se sustituye silenciosamente.
7. Conceder SEND_SMS cuando se solicite. Ante denegación permanente se ofrece abrir Ajustes. El retorno desde permisos/Ajustes actualiza las líneas disponibles.

## Activar y revisar resultados

Pulsar **SOS** inicia la alerta a todos los destinatarios elegibles, sin esperar respuesta de uno para avisar a otro. No hay escalamiento entre grupos. El motor deduplica por número normalizado y divide mensajes largos mediante SmsManager.

- **En proceso:** se esperan los resultados de envío de sus partes.
- **Enviado:** el resultado de envío fue favorable; no acredita lectura ni asistencia.
- **Error:** falló una parte, la entrega reportó fallo o no llegó resultado de envío a tiempo.
- **Entrega reportada:** el operador informó recepción. No confirma que alguien esté ayudando.

La reserva activa se guarda en Room y bloquea otra activación mientras se procesa la primera, incluso al usar pantalla y widget a la vez. Al reabrir no se reenvían automáticamente intentos interrumpidos.

**Reintentar fallidos** conserva los destinatarios y la línea de la activación original y solo vuelve a enviar a quienes tienen error. Los envíos favorables no se repiten. Si pasan 120 segundos sin resultados de envío, se informa resultado desconocido: comprobar con el contacto antes de reintentar porque el SMS podría haber salido. No hay reintento automático ni lectura de SMS.

**Historial** conserva fecha, origen y resultados, además de la copia de mensaje, domicilio y destinatarios de cada activación. Editar contactos después no cambia el historial.

## Llamadas de respaldo

La pantalla incluye al contacto principal y cuatro accesos oficiales: PNP **105**, SAMU **106**, Defensa Civil **115** y Bomberos **116**, definidos en [REQUISITOS_ENTREGABLE.md](REQUISITOS_ENTREGABLE.md) y contrastados con la [Plataforma del Estado Peruano](https://www.gob.pe/547-telefonos-de-emergencia).

Todos usan `ACTION_DIAL`: se abre el marcador con el número y la persona confirma manualmente la llamada. La app no llama automáticamente, no requiere CALL_PHONE y no envía SMS a esos números oficiales. No realizar llamadas de prueba a los servicios de emergencia.

## Widget

Añadir el widget NONNO desde el launcher de Android. Tocar su superficie abre directamente la misma pantalla de emergencia e intenta activar una vez. Si falta configuración, muestra Contactos/Grupos o Configuración; si falta permiso SMS, muestra su explicación. El widget no solicita permisos por su cuenta. Tras resolver un requisito, la persona activa desde la pantalla.

El diseño usa `emergency_widget.xml` de Antigravity y un PendingIntent explícito e inmutable a `EmergencyActivity`, que no está exportada. Recrear la actividad conserva la petición consumida para evitar reenviar por rotación.

## Datos y sesión

Room guarda una base independiente `nonno-emergency.db` dentro de `noBackupFilesDir`, sin respaldo automático ni sincronización con servidor. Salir del módulo o cerrar una sesión no debe borrar sus contactos, configuración ni historial. Borrar datos de Android o desinstalar sí los elimina.

La aplicación conserva `AppNavigation` de main con bienvenida, login y registro, e incorpora la ruta `emergency` fuera del requisito de sesión. También hay acceso desde el menú de pruebas del voluntario. Login/registro aún muestran los avisos de conexión pendientes definidos por main; el módulo de emergencia no consulta credenciales. Una futura sesión real no debe eliminar su base al cerrar sesión.

Para consolidar Room con otros módulos, migrar las ocho entidades/DAO y copiar la base preservando claves, historial, segmentos y reserva activa. No usar migración destructiva. La comprobación E-31 requiere la futura migración concreta; no se declara completada anticipadamente.

## Compilar e instalar

Desde PowerShell en la raíz del worktree, con las rutas locales válidas:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:installDebug
```

APK generado: `android/build/outputs/apk/debug/app-debug.apk`. Requiere Android API 24 o posterior. Para la prueba física, conectar/autorizar el teléfono e instalar esa APK; la instalación puede requerir conceder el permiso SMS según el instalador y Android.

## Verificar sin enviar SMS reales

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebugAndroidTest
.\gradlew.bat :app:connectedDebugAndroidTest
```

Las pruebas usan transportes falsos y reportes simulados. `EmergencyContainer.fake()` queda solo para pruebas/previews y las fábricas de UI de producción usan `from(context)`. Para un motor persistente simulado puede inyectarse `FakeSmsGateway` mediante `local(context, gateway, lines)`; usa una base distinta del historial real.

La persona responsable ejecuta las comprobaciones de SIM/operador de [PRUEBA_SMS.md](PRUEBA_SMS.md) y completa [MATRIZ_DISPOSITIVOS.md](MATRIZ_DISPOSITIVOS.md). Las pruebas de software no certifican recepción SMS, cobertura, saldo ni compatibilidad de todas las SIM/launchers.
