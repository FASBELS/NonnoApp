# Avance del integrante 3

> Registro técnico del módulo. Para ejecutar la versión integrada, utiliza [la guía actual](../EJECUTAR_PROYECTO.md); las demostraciones y el gateway independiente descritos en el historial fueron retirados. La organización vigente está en [ESTRUCTURA.md](ESTRUCTURA.md).


Fecha: 25/10/2026. Incluye búsqueda cercana, descartes personales y calificaciones en Ktor; mapa MapLibre/OpenStreetMap, ubicación del dispositivo, lista, vista previa, detalle privado, aceptación y tareas asignadas en Android.

## Contratos backend

Todas las rutas requieren el JWT existente. El usuario y rol proceden del token. Se reutilizan las tablas de V4 y V6 sin modificar migraciones aplicadas.

| Método y ruta | Rol | Resultado |
|---|---|---|
| `GET /v1/volunteer/nearby?latitude=-12.0464&longitude=-77.0428&radiusKm=10&category=compras&limit=20&offset=0` | VOLUNTEER | `200`, solicitudes pendientes no descartadas |
| `PUT /v1/volunteer/dismissals/{requestId}` | VOLUNTEER | `204`, descarte personal |
| `POST /v1/requests/{requestId}/rating` | ELDER propietario | `201`, calificación de su solicitud finalizada |
| `GET /v1/volunteer/ratings?limit=20&offset=0` | VOLUNTEER | `200`, calificaciones recibidas por el usuario autenticado |

Ejemplo de búsqueda:

```json
{
  "items": [{
    "id": "e682b044-ceaf-4d1d-a830-e17961172ee8",
    "category": "compras",
    "approximateLocation": {"latitude": -12.05, "longitude": -77.04},
    "approximateDistanceKm": 0.503,
    "createdAt": "2026-10-25T15:00:00Z"
  }],
  "limit": 20,
  "offset": 0
}
```

Radio 1–100 km, latitud −90–90, longitud −180–180, límite 1–50, offset 0–10000. La categoría es opcional, de 1–40 caracteres; se compara exactamente después de recortar espacios. El catálogo compartido está pendiente. Valores no finitos y parámetros mal formados producen `400`. Orden: distancia, fecha descendente y UUID.

La distancia y el radio usan coordenadas redondeadas a dos decimales de `request_discovery`, evitando inferir coordenadas exactas mediante búsquedas repetidas. El límite del radio también es aproximado. No se exponen descripción, dueño ni posición exacta. El centro de búsqueda no se guarda en `volunteer_locations`.

Se requiere un consentimiento `LOCATION_SHARING` aceptado y sin revocar del voluntario; si falta devuelve `403`. Se omiten solicitudes de adultos mayores sin ese consentimiento. El integrante 1 debe integrar su gestión real. `devToken` no crea consentimientos: una búsqueda vacía o `403` puede ser correcta. No se añadió una ruta provisional que conceda consentimiento.

El descarte se guarda en `request_dismissals` sin cambiar `requests` ni afectar a otros voluntarios. Repetirlo mientras la solicitud sigue pendiente devuelve `204`; si fue aceptada o cerrada devuelve `409`. No se incluye restaurar descartes.

Cuerpo de calificación:

```json
{"score": 5, "comment": "Gracias por la ayuda"}
```

`score`: entero 1–5. `comment`: opcional, hasta 1000 caracteres tras recortar espacios; vacío se guarda como `null`. Respuesta:

```json
{
  "requestId": "e682b044-ceaf-4d1d-a830-e17961172ee8",
  "score": 5,
  "comment": "Gracias por la ayuda",
  "createdAt": "2026-10-25T16:00:00Z"
}
```

La solicitud se bloquea durante validación e inserción. Una solicitud ajena o inexistente devuelve `404`; una no finalizada o ya calificada devuelve `409`. La restricción única y el trigger PostgreSQL conservan la protección de participantes y estado. No se incluye editar calificaciones. La consulta devuelve `{items, limit, offset}` y solo expone calificaciones del propio voluntario, sin identificadores del adulto mayor.

Errores compartidos: `400 INVALID_REQUEST`, `401 UNAUTHORIZED`, `403 FORBIDDEN`, `404 REQUEST_NOT_FOUND`, `409 REQUEST_CONFLICT`, con JSON `code` y `message`.

## Android

Código en `android/src/main/java/com/example/nonnoapp/volunteer/`:

- `VolunteerRepository`: contrato y modelos Android independientes del backend.
- `HttpVolunteerRepository`: REST HTTPS, JWT recibido desde la sesión, paginación, tiempos máximos y mensajes por error. Usa `HttpURLConnection` hasta que el integrante 1 consolide Retrofit; no incluye credenciales persistidas ni renovación.
- `DemoVolunteerRepository`: solicitudes ficticias en memoria con filtros, aceptación y descartes locales.
- `VolunteerViewModel`: estado observable, bloqueo de operaciones simultáneas y manejo del conflicto de aceptación.
- `VolunteerScreen`: elección visual de zona, radio y categoría, lista, vista previa, aceptación, descarte y tareas asignadas. No muestra ni solicita coordenadas.
- `LocationPickerDialog`: selector reutilizable de punto con pin fijo, mapa desplazable, ubicación actual, confirmación y cancelación.

La entrada abre **demostración**, indicada en pantalla. El mapa y la ubicación son reales; las solicitudes son ficticias y sus cambios viven en memoria. No usa sesión real ni escribe en el backend. Al usar la ubicación o confirmar una zona con el selector de pin, se reubican únicamente los ejemplos pendientes; las tareas ya aceptadas conservan su posición.

Antes de aceptar se ocultan descripción y ubicación exacta. Tras aceptar se muestra el detalle devuelto por el servidor. Tareas asignadas usa `GET /v1/requests`, detalle `GET /v1/requests/{id}` y aceptación `PUT /v1/requests/{id}/accept`. `404/409` retiran la tarjeta obsoleta y muestran un mensaje. La actualización es manual. Cancelar y finalizar siguen correspondiendo al adulto mayor.

Integración desde la navegación autenticada, con un repositorio estable por sesión:

```kotlin
val repository = remember(sessionId, apiUrl) {
    HttpVolunteerRepository(apiUrl) { sessionProvider.accessToken }
}
VolunteerScreen(repository = repository)
```

`sessionId`, `apiUrl` y `sessionProvider` representan dependencias que debe entregar el integrante 1. El proveedor devuelve el token vigente. Al cerrar sesión se debe retirar la pantalla y su ViewModel de navegación para limpiar información privada. Usar un propietario de ViewModel por sesión/pantalla. No incluir tokens en código, intents ni archivos versionados.

El cliente exige HTTPS y no sigue redirecciones. La API local del README usa HTTP: para probar el cliente real hace falta un proxy HTTPS con certificado confiable. No se habilitó tráfico HTTP global en Android.

## Pendiente de integrar

| Responsable | Pendiente |
|---|---|
| 1 con 3 | Sesión real, renovación, navegación por rol, consentimiento, configuración de URL y sustitución de demostración. Consolidar Retrofit y dependencias. |
| 2 con 3 | Formulario y visualización Android de calificaciones; incorporarlo al finalizar. El backend ya está preparado. |
| 3 | Validar en dispositivos reales el mapa MapLibre/OpenStreetMap y la ubicación por LocationManager. Permisos, alternativa de lista y selector visual con pin ya implementados. |
| 3 | Dispositivos, FCM, notificaciones, recordatorios y WebSocket con recuperación REST. |
| 1 con 3 | Disponibilidad, intereses, catálogo y verificación declarativa del perfil. La búsqueda actual no aplica disponibilidad ni intereses guardados. |
| 2 | API de archivos privados y reproducción de notas de voz en el detalle. |
| 5 con 3 | Despliegue HTTPS y conexión futura de eventos con push. Se conserva la aceptación atómica existente. |
| Equipo | Pruebas del mapa en teléfonos reales, texto grande, TalkBack, denegación de permisos, GPS apagado y red interrumpida. |

## Verificación

```powershell
./gradlew.bat :backend:test
./gradlew.bat :app:assembleDebug
```

`VolunteerServiceTest` cubre roles, parámetros y calificaciones. `VolunteerIntegrationTest` usa un esquema temporal PostgreSQL para consentimientos, privacidad, radio/categoría, aislamiento e idempotencia de descartes, calificación por dueño tras finalizar, duplicados y autorización HTTP. Necesita `NONNO_TEST_DB_URL` y credenciales según `backend/README.md`; sin base se omite explícitamente.

Verificación final del 25/10/2026: `:backend:test --offline --rerun-tasks` terminó correctamente con **19 pruebas, 0 omitidas y 0 fallidas**, usando PostgreSQL 17 en un contenedor temporal con puerto local aleatorio y esquemas de prueba. El contenedor se eliminó al terminar. Se comprobó también el rechazo HTTP de puntuaciones decimales y duplicadas, y la desaparición de solicitudes al revocar consentimiento. `git diff --check` no reportó errores.

Verificación posterior con el SDK instalado: `:app:assembleDebug` y `:app:testDebugUnitTest` terminaron correctamente; las tres pruebas de demostración pasaron. Se corrigió el daemon de Gradle para usar JDK 21 completo, coherente con el backend. El JRE incluido en la extensión de VS Code no contiene `jlink.exe` y no sirve para esta compilación. El paquete disponible del SDK es `platforms;android-37.0`. La instalación y validación en dispositivo siguen pendientes.

## Java para compilar desde CMD

Cada integrante debe usar un JDK 21 completo. `gradle/gradle-daemon-jvm.properties` declara esa versión sin rutas personales. En este equipo ya existe uno en la caché de Gradle:

```bat
set "JAVA_HOME=C:\Users\Cliente\.gradle\jdks\eclipse_adoptium-21-amd64-windows.2"
set "ANDROID_HOME=C:\Android\Sdk"
gradlew.bat :app:installDebug
```

Otros integrantes deben sustituir estas rutas por sus propias instalaciones. No necesitan cambiar el SDK ni la versión compartida de Java.

## Mapa gratuito y ubicación

Se sustituyó Google Maps por MapLibre Native 13.6.1 + OpenStreetMap por elección del equipo para evitar claves y facturación. Las versiones están fijadas en `gradle/libs.versions.toml`. Se utilizan los mosaicos raster HTTPS públicos de OSM con atribución visible y enlazada, User-Agent propio y caché HTTP de 32 MiB que respeta las cabeceras del servidor. No hay descargas masivas ni precarga de áreas. El servicio público está pensado aquí para interacción moderada del prototipo, sin disponibilidad garantizada; antes de un despliegue con muchos usuarios debe revisarse el proveedor.

- Política: https://operations.osmfoundation.org/policies/tiles/
- MapLibre: https://maplibre.org/maplibre-native/android/examples/getting-started/

`maps/maplibre/MapLibreMapProvider.kt` encapsula MapView, sus conversiones, ciclo de vida y liberación de recursos. `MapSurface` y `MapProvider` ofrecen el contrato independiente del SDK. Las solicitudes usan los mismos modelos visibles en la lista: ubicación aproximada antes de aceptar, detalle autorizado después. El punto azul identifica la posición obtenida del dispositivo. La selección con pin confirma el centro de búsqueda, no crea solicitudes.

`VolunteerLocation.kt` usa LocationManager del sistema, sin depender de Google Play Services. Se solicitan permisos preciso/aproximado juntos y se acepta solo aproximado. Una consulta puntual espera hasta 20 segundos y retira sus listeners al obtener posición, cancelar o vencer el tiempo. No se pide ubicación en segundo plano. Si se deniega o no hay posición, se puede elegir el punto manualmente con el pin del mapa, sin introducir coordenadas. La app no persiste el punto GPS; la búsqueda real, cuando se integre sesión, envía el centro a la API. Cargar un mapa informa al proveedor de los mosaicos de la zona visualizada; la app no le envía el texto ni los identificadores de las solicitudes.

### Probar en el teléfono desde CMD

```bat
set "JAVA_HOME=C:\Users\Cliente\.gradle\jdks\eclipse_adoptium-21-amd64-windows.2"
set "ANDROID_HOME=C:\Android\Sdk"
gradlew.bat :app:installDebug
```

Abrir NONNO con internet: aparecen ejemplos en Lima. Pulsar «Usar mi ubicación», conceder permiso y mantener la ubicación del teléfono activa. Verificar el punto azul, tocar una solicitud y aceptarla. Probar también «Lista», «Elegir punto en el mapa», cancelación del selector, permiso denegado y GPS desactivado. Esta revisión de pantalla y GPS requiere el dispositivo; compilar no acredita su funcionamiento en cada modelo.

## Selección de ubicación sin coordenadas

La interfaz utiliza «Elegir punto en el mapa»: abre un selector de pantalla completa con un pin fijo. Se mueve y amplía el mapa por debajo; la punta coincide con el centro real de la cámara. «Usar este punto» confirma el punto interno sin redondearlo; «Cancelar» y Atrás descartan el borrador y conservan la zona anterior. El botón se habilita al cargar el mapa y se bloquea mientras se mueve. «Usar mi ubicación» permite centrar el mapa con GPS y ajustar el punto antes de confirmar. La búsqueda explícita de direcciones usa el gateway común de Nominatim descrito abajo; no se realiza geocodificación inversa al mover el mapa.

Se retiraron los campos de latitud/longitud y las coordenadas del detalle. Las coordenadas siguen siendo datos internos necesarios para la API. Las ubicaciones de otras solicitudes continúan aproximadas antes de aceptar, independientemente de la precisión del punto de búsqueda elegido por el usuario.

El componente público `LocationPickerDialog(initialPoint, onDismiss, onConfirm)` se puede reutilizar desde el formulario del adulto mayor. Ese formulario pertenece al integrante 2 y todavía no existe en esta copia; al integrarlo debe almacenar el punto confirmado como ubicación de la solicitud, sin exponer campos numéricos. No se creó un flujo de adulto mayor simulado adicional.

Verificación: `:app:assembleDebug`, las cuatro pruebas de demostración y `:app:lintDebug` finalizaron correctamente tras el cambio. La comprobación táctil de selección, GPS y cancelación queda para el teléfono.

## Búsqueda de direcciones con Nominatim

El selector incluye campo de dirección o lugar en Perú, botón «Buscar» y lista de hasta cinco coincidencias con nombres completos. No consulta al escribir ni al mover el mapa. El teclado también permite ejecutar la búsqueda de forma explícita. Seleccionar un resultado centra el mapa bajo el pin; se puede ajustar antes de «Usar este punto». Cancelar conserva el punto anterior. Hay mensajes de carga, falta de resultados y error; el mapa y la ubicación del dispositivo siguen utilizables si la búsqueda no responde.

### Probar con un solo comando en CMD

Conectar y autorizar el celular por USB y ejecutar desde la raíz:

```bat
probar-buscador.cmd
```

El script configura rutas solo para su ejecución, conecta `adb reverse tcp:8090 tcp:8090`, instala la app, genera la distribución del backend y ejecuta el gateway local en `127.0.0.1:8090`. Mantener esa ventana abierta, la PC con internet y el teléfono conectado. Abrir NONNO → Elegir punto en el mapa → escribir «Plaza de Armas, Arequipa» → Buscar → elegir resultado → ajustar pin → Usar este punto. Ctrl+C detiene el gateway; si se vuelve a ejecutar el script, cerrar primero el anterior. No requiere PostgreSQL ni sesión para esta prueba local. El mapa también requiere internet en el celular para descargar mosaicos.

Alternativa en dos terminales CMD con JAVA_HOME/ANDROID_HOME configurados:

```bat
gradlew.bat :backend:runGeocoding
```

En otra terminal:

```bat
"%ANDROID_HOME%\platform-tools\adb.exe" reverse tcp:8090 tcp:8090
gradlew.bat :app:installDebug
```

### Arquitectura y reglas de uso

`PlaceSearchRepository` desacopla el selector. `GatewayPlaceSearchRepository` hace POST a `/v1/places/search` del backend NONNO; Android nunca consulta directamente al servidor público de Nominatim. En la demostración debug se usa el gateway local por USB. La excepción HTTP está limitada a `127.0.0.1` y solo existe en `src/debug`; la versión release exige integrar el backend HTTPS real. `HttpVolunteerRepository` proporciona automáticamente el buscador con su misma URL y proveedor de token. Se puede inyectar otra implementación de `PlaceSearchRepository` en `VolunteerScreen` o `LocationPickerDialog`.

El backend principal publica esa ruta dentro de su autenticación JWT, para ambos roles. El servidor de desarrollo sin sesión escucha solo en loopback y no debe exponerse a internet. Cuerpo:

```json
{"query":"Plaza de Armas, Arequipa"}
```

Respuesta:

```json
{"items":[{"name":"Plaza de Armas, 7 Esquinas, Arequipa, Perú","latitude":-16.3988333,"longitude":-71.5369705}],"attribution":"© OpenStreetMap contributors"}
```

La consulta se normaliza, requiere 3–200 caracteres y se restringe a Perú (`countrycodes=pe`) con idioma español. Error de entrada: 400; proveedor no disponible: 503. No se hace reintento automático. La caché local de disco dura siete días y se limita a 512 búsquedas; los archivos se nombran por hash, sin persistir el texto de entrada. Los resultados contienen nombres de lugares públicos. Una exclusión mutua serializa todas las consultas externas y separa sus comienzos al menos 1,1 segundos. Un bloqueo de archivo evita arrancar otro gateway con la misma caché. Se conserva la última marca de petición para respetar el intervalo tras reiniciar. Si el proveedor falla, se bloquean nuevas consultas externas durante 60 segundos; las ya cacheadas siguen disponibles.

**Todos los teléfonos deben compartir un único gateway.** No ejecutar gateways independientes del mismo proyecto en varias PC o réplicas de servidor para consultar al proveedor público simultáneamente: sus límites se aplican al total de la aplicación. El modo USB está destinado a pruebas individuales. Para pruebas simultáneas del equipo, usar una única instancia central accesible a todos los clientes.

Configuración del servidor, sin actualizar la app:

- `NONNO_GEOCODING_PROVIDER_URL`: endpoint HTTPS de búsqueda compatible con Nominatim; por defecto `https://nominatim.openstreetmap.org/search`. Reiniciar el gateway al cambiarlo.
- `NONNO_GEOCODING_USER_AGENT`: identificación propia; por defecto identifica NONNO y el prototipo académico. Para despliegue se recomienda añadir un contacto real del equipo.
- `NONNO_GEOCODING_CACHE_DIR`: directorio de caché y bloqueo; por defecto `build/geocoding-cache`. Compose conserva la caché en el volumen `geocoding_cache`.

La política del servicio público prohíbe autocompletar, consultas sistemáticas y enviar datos personales/confidenciales; exige atribución, identificación y máximo una petición por segundo para toda la app. El selector informa que el texto se envía a OpenStreetMap/Nominatim e invita a usar lugares públicos sin datos personales. No se añaden nombres de usuarios, identificadores de solicitudes ni coordenadas GPS a la consulta del proveedor. Revisar condiciones antes de publicar o ampliar el piloto:

https://operations.osmfoundation.org/policies/nominatim/

### Verificación de esta entrega

- Android compiló y pasaron sus cuatro pruebas de demostración y Lint.
- Backend: 21 pruebas aprobadas, cuatro de PostgreSQL omitidas por no configurar base en esta ejecución; ninguna fallida. Las seis pruebas nuevas verifican caché persistente, concurrencia y separación de llamadas, bloqueo de gateway duplicado, errores, validación y contrato HTTP con proveedor simulado. No consultan Nominatim.
- Se arrancó la distribución real del gateway y se hizo una consulta pública manual de «Plaza de Armas, Arequipa»: devolvió cuatro coincidencias. Se detuvo el servidor de prueba al terminar.
- Pendiente: validar buscador y ajuste táctil del pin en el teléfono, y conectar la sesión/URL de producción con el integrante 1.

## Proveedor de mapas intercambiable

La app sigue usando MapLibre. El contrato común y la guía para implementar otro motor están en `docs/MAPAS.md`. Las pantallas no importan tipos de MapLibre; solo la implementación bajo `maps/maplibre/` conoce el SDK. `MainActivity` selecciona el proveedor. El buscador, GPS, confirmación, pin y reglas de solicitudes quedan independientes. Verificación de la separación: compilación, siete pruebas Android y Lint correctos; Google Maps todavía no está implementado ni configurado.

## Interfaz del voluntario

El flujo usa una presentación centrada en mapa, inspirada en la jerarquía de aplicaciones de movilidad y con identidad visual propia de NONNO. `VolunteerHomeContent.kt` contiene la presentación y un tema local claro, blanco y celeste, inspirado en las capturas Canva del equipo; `VolunteerScreen.kt` conserva la conexión con sesión/repositorios y acciones. No se modificó el tema global ni se añadieron pantallas de otros integrantes.

- Cabecera de voluntariado con indicador DEMO cuando corresponda.
- Acceso «¿Dónde quieres ayudar?» para abrir el selector con búsqueda y pin.
- Alternativa Mapa/Lista y panel de filtros por radio/categoría. Los valores inválidos se corrigen dentro del panel antes de aplicarlos.
- Tarjetas con categoría, distancia aproximada o estado de tarea, y acceso al detalle.
- Detalle con estado legible, aviso de privacidad antes de aceptar y acción «Quiero ayudar». El descarte sigue siendo personal.
- Navegación inferior funcional entre Explorar y Mis tareas; actualización manual y estados de carga, error y vacío.

Se conserva MapProvider independiente del proveedor, GPS, Nominatim y los contratos de la API. El rediseño no añade perfiles ficticios, pagos ni acciones que no estén implementadas. Para probar solo la presentación se puede usar `gradlew.bat :app:installDebug`; para probar también el buscador local, ejecutar `probar-buscador.cmd` y mantenerlo abierto. La validación visual con distintos tamaños de letra y TalkBack sigue requiriendo el teléfono.

### Referencia estética del equipo

Se consultó visualmente el Canva compartido: https://www.canva.com/design/DAG-uvvPjqo/Pd1-q8hzsdfS3h_0ibIXsA/edit. Se tomó como referencia su base blanca/celeste, acciones y títulos azules, bordes suaves y detalles verdes/amarillos. La paleta adaptada y la tipografía local están en `VolunteerStyle.kt`; no se afirma haber extraído códigos exactos ni la fuente original del Canva.

La cabecera usa un degradado celeste suave, el indicador DEMO un tono cálido y las tarjetas diferencian compras, compañía y otras categorías con detalles de color, manteniendo sus etiquetas de texto. Se mantienen contraste de texto y controles existentes. La corrección posterior fija el aspecto claro de las capturas, incluso con el teléfono en modo oscuro. El cambio no modifica el documento de Canva ni la lógica de mapa, solicitudes o buscador.

### Corrección de fidelidad respecto de las capturas

Las capturas facilitadas por el equipo muestran una composición clara e ilustrada, no solo una paleta azul. Se fijó el modo claro del voluntario y se desactivó la conversión automática a oscuro en su vista. Se ajustaron las barras de sistema del inicio actual a fondo blanco e iconos oscuros.

`VolunteerIllustrations.kt` dibuja localmente una cabecera con ondas celestes, sol, hojas suaves y un símbolo de dos personas formando un corazón en azul/amarillo. Se conserva el nombre NONNO con el lema «siempre cerca». El título central, la tipografía azul marino, los botones azules y los detalles inferiores retoman la composición de la referencia. Los elementos son vectores nativos, sin descargas ni recursos de usuario inventados.

Compilación, siete pruebas Android y Lint completados. La nueva APK se instaló correctamente en el teléfono conectado; las capturas remotas aparecieron negras incluso tras confirmar que el teléfono está despierto y NONNO en primer plano. No se utilizan como prueba visual de la interfaz; la comprobación visual se realiza desde el teléfono.

## Panel de solicitudes deslizable

El mapa y las solicitudes usan `BottomSheetScaffold` de Material 3. El panel tiene posiciones baja y ampliada; se arrastra desde la manija superior o el contenido. La lista coordina su scroll con el movimiento de la hoja: al ampliarla permite recorrer solicitudes, y al bajar desde el inicio vuelve a dejar espacio al mapa. También existen botones «Ampliar» y «Ver mapa» como alternativa al gesto.

Seleccionar una solicitud abre el panel para mostrar sus acciones. «Lista» y «Mis tareas» abren una pantalla independiente con scroll normal, sin hoja ni manija. La barra de navegación permanece fuera de la hoja y no desaparece al moverla. El área nativa del mapa se ajusta al espacio descubierto para mantener visible la atribución del proveedor. No se reintroduce la franja decorativa de hojas.

Compilación, siete pruebas Android y Lint correctos. Verificar en teléfono: subir/bajar con la manija, scroll de lista, selección de marcador, aceptar/descartar, cambio Mapa/Lista y botones de ampliación. Las pruebas existentes validan los datos; no sustituyen la comprobación táctil de estos gestos.

### Expansión casi a pantalla completa

La hoja ahora ocupa todo el espacio sobre la navegación inferior y se despliega por encima de la cabecera. Al ampliarse queda un pequeño margen superior; la cabecera no reserva altura a la lista ni desaparece mediante cambios bruscos de layout: queda debajo de la hoja y vuelve a verse al bajarla.

Se mide la cabecera para ajustar el mapa al espacio descubierto, manteniendo la atribución visible. La cabecera cubierta se retira del árbol semántico mientras la hoja está ampliada. La pantalla Lista tiene su propia acción «Volver al mapa». La acción de volver del detalle se muestra dentro de la hoja, para seguir accesible con la cabecera tapada.

Compilación, siete pruebas Android y Lint correctos; queda verificar el gesto de subida/bajada en el dispositivo.

### Lista como pantalla independiente

`VolunteerListScreen.kt` es una página propia, sin `BottomSheetScaffold`, mapa oculto ni manija. La opción Lista y la navegación Mis tareas abren esa página. Comparte las mismas tarjetas, detalles, filtros y repositorio; no duplica solicitudes ni modifica las reglas de aceptación/descarte.

«Volver al mapa» regresa a la vista del mapa con el panel en su posición baja. Desde el detalle de la lista se puede elegir «Ver ubicación en el mapa» y conservar la solicitud seleccionada. Atrás del teléfono vuelve del detalle a la lista y luego al mapa. Solo en la pantalla de mapa existe una hoja que se arrastra hacia arriba/abajo; la opción Lista ya no modifica sus anclas o gestos.

Verificación: compilación, siete pruebas Android y Lint correctos. Validar en teléfono Lista → detalle → Atrás → Volver al mapa, y el deslizamiento del panel únicamente en mapa.

## Entrada provisional de la aplicación

Al iniciar una actividad nueva, NONNO muestra `MainMenuPlaceholder.kt`, un menú sencillo con una sola opción: «Probar módulo del voluntario». `MainActivity` mantiene únicamente el estado de entrada/salida de esa prueba. El mapa deja de ser el home de la aplicación.

La pantalla de prueba conserva sus flujos y ofrece «Menú principal» para salir. Atrás también regresa al menú; dentro de Lista se conserva su navegación interna antes de salir al mapa. La selección de entrada se guarda durante recreaciones normales de actividad, sin reiniciar al usuario en cada rotación. El responsable de base/navegación puede sustituir este placeholder sin modificar el módulo de voluntario. No se añadieron registro, sesión ni otras secciones ficticias.

Verificación: compilación, siete pruebas Android y Lint correctos.
