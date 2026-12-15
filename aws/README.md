# Despliegue temporal de NONNO en AWS (EC2)

Este paquete usa una EC2 Ubuntu 24.04 LTS de una sola instancia para ejecutar Docker Compose: Caddy (proxy HTTPS/WebSocket), Ktor (API), PostgreSQL y archivos privados persistentes. No despliega un sitio ni una interfaz web: la gente usa la APK Android instalada en sus teléfonos. El navegador solo se usa para la consola AWS; `/health/ready` es una comprobación técnica de la API. Hace falta un hostname DNS apuntando a EC2 para obtener un certificado TLS confiable.

## 1. Generar el ZIP compilado en Windows

Desde la raíz del repositorio, en PowerShell:

```powershell
.\scripts\package-aws.ps1
```

El comando compila `:backend:installDist` y genera `local/releases/nonno-aws-<fecha>-<id>.zip`, con distribución JVM, migraciones, Dockerfile, Compose, Caddy y bootstrap para Ubuntu. El ZIP no lleva secretos, datos, configuración Firebase ni APK. Guarda el SHA-256 que imprime el script.

## 2. Preparar la cuenta y obtener un hostname gratis

1. En AWS Console revisa **Billing → Credits** y confirma el saldo/vencimiento. En una cuenta Free revisa primero qué servicios y tipos EC2 están habilitados; cambia a Paid solo si AWS lo exige y aceptas facturación después de créditos.
2. En tu navegador abre [DuckDNS](https://www.duckdns.org/) e inicia sesión con uno de los proveedores que ofrece.
3. En **domains**, escribe un nombre corto y único, por ejemplo `nonno-andre-prueba`; pulsa **add domain**. El hostname completo será `nonno-andre-prueba.duckdns.org`. DuckDNS ofrece subdominios dinámicos gratuitos: no estás comprando un dominio.
4. Guarda el token de DuckDNS de forma privada. No lo compartas ni lo pegues en el chat. Tras crear EC2, en DuckDNS escribe la IPv4 pública de la instancia para ese hostname y actualízalo. Si detienes y reinicias EC2, actualiza la IP porque puede cambiar.
5. Configura `NONNO_DOMAIN=nonno-andre-prueba.duckdns.org` (el hostname exacto que elegiste) en `.env`. Usa el nombre que creaste; no le agregues `api.`.
6. En **Billing → Budgets**, configura alertas por correo. Una alarma notifica; no detiene la instancia.

Cuando el hostname resuelva a EC2 y los puertos 80/443 estén abiertos, Caddy pedirá y renovará TLS automáticamente. Let's Encrypt valida el hostname mediante HTTP por el puerto 80. No necesitas Route 53, comprar un dominio, ALB, certificado manual, S3 ni sitio web para esta arquitectura. ([DuckDNS](https://www.duckdns.org/spec.jsp), [validación HTTP de Let's Encrypt](https://letsencrypt.org/docs/challenge-types/))

Como referencia, 14 días completos de una `t4g.medium` Linux en `us-east-1` (si la cuenta permite ese tipo) más una IPv4 pública y 30 GiB gp3 rondan **USD 14 antes de tráfico e impuestos**. La IPv4 pública tiene precio publicado de USD 0.005/h y gp3 se cobra por GiB-mes; el precio EC2 varía por región y fecha. Comprueba el costo exacto con [AWS Pricing Calculator](https://calculator.aws/) antes de lanzar. DuckDNS no añade compra anual.

## 3. Lanzar la instancia EC2

En **EC2 → Launch instance**:

1. Nombre: `nonno-temporal`; AMI **Ubuntu Server 24.04 LTS** (64-bit Arm si usarás `t4g.medium`; x86_64 si escoges `t3.medium`).
2. Tipo sugerido: `t4g.medium` (2 vCPU, 4 GiB) en modo CPU standard. Si no aparece por cuota o disponibilidad, `t3.medium` x86_64. Confirma la elegibilidad y el costo en la región elegida.
3. Crea/selecciona key pair y descarga el `.pem`; no lo subas a Git ni al ZIP.
4. Security Group: entrada TCP **22 solo My IP**; TCP **80 y 443 desde `0.0.0.0/0`** (y IPv6 si lo usas). Nunca abras 5432 ni 8080.
5. EBS: 30 GiB `gp3`, cifrado activado, borrar al terminar habilitado. Evita volúmenes/Snapshots adicionales salvo backup deliberado.
6. En **Advanced details → User data**, pega el contenido de `NonnoAWS/bootstrap-ubuntu.sh` del ZIP (o del repositorio). No pongas secretos en User data.
7. Lanza y espera a que los checks de estado indiquen **2/2**. Copia la IPv4 pública; actualiza el DNS A y espera a que resuelva antes de iniciar Caddy. Para mantener una IP entre stop/start, asigna y asocia Elastic IP; también se factura por hora. Si no necesitas parar/reiniciar durante estas dos semanas, conserva la IPv4 asignada y no detengas la instancia.

## 4. Subir y arrancar el backend

Con SSH desde PowerShell, ajustando las rutas, IP y clave:

```powershell
scp -i .\nonno-temporal.pem .\nonno-aws-FECHA-ID.zip ubuntu@IP_PUBLICA:/tmp/nonno.zip
ssh -i .\nonno-temporal.pem ubuntu@IP_PUBLICA
```

Si aparece `docker: command not found`, espera unos minutos a que termine `bootstrap-ubuntu.sh`, vuelve a conectar y comprueba `docker compose version`. Luego, dentro de SSH:

```bash
sudo apt-get update
sudo apt-get install -y unzip openssl
sudo mkdir -p /opt/nonno
sudo chown ubuntu:ubuntu /opt/nonno
unzip /tmp/nonno.zip -d /opt/nonno
cd /opt/nonno/NonnoAWS
cp .env.example .env
chmod 600 .env
```

Edita `.env` con `nano .env`:

- `NONNO_DOMAIN`: dominio exacto que ya apunta a la IPv4 pública.
- `NONNO_DB_PASSWORD`: contraseña generada en el servidor, por ejemplo `openssl rand -hex 32`.
- `NONNO_JWT_SECRET`: un valor aleatorio distinto de al menos 32 bytes; `openssl rand -hex 48`.
- Mantén FCM vacíos si aún no tienes credenciales verificadas. El flujo de solicitudes y WebSocket funciona sin esas integraciones; la emergencia conserva su respaldo SMS local.

No pegues comandos que impriman secretos en una captura/log. Verifica permisos `chmod 600 .env`. No cambies estas claves mientras haya sesiones/datos que quieras conservar.

En el `curl` de prueba usa tu hostname DuckDNS, por ejemplo `curl -fsS https://nonno-andre-prueba.duckdns.org/health/ready`; no necesitas abrirlo como sitio web. Valida e inicia:

```bash
docker compose --env-file .env config --quiet
docker compose --env-file .env up -d --build --wait
docker compose --env-file .env ps
curl -fsS https://nonno-andre-prueba.duckdns.org/health/ready
```

Reemplaza el ejemplo por el hostname que creaste. El resultado esperado es `ready`. Revisa incidencias con:

```bash
docker compose --env-file .env logs --tail 100 caddy migrate backend postgres
```

La primera solicitud de HTTPS puede demorar unos minutos mientras Caddy completa la validación ACME. Si falla, confirma DNS público correcto, reloj del sistema y acceso TCP 80/443; consulta logs de `caddy`.

## 5. Compilar y conectar Android

Cuando conozcas el hostname DuckDNS final, desde la raíz del repositorio en Windows:

```powershell
.\gradlew.bat :app:assembleRelease "-Pnonno.apiUrl=https://nonno-andre-prueba.duckdns.org/"
```

La salida habitual es `app/build/outputs/apk/release/app-release-unsigned.apk`; para distribuirla fuera de pruebas debes firmarla con la clave de release de la app, que no está en este paquete. La clave de firma se conserva fuera de Git y del servidor AWS. Para ejecutar localmente en Android Studio usa una build debug configurada con el mismo HTTPS:

```powershell
.\gradlew.bat :app:assembleDebug "-Pnonno.apiUrl=https://nonno-andre-prueba.duckdns.org/"
```

Instala en dos teléfonos/emuladores, crea un usuario adulto y un voluntario y comprueba solicitud, aceptación, evento WebSocket, reinicio/reconexión y audio privado. FCM necesita credenciales externas reales; los logs del backend no prueban la entrega de una notificación en el dispositivo.

## 6. Mantenerlo durante las dos semanas

- Deja la instancia en estado **running** solo durante los días en que necesitas el backend. Apagar el SO no termina la instancia facturable; usa **EC2 → Instance state → Stop** cuando aceptes la interrupción.
- Tras stop/start la IPv4 pública automática puede cambiar. Si no asignaste Elastic IP, actualiza DNS A y espera propagación antes de usar Android.
- Conserva copias seguras de `.env`, key pair y cualquier dato que debas retener. Haz una prueba de backups antes de tener datos que no quieras perder.
- Verifica **Billing → Bills/Cost Explorer** diariamente durante la primera semana y antes de cerrar. El saldo de crédito no es un límite automático en el plan Paid.

## 7. Cerrar y evitar cargos al terminar

Primero decide si conservarás los datos. Para guardar DB y archivos privados antes de terminar:

```bash
cd /opt/nonno/NonnoAWS
bash backup.sh
```

Los dos archivos de `backups/` contienen datos sensibles; cópialos por SSH a una unidad segura y cifrada, y comprueba que se puedan leer antes de eliminar recursos. No subas datos reales a un bucket público.

Para apagar pero conservar EBS/datos para volver a arrancar, usa **EC2 → Instance state → Stop**. Se detiene el cómputo, pero los volúmenes EBS y Elastic IP asignada siguen generando cargo.

Para terminar definitivamente después de dos semanas:

1. Conserva los backups si los necesitas; si no, acepta que al eliminar la instancia se perderán DB, archivos y caché.
2. **EC2 → Instance state → Terminate**. Comprueba que el volumen raíz tenga `Delete on termination = Yes`.
3. **EC2 → Elastic IPs**: libera la dirección si la asignaste y ya no la necesitas.
4. **EC2 → Volumes/Snapshots**: elimina únicamente volúmenes/snapshots de esta prueba que ya no debas conservar.
5. Elimina el Security Group y key pair de prueba si no están en uso; borra el registro DNS que apuntaba a esa IP.
6. No necesitas una hosted zone de Route 53 para DuckDNS; elimina cualquier recurso DNS que hayas creado por separado y verifica la factura.
7. Comprueba en Billing que no queden recursos activos: EC2, EBS, Elastic IP, snapshots, S3, Route 53, CloudWatch ni servicios de SMS externos.

## 8. Límites de esta configuración

- Es un único servidor: caída de EC2, mantenimiento o fallo de disco dejan la API fuera de línea. No tiene alta disponibilidad ni SLA.
- PostgreSQL y archivos quedan en un volumen Docker de la instancia, sin copia externa automática. Si se termina el host sin backup, se pierden.
- No se despliega FCM, Firebase ni Google Maps; necesitan credenciales/facturación/configuración externas y pruebas propias.
- La publicación pública requiere hostname DNS y política de privacidad/retención adecuados para datos personales y ubicaciones.
- Los $100 dependen de tu cuenta/plan, créditos elegibles, región, tráfico, dominio, impuestos y servicios externos. Verifica el estimador antes de lanzar y vigila el saldo.

## Actualización 1.4.2 para la demostración

Conserva la instalación actual y haz una copia de seguridad con bash backup.sh antes de actualizar. El ZIP privado de esta entrega incluye compose.override.yaml con los dos destinatarios de prueba. Si ya existe un archivo con ese nombre, conserva su configuración y combina las dos variables del servicio backend antes de desplegar. No publiques el ZIP ni el archivo de destinatarios. Si generas otro paquete desde el repositorio, define NONNO_DNI_00000001_EMAIL y NONNO_DNI_00000002_EMAIL en el .env del servidor con dos direcciones diferentes. El override tiene prioridad sobre el .env.

Desde la carpeta del despliegue privado, conserva .env y .secrets, revisa SMTP_USER y SMTP_PASSWORD y ejecuta estos comandos tras extraer el paquete.

```bash
chmod 600 compose.override.yaml
docker compose --env-file .env -f compose.yaml -f compose.override.yaml config --quiet
docker compose --env-file .env -f compose.yaml -f compose.override.yaml up -d --build --wait
curl -fsS https://nonno-app.duckdns.org/health/ready
```

Se reutilizan las migraciones V16 y V17. Despliega el backend antes de probar el APK 1.4.2. Las versiones anteriores del cliente no solicitan códigos de voluntario vinculados al DNI. Cada dirección debe estar libre para crear una cuenta nueva. No compartas códigos ni grabes la bandeja de entrada. Para la demo usa cuentas ficticias y evita datos de personas reales.
