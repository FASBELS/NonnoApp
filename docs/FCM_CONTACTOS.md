# Solicitudes de personas de confianza

El voluntario conserva el formulario de DNI del adulto mayor, DNI propio y celular.
`Solicitar código` crea una solicitud persistente. La notificación no contiene el
código: abre el detalle de la solicitud en la cuenta destinataria.

Ruta del adulto mayor: **Inicio → Emergencia → Personas de confianza → Por confirmar
→ Ver solicitud → Mostrar código**. El acceso también está en Preparar mi ayuda.

El código dura diez minutos desde que el adulto mayor lo muestra por primera vez.
Solo ese adulto mayor puede consultarlo y solo el voluntario solicitante puede
validarlo. Tiene cinco intentos y un solo uso. La solicitud permanece siete días;
si el código vence, se cancela y se crea una solicitud nueva. Rechazar la solicitud
impide usar su código. El DNI del adulto mayor debe estar registrado previamente
en Personas de confianza. No se consulta RENIEC.

## Configuración de Firebase pendiente

1. Crea un proyecto en Firebase y registra una app Android con paquete
   `com.example.nonnoapp`. Descarga su `google-services.json`.
2. Este proyecto ya admite recursos Firebase mediante propiedades Gradle.
   Usa esta configuración de propiedades con los archivos Gradle actuales:
   no agregues otro `id("com.android.application")`, porque ya está declarado
   mediante `alias(libs.plugins.android.application)`. Tampoco hace falta añadir
   el plugin `com.google.gms.google-services` para este método.
   En `%USERPROFILE%\.gradle\gradle.properties` agrega los siguientes valores
   tomados del JSON, del cliente Android cuyo paquete coincida:

   ```properties
   nonno.firebaseAppId=valor_de_client.client_info.mobilesdk_app_id
   nonno.firebaseApiKey=valor_de_client.api_key.current_key
   nonno.firebaseProjectId=valor_de_project_info.project_id
   nonno.firebaseSenderId=valor_de_project_info.project_number
   ```

   `nonno.firebaseAppId` es `client_info.mobilesdk_app_id`: tiene formato
   `1:NUMERO:android:IDENTIFICADOR`. No es el nombre del paquete, el Project ID
   ni la API key. Copia los valores completos, sin comillas. En el JSON,
   `client` y `api_key` son listas; elige el cliente cuyo
   `client_info.android_client_info.package_name` sea `com.example.nonnoapp`.

   `app/build.gradle.kts` debe conservar `resValues = true` dentro de
   `android { buildFeatures { ... } }`. AGP 9 desactiva esta función por defecto,
   y Firebase necesita esos recursos generados por las llamadas `resValue`.
   La compilación sin propiedades Firebase no detectaba esta omisión.

   Con este método, guardar `google-services.json` en `app/` no lo procesa
   automáticamente: la app usa las cuatro propiedades anteriores. El JSON
   sirve como referencia para copiarlas. No mezcles este método con el plugin
   Google Services, que también genera los mismos recursos.

   Google Maps se configura por separado mediante `NONNO_MAPS_API_KEY` y el
   metadato `com.google.android.geo.API_KEY`; no utiliza estas propiedades
   Firebase. Mantén las claves restringidas a sus APIs correspondientes.

   No agregues estos ejemplos literalmente. No hace falta Firebase Authentication,
   Firestore ni configurar SMS. Después de poner estos datos, recompila e instala:

   ```powershell
   .\gradlew.bat :app:installDebug
   ```

   El archivo se llama `gradlew.bat` (con punto), no `gradlew\.bat`. Ejecuta el
   comando desde la raíz de NonnoApp, con el celular conectado por USB y la
   depuración USB autorizada. No hace falta borrar la caché ni ejecutar clean
   para resolver los dos errores de configuración anteriores.

3. Habilita **Firebase Cloud Messaging API (HTTP v1)** en el proyecto. En
   Configuración del proyecto → Cuentas de servicio, genera una clave privada.
   Guarda el JSON solo en el servidor; para Docker local, usa
   `.secrets/firebase-service-account.json`, carpeta ignorada por Git.
   La cuenta debe tener permiso para enviar mensajes FCM en el mismo proyecto.
4. El contenedor ya monta `.secrets` en `/run/nonno-secrets`. En la terminal que
   uses para levantar Docker, define la ruta dentro del contenedor:

   ```powershell
   $env:NONNO_FCM_SERVICE_ACCOUNT='/run/nonno-secrets/firebase-service-account.json'
   docker compose up -d --force-recreate backend
   ```

   La variable de esta terminal tiene prioridad sobre `.env`; no hace falta editarlo.
   En Railway o AWS monta el archivo como secreto y configura esa variable con su
   ruta real. Mantén estables `NONNO_EMERGENCY_KEY` (o el secreto JWT utilizado por
   defecto) y la clave de cifrado de dispositivos entre reinicios.
5. Abre Nonno con la cuenta del adulto mayor y permite las notificaciones.
   La app registra su dispositivo al entrar y permite activar avisos desde
   Personas de confianza. Ambos teléfonos necesitan acceso al mismo servidor.
   Para probar por USB en este equipo:

   ```powershell
   adb reverse tcp:8088 tcp:8088
   ```

## Comprobación manual con Firebase configurado

- Juan registra su DNI en Personas de confianza.
- Anthony completa el formulario y pulsa Solicitar código.
- Con Nonno en segundo plano, Juan recibe el aviso. Ver solicitud abre el detalle.
- Borrar el aviso no borra la solicitud: sigue en Personas de confianza.
- Juan muestra el código y se lo comparte a Anthony. Confirmar vínculo actualiza
  los contactos en ambas cuentas.
- Rechazar, código incorrecto, código vencido y código ya utilizado no crean vínculos.
- Si se deniegan notificaciones o Firebase no está configurado, se puede completar
  el flujo abriendo Personas de confianza; no se garantiza la entrega del aviso.
- Si Android fuerza la detención de Nonno, vuelve a abrirla para recibir avisos.

## Referencias

- https://firebase.google.com/docs/cloud-messaging/android/get-started
- https://firebase.google.com/docs/cloud-messaging/android/receive-messages
- https://firebase.google.com/docs/cloud-messaging/send/v1-api
- https://developer.android.com/build/releases/agp-9-0-0-release-notes

La migración V11 invalida códigos SMS antiguos todavía pendientes; conserva los
vínculos y las cuentas existentes. Los códigos nuevos no se guardan en texto claro.
