# Auditoría funcional — NONNO 1.1.1

Se ejecutaron 152 comprobaciones HTTP satisfactorias y 28 escenarios Android, en suites y repeticiones enfocadas. El recorrido final de interfaz pasó: crear solicitud, sincronizar, aceptar desde otra cuenta, recibir el cambio en vivo, finalizar y calificar. Android Lint: 0 errores, 77 advertencias y 4 sugerencias.

## Cobertura

- Registro, validaciones, perfiles, autenticación, renovación, cierre de sesión y aislamiento entre cuentas.
- Fotos obligatorias, cámara y galería mediante sus contratos Android, vista previa, confirmación, reducción JPEG, orientación EXIF, almacenamiento en PostgreSQL y acceso autenticado.
- Todas las categorías, creación idempotente, búsqueda por operación, filtros geográficos, consentimiento, ocultar solicitudes, privacidad de coordenadas y aceptación simultánea por dos voluntarios.
- Cancelación, finalización, calificación, historial y vencimiento automático; las solicitudes aceptadas se conservan.
- Creación local sin conexión, recuperación de respuesta perdida, reintento conservando el audio subido, separación por propietario y migración Room V1–V2 sin perder solicitudes.
- Grabación AAC real en el emulador, reproducción hasta terminar, subida y descarga exacta, vista previa autorizada y rechazo del acceso de otra cuenta.
- Personas de confianza, códigos, permisos de ambos roles, grupos locales persistentes, deduplicación y preparación del compositor SMS con todos los destinatarios, sin enviar mensajes reales.
- Widgets, tamaños e iconos, recordatorios persistidos, edición, cancelación, cambio de cuenta, validación de fechas y reclamación de entrega sin duplicados.
- WebSocket: creación, aceptación, cursor creciente, reanudación sin repetir eventos, rechazo de cursor inválido y cierre al cerrar sesión.
- Geocodificación real, coordenadas válidas, validación de consultas y caché consistente.
- Respaldo y restauración de PostgreSQL y archivos privados; comparación de cantidades y SHA256 de un audio restaurado; lectura de la foto tras restaurar; actualización del respaldo V12 a V13.
- Imagen Docker del paquete, migraciones y API en Linux. Firebase validado con HTTP 200 usando validate_only, sin publicar mensajes.

## Fallos reproducidos y corregidos

1. Los dispositivos podían seguir recibiendo avisos después de cerrar sesión. V13 los vincula a la sesión y las consultas de envío comprueban que siga activa. Se probó que cerrar una sesión conserva los avisos de otro teléfono y que una sesión revocada no puede volver a registrar el dispositivo.
2. Los recordatorios se marcaban avisados aunque Android bloqueara las notificaciones. Ahora permanecen pendientes y pueden recuperarse al conceder permiso y abrir la agenda. Se comprobó su entrega posterior sin duplicados.

La prueba de interfaz se repitió tras un bloqueo de System UI del emulador y ajustes del manejo del teclado en el arnés de pruebas. La repetición final del recorrido completo pasó.

## Entrega

Archivos: local/releases/nonno-1.1.1.apk y local/releases/nonno-1.1.1-aws.zip. Actualizar primero el servidor y después instalar la APK sobre la anterior. Abrir la app una vez para registrar el dispositivo Firebase con su sesión. EC2 no se modificó durante esta auditoría.

Las pruebas no certifican todas las marcas de teléfono. Quedan sujetos a comprobación física la entrega final de Firebase, el envío mediante SIM, las llamadas, el motor de voz del teléfono y las particularidades de cada cámara y lanzador. Las pruebas de cámara/galería verifican los contratos, URI, transformación y confirmación; no certifican el hardware de todas las cámaras.
