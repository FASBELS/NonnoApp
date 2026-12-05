# Plan de despliegue de NONNO en AWS

**Estado:** plan de implementación; todavía no se ha creado infraestructura AWS ni se ha publicado un servicio.  
**Fecha de referencia:** 27 de noviembre de 2026.  
**Objetivo:** publicar la API de NONNO para que las aplicaciones Android se conecten por HTTPS, mantener solicitudes y alertas sincronizadas en tiempo real, proteger datos personales y archivos privados, y controlar el gasto con los USD 100 disponibles.

## 1. Resumen de la arquitectura propuesta

La recomendación para el primer despliegue es una sola instancia Linux de Amazon EC2. La variante AWS preparada en `aws/` ejecuta Docker Compose con Caddy como proxy TLS/WebSocket (solo tráfico de API), backend Ktor, migraciones y PostgreSQL. No publica páginas ni una interfaz web: las personas usan la APK Android instalada en sus teléfonos. El volumen de archivos privados permanece persistente en EBS. `backend/deploy/compose.yaml` conserva Nginx para el despliegue VPS existente.

Esta primera etapa reduce cambios de código y costos fijos. Tiene un único punto de falla y requiere operar PostgreSQL, actualizaciones y respaldos. Cuando haya usuarios, mediciones de carga y presupuesto recurrente, se puede separar PostgreSQL en RDS y mover los archivos privados a S3 mediante una implementación compatible con el control de acceso actual.

```text
Android (Kotlin / Compose)
  ├─ REST HTTPS ─────────────┐
  ├─ WebSocket seguro (WSS) ─┤   api.dominio
  ├─ archivos privados ──────┤        │
  └─ emergencia SMS local    │        ▼
                         DNS → EC2: Caddy TLS (proxy/API)
                                             │ red Docker privada
                                   ┌─────────┴─────────┐
                                   ▼                   ▼
                              Ktor :8080          PostgreSQL 17
                                   │             volumen EBS
                                   ├─ volumen privado de audios/fotos
                                   ├─ caché de geocodificación
                                   ├─ FCM HTTP v1 (opcional)
                                   └─ proveedor SMS (opcional)

Backups cifrados → S3 privado (fase inicial operativa o fase siguiente)
```

## 2. Qué hace el proyecto y dónde viven sus datos

### 2.1 Funciones Android que no se trasladan a AWS

- Interfaz Android nativa en Kotlin y Jetpack Compose, roles de adulto mayor y voluntario, navegación, formularios, filtros, perfiles y mapas.
- La app mantiene datos en el teléfono con Room y almacenamiento local. WorkManager reintenta la sincronización cuando vuelve la conectividad.
- Emergencia local: contactos, grupos, mensaje, SIM elegida e historial/resultado de SMS se mantienen en el dispositivo. `SmsManager`, llamadas y widgets necesitan Android, SIM, permiso y cobertura; AWS no puede enviar un SMS desde la SIM del usuario.
- La alerta conectada usa el backend y puede enviar notificaciones FCM. Si falla internet o el servidor, el teléfono conserva el respaldo SMS según el flujo de emergencia. La activación puede alcanzar más de un canal; mostrar y operar ese comportamiento conscientemente.
- Los mosaicos del mapa y la geocodificación dependen de sus proveedores y términos de uso. No alojar ni cachear mosaicos de OpenStreetMap en AWS como si fueran propios. El backend centraliza Nominatim con caché y límite compartido; mantener una sola instancia del gateway conforme a la política del proveedor.

### 2.2 Datos del servidor (PostgreSQL)

Las migraciones actuales crean, entre otros, usuarios y perfiles, consentimientos, sesiones, solicitudes, eventos, metadatos de archivos, ubicaciones temporales e intereses, descartes, calificaciones, reportes históricos, dispositivos y trabajos de notificación, vínculos de emergencia, desafíos, alertas y configuración. Consultar `backend/SCHEMA.md` y todas las migraciones V1–V11 para el inventario vigente antes de cada release.

Datos especialmente sensibles: nombres/correos, hashes de contraseñas, consentimientos, ubicación exacta de una solicitud, vínculos de emergencia, DNI representados con HMAC, teléfonos asociados, sesiones y tokens de dispositivo cifrados. La vista de descubrimiento redondea coordenadas y omite descripción e identidad, pero la tabla de solicitudes sí conserva coordenadas exactas para propietario y voluntario asignado.

### 2.3 Archivos y datos del teléfono

- Audio, fotos y otros medios privados: hoy el contenido se conserva fuera de PostgreSQL en el volumen `private_files`; la base guarda propietario, categoría, longitud/tamaño, extensión/checksum y relación con el perfil o solicitud. El backend valida permisos de descarga. No convertir el bucket en público ni guardar bytes grandes en filas SQL.
- Caché de geocodificación: volumen separado; reconstruible, con retención y respeto a las políticas del proveedor.
- Base local de emergencia y elementos pendientes: teléfono del usuario; no son parte del backup del servidor.
- Secretos de backend: `.env`, fichero de servicio Firebase y demás claves deben residir en un almacén de secretos o fichero local protegido; nunca en Git, imágenes Docker, APK, parámetros de URL ni logs.
- Código y artefactos reproducibles: GitHub y pipeline de CI; APK firmada y claves de firma se gestionan separadas de la cuenta de AWS.

## 3. Flujos en vivo, sincronización y latencia

### Solicitud y aceptación comunitaria

1. Android crea la solicitud localmente, con un `operationId` estable para la idempotencia, y WorkManager agenda el envío.
2. Ktor valida JWT, rol, consentimiento y contenido; PostgreSQL confirma la solicitud y su evento en transacción. Los reintentos con el mismo identificador no duplican la solicitud.
3. El WebSocket autenticado `/v1/requests/events?after=...` transmite cambios persistidos con secuencia/cursor. Android reconecta y usa REST para recuperar huecos; REST/PostgreSQL son la fuente de verdad.
4. La aceptación concurrente se resuelve en backend/base de datos: solo un voluntario queda asignado.

### Alerta de emergencia conectada

1. El móvil intenta registrar la alerta por internet.
2. El servidor confirma alerta y trabajos de notificación; la cola guarda intentos y deduplicación. FCM entrega a dispositivos si las credenciales y los permisos están configurados.
3. La app espera el acuse definido por el producto (hasta 25 segundos según la guía actual) y usa el respaldo SMS local para destinatarios sin acuse conocido.
4. Probar modo offline, caída del backend, FCM demorado, SMS fallido, reintentos y resultados ambiguos. Los mensajes duplicados entre canales son posibles al cambiar de red; la UI debe explicarlo.

### Archivos privados

Subida autenticada → validación de tamaño/formato/propiedad → bytes en volumen privado → metadatos y checksum PostgreSQL → asociación transaccional a perfil/solicitud → descarga autenticada solo por propietario o participante permitido. Incluir en backups tanto la DB como los bytes; coordinar una ventana o estrategia consistente para que las referencias y objetos correspondan.

### Objetivos iniciales de rendimiento (SLO a comprobar)

No son garantías ni mediciones AWS: son criterios para una prueba representativa con teléfonos y una región concreta.

| Flujo | Objetivo inicial | Cómo medir |
|---|---:|---|
| API de lectura autenticada, p95 | < 500 ms | 100–500 usuarios de prueba, datos realistas, fuera de la misma VPC |
| Crear/aceptar solicitud, p95 | < 800 ms | medir ida y vuelta incluyendo transacción y publicación de evento |
| WebSocket: evento persistido a cliente conectado, p95 | < 1 s | marcas de tiempo en servidor y cliente, reloj sincronizado |
| Reconexión/reanudación de cursor tras corte | < 5 s | cortar red y restaurar; verificar no duplicar ni perder estado |
| Alerta backend a FCM aceptada | < 3 s p95 como objetivo de transporte | separar aceptación FCM de entrega visible del sistema operativo |
| Carga/descarga de audio | definir con tamaño real; meta inicial < 3 s para archivo de 1 MB | red móvil real, tamaños p50/p95 y concurrencia |

La región AWS afecta directamente a RTT. Comenzar evaluando `us-east-1` y medir desde Perú con operador móvil; comparar una región sudamericana disponible si el costo/disponibilidad encaja. No adoptar multi-AZ ni más instancias por intuición: primero capturar p50/p95/p99, usuarios concurrentes, conexiones WebSocket, tamaño de archivos, CPU, memoria, I/O, reinicios y costo mensual.

La prueba base conocida del proyecto fue 30 GET secuenciales localmente (p95 106 ms, máximo 360 ms, documento de backend); no predice latencia en AWS ni carga concurrente. Antes de uso público sustituirla por una prueba de carga de staging.

## 4. Fases de despliegue

### Fase 0 — Preparación y decisiones (sin recursos de cómputo)

1. Confirmar plan Free o Paid, saldo, fecha de vencimiento, servicios habilitados, presupuesto máximo mensual y región desde Billing. Los créditos promocionales tienen condiciones; el plan Free limita servicios y duración. La documentación vigente habla de USD 100 de alta y hasta USD 100 adicionales por actividades; el plan gratuito cierra al agotarse los créditos o al terminar su periodo. No asumir que los créditos evitan todo costo externo o que seguirán activos tras cambiar de plan.
2. Elegir dominio (`api.<dominio>`), región y responsable de alertas de factura. No hay dominio/DNS/certificado confirmado en el repositorio.
3. Inventariar secretos de producción: JWT, clave HMAC de emergencia, clave de cifrado push, DB, credenciales FCM y proveedor SMS si se habilita. Rotar cualquier secreto de demostración; crear valores diferentes de local.
4. Cerrar requisitos de privacidad: política de retención de ubicación/solicitudes, consentimiento, proceso de exportación/borrado, soporte y responsable de datos. Revisar obligaciones legales aplicables en Perú con el responsable del producto.
5. Revisar migrations V1–V11: el nombre `V8`/comentarios históricos de `SCHEMA.md` pueden diferir del estado real; obtener el inventario desde los SQL y `flyway_schema_history` en staging.

### Fase 1 — Prueba de concepto económica en EC2

1. En una región elegida, crear VPC con una subred pública para la instancia y reglas de seguridad: entrada TCP 80 y 443 pública; SSH solo desde IP administrativa fija, preferiblemente sustituirlo por AWS Systems Manager Session Manager; no abrir 5432 ni 8080 a Internet.
2. Lanzar Amazon Linux/Ubuntu LTS en arquitectura x86_64 o ARM64. Elegir un tipo burstable pequeño (referencia a cotizar: t4g.small ARM64 o equivalente elegible en la cuenta). Confirmar compatibilidad de todas las imágenes multi-arquitectura; fijar versiones de imagen, no `latest`.
3. Disco EBS cifrado, capacidad inicial 20–30 GiB, alertar antes de 70% y 85%; no almacenar base y únicos backups en el mismo disco.
4. Instalar Docker Engine/Compose, sincronizar el paquete generado por `scripts/package-vps.ps1` o compilar en CI y desplegarlo. No compilar Android ni Gradle dentro de la instancia de producción.
5. Cargar entorno/secrets desde SSM Parameter Store SecureString o Secrets Manager. Limitar IAM Role EC2 a leer solo esos parámetros y escribir logs/backup al bucket requerido. No copiar claves en el repositorio ni imprimir entorno completo en logs.
6. Usar `aws/compose.yaml`: Caddy termina HTTPS automáticamente para el dominio y reenvía REST/WebSocket al backend privado. PostgreSQL y Ktor no publican puertos al host; los health checks, volúmenes persistentes y límites de memoria están definidos en Compose. Caddy no sirve interfaz ni archivos estáticos del producto.
7. Crear DNS A del subdominio hacia la IPv4 de EC2, permitir solo 80/443 públicos y mantener la IPv4 estable durante el piloto. Caddy gestiona certificados TLS automáticamente. Si se registra dominio en Route 53, la tarifa anual se cobra aparte y los créditos promocionales no cubren el registro; valorar un dominio existente o subdominio compatible para una prueba de dos semanas.
8. Ejecutar migraciones antes de API, health check `/health/live` y `/health/ready`, prueba REST, WSS, subida/descarga de archivo privado, FCM simulado/real y actualización Android con `-Pnonno.apiUrl=https://api.<dominio>/`.
9. Habilitar snapshots/backups y restaurar en ambiente aislado antes de cargar datos reales.

### Fase 2 — Lanzamiento controlado

- Construir staging separado de producción (base, secretos y bucket distintos) y limitar cuentas de prueba.
- Distribuir APK de prueba con endpoint HTTPS, firma de release segura y versiones identificables. No entregar una APK que apunte a localhost.
- Habilitar FCM HTTP v1 solo cuando Firebase del proyecto, appId/senderId, SHA del paquete y cuenta de servicio estén verificados. La configuración de prueba local no basta para acreditar entregas reales.
- Invitar un grupo piloto, medir por una semana, revisar errores de sincronización, latencia, consumo de DB/disco, tráfico, alertas duplicadas y soporte.

### Fase 3 — Separación y escala cuando los datos lo justifiquen

1. RDS PostgreSQL en subredes privadas, backups automáticos y cifrado KMS; migración con dump/restore ensayado, ventana de mantenimiento y rollback documentados. Mantener el endpoint no público.
2. S3 privado para audio/fotos/backups. Requiere diseñar una interfaz de almacenamiento (actualmente filesystem local), claves de objeto aleatorias, cifrado SSE-KMS o SSE-S3, bloqueo de acceso público y descarga autorizada mediante backend o URL presignada breve. URL presignada solo después de autenticar y comprobar propietario; nunca persistirla como permiso permanente. Evaluar multipart para archivos grandes.
3. SQS para separar trabajos FCM/SMS si el volumen, reintentos y observabilidad lo requieren. Mantener deduplicación/idempotencia y DLQ; la tabla actual `notification_jobs` ya modela estado/intententos y no se debe duplicar trabajo sin decisión de arquitectura.
4. ECS/Fargate o Auto Scaling detrás de ALB para alta disponibilidad. Como el backend ya usa PostgreSQL para sesiones/eventos y caché, validar que no haya estado esencial en memoria o volúmenes locales antes de ejecutar réplicas. WebSocket reconectable por cursor y balanceador con timeout adecuado.
5. Multi-AZ solo con presupuesto recurrente y objetivo de disponibilidad acordado. RDS Multi-AZ, NAT Gateway, ALB y dos réplicas suman costos permanentes; estimar en AWS Pricing Calculator primero.

## 5. Seguridad y privacidad

- TLS obligatorio desde Android hasta Nginx/ALB. Configurar WSS, HSTS para hosts web si aplica, redirección 80→443 y certificados renovables.
- Security Groups de mínimo privilegio: solo web público; SSH limitado o sin SSH público; PostgreSQL nunca público. Cifrado en reposo de EBS, snapshots, S3, RDS y parámetros.
- IAM Identity Center/roles separados para desarrollo y operación; MFA, ninguna access key raíz; credenciales temporales; permisos mínimos y CloudTrail.
- Secrets Manager o Parameter Store para JWT/HMAC/FCM/DB. Rotación planeada; no cambiar claves de cifrado de tokens sin plan de re-cifrado/revocación.
- PostgreSQL: usuario de aplicación distinto del administrador, contraseñas robustas, conexión solo privada, migraciones controladas, backups protegidos y prueba periódica de restore.
- Archivos: bucket/volumen privado, validar MIME real y firma del contenido, tamaño máximo, checksum, nombre de objeto opaco, autorización por dueño/participante, protección contra path traversal, límites de tasa, registros sin bytes/tokens.
- Ubicación: minimizar precisión y retención; solo consentimiento vigente; no escribir coordenadas ni DNI/PII en logs/telemetría; controlar acceso operativo.
- JWT y sesiones: secretos únicos y aleatorios, expiración/revocación, no registrar Authorization, cookies no aplican a token móvil salvo que se introduzcan.
- Logs: omitir passwords, códigos, JWT, teléfonos y payloads de SMS; retención corta ajustada a soporte. Auditar accesos a archivos y cambios de emergencia.
- Android release: endpoint solo HTTPS, restricciones de claves de mapas por paquete/SHA, no incluir claves de servidor, firma de APK protegida fuera de Git. Firebase `google-services.json` contiene configuración identificadora y claves cliente restringibles; no sustituye la cuenta de servicio privada. No versionar configuración local por defecto.

## 6. Backups, continuidad y recuperación

| Componente | Política inicial propuesta | Restauración |
|---|---|---|
| PostgreSQL | dump lógico diario cifrado a S3 privado; retener 7 diarios + 4 semanales; snapshot EBS antes de migración mayor | crear DB aislada, ejecutar `restore-check.sh`, validar conteos, migraciones y login de prueba |
| Archivos privados | sincronización incremental cifrada a bucket versionado; retención 30 días, lifecycle a almacenamiento económico según acceso | restaurar en staging, comparar conteos/checksums con `private_files` |
| Secretos | backup/configuración bajo control de acceso separado; documentar recuperación y rotación | restaurar secreto solo con rol autorizado y verificar conexión |
| Configuración | Compose, Nginx, scripts y migraciones en Git; imágenes versionadas | reconstruir host desde imagen base/documentación, nunca confiar en cambios manuales no registrados |

RPO inicial deseado: hasta 24 h para datos de base en piloto, reducir cuando exista carga real. RTO piloto: hasta 4 h de recuperación manual. Estos objetivos requieren medir duración de backup/restore y no equivalen a SLA AWS. Hacer prueba completa trimestral y antes de releases de esquema. Backup en el mismo EBS no cuenta como copia independiente. Limitar acceso, activar versionado de S3 y considerar MFA Delete/Object Lock solo si el costo y operación lo justifican.

## 7. Observabilidad y operaciones

- CloudWatch: métricas de CPU, memoria/disco vía agente, estado de instancia, espacio PostgreSQL, conexiones, consultas lentas, reinicios de contenedores, 4xx/5xx, latencia API, errores de WebSocket, backlog/intentos FCM, fallos de archivos y espacio de backup.
- Health checks separados: liveness del proceso y readiness con DB/migraciones; alarmas de caída, CPU sostenida, disco >70%, errores 5xx, backup ausente y presupuesto/forecast.
- Centralizar logs Nginx/Ktor/migración con rotación y retención 7–14 días en piloto. Evitar logs de cuerpos y PII. Vigilar costo de ingesta/retención.
- Runbooks: instancia caída, disco lleno, DB no lista, migración fallida, certificado por vencer, restaurar backup, invalidar sesión/FCM token, revocar clave y rollback de APK/backend.
- Deploy: compilar y etiquetar artefacto una vez, respaldar DB, ventana de mantenimiento para cambios incompatibles, ejecutar migraciones aditivas, health checks, humo REST/WSS y conservar imagen anterior para rollback. Migraciones destructivas en fases expand/contract.

## 8. Control de costo de los USD 100

La cifra real depende de región, tipo de instancia, horas encendida, IPv4 pública, EBS, snapshots, tráfico, logs, DNS, plan de cuenta, impuestos y precios externos. No se debe prometer “costo cero”. Los precios cambian: generar una estimación con AWS Pricing Calculator usando región y horas reales antes de crear recursos.

| Diseño | Uso previsto | Orden de magnitud / riesgo para el crédito |
|---|---|---|
| EC2 único + Docker Compose + EBS pequeño | recomendado para demo/piloto y bajo tráfico | menor costo fijo; presupuestar aproximadamente USD 15–35/mes de AWS según región/tamaño/tráfico/IPv4/backup. USD 100 podría cubrir unos pocos meses, no operación indefinida. Cotizar antes. |
| EC2 + RDS PostgreSQL | mejora de recuperación/operación de DB | añade instancia DB, almacenamiento, backups y posible transferencia; puede superar USD 40–100/mes según modo y región. No activarlo sin calculadora y prueba de saldo. |
| ALB + ECS/Fargate + RDS + NAT + multi-AZ | alta disponibilidad y escalamiento | múltiples cargos horarios, NAT/IPv4/tráfico; puede agotar USD 100 rápidamente. No corresponde al primer piloto. |
| S3 privado para medios/backups | persistencia desacoplada | almacenamiento suele ser bajo con pocos GB, pero requests, recuperación, transferencia y versiones también cuestan; establecer lifecycle y límites. |

**Referencia para el piloto de 14 días:** una EC2 `t4g.medium` Linux en `us-east-1` (si la cuenta permite ese tipo) por 336 horas, más una IPv4 pública y 30 GiB gp3 rondan USD 14 antes de tráfico e impuestos. Es una ilustración, no una cotización: EC2 cambia por región y fecha. Para evitar el registro de un dominio pagado, el piloto usa un subdominio DuckDNS gratuito que apunta a la IPv4 de EC2 y permite TLS por validación HTTP.

Antes de lanzar:

1. Crear AWS Budget mensual de USD 15–20 para el piloto, avisos al 50/80/100%; presupuesto de forecast y alertas de anomalía. Un presupuesto alerta, no necesariamente corta recursos ni sustituye supervisión.
2. Consultar Billing/credits cada semana, confirmar servicios elegibles y no activar accidentalmente funciones de pago. AWS documenta que el plan Free restringe servicios y que el periodo termina por tiempo o agotamiento; Paid expone todos los servicios y cobra lo que exceda créditos.
3. Detener EC2 cuando no se use si la demo no necesita disponibilidad continua; recordar que volúmenes EBS, snapshots, dirección IP y otros recursos pueden seguir facturando.
4. No desplegar NAT Gateway, ALB, RDS Multi-AZ, WAF, OpenSearch, EKS, CloudFront con tráfico alto ni endpoints privados sin cotizar el costo mensual.
5. Revisar transferencias de salida y uso de mapas, SMS, Firebase y dominio; no todos son cubiertos por créditos AWS.

El paquete del piloto, los pasos para crear el subdominio DuckDNS, instalación, APK y apagado están en [`aws/README.md`](aws/README.md). [`scripts/package-aws.ps1`](scripts/package-aws.ps1) genera un ZIP con el backend JVM compilado, migraciones y configuración Docker. La variante AWS expone solo API/HTTPS/WebSocket; la interfaz permanece en la APK Android.

## 9. Validación previa a usuarios reales

- [ ] Android release apunta a HTTPS real y no contiene localhost; firma y API keys de mapas restringidas.
- [ ] Crear cuentas de ambos roles; comprobar autorización, consentimiento, recuperación de sesión y revocación.
- [ ] Crear/aceptar/cancelar/finalizar solicitud, repetir `operationId`, probar carreras y caída de red.
- [ ] WebSocket con dos dispositivos, reconexión, cursor atrasado y recuperación REST; probar Nginx proxy con WSS y timeout largo.
- [ ] Subir/descargar audio y foto permitidos; acceso de tercero rechazado; checksum, límite, archivo malformado y cleanup huérfano.
- [ ] Emergencia con red, sin red, FCM correcto/lento/fallido y SMS de respaldo (dispositivo/SIM autorizados); comprobar duplicidad y consentimiento.
- [ ] Restaurar DB y archivo desde backup a staging y comprobar referencias.
- [ ] Prueba de carga de staging en concurrencia acordada; registrar p50/p95/p99, conexiones WS, CPU/RAM, DB, archivos y costos estimados.
- [ ] TLS, reglas de red, secretos, logs sin PII, retención, alarmas y presupuesto revisados.
- [ ] Verificación humana de SMS/llamadas en hardware y operador reales; simulación Android no prueba entrega al destinatario.

## 10. Decisiones pendientes para iniciar

1. Región objetivo y medición desde los operadores peruanos.
2. Nombre del dominio y titularidad del DNS.
3. Plan Free/Paid de la cuenta AWS, saldo y vencimiento del crédito.
4. Volumen inicial estimado: usuarios activos, simultáneos, solicitudes por día, conexiones WebSocket, tamaño/cantidad de audios y fotos, retención legal.
5. Disponibilidad y RPO/RTO exigidos por el proyecto.
6. Proveedor y credenciales reales para FCM y eventual SMS de backend.
7. Política de retención/consentimiento y responsable de tratamiento de datos.
8. Si el piloto acepta un único servidor y ventana de mantenimiento (recomendado para no exceder el presupuesto).

## 11. Referencias de AWS

- [Free Tier y créditos vigentes](https://aws.amazon.com/free/) — la página actual anuncia USD 100 iniciales y hasta USD 100 adicionales; revisar términos de la cuenta concreta.
- [Planes Free y Paid](https://docs.aws.amazon.com/awsaccountbilling/latest/aboutv2/free-tier-plans.html) — acceso a servicios, duración y cobros después de créditos.
- [Términos de Free Tier](https://aws.amazon.com/free/terms/) — elegibilidad y vigencia de créditos promocionales.
- [AWS Pricing Calculator](https://calculator.aws/) — crear estimación de la región y arquitectura real antes de desplegar.
- [EC2 On-Demand](https://aws.amazon.com/ec2/pricing/on-demand/) — cómputo y transferencia.
- [RDS PostgreSQL](https://aws.amazon.com/rds/postgresql/pricing/) — horas, almacenamiento, backup y transferencia.
- [S3](https://aws.amazon.com/s3/pricing/) — almacenamiento, solicitudes, recuperación y transferencia.
- [Route 53](https://aws.amazon.com/route53/pricing/) — hosted zone y consultas DNS.
- [ACM FAQs](https://aws.amazon.com/certificate-manager/faqs/) — certificados para servicios integrados; comprobar elegibilidad para EC2/Nginx.
- [ALB WebSockets](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/load-balancer-listeners.html) — opción futura para conexión persistente.
- [Reglas de Security Groups](https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/security-group-rules-reference.html) — abrir solo tráfico requerido.

