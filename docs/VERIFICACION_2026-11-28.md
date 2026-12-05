# Verificación NONNO 1.1 — 28 de noviembre de 2026

## Resultado

Cambios comprobados en local. El servidor AWS conserva la versión anterior hasta ejecutar la guía de actualización. Se mantuvieron los secretos, la firma Android y los datos existentes del despliegue.

## Pruebas realizadas

- Compilación de app y backend: correcta.
- Android 16, emulador Nonno_Integration: 12 pruebas, 0 fallos, 0 omitidas. Incluyen registro con foto obligatoria, iconos y dimensiones de widgets, categorías, sesiones, alertas, persistencia de fechas y navegación autenticada de ambos perfiles contra un backend local.
- Android Lint: 0 errores, 77 advertencias y 4 sugerencias. Las advertencias incluyen APIs obsoletas, atributos usados solo en versiones recientes y recomendaciones de mantenimiento; no se presenta como una ejecución sin advertencias.
- Integración con PostgreSQL 17: fotos obligatorias, bytes persistidos, imágenes inválidas rechazadas sin sustituir la anterior, sesiones, vínculos de confianza, autorización, códigos, alertas, idempotencia, vencimiento y anulación de invitaciones pendientes de solicitudes vencidas.
- Migración V1–V12 desde una base vacía; actualización adicional desde el esquema V11 conservando una cuenta preexistente.
- API HTTP real: registro de ambos roles, autenticación para fotos, modificación, persistencia tras iniciar sesión y creación idempotente de solicitudes.
- WebSocket real: recepción de eventos de creación y aceptación.
- Servidor en ejecución: vencimiento automático sin Firebase y conservación de solicitudes aceptadas.
- Imagen Linux creada desde el ZIP preparado para AWS: arranque, migraciones, HTTP y WebSocket comprobados.
- Firebase: autorización OAuth correcta y validación FCM HTTP v1 con validate_only=true, HTTP 200. No se publicó un mensaje de prueba.
- Coincidencia entre la credencial Firebase local y la de EC2; coincidencia de los cuatro valores Firebase Android con google-services.json y del proyecto con la cuenta de servicio.
- APK 1.1, versionCode 2, paquete com.example.nonnoapp: firma verificada e instalación de actualización mediante adb install -r satisfactoria en el emulador.
- ABI incluidas: arm64-v8a, armeabi-v7a, x86 y x86_64. Android mínimo API 24 / 7.0.
- API de la APK final: https://nonno-app.duckdns.org/; Google Maps configurado.
- ZIP sin .env, claves PEM, google-services.json ni cuenta de servicio Firebase.
- AWS existente: backend y PostgreSQL saludables; endpoint público HTTPS responde ready.

## Cambios funcionales

- Widgets de alerta 2×2 y llamadas 3×2; iconos, contacto verde y servicios naranja.
- Iconos y colores por categoría compartidos entre adulto, tarjetas de voluntario y marcadores de ambos proveedores de mapas. Los marcadores de ayuda no muestran texto; las tarjetas conservan los detalles.
- Mejor espaciado del perfil, direcciones como opciones con borde y altura adaptable, menú redondeado y sombras en navegación inferior.
- Transiciones nativas de Compose, eliminación de indicadores de carga transitorios y aumento de textos pequeños del adulto.
- Solicitudes pendientes canceladas a las dos horas con evento y aviso persistidos; ninguna solicitud aceptada vence. Se anulan invitaciones pendientes para evitar avisos obsoletos tras el vencimiento.
- Mensajes diferenciados de publicación, aceptación, cancelación, vencimiento y finalización, tanto en primer plano como en las notificaciones que muestra Android en segundo plano.
- Acceso al flujo local de múltiples contactos y grupos SMS junto al vínculo entre cuentas. El usuario revisa y envía desde su app de mensajes.
- Foto obligatoria en cuentas nuevas de ambos roles, cámara/galería, confirmación, edición desde el perfil y almacenamiento binario en PostgreSQL. Las cuentas existentes siguen funcionando y pueden añadir su foto.

## Límites de la verificación

El emulador y validate_only no sustituyen una prueba de entrega Firebase entre teléfonos físicos, del envío por SIM o de llamadas reales. Tampoco certifican todos los fabricantes, lanzadores o versiones Android. La actualización conserva la firma debug existente para permitir instalar sobre la versión ya distribuida; no cambia a una firma release.

Seguir ACTUALIZACION_AWS_2026-11-28.md: respaldo, actualización del backend, comprobación de ready y actualización de APK. No borrar volúmenes ni reemplazar .env con su ejemplo.

## Verificación adicional de alertas — NONNO 1.1.13

- `Mis Alertas` queda en la esquina superior derecha de la cabecera del voluntario. La bandeja explica a quién pertenecen; cuando está vacía, incluye acceso al flujo para enlazar a un adulto mayor. Alerta recibida: tarjeta roja con contacto, mensaje, fecha/hora, dirección y llamada.
- Las alertas sincronizan desde `/v1/emergency/inbox` cada 15 segundos y al recibir el evento push. La pulsación de una notificación y la entrada desde el mapa abren la alerta dentro de la app. El mapa usa un pin rojo con signo de admiración y centra la zona en la dirección del contacto.
- La ubicación del marcador es una búsqueda geográfica de la dirección que guardó el adulto mayor. El flujo no envía ni guarda coordenadas GPS del instante de la emergencia; por ello la interfaz avisa explícitamente que no es rastreo en vivo.
- Compilación final de app y distribución backend: API `https://nonno-app.duckdns.org/`. APK: versionCode 15, versionName 1.1.13.
- API HTTP contra loopback y PostgreSQL aislado: 173 comprobaciones aprobadas, incluidas vínculo/desvínculo, privacidad de bandeja, datos de alerta y ciclo de solicitudes. Integración PostgreSQL de emergencia, sesiones, fotos y vencimientos: todas las comprobaciones del ejecutable de integración pasaron.
- Emulador Android 16: 31 pruebas instrumentadas aprobadas en persistencia, audio AAC, fotos, widgets, avisos de emergencia y estados visuales. Capturas seleccionadas: `Descargas/Nonno-1.1.13-capturas-final`.
- Android Lint de la APK final: 0 errores y 83 advertencias, principalmente sugerencias de dependencias/Gradle y recursos que Lint no pudo vincular estáticamente.
- El ensayo UI separado que intentaba navegar MainActivity autenticada no encontró jerarquías Compose al lanzar la Activity externa. No cuenta como prueba pasada; se retiró ese arnés temporal. El ciclo de solicitudes se verificó mediante HTTP y PostgreSQL aislados.

La bandeja de alertas se comprobó con datos sintéticos locales, y el transporte push se simuló en integración. La entrega FCM entre dos teléfonos, permisos del fabricante, ubicación GPS en emergencia, llamadas y envío SMS por operador requieren dispositivo y cuenta reales; no quedan certificados por esta prueba local.
## Ajustes de Mis Alertas — 1.1.14

- El diálogo ya no ofrece «Ya revisé la alerta» ni «Ver mis contactos». Cerrar únicamente cierra el detalle; no declara resuelta la emergencia ni retira el marcador.
- La alerta más reciente queda como tarjeta principal; las anteriores se ven resumidas y abren su detalle al tocarlas. La bandeja recibe alertas actuales de cada adulto mayor vinculado.
- Los enlaces iniciados desde Mis Alertas llevan al perfil y desde allí a «Voluntario / Contacto». El mapa reserva rojo con signo «!» para emergencia; alimentos/compras usan ámbar.
- Notificación tocada con app abierta o cerrada: el ID se conserva en almacenamiento local hasta que la bandeja lo consume y abre el detalle correspondiente.
- Verificación 1.1.14: Kotlin/Android tests compilan; Lint finalizó con 0 errores, 86 avisos y 4 sugerencias. En Android 16 pasaron 8 pruebas instrumentadas, 0 fallaron y 3 se omitieron porque el equipo no recibió credenciales QA. Las dos pruebas omitidas son flujos que requieren sesión de voluntario/adulto mayor contra backend.
- No se modificó el backend. No se hizo una validación real de emergencia con teléfonos de usuarios ni se subió nada a EC2 en esta actualización.
