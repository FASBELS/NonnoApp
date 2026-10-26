# Proveedor de mapas de NONNO

MapLibre continúa siendo el motor activo. La separación permite sustituir el motor sin reescribir búsqueda de direcciones, selección de punto, ubicación del dispositivo o reglas de solicitudes. Google Maps no está implementado todavía.

## Organización

| Archivo / carpeta Android | Responsabilidad |
|---|---|
| `maps/MapProvider.kt` | Contrato `MapProvider`, modelos neutrales y `LocalMapProvider`. No contiene tipos de ningún SDK. |
| `maps/MapSurface.kt` | Componente común: pin fijo de selección, vista previa, mensajes de error y composición del proveedor. |
| `maps/maplibre/MapLibreMapProvider.kt` | Único adaptador que importa `org.maplibre`. Inicialización, MapView, ciclo de vida, HTTP/caché OSM, atribución, cámara, marcadores y conversiones. |
| `volunteer/MapPresentation.kt` | Convierte solicitudes y áreas de búsqueda a puntos, marcadores y cámara neutrales. No redondea ni añade datos privados. |
| `MainActivity.kt` | Selecciona el motor activo para toda la composición, incluidos los diálogos. |

Las rutas de la tabla son relativas a `app/src/main/java/com/example/nonnoapp/`.

## Contrato

- `MapPoint`: latitud/longitud finitas y válidas. No depende de `LatLng` de ningún proveedor.
- `MapMarker`: identificador, título y punto; no recibe solicitudes completas ni su descripción privada.
- `MapCamera`: punto central, zoom y `recenterKey`. Cambiar la clave permite volver a centrar incluso en el mismo punto después de desplazar el mapa manualmente.
- `MapContent`: cámara, marcadores, ubicación actual opcional y modo `BROWSE` o `SELECT_LOCATION`.
- `MapEvents`: clic en marcador por identificador, punto central actualizado, inicio/fin de movimiento y error recuperable.
- `MapProvider.Content`: renderiza dentro del espacio definido por `Modifier`.

En selección, el centro informado debe ser el punto geográfico bajo la punta del pin, sin desplazamientos visuales por padding. El proveedor debe emitir un punto al aplicar la cámara inicial o volver a centrar y al terminar cada movimiento; esto habilita la confirmación. No debe mover la cámara por cambios de callbacks o recomposiciones sin cambio de `MapCamera`. El componente común dibuja el pin; el motor no debe duplicarlo.

Cada proveedor administra su propio ciclo de vida nativo y la atribución o logotipos exigidos. `MapSurface` elimina la composición anterior si se cambia de proveedor, liberando su vista nativa. Los callbacks deben usar sus versiones actuales y no publicar eventos tras destruir la vista.

## Elección actual

En `MainActivity`:

```kotlin
CompositionLocalProvider(LocalMapProvider provides MapLibreMapProvider) {
    // Navegación / contenido de la aplicación.
}
```

Las pantallas usan `MapSurface`; no crean el SDK. Se puede proporcionar una implementación de prueba mediante el mismo `LocalMapProvider`, sin modificar los flujos del voluntario o el selector. Las vistas previas muestran un sustituto estático para evitar inicializar un mapa nativo o descargar mosaicos.

## Futuro adaptador Google Maps

1. Añadir y validar su dependencia Android y configuración de credenciales con el responsable de la base Android. Mantener las claves fuera del repositorio.
2. Implementar `MapProvider` en una carpeta `maps/google/`, convirtiendo los modelos neutrales a los tipos del SDK. Respetar sus requisitos de atribución y ciclo de vida.
3. Traducir eventos de clic y cámara al contrato común, con la punta del pin alineada al punto confirmado.
4. Cambiar la implementación proporcionada en `MainActivity`.
5. Verificar en teléfono mapa, gestos, clic en marcador, pin, búsqueda seguida de ajuste, recentrado, cancelación, rotación y regreso desde segundo plano.

No basta cambiar el nombre del proveedor: el adaptador y la configuración de Google deben existir primero. El código de solicitudes, sus permisos de detalle, el gateway Nominatim, la obtención de GPS y el botón de confirmar no necesitan sustituirse por ese cambio. La decisión de usar otro buscador de direcciones es independiente del motor que dibuja el mapa.

## Validación

```bat
gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

La separación se verificó con compilación, siete pruebas Android y Lint. Las pruebas de presentación comprueban conservación de precisión al cruzar la interfaz, posición e identificador de marcadores y zoom por radio. Solo el adaptador MapLibre importa clases `org.maplibre`. La equivalencia táctil entre motores requerirá validar el futuro adaptador Google en un dispositivo.
