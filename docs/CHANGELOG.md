## En desarrollo · SMS de emergencia

- Se mantiene un minuto entre avisos del adulto mayor y una hora de consulta de la alerta por internet para el voluntario.
- El aviso automático, el reintento y el borrador conservan el encabezado `NONNO ALERTA DE EMERGENCIA`, el mensaje y la referencia si existe. Android divide el texto según la SIM. Si deniega esa consulta, NONNO cuenta las unidades GSM-7 o UTF-16.
- «SMS sin confirmar» se muestra en ámbar cuando Android acepta la solicitud sin informe de entrega. Se ofrecen Mensajes y el marcador. NonnoSms registra el código de Android, el del módem si llega a NONNO y el estado de entrega sin números ni contenido.
- En los contactos del voluntario, pulsar «Activar alarma SMS» junto al adulto mayor, guardar la línea emisora y permitir recibir SMS y notificaciones. El servidor no comparte ese teléfono con el voluntario. La asociación queda en el dispositivo y se elimina al sincronizar una desvinculación. Si cambia la línea emisora, actualizar el número.
- La alarma local requiere una sesión de voluntario recordada y un vínculo sincronizado previamente. Comprueba remitente y encabezado, sin autenticar criptográficamente el SMS. No lee el historial ni envía acuses por SMS. Si Android deniega el permiso o el mensaje no llega, NONNO no puede generar esa alarma. La entrega de la red se verifica con dos SIM reales.

## 2026-12-13 — 1.3.6 · Estándar de diálogos y aviso más claro

- Diálogos de confirmación con un estándar único en adulto mayor y voluntario: la acción positiva en azul con borde y texto blanco, y la de cancelar o negativa en rojo con borde y texto blanco. Botones de 56 dp con texto de 18 sp. En «salir sin guardar», salir o descartar va en rojo y seguir editando en azul. Se dejó de usar el verde para confirmar.
- «¿Pedir ayuda?» usa el diálogo estándar: ancho máximo, margen de 24 dp y botones apilados a lo ancho.
- Si la alerta por internet llegó a todos, ya no se muestra el error del SMS paralelo.
- Si el teléfono bloquea los SMS de NONNO con el permiso concedido, el botón abre los Ajustes de la app en vez de Preparar mi ayuda.

## 2026-12-12 — 1.3.5 · SMS sin falsos «enviado»

- Android 17 cede el SMS a Google Mensajes (AlternativeMessageTransportService) y devuelve «enviado» al aceptar la cesión, no al salir por el módem. Una app normal no puede forzar la vía directa: `sendTextMessageWithoutPersisting` exige privilegios.
- Si la app de mensajes predeterminada recibe esa cesión, no hay internet y la señal móvil es nula, NONNO no intenta el SMS y muestra el error para que el adulto mayor llame.
- Con la vía directa (sin cesión), un fallo de radio o red (`111`, sin servicio, error de red) se reintenta automáticamente una sola vez a los 15 s. Si vuelve a fallar se muestra el error. El SMS cedido nunca se repite, para no duplicarlo.
- Con internet, el SMS sale a la vez que la alerta online, si ya hay permiso. Mensajes usa RCS cuando ambos lo tienen. Si un contacto no confirma la alerta online, recibe un segundo SMS automático.
- Pantalla de emergencia simplificada para el adulto mayor: confirmación de una línea, «Falta preparar tu ayuda» con botón a Preparar mi ayuda y, si el aviso falla, «No se pudo enviar el aviso» con botón «Llamar a…». Se quitó «Usar Mensajes (RCS o SMS)».
- Diagnóstico en Xiaomi 2502FRA65G con Entel: sin Wi‑Fi ni datos, el módem rechazó el SMS con `+CMS ERROR: 2172` (WCDMA −111 dBm, nivel 0), con o sin Google Mensajes. La causa fue la cobertura, no RCS.

## 2026-12-12 — 1.3.4 · Widget de emergencia y ubicación del voluntario

- «Enviar alerta» solicita el aviso con un toque desde el escritorio. Se actualizan los widgets instalados al reemplazar la aplicación. El widget de llamadas conserva su comportamiento.
- La pantalla y el widget comparten la selección del canal, los acuses por contacto, el bloqueo de envíos simultáneos y el intervalo de un minuto. El trabajo no exige conexión y espera a que se despachen las solicitudes SMS. Se descartan trabajos reiniciados, toques de hace un minuto o más y cambios de cuenta.
- El widget necesita una cuenta de adulto mayor recordada y la configuración previa de los contactos. Para SMS hay que conceder el permiso en NONNO. No se abre un diálogo para pedir ubicación ni se obtiene una posición GPS desde segundo plano. El envío puede usar el domicilio guardado.
- «Usar mi ubicación» muestra el progreso en el botón y el resultado relevante junto al control. Los avisos transitorios generales permiten tocar los controles que quedan detrás. El mapa deja de mostrar «Buscando tu ubicación» al restaurar una zona o al recibir las coordenadas.
- Verificación en dispositivo pendiente. Actualizar sobre la versión anterior, comprobar el widget existente sin abrir NONNO, verificar el intervalo con un segundo toque y abrir la vista del voluntario con una zona guardada. En filtros y mapa, comprobar que los botones cercanos respondan mientras aparece un aviso.

## 2026-12-12 — 1.3.3 · Comparación con el APK de emergencia 8ff0b01

- Se inspeccionó el DEX del APK de referencia y la revisión de Git. Se recuperó la llamada a `sendMultipartTextMessage` para uno o más segmentos con la SIM seleccionada y resultados por parte. La versión 1.3.1 ya usaba esa llamada, por lo que este cambio aislado no demuestra la causa del fallo.
- Los teléfonos sincronizados pasan por la misma normalización y eliminación de duplicados que los contactos locales. Se conservan el encabezado NONNO, el aislamiento por cuenta, el respaldo tras la alerta en línea y el intervalo de un minuto.
- El estado por destinatario indica si se registró el retorno de la llamada a Android antes de vencer el plazo. Este dato no acredita envío ni entrega. Se mantienen los resultados tardíos y el acceso a Mensajes.
- El APK de referencia usa otra firma y el mismo identificador de aplicación. Para probar sin desinstalar la 1.3.2, actualizar a la 1.3.3 firmada con la clave de pruebas habitual. Comparar con la misma SIM, dispositivo, contacto y cobertura, sin Wi-Fi ni datos, y verificar la recepción antes de reconectar.

## 2026-12-12 — 1.3.2 · Diagnóstico y recuperación de SMS

- En la prueba de 1.3.1 quedaron dos destinatarios sin resultado al vencer el minuto. Ese estado se genera localmente y no permite determinar si el operador aceptó el SMS. No se pudo inspeccionar el teléfono emisor.
- Para una parte se usa `sendTextMessage` y para varias se conserva `sendMultipartTextMessage`. Se muestra el motivo cuando Android informa falta de servicio, radio apagada o límite de SMS, y el código para otros errores.
- Un fallo explícito de una parte tiene prioridad sobre otras respuestas pendientes. Al vencer el plazo se libera la alerta y se conserva la posibilidad de recibir resultados tardíos hasta que se reintente ese destinatario. Un reporte positivo de entrega también acredita el envío de esa parte.
- En caso de error o falta de confirmación, «Abrir Mensajes» prepara el mismo texto para un solo contacto. El usuario confirma el envío en Mensajes. NONNO no conoce el resultado de ese envío manual. Revisar la conversación antes de repetir para evitar duplicados.
- Para la prueba física, desactivar Wi-Fi y datos manteniendo la red celular. Comprobar primero si se puede enviar un SMS convencional desde la misma SIM al mismo número, sin usar RCS. Comparar con un aviso de prueba acordado con los contactos. Si falla, recoger durante la prueba `adb logcat -v time -s NonnoSms`. La traza indica la llamada a Android, el retorno de la función y los resultados por parte sin registrar números ni mensajes. El retorno de la función por sí solo no confirma el envío.

## 2026-12-12 — Alertas de emergencia por Wi-Fi, datos móviles y SMS

- La app del adulto mayor usa la alarma por internet cuando Android valida internet por Wi-Fi o datos móviles, sin exigir una velocidad mínima. La conexión del contacto no decide el canal inicial. Se conserva el tono de alarma del canal de emergencias y el respaldo por SMS para contactos sin acuse de recepción.
- Sin internet en el teléfono del adulto mayor, aunque el contacto esté conectado, se usa la SIM y la lista local de contactos. Se omite la solicitud de ubicación y la lectura de esa lista ya no espera el bloqueo de una consulta HTTP. Se necesitan contactos con teléfono guardados previamente, permiso de SMS, línea habilitada, cobertura y saldo o plan.
- Cada cuenta puede iniciar otra alerta tras 60 segundos, incluso si cambia de red o vuelve a abrir la app. El tiempo se guarda al iniciar el SMS o confirmar la recepción por internet. La pantalla indica los segundos restantes al intentar repetir. El servidor pasa de 30 a 60 segundos entre nuevas alertas. Cada alerta en la app del contacto vence de forma independiente a los 60 minutos de su creación. La más reciente se destaca durante los primeros cinco minutos. Las demás siguen disponibles en el historial hasta vencer. Este plazo no borra mensajes de la bandeja SMS.
- El plazo para que Android informe el envío de SMS baja de 120 a 60 segundos. Si no hay respuesta, el siguiente envío puede continuar. Un resultado desconocido no descarta que el mensaje llegue más tarde. Reintentar un envío fallido sigue siendo una acción independiente.

### Verificación

- Pruebas unitarias en `AlertPolicyTest` para las combinaciones de red, el límite de 60 segundos y el vencimiento independiente de dos alertas.
- Pendiente en dos teléfonos de prueba con contactos vinculados y sincronizados. Con internet en ambos y Wi-Fi en el emisor, verificar el sonido con la pantalla bloqueada y las notificaciones habilitadas. Comprobar que un acuse a tiempo evita el SMS.
- Apagar Wi-Fi y datos en ambos sin activar modo avión. Comprobar el mensaje en la aplicación de SMS del receptor. Repetir con internet solo en el receptor y comprobar el SMS. Luego activar datos móviles en el emisor sin Wi-Fi y comprobar la alarma por internet. Distinguir el estado de envío del emisor de la entrega real.
- Intentar otra alerta a los 59 segundos y al completar el minuto, alternando SMS y Wi-Fi. Probar también sin conexión en el receptor y con Wi-Fi en el emisor para verificar el respaldo.

## 2026-12-11 — Mis solicitudes sin historial de avisos de emergencia

- «Mis solicitudes» muestra únicamente las solicitudes activas y su historial; se retira el bloque «Avisos a mis contactos» y su consulta periódica al servidor.
- Se eliminan las pantallas de historial de avisos enviados y el acceso «Avisos anteriores». En Emergencia se muestra el estado SMS únicamente mientras el envío está en proceso.
- Se conserva el envío de emergencia, sus permisos y el estado interno del transporte SMS. Este cambio no borra los registros internos del transporte ni los datos del servidor.

## 2026-12-04 — Versión 1.2.5: edición de foto de perfil sin duplicación

Autor: **iT0XHL**.

- Nueva versión Android **1.2.5** (`versionCode 23`), conectada a la API HTTPS existente. Se conserva el certificado de las APK anteriores para permitir la actualización sin borrar datos.
- La tarea estándar de compilación del backend admite sus comprobaciones ejecutables de integración sin exigir clases JUnit inexistentes; `verifyEmergency` conserva la validación real con PostgreSQL. El arnés Android de notificaciones simula la respuesta de la API para comprobar sonido y vibración sin depender del servidor público.

- En ambos perfiles, el selector de cámara/galería ocupa el lugar de la foto actual: al editar o seleccionar otra imagen se conserva una sola foto circular visible.
- Los controles de foto reutilizan la forma y altura de los botones de cada rol. Se conserva una sola acción «Cancelar», en rojo, que cierra la edición sin guardar. «Usar esta foto» permanece deshabilitado hasta seleccionar o tomar una foto nueva y terminar su preparación; la foto actual no habilita la confirmación.
- Se mantiene el contrato existente `PUT /v1/me/photo`, su autorización y caché. Este ajuste de interfaz requiere actualizar únicamente la APK, sin migraciones ni despliegue de backend por este cambio.
- Verificación: la prueba visual reprodujo dos imágenes antes de la corrección en adulto y voluntario. Después pasaron cuatro pruebas instrumentadas: edición/selección/cancelación con confirmación deshabilitada sin foto nueva en ambos roles y dos comprobaciones de decodificación de fotos. Las seis capturas se regeneraron después de unificar la acción roja «Cancelar».
- Validación de la versión 1.2.5: **17 pruebas Android** y **88 comprobaciones de integración con PostgreSQL temporal** aprobadas. El entorno temporal se eliminó al terminar; las pruebas de integración no modificaron la base de AWS.
- Compilaciones debug y release correctas; release usa `https://nonno-app.duckdns.org/` y supera Lint vital. La APK distribuida `nonno-1.2.5.apk` se alinea y firma con el certificado debug existente de las versiones anteriores; se comprueban firma, versión y SHA-256. Salud pública comprobada con HTTP 200 y respuesta `ready`.
- Capturas de las pantallas reales en emulador, con datos e ilustraciones de prueba, guardadas en `C:\Users\user\Downloads\Nonno-perfil-2026-12-04\despues`.

## 2026-11-28 — Encabezados de perfiles alineados

- Adulto mayor y voluntario comparten la misma identidad visual: avatar de 40 dp, nombre en una línea y «Mi perfil» debajo, con espacio suficiente para que la foto no lo cubra.
- «Mis Alertas» se conserva en la cabecera del voluntario. Se compactó el encabezado y se dejó más separación antes del mapa; el mensaje de zona vacía usa texto secundario más pequeño.
- APK Android: `1.2.0` (`versionCode 18`).
## 2026-11-28 — Versión 1.2.0: alertas de contactos

- El acceso «Mis Alertas» actualiza su bandeja automáticamente cada 15 segundos y al recibir cambios push. Quitada la acción manual de actualizar; el regreso es una flecha.
- La alerta más reciente se destaca durante cinco minutos y abre una sola vez por alerta, incluso si la notificación se descarta. Después pasa a una fila breve de historial; tocar la fila abre el detalle.
- El voluntario puede confirmar «Voy en camino». El servidor guarda la confirmación una sola vez y envía al adulto mayor un aviso Firebase con quién la recibió y confirmó que va en camino.
- Si el adulto tiene dirección configurada, se conserva como referencia. Si falta, Android solicita ubicación al enviar la alerta y transmite una ubicación puntual cuando el permiso y el proveedor la conceden; no se inicia seguimiento GPS continuo.
- Ajustados el tamaño de la foto en el encabezado del voluntario y el espacio entre la búsqueda de ubicación y el mapa.
- El backend añade V14 para guardar coordenadas opcionales y el momento de confirmación. La actualización del servidor es necesaria antes de usar ubicación nueva y confirmación.
- Nueva versión Android: `1.2.0` (`versionCode 18`).
## 2026-11-28 — Acciones de Mis Alertas

- Quitado el botón «Ver dirección en mapas» del detalle de alerta. La acción de llamada ahora es un botón rojo sólido, igual que el estilo de emergencia.
- Nueva versión Android: `1.1.15` (`versionCode 17`).

## 2026-11-28 — Flujo de alertas de contactos

- La alerta actual muestra el detalle destacado; las anteriores quedan en filas breves que abren su detalle al tocarlas. Se retiraron «Ya revisé la alerta» y «Ver mis contactos».
- Al tocar una notificación se conserva el identificador y se abre esa alerta dentro de la app, incluso al iniciar desde cerrada. Cerrar el detalle no cambia el estado de la emergencia.
- En el mapa se muestra la alerta más reciente por cada adulto mayor vinculado. Los marcadores de emergencia usan rojo y signo de admiración; alimentos/compras usan ámbar para distinguirlos.
- El enlace desde Mis Alertas conduce al perfil; desde allí se continúa en «Voluntario / Contacto».
- Nueva versión Android: `1.1.14` (`versionCode 16`).

## 2026-11-28 — Mis Alertas y marcador urgente

- Añadido el acceso «Mis Alertas» en la esquina superior derecha del voluntario, con estado vacío y enlace al flujo de contactos de confianza.
- La bandeja muestra el mensaje, contacto, hora, dirección, llamada y estado de revisión sobre una superficie de emergencia roja. Los eventos push y la sincronización periódica actualizan la bandeja.
- Las alertas con dirección aparecen en el mapa con un pin rojo con signo de admiración; tocarlo abre el detalle. La vista centra la zona del contacto.
- El mapa usa la dirección guardada como referencia y la app aclara que no es GPS en vivo. No se añadió seguimiento de ubicación del adulto mayor.
- Nueva versión Android: `1.1.13` (`versionCode 15`).

## 2026-11-27 — Personas de confianza con FCM, ajustes de interfaces y configuración Firebase

### Solicitudes de vinculación

- Sustituido el envío del código de vinculación por SMS por una solicitud persistente y un aviso mediante Firebase Cloud Messaging HTTP v1. El formulario del voluntario conserva el DNI del adulto mayor, el DNI propio y el celular; la acción ahora se llama «Solicitar código».
- Añadida la sección «Por confirmar» en Personas de confianza, separada de los contactos vinculados. El adulto mayor puede entrar desde Inicio → Emergencia → Personas de confianza → Ver solicitud. Emergencia incorpora un acceso directo con la cantidad de pendientes y Preparar mi ayuda muestra el mismo indicador.
- Incorporado el detalle de solicitud con el nombre del voluntario, explicación de la vinculación, «Mostrar código», contador de vencimiento y «Rechazar solicitud». El código se comparte voluntariamente y no aparece en la notificación.
- La notificación de NONNO incluye «Ver solicitud» y abre directamente el detalle correspondiente. Se comprueban el rol y la cuenta destinataria; borrar el aviso no elimina la solicitud guardada en el servidor.
- El voluntario puede retomar una solicitud pendiente, introducir el código de seis dígitos, confirmar el vínculo o cancelar la solicitud. Cancelar y rechazar usan fondo rojo y texto blanco. Si el código vence, se cancela la solicitud y se solicita uno nuevo.
- Incorporados actualización de pendientes mientras la pantalla está activa, mensajes de fallo de conexión, reintento y acceso para activar las notificaciones. Si el permiso se deniega, se puede abrir la configuración de avisos de Android; al regresar se actualiza el estado del permiso.

### Backend, protección del código y persistencia

- Ampliado el listado de contactos con solicitudes pendientes para ambos roles. Añadidas las rutas autenticadas `POST /v1/emergency/contacts/requests/{id}/code` y `DELETE /v1/emergency/contacts/requests/{id}`; se conservan las rutas de creación y validación del desafío.
- Solo el adulto mayor destinatario puede consultar el código y solo el voluntario solicitante puede validarlo. El DNI del adulto mayor debe estar registrado previamente en Personas de confianza; esta declaración no constituye una verificación con RENIEC.
- El código dura diez minutos desde su primera visualización, admite cinco intentos de validación y tiene un solo uso. Reabrirlo no extiende su vigencia. Las solicitudes pendientes se conservan hasta siete días y pedir nuevamente una solicitud vigente reutiliza la existente, manteniendo los límites de frecuencia.
- El código se deriva mediante HMAC y su verificador se almacena sin texto claro. Se rechazan solicitudes ajenas, rechazadas, vencidas o ya utilizadas antes de crear el vínculo.
- Añadido despacho de avisos de contacto a los dispositivos del adulto mayor con reintentos persistidos. El registro de dispositivos puede reactivar avisos pendientes; los tokens siguen cifrados y el registro Android comprueba que la cuenta no haya cambiado durante la operación.
- Añadida la migración `V11__contact_requests.sql` tanto para Flyway empaquetado como para Docker: rechazo de solicitudes, estado de entrega, intentos y programación de avisos. Invalida los desafíos SMS antiguos aún pendientes y conserva las cuentas y vínculos existentes.
- Retirado el transporte de SMS del servidor del código de vinculación. El respaldo por SMS de las alertas de emergencia permanece como una función independiente. Sin FCM configurado o sin permiso de notificaciones, las solicitudes se pueden consultar manualmente en Personas de confianza.

### Interfaces del adulto mayor y voluntario

- Incorporados al historial los ajustes recientes del inicio y perfil del adulto mayor: Emergencias debajo de «Otro tipo de ayuda», retiro de textos de ubicación obtenida/en curso y conservación de los avisos de error.
- El perfil del adulto mayor ocupa una pantalla completa con regreso, explicación de los datos modificables, edición de nombre y correo, configuración de Mi casa, guardado y cierre de sesión. El backend valida la actualización del correo y la sesión conserva los datos actualizados.
- Ajustadas las interfaces del voluntario al diseño de referencia: espaciados, formas y bordes de campos y botones, cabecera, perfil, filtros, selección de ubicación, listados, detalle, tareas, reproducción de audio y estados vacíos. Incorporados recursos de flecha y ondas y la fecha de creación en el modelo de solicitudes del voluntario.
- Compactado el espacio alrededor de «¿Qué necesitas?» en el inicio del adulto mayor: retirados los 32 dp adicionales sobre el título y reducida su altura mínima reservada de 47 a 40 dp.

### Configuración y documentación

- Corregido `app/build.gradle.kts` con `resValues = true`, necesario para los recursos Firebase definidos mediante `resValue` con AGP 9. La compilación sin propiedades Firebase no activaba esa rama de configuración y no exponía el fallo.
- Documentado el uso de las cuatro propiedades `nonno.firebaseAppId`, `nonno.firebaseApiKey`, `nonno.firebaseProjectId` y `nonno.firebaseSenderId` en el `gradle.properties` del usuario. Se comprobó la correspondencia con el cliente Android de `google-services.json` y se corrigió localmente el App ID.
- Añadida `docs/FCM_CONTACTOS.md` con preparación de Firebase, permiso de notificaciones, credencial privada del servidor, montaje Docker, comandos y recorrido de comprobación. Aclarado que este método genera recursos desde propiedades y no requiere añadir el plugin Google Services ni duplicar el plugin Android ya declarado mediante su alias.
- Diferenciada la configuración Firebase de `NONNO_MAPS_API_KEY`, utilizada por Google Maps. La guía distingue el JSON Android de la cuenta de servicio privada y las rutas del equipo de las rutas dentro del contenedor; el comando de variable de entorno depende de si se utiliza PowerShell o CMD.
- Añadido `app/google-services.json` a `.gitignore`; `.env`, `.secrets/` y la configuración local continúan excluidos. Las propiedades del usuario permanecen fuera del repositorio. La configuración del despliegue debe proporcionar la credencial del servidor y la URL pública de la API para pruebas compartidas.

### Verificación y estado de entrega

- Compilados Android y backend con `:app:assembleDebug` y `:backend:installDist`. Ejecutada `:backend:verifyEmergency` en PostgreSQL temporal independiente: pendientes recuperables, destinatario del aviso, ausencia del código en el aviso, permisos por rol y propietario, vencimiento, cinco intentos, rechazo, uso único y compatibilidad de las alertas existentes. El transporte de notificaciones de esta prueba fue simulado.
- Aplicada V11 a la base local mediante Docker; migración finalizada correctamente y backend saludable. La base temporal de pruebas se retiró al terminar.
- Instalado el APK del flujo de contactos en el celular, con comprobación de coincidencia SHA-256. Tras configurar Firebase, `:app:installDebug` volvió a finalizar correctamente y se verificó la generación de sus cuatro recursos Android. El usuario confirmó el funcionamiento del flujo en su prueba manual.
- El último ajuste de espaciado del inicio compiló correctamente con `:app:assembleDebug`; esa compilación todavía no se reinstaló en el celular. El despliegue público y la comprobación en el entorno del equipo permanecen pendientes.

## 2026-11-20 — Correcciones de inicio de sesión y permiso de ubicación

- En la solicitud del adulto mayor, si la ubicación actual no llega o falla, el formulario mantiene un aviso visible junto al botón para volver a intentarlo. El aviso explica que no se obtuvo la ubicación y, si existe, recuerda la alternativa de elegir Mi casa.
- Ampliado de 10 a 20 segundos el tiempo máximo para obtener la ubicación actual. El resultado puede variar según la disponibilidad de señal y ubicación del dispositivo, especialmente al aire libre o dentro de edificios.
- La confirmación de solicitud ya no muestra el aviso redundante de «Aún no fue enviada» inmediatamente después de guardar. Distingue entre solicitud pendiente, envío en curso, reintento/error y confirmación del servidor, evitando presentar como desconectado el tiempo breve previo a la sincronización.
- Verificación: `:app:assembleDebug` compiló correctamente con la corrección de sincronización; APK instalada en el Redmi 13 por ADB conservando los datos existentes, y la actividad principal abrió correctamente.

- El botón de ingreso muestra «Iniciando sesión…» y bloquea envíos duplicados mientras espera. Al recibir una respuesta válida, la app guarda la sesión y abre el inicio del rol en el mismo intento.
- El acceso tiene un límite de ocho segundos y muestra un aviso de conexión que permite reintentar. La petición de inicio de sesión se cancela si la pantalla se cierra o la app pasa a segundo plano mientras espera.
- En el formulario del adulto mayor, una denegación de ubicación muestra una explicación y permite volver a solicitar el permiso. Si Android deja de mostrar su diálogo, el formulario ofrece abrir los permisos de NONNO en Ajustes. Al volver con el permiso concedido, se intenta obtener la ubicación.
- Verificación: `:app:assembleDebug` completó correctamente. La APK se actualizó por ADB en un Redmi 13 conservando los datos y se comprobó el arranque con el enlace al backend local. La prueba automatizada de reconexión y denegación se interrumpió por un bloqueo de System UI en el emulador.

## 2026-11-17 — Restauración de la estructura raíz

- Devueltos Gradle, backend, servicio de archivos, SQL, scripts y documentación a la raíz de `NonnoApp`. `app` vuelve a contener únicamente el módulo Android.
- Conservada la reorganización interna por funcionalidades y capas, el transporte REST compartido y la limpieza del código.
- Actualizadas las rutas del IDE, las guías y el paquete VPS. Las migraciones, los recursos, la configuración local y el código funcional se conservan sin cambios.

## 2026-11-16 — Organización completa dentro de app

- Concentrados Android, backend, archivos, SQL, configuración, scripts y documentación en `app`. Android está en `android` y conserva el nombre Gradle `:app`.
- Organizadas las funcionalidades en `features`, la infraestructura en `core` y la navegación en `app/navigation`. Separadas la pantalla y la ruta del voluntario y centralizado el transporte REST.
- Conservados los datos locales, las migraciones, los esquemas de Room y los nombres de componentes Android persistidos. Actualizadas las rutas de Gradle, Docker y las guías de ejecución.
- Retirados demos, duplicados, código y recursos sin uso. Las 184 pruebas se ejecutaron antes de retirar las suites, sus dependencias y resultados generados por solicitud del equipo.
- Unificados formato e imports; retirados comentarios extensos y notas provisionales.


## 2026-11-16 - Rediseño de interfaces del adulto mayor y voluntario

- Se integró la cabecera del adulto mayor sobre el fondo ilustrado, retirando la barra superior separada y su divisor. El nombre/avatar abre el perfil mediante `IntegracionesAdulto.onPerfil`; en voluntariado, la cabecera también permite abrirlo.
- Se retiró la fila superior compartida de nombre, SOS y cierre de sesión de `ConnectedCommunityScreen`. El cierre de sesión se trasladó al diálogo de perfil; el acceso a emergencia desde la bienvenida y el inicio del adulto mayor se conserva.
- Se aumentaron los tamaños de letra y los interlineados de ambos roles. Los diálogos de perfil y calificación adoptan el tema del rol y mayor separación entre controles.
- La entrada «Tu agenda» presenta dos tarjetas grandes de color: «Mi agenda» para recordatorios y «Solicitudes» para pedidos de ayuda. El listado de solicitudes usa un selector segmentado de activas/historial y una etiqueta de estado ancha y centrada.
- El botón flotante de recordatorios muestra «+ Agregar recordatorio». El editor solicita elegir explícitamente fecha y hora al crear y mantiene Guardar deshabilitado hasta completar esas selecciones y un título; la validación de fecha futura permanece en el dominio.
- Se ajustaron tamaños y espacios del formulario de ayuda, la presentación del micrófono y reproducción, y las acciones inferiores. La confirmación muestra «Guardada sin conexión» mientras la solicitud no está `CONFIRMADA`, y «Tu solicitud fue enviada correctamente» cuando el servidor la confirma. La primera condición representa el estado de sincronización, no una comprobación directa de conectividad.
- En voluntariado se aumentó el título y se ajustó la altura visible del panel inferior de solicitudes para acompañar la nueva tipografía.
- Registro contrastado con el código y el commit `8d5f43c` («Rediseño de interfaces de usuario»). Esta actualización documental no añade una validación visual en dispositivo ni una nueva ejecución de pruebas de la app.


## 2026-11-16 — Retiro del flujo de reporte de problemas

- Retirados los accesos y el formulario de reporte de las pantallas del adulto mayor y del voluntario, tanto en Android como en el diseño actual de Figma.
- Eliminados el servicio y la ruta de reportes del backend. La migración V6 y su tabla histórica permanecen sin cambios para conservar la compatibilidad de Flyway con bases ya migradas.
- El retiro comprende el diálogo compartido `IncidentReportDialog`, su cliente Android, callbacks de navegación y las acciones de reporte de detalles del adulto mayor y tareas del voluntario; ya no se publica `POST /v1/incident-reports`. Se mantiene la calificación de ayudas finalizadas, que es una función distinta.
- La entrada del 2026-11-03 se conserva como antecedente histórico de la función posteriormente retirada. Las menciones a reportes en el plan original describen el alcance inicial; no acreditan una función vigente.

## 2026-11-03 — Reporte básico de incidentes e integración de identidad

**Responsable: Fabio · Rama: fabio/revision-integracion · Cambios locales pendientes de commit**

- Retirado el enlace «Explorar demostración del voluntario» de la bienvenida y su callback: el acceso de usuarios se realiza mediante registro e inicio de sesión. Se conservan los componentes internos de demostración para pruebas.

- Incorporado `IncidentReportDialog` compartido: motivo de seguridad, conducta inapropiada u otro; descripción obligatoria de hasta 2000 caracteres, estado de envío y conservación del formulario ante errores.
- Conectado el reporte al detalle del adulto mayor mediante `serverId` y a las tareas asignadas del voluntario desde mapa y lista. La demostración no permite enviar reportes.
- Añadida la ruta autenticada `POST /v1/incident-reports`, registrada en `Application.kt`. Valida datos y participación del propietario o voluntario asignado; obtiene el autor de la sesión y guarda el reporte `OPEN` mediante una transacción en la tabla existente `incident_reports`, sin nuevas migraciones.
- Separada la confirmación de envío de los mensajes de error: usa los colores de confirmación del tema y permite cerrarla; los errores conservan su presentación independiente.
- Corregido el cierre al abrir voluntariado con la API local: el buscador admite HTTP en `127.0.0.1` únicamente en compilaciones debug.
- Validación automática: compilación Android debug y backend correctas. `ConnectedPlatformIntegrationTest`: 2 pruebas, 0 fallos y 0 omitidas; incluye envíos del propietario y voluntario asignado, rechazo sin sesión y de terceros/voluntario sin asignar, datos inválidos y comprobación del autor, solicitud, descripción y estado persistidos. Se ejecutó en un esquema temporal separado de las cuentas de prueba manuales.
- Validación local: imagen Docker reconstruida, backend saludable y ruta desplegada con rechazo HTTP 401 sin sesión. APK instalada conservando datos. Fabio comprobó manualmente el envío con confirmación desde adulto mayor y voluntario, además de login/logout, persistencia de sesión y nombre de ambos perfiles, revocación y autorización de ubicación y acceso a emergencia sin sesión. La presentación nueva de la confirmación requiere comprobación visual en el emulador.
- Alcance: el reporte queda registrado para revisión; no incluye panel administrativo ni envío de alertas de emergencia. Pendientes de cierre del bloque: revisión de accesibilidad y procedimiento de APK firmada.

## 2026-10-30 — Plataforma comunitaria e integración local

**Autor: iT0XHL · Rama: dev-andre**

### Compilación y compatibilidad

- Corregido el bloqueo de AGP por la ruta Windows con caracteres no ASCII y la carga de clases de pruebas mediante codificación compatible del daemon Gradle.
- Corregidos cuatro errores de Lint: permiso revocable de notificaciones, atributos de tema reservados a API 27/29 y lectura de recursos en Compose. Los temas se separan por versión Android.
- Conservada y validada la actualización local a AGP 9.5.0. Alineadas las dependencias Ktor del servicio de archivos con el backend.

### Aplicación Android y API

- Conectados los formularios existentes de registro/login con cuentas PostgreSQL, navegación por rol, perfil y cierre de sesión; se conservan las demostraciones y la emergencia sin sesión.
- Añadidas contraseñas PBKDF2-HMAC-SHA256 con sal aleatoria, JWT con sesión persistida y revocable, consentimiento de datos/ubicación y validación de propietario/rol.
- Añadido `NonnoApplication` con clientes y runtime de producción; sesiones Android cifradas con Keystore y exclusión de sesión, solicitudes privadas y audio del respaldo automático.
- Integrados los contratos `/v1/requests` y `/v1/solicitudes` mediante un adaptador de categorías, fechas y metadatos. Recuperación autorizada por operación y conservación de aceptación atómica, transiciones e idempotencia.
- Conectados Room/WorkManager a sesión y transporte reales, con reintentos sin duplicación y recuperación después de perder la respuesta del servidor.
- Montado el servicio privado de audio/fotos con JWT compartido. PostgreSQL valida propiedad, tipo y estado del audio y lo asocia en la transacción de creación; lectura solo por dueño o voluntario asignado.
- Conectados búsqueda aproximada con consentimiento, ubicación temporal/radio del voluntario, aceptar/descartar, tareas asignadas y calificación de servicios finalizados.
- Conectados eventos WebSocket a ambos roles, reconexión y recuperación REST; el servidor comprueba expiración y revocación durante la conexión.
- Añadida cola de notificaciones confirmada junto con solicitud/evento, tokens de dispositivos cifrados, deduplicación e intentos por dispositivo. Transporte FCM HTTP v1 y recepción Android configurables, con permiso y acceso desde la notificación. Sin Firebase configurado, los trabajos quedan pendientes y REST/WebSocket siguen disponibles.

### PostgreSQL, Docker y operación

- Añadida V8 para referencia/consentimiento, operación/extensión de archivos y avisos de finalización, sin editar V1–V7 ni recrear tablas existentes.
- Añadido adaptador de archivos al esquema compartido V5/V8, preservando las claves de almacenamiento anteriores. La migración independiente de la biblioteca se mueve fuera del descubrimiento automático de Flyway para evitar colisión con V1.
- Añadido Compose en la raíz, ejemplo de entorno sin secretos, volumen privado persistente y configuración de archivos/FCM para desarrollo y despliegue futuro. Se excluyen credenciales, datos privados y artefactos temporales de Git y del contexto Docker.
- Añadidas trazas `X-Request-ID` en respuestas/logs sin contraseñas, tokens o cuerpos. Correlación de llamadas HTTP/WebSocket con solicitudes y eventos SQL.
- Añadidos `tests/scripts/verify-local.py` y `scripts/local-backup.py`: pruebas reales de API, audio y buscador; respaldo consistente de BD y archivos, restauración en base aislada, comprobación de SHA-256 y arranque del backend restaurado.

### Documentación y validación

- Añadida [guía corta desde cero](../EJECUTAR_PROYECTO.md): requisitos, Docker, `.env`, sincronización de Gradle, ejecución Android y `adb reverse` para conectar el dispositivo a la API local. Documentado cómo repetir el enlace después de reiniciar el emulador.
- Eliminado `PLAN_TEMPORAL_INTEGRANTE_5.md`; consolidada la entrega en [INTEGRANTE_5.md](INTEGRANTE_5.md), con contratos, configuración futura, instrucciones y evidencias. Actualizados README y documentación de backend, esquema SQL, despliegue y archivos.
- 160 pruebas aprobadas sin fallos ni omisiones: 96 unitarias Android, 28 backend/PostgreSQL, 13 de archivos y 23 instrumentadas en emulador. Incluyen actualización V7→V8 conservando datos/checksums, login/navegación/logout y sincronización Room→API→PostgreSQL.
- Compilación debug y release sin firmar correctas; Lint debug y vital release sin errores. Verificadas llamadas reales, aceptación concurrente, privacidad de audio, eventos por cursor, buscador y restauración de datos/archivos.
- VPS/HTTPS público, entrega real de FCM y firma final quedan sujetos a configuración externa; el alcance acordado y validado es local con Docker.

## 2026-10-29 — Integración del adulto mayor y emergencia; compatibilidad SMS

### Integración local

- Se combinó `origin/main` con `ramaAn` en el commit `0298db4`. Se incorporó el módulo de emergencia de Adrian: persistencia Room local, contactos/configuración, motor de SMS, estados por destinatario, permisos, actividad, widget, documentación y pruebas.
- Se resolvieron conflictos en `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `MainMenuPlaceholder.kt`, `AppNavigation.kt` y `gradle/libs.versions.toml`. Se conservaron las entradas debug del adulto mayor y emergencia, sus permisos/servicios/receivers y dependencias de ambos módulos.
- Después de resolver el merge, `:app:assembleDebug` y `:app:testDebugUnitTest` finalizaron con `BUILD SUCCESSFUL`.

### Incidencia SMS y solución

- En el Xiaomi Redmi 13, el permiso aparecía concedido y había una SIM activa, pero el SOS era rechazado con «Línea SMS no disponible» y la configuración mostraba «Este dispositivo no ofrece telefonía SMS».
- La causa estaba en `AndroidSimLineProvider`: se usaba `FEATURE_TELEPHONY_MESSAGING` como bloqueo previo y la ROM no anuncia esa característica, así que el código no llegaba a consultar `SubscriptionManager`.
- Se cambió solo esa detección a `FEATURE_TELEPHONY`. El resto del flujo de selección de SIM, permisos, `SmsManager` y envío se conservó.
- `:app:testDebugUnitTest` pasó tras el cambio. Anthony instaló la versión en el Xiaomi y confirmó manualmente que SOS funciona con su SIM activa. La validación cubre ese dispositivo y escenario, no todos los modelos u operadores.

### Estado del módulo del adulto mayor — Anthony (Integrante 2)

- Inicio y categorías de ayuda accesibles; formulario para escribir o grabar solicitud, escuchar/regrabar audio, consentimiento de ubicación y validaciones.
- Persistencia local de solicitudes con Room y audio privado; pantallas de solicitudes guardadas, activas, historial y detalle. La confirmación local se distingue de la confirmación remota.
- Sincronización Android preparada con WorkManager, reintentos e identificador de operación estable; aún requiere contrato final y conexión a API/sesión reales.
- Agenda separada de solicitudes con recordatorios locales, fecha/hora, alarmas, edición/eliminación y lectura TTS.
- Tema claro legible, colores originales de categorías y fondo decorativo celeste inspirado en referencias. Se ajustaron zona inferior, avatar, línea del panel de envío y duplicación del mensaje de validación.
- `:files-service` es biblioteca Ktor preparada para archivos privados; aún no está montada en el backend.
- La actividad `src/debug` sirve para demostración local y no representa autenticación, servidor ni comunicación real con voluntarios.

### Responsabilidades para la integración completa

| Integrante | Acciones pendientes de su responsabilidad | Coordinación | Criterio para cerrar |
|---|---|---|---|
| **1 — Fabio** | Conectar login/registro, sesión/JWT y navegación real por rol. Proveer URL/API, sesión vigente, dependencias del `AdultoMayorRuntime` y aislamiento/cierre de sesión. Añadir las entradas finales de voluntario y emergencia. | Con Anthony: contrato de sesión y ciclo de vida de repositorio/agenda. Con Andre: claims, expiración y `401`. Con Juan/Adrian: navegación por rol. | Cada usuario entra a su módulo con sesión real; cerrar sesión limpia datos/trabajos privados. Emergencia local sigue disponible conforme al diseño del módulo. |
| **2 — Anthony** | Mantener solicitudes, audio/ubicación, Room, recordatorios y sincronización. Adaptar `SolicitudesApi`, DTO/mapeos y reconciliación al contrato acordado. Conectar cambios/calificación de Juan. Coordinar esquemas/permisos compartidos sin asumir el módulo ajeno. | Con Andre: rutas, payload, estados, idempotencia, paginación y archivos. Con Fabio: sesión y propietario. Con Juan: callback/Flow de cambios y calificación. Con Adrian: manifiesto, permisos y Room. | Solicitud de texto/audio se guarda localmente y se sincroniza exactamente una vez; reintentos recuperan resultado y muestran estado remoto. Agenda queda por usuario. |
| **3 — Juan** | Conectar módulo Android de voluntario a sesión real; integrar búsqueda, aceptación/descarte, tareas, calificación del adulto mayor, eventos WebSocket/FCM y recuperación REST tras reconexión. | Con Fabio: sesión/navegación. Con Anthony: actualización de solicitudes y calificación. Con Andre: endpoints, autorización, eventos y notificaciones. | Voluntario real puede aceptar una solicitud disponible; adulto mayor ve cambios y solo califica una solicitud propia finalizada. |
| **4 — Adrian** | Módulo base de emergencia ya está en `main` y `ramaAn`. Completar punto de entrada en navegación definitiva y verificar widget, configuración, estados del SMS y permisos en dispositivos reales. Mantener el flujo local independiente de backend. | Con Fabio: acceso desde navegación final. Con Anthony: convivencia de Room/manifiesto y confirmación de la corrección SMS en la integración. Adrian conserva propiedad del módulo de emergencia. | SOS y widget se prueban con SIM física, errores por destinatario visibles, datos sobreviven reinicio y no interfieren con agenda/solicitudes. |
| **5 — Andre** | Definir/implementar contrato final de solicitudes en Ktor/PostgreSQL, autorización, idempotencia, transiciones, ubicación y eventos. Montar `:files-service` o proporcionar solución acordada de archivos de audio. | Con Anthony: DTO, verbos/rutas, errores, audio e idempotencia. Con Juan: aceptación/calificación/eventos. Con Fabio: JWT/claims. | Pruebas de API verifican propietario/rol, creación idempotente, transiciones válidas, eventos y acceso privado a audio; la app Android sincroniza contra el servidor real. |

### Orden de integración sugerido

1. Acordar ejemplos JSON, JWT, rutas, estados, errores, ubicación, `operationId` y audio entre Fabio, Anthony, Juan y Andre.
2. Fabio conecta sesión real y navegación; mantener demostraciones debug separadas.
3. Andre termina API/persistencia; Anthony adapta Room/Retrofit/Worker y valida sin red, reintentos y sesión expirada.
4. Andre monta archivos privados; Anthony comprueba carga, asociación y descarga de voz autorizada.
5. Juan conecta voluntario, cambios y calificación. Adrian termina navegación/widget y pruebas de emergencia. Cada uno mantiene sus archivos/validaciones de dominio.
6. El equipo ejecuta compilación, unitarias, instrumentadas con dispositivo, pruebas de API y recorrido manual integrado antes de desplegar.
7. Integrar por PR pequeño; cambios en navegación, Gradle, manifest o esquemas Room se revisan con responsables de esos archivos.

### Estado remoto

- El commit `7312b3b` subió la corrección SMS y la documentación a `ramaAn` y luego avanzó `main`; al cerrar esta entrada, `origin/ramaAn` y `origin/main` apuntan a ese commit.
- Esta entrada concentra el registro previamente mantenido en `docs/integrante-2-anthony/RESUMEN_TRABAJO_ANTHONY.md`. El changelog queda como registro de avances del equipo; el documento duplicado de Anthony se retira.

---

# Historial de cambios

## 2026-10-25 — Integración local de autenticación y voluntariado

- Se combinaron las dependencias de navegación, MapLibre y búsqueda sin retirar las de ninguno de los bloques.
- Se conservó la bienvenida como inicio y se añadió un acceso explícito a la demostración del voluntario, con su menú provisional, proveedor de mapas y navegación de regreso. Este acceso no inicia sesión.
- Se conservaron las entradas de Fabio y del integrante 3 en este historial.
- La autenticación real y la integración por roles siguen pendientes.

## 2026-10-25 — Pantallas de autenticación Android — Fabio

### Implementado

- Pantalla de bienvenida con logo NONNO.
- Pantalla de inicio de sesión con validación de correo y contraseña.
- Pantalla de registro con selección de adulto mayor o voluntario.
- Validaciones de nombre, correo, teléfono, contraseña, confirmación y consentimiento.
- Tarjetas ilustradas para seleccionar el rol.
- Navegación entre bienvenida, inicio de sesión y registro.
- Componentes compartidos de fondo decorativo, logo e iconos.
- Colores y tipografía comunes para las pantallas de autenticación.
- Incorporación de Navigation Compose al catálogo de dependencias.

### Reorganización

- Se trasladaron Color.kt, Theme.kt y Type.kt desde ui/theme a core/ui/theme.
- Se actualizaron los paquetes y las referencias del tema.

### Verificación

- Compilación Kotlin de Android completada correctamente.
- Comprobación manual de las pantallas y los avisos temporales en el emulador.

### Pendiente

- Conectar registro e inicio de sesión con la API.
- Implementar autenticación y creación de cuentas reales.
- Completar el contenido de privacidad y su integración con consentimientos.

## 2026-10-25 — Primer avance del integrante 3

### Backend: búsqueda, descartes y calificaciones

- Se implementó búsqueda cercana por radio y categoría, con paginación y consentimiento de ubicación. Las posiciones aproximadas protegen la descripción, identidad y coordenadas exactas antes de aceptar una solicitud.
- Se añadieron descartes personales idempotentes, sin cancelar solicitudes ni afectar a otros voluntarios, y calificaciones de servicios finalizados: solo puede calificar el adulto mayor propietario, una vez, con puntuación de 1 a 5 y comentario opcional.
- Se reutilizó el esquema existente sin modificar migraciones aplicadas. Se conservaron autenticación JWT, detalle privado y aceptación atómica del backend de solicitudes.

### Android: módulo del voluntario y navegación

- Se añadieron repositorio, ViewModel y flujos de búsqueda, filtros, lista, detalle, aceptación, descarte y tareas asignadas, con estados de carga, error y lista vacía y manejo de conflictos al aceptar.
- El módulo utiliza solicitudes ficticias identificadas como demostración. El cliente REST HTTPS queda preparado para recibir una sesión real; mapa, GPS y búsqueda de direcciones utilizan servicios reales.
- El inicio muestra un menú principal provisional con el botón «Probar módulo del voluntario» y regreso al menú. El mapa queda dentro del módulo para su posterior integración en la navegación definitiva.

### Mapas, ubicación y direcciones

- Se integró MapLibre Native con OpenStreetMap, atribución visible y enlazada, identificación propia y caché HTTP, sin claves de Google Maps ni configuración de facturación.
- Se añadió ubicación actual puntual con permisos precisos o aproximados y manejo de permisos denegados o posición no disponible, sin seguimiento en segundo plano. Los marcadores conservan posiciones aproximadas hasta la aceptación autorizada.
- Se sustituyeron los campos de coordenadas por un selector de pantalla completa con pin central: permite mover el mapa, usar la ubicación actual, confirmar o cancelar sin cambiar la zona anterior.
- El buscador Nominatim funciona por botón y presenta una lista de resultados. Elegir una dirección centra el mapa y permite ajustar el pin antes de confirmar, sin autocompletado ni consultas al mover el mapa.
- Se creó un gateway común con consultas espaciadas, caché persistente, identificación, proveedor configurable y manejo de fallos. La ruta principal exige autenticación; el servidor de prueba escucha únicamente en localhost.
- Se separó MapLibre mediante contratos neutrales de cámara, puntos, marcadores y eventos e inyección desde MainActivity. Un futuro proveedor Google Maps podrá añadirse conservando las pantallas y el selector.

### Diseño y comportamiento de las pantallas

- Se adaptó la estética a las capturas Canva: blanco y celeste, títulos azul marino, botones azules y detalles pastel. Se añadieron cabecera ilustrada, ondas, sol, hojas y emblema, conservando NONNO y fijando el estilo claro. Se retiró la franja decorativa sobre la navegación inferior.
- El mapa incorpora un panel deslizable de solicitudes que sube casi hasta el borde superior y oculta la cabecera. Al bajarlo reaparecen cabecera y mapa; la navegación inferior y la atribución permanecen visibles.
- Lista y Mis tareas utilizan una pantalla independiente con desplazamiento normal, detalle propio y regreso explícito al mapa. Atrás respeta los niveles y el mapa vuelve con el panel bajo.
- Se separaron estilos, ilustraciones, lista, contenido del mapa y menú provisional en archivos propios para facilitar cambios de diseño e integración.

### Ejecución local, verificación y documentación

- Se configuraron SDK Android y JDK 21 completo, evitando el JRE de VS Code sin las herramientas necesarias. Se compiló e instaló la APK de depuración en el celular mediante ADB.
- Se añadió probar-buscador.cmd para instalar la app, configurar la conexión USB y arrancar el gateway local. HTTP se permite únicamente en localhost para debug; este modo requiere PC, USB e internet.
- La verificación final Android completó compilación, siete pruebas unitarias y Lint. El backend inicial pasó 19 pruebas con PostgreSQL temporal; tras añadir el buscador pasaron 21 pruebas y se omitieron cuatro de integración por no disponer de PostgreSQL en esa ejecución. Se comprobó una consulta real de direcciones en Arequipa.
- Se actualizaron README, guías del backend, plan compartido, docs/INTEGRANTE_3.md y docs/MAPAS.md con contratos, privacidad, instrucciones de prueba y cambio futuro del proveedor. Docker conserva la caché del buscador.

### Pendientes de integración

- Conectar sesión, roles y navegación definitiva del integrante 1 y archivos/audio del integrante 2. La demostración aún no representa un flujo completo con usuarios reales.
- Añadir el formulario Android de calificación, integrar el selector en el formulario del adulto mayor y conectar FCM, WebSocket Android y recordatorios según los responsables del equipo.
- Publicar backend y gateway con HTTPS para utilizarlos sin PC ni USB y completar la validación manual de interfaz, gestos, GPS y permisos en dispositivos. Se mantiene MapLibre; Google Maps queda como alternativa futura.

## 2026-10-24 — Limpieza de la plantilla Android

- La pantalla inicial muestra el nombre del proyecto desde `strings.xml`; se retiró el saludo genérico de Android.
- Se eliminaron dos pruebas de ejemplo que no verificaban comportamiento de NONNO y comentarios de plantilla sin uso en el tema Compose.
- Se revisaron los archivos Kotlin actuales de `app/` y `backend/` en busca de código sin uso, marcadores pendientes y validaciones ausentes. La aplicación Android continúa siendo una base de Compose; sus funcionalidades planificadas aún deben implementarse.
- La compilación Android no pudo comprobarse en este equipo porque no hay SDK Android configurado; la revisión de estos cambios fue estática.

## 2026-10-24 — Esquema comunitario completo y migración Docker

- Se revisaron los dos entregables PDF referenciados por el plan. `V4` añade usuarios, perfiles por rol, consentimiento y sesiones, y enlaza las solicitudes existentes mediante claves foráneas sin borrar sus datos. Las cuentas heredadas quedan `MIGRATED` y sin credenciales de inicio de sesión.
- `V5` prepara archivos privados del VPS, fotos de perfil y notas de voz con límites de tamaño y formato. Las relaciones compuestas impiden asociar archivos de otra persona o de otro tipo. La base admite descripción vacía para un futuro flujo solo con audio; la API textual actual continúa validando texto.
- `V6` añade ubicación temporal e intereses del voluntario, descartes personales, la vista de ubicación aproximada `request_discovery`, calificaciones limitadas a servicios finalizados y reportes de incidentes. `V7` añade dispositivos FCM, trabajos de notificación deduplicables e intentos de entrega.
- PostgreSQL contiene 18 tablas de aplicación y una vista. Los contactos, grupos, configuración, activaciones y resultados de SMS siguen siendo datos locales Android, conforme al requisito de operar sin internet. El esquema completo, relaciones y límites de integración están en `backend/SCHEMA.md`.
- Las siete migraciones se copiaron a `sql/`. Los Compose de desarrollo y despliegue mantienen PostgreSQL y Ktor en contenedores; `migrate` aplica automáticamente los SQL montados antes de iniciar la API, incluso con un volumen existente. Ktor vuelve a validar Flyway al arrancar.
- Se actualizaron los tokens locales de prueba para crear cuentas y perfiles compatibles con las nuevas claves foráneas. Las 15 pruebas del backend pasan con PostgreSQL de prueba y comprueban migraciones, roles, propiedad de archivos, calificaciones, notificaciones y sincronía entre los SQL de Flyway y Docker.
- Se probó Docker sobre el volumen existente y sobre una base vacía: en ambos casos `migrate` terminó antes que Ktor; la base nueva recibió siete migraciones y 18 tablas. También se verificó por HTTP una creación (`201`), su reintento (`200`) y cancelación. Las rutas de identidad, archivos, búsqueda, calificaciones y FCM todavía requieren sus servicios de aplicación.

## 2026-10-24 — Copia del esquema SQL

- Se añadió `sql/` en la raíz con copias idénticas de `V1__requests.sql`, `V2__request_events.sql` y `V3__request_text_constraints.sql` para consulta y resguardo.
- La guía `sql/README.md` identifica las migraciones de `backend/src/main/resources/db/migration/` como fuente de verdad. Esta copia solo contiene el esquema; los respaldos de datos se hacen con `backend/deploy/backup.sh`.
- No cambió la estructura de PostgreSQL ni se añadió una migración nueva.

## 2026-10-24 — Base del backend de solicitudes (integrante 5)

### Organización y arranque

- Se añadió `backend/` como módulo Kotlin/JVM independiente del APK Android y se registró en `settings.gradle.kts`. Las versiones de sus dependencias se incorporaron al catálogo Gradle compartido.
- Se configuró Ktor con rutas, servicio de dominio y repositorio PostgreSQL. Hikari administra las conexiones y Flyway valida y aplica migraciones antes de que el servidor reciba solicitudes.
- `GET /health/live` indica que el proceso responde; `GET /health/ready` comprueba PostgreSQL. El host local predeterminado es `127.0.0.1` y los secretos se reciben por variables de entorno.

### Esquema PostgreSQL

- `V1__requests.sql` creó `requests` con UUID de solicitud, dueño y operación, categoría, descripción, coordenadas, estado, voluntario opcional y fechas con zona horaria. La restricción única `(owner_id, operation_id)` sostiene los reintentos idempotentes; otras restricciones verifican estados, asignación y coordenadas. Los índices atienden listados propios y solicitudes pendientes.
- `V2__request_events.sql` añadió `request_events`, ligado por clave foránea a `requests`, con secuencia creciente, UUID de evento, estado y fecha. Se añadieron índices para historial por solicitud y tareas asignadas al voluntario.
- `V3__request_text_constraints.sql` convirtió campos de texto de longitud fija a `TEXT` con verificaciones explícitas de formato y tamaño. Se conservaron las migraciones ya aplicadas, sin reescribir `V1`.
- No existen todavía tablas de usuarios, archivos, ubicación de búsqueda o calificaciones: sus responsables deben definirlas. Los UUID de participantes aún no pueden tener claves foráneas hacia usuarios.

### API y reglas de negocio

- `POST /v1/requests` crea solicitudes de adultos mayores. Un reintento con el mismo identificador de operación y contenido devuelve la misma solicitud (`200`); la reutilización con otro contenido devuelve `409`.
- `GET /v1/requests` pagina solicitudes propias o asignadas; `GET /v1/requests/{id}` protege descripción y ubicación exacta frente a terceros. Los cambios de estado están disponibles en `PUT /accept`, `/cancel` y `/finish` sobre cada solicitud.
- El servicio valida rol, categoría, descripción, coordenadas, paginación y transiciones. La aceptación usa una actualización condicional en PostgreSQL: dos voluntarios concurrentes no pueden quedarse con la misma solicitud.
- La API exige JWT HS256 con emisor, audiencia, expiración, `sub` UUID y rol. El generador `devToken` está en las fuentes de prueba y sirve solo para ejecución local; la identidad definitiva depende del integrante 1.
- Los errores conocidos tienen códigos y estados HTTP estables. La API no acepta que el cliente indique dueño o voluntario en el JSON de creación.

### Eventos y despliegue

- Cada cambio inserta un evento en la misma transacción que actualiza la solicitud. El WebSocket autenticado `/v1/requests/events?after=<sequence>` lee eventos confirmados y permite reanudar la lectura. Se aplican reglas de visibilidad por participante; los bloqueos de transacción ordenan los eventos que comparte un usuario. Un cursor inválido cierra la conexión. El estado final se consulta por REST.
- `backend/deploy/` prepara el contenedor JVM, PostgreSQL persistente, Nginx con TLS, variables de entorno, salud y scripts de respaldo/restauración. No se ha desplegado en un VPS porque aún faltan servidor, dominio, certificado y contrato JWT final.

### Verificación y límites

- Las pruebas JUnit 5 cubren configuración, salud, validaciones, autorización, privacidad, reintentos, estados, concurrencia, migraciones, eventos y WebSocket con PostgreSQL de prueba. Las pruebas de integración crean y eliminan un esquema temporal.
- Se compiló y ejecutó el backend localmente. Se comprobó una creación real, su reintento sin duplicado y una cancelación; la salud respondió `200`. Se validó la configuración Compose y la sintaxis de los scripts, y se ensayó una restauración local en otra base. La medición de 30 lecturas secuenciales locales dio percentil 95 de 106 ms; no representa una prueba de carga ni acredita el objetivo del VPS.
- La app Android sigue siendo la plantilla inicial de Compose. No se ha verificado su compilación en este entorno porque falta el SDK Android. Las interfaces, el SMS, las notas de voz, la búsqueda, las calificaciones y FCM requieren los bloques de los integrantes correspondientes.

### Documentación

- Se creó el README de la raíz para explicar estructura, arranque, pruebas y estado real del proyecto. Los detalles de API y base permanecen en `backend/README.md` y `backend/SCHEMA.md`.
- `docs/` conserva el plan del equipo y este historial. Se retiró el contrato Markdown anterior de `docs/` y su contenido vigente quedó resumido en la guía del backend. Se eliminó el duplicado del plan que estaba en la raíz.
