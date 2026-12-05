# Actualización NONNO 1.2.0

## Archivos preparados

- APK Android: `local/releases/nonno-1.2.0.apk`, paquete `com.example.nonnoapp`, `versionCode 18` y API `https://nonno-app.duckdns.org/`.
- ZIP de backend: el archivo `nonno-aws-*.zip` más reciente dentro de `local/releases/`. Incluye el backend, la migración V14 y el script de backup corregido.
- Capturas de interfaz: `C:\Users\user\Downloads\Nonno-1.2.0-capturas-final`. La imagen 01 es la pantalla real de inicio; la 02 muestra Mis Alertas con datos de muestra; la 03 muestra el encabezado y el espacio de búsqueda/mapa con componentes de la app.

## 1. Actualizar backend en EC2

En PowerShell, desde la raíz de NonnoApp:

```powershell
$zip = Get-ChildItem .\local\releases\nonno-aws-*.zip | Sort-Object LastWriteTime -Descending | Select-Object -First 1
scp -i "$env:USERPROFILE\Downloads\nonno-temporal.pem" $zip.FullName ubuntu@3.147.79.214:/tmp/nonno-update.zip
ssh -i "$env:USERPROFILE\Downloads\nonno-temporal.pem" ubuntu@3.147.79.214
```

Dentro de Ubuntu, primero extrae los archivos. Esto actualiza `backup.sh` antes de usarlo y no borra la base de datos:

```bash
unzip -o /tmp/nonno-update.zip -d /opt/nonno
cd /opt/nonno/NonnoAWS
bash backup.sh
```

Si el respaldo termina correctamente, actualiza el servicio:

```bash
docker compose --env-file .env stop backend
docker compose --env-file .env up -d --build --wait
docker compose --env-file .env ps
curl -fsS https://nonno-app.duckdns.org/health/ready
```

El resultado del último comando debe ser `ready`. La migración V14 se ejecuta automáticamente. Es aditiva: agrega ubicación opcional y confirmación de camino; no borra cuentas, alertas, solicitudes ni fotos. Conserva `.env`, `.secrets` y los volúmenes. **No ejecutes `docker compose down -v`**. El respaldo se guarda en `backups/`.

## 2. Instalar la APK en tu teléfono

Conecta el teléfono por USB, habilita Depuración USB y acepta el aviso de confianza. En otra ventana de PowerShell, desde la raíz del repositorio:

```powershell
adb devices
adb install -r .\local\releases\nonno-1.2.0.apk
```

El parámetro `-r` conserva los datos locales. También puedes copiar el APK al teléfono e instalarlo como actualización; si Android muestra conflicto de firma, no desinstales la versión anterior.

## Qué queda habilitado

- Mis Alertas se actualiza en segundo plano cada 15 segundos y al recibir push; ya no muestra botón de actualización.
- La alerta más reciente queda destacada por cinco minutos. El mismo aviso no vuelve a interrumpir tras ser presentado; luego queda como fila breve de historial.
- El voluntario confirma «Voy en camino». El servidor guarda la confirmación y Firebase notifica al adulto mayor quién recibió la alerta y confirmó que va hacia allí.
- Una dirección configurada sigue siendo la referencia. Si no existe, Android pide permiso de ubicación al enviar la alerta y transmite una ubicación puntual, si se concede. La app no hace seguimiento GPS continuo.
- Para Firebase, las notificaciones dependen de que la cuenta de servicio esté configurada en `.secrets`/`.env` y que el teléfono haya concedido permiso de notificaciones.

## Comprobaciones hechas y límites

La APK se instaló en el emulador y abrió la pantalla de inicio. Pasaron compilación Android, compilación backend y pruebas instrumentadas: 12 pruebas, 0 fallas; 3 se omitieron por condiciones del entorno de emulación. Las capturas de Mis Alertas y del encabezado usan datos de muestra para mostrar el diseño. El envío real de Firebase, GPS y confirmación entre teléfonos debe verificarse después de actualizar EC2 con dos cuentas y dos dispositivos conectados.
