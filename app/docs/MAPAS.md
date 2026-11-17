# Proveedor de mapas de NONNO

Con una clave configurada, NONNO dibuja el mapa con Google Maps SDK for Android. Sin clave, usa MapLibre con OpenStreetMap. El buscador sigue usando Nominatim a través del backend.

## Organización

| Archivo / carpeta Android | Responsabilidad |
|---|---|
| `core/maps/MapProvider.kt` | Contrato `MapProvider`, modelos neutrales y `LocalMapProvider`. No contiene tipos de ningún SDK. |
| `core/maps/MapSurface.kt` | Componente común: pin fijo de selección, vista previa, mensajes de error y composición del proveedor. |
| `core/maps/maplibre/MapLibreMapProvider.kt` | Único adaptador que importa `org.maplibre`. Inicialización, MapView, ciclo de vida, HTTP/caché OSM, atribución, cámara, marcadores y conversiones. |
| `core/maps/google/GoogleMapsProvider.kt` | Adaptador de Google Maps para cámara, marcadores, eventos de selección y ciclo de vida. |
| `features/volunteer/presentation/MapPresentation.kt` | Convierte solicitudes y áreas de búsqueda a puntos, marcadores y cámara neutrales. No redondea ni añade datos privados. |
| `MainActivity.kt` | Selecciona el motor activo para toda la composición, incluidos los diálogos. |

Las rutas de la tabla son relativas a `android/src/main/java/com/example/nonnoapp/`.

## Contrato

- `MapPoint`: latitud/longitud finitas y válidas. No depende de `LatLng` de ningún proveedor.
- `MapMarker`: identificador, título y punto; no recibe solicitudes completas ni su descripción privada.
- `MapCamera`: punto central, zoom y `recenterKey`. Cambiar la clave permite volver a centrar incluso en el mismo punto después de desplazar el mapa manualmente.
- `MapContent`: cámara, marcadores, ubicación actual opcional y modo `BROWSE` o `SELECT_LOCATION`.
- `MapEvents`: clic en marcador por identificador, punto central actualizado, inicio/fin de movimiento y error recuperable.
- `MapProvider.Content`: renderiza dentro del espacio definido por `Modifier`.

En selección, el centro informado debe ser el punto geográfico bajo la punta del pin, sin desplazamientos visuales por padding. El proveedor debe emitir un punto al aplicar la cámara inicial o volver a centrar y al terminar cada movimiento; esto habilita la confirmación. No debe mover la cámara por cambios de callbacks o recomposiciones sin cambio de `MapCamera`. El componente común dibuja el pin; el motor no debe duplicarlo.

Cada proveedor administra su propio ciclo de vida nativo y la atribución o logotipos exigidos. `MapSurface` elimina la composición anterior si se cambia de proveedor, liberando su vista nativa. Los callbacks deben usar sus versiones actuales y no publicar eventos tras destruir la vista.

## Activar Google Maps

1. Habilita **Maps SDK for Android** en un proyecto de Google Cloud con facturación vinculada.
2. Ejecuta `gradlew.bat :app:signingReport`. En Google Cloud, restringe la clave a **Maps SDK for Android** y a la aplicación Android `com.example.nonnoapp` con el SHA-1 de la variante que vayas a instalar.
3. Añade `NONNO_MAPS_API_KEY=tu_clave` al archivo `.env` de la raíz del proyecto. Git ignora el archivo. En una compilación automatizada también puedes definir `NONNO_MAPS_API_KEY` como variable de entorno.
4. Reinstala con `gradlew.bat :app:installDebug` y abre Voluntariado. Comprueba que el mapa muestre el logotipo de Google, que puedas moverlo y seleccionar un punto, y que al pulsar un marcador se abra su solicitud.

Para una APK de entrega, registra el SHA-1 de la firma de esa APK. Si se distribuye por Google Play con Play App Signing, usa el SHA-1 del certificado de firma de la app de Play Console.

Las pantallas usan `MapSurface`; no crean el SDK. Se puede proporcionar una implementación de prueba mediante el mismo `LocalMapProvider`, sin modificar los flujos del voluntario o el selector. Las vistas previas muestran un sustituto estático para evitar inicializar un mapa nativo o descargar mosaicos.

## Validación

```bat
gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

Las pruebas de presentación comprueban la precisión de las coordenadas, la posición e identidad de los marcadores y el zoom por radio. La carga de Google Maps y los gestos se comprueban en un dispositivo con una clave activa.
