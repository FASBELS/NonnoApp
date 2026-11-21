# Ejecutar NONNO desde cero

**Requisitos:** Android Studio con SDK 37, JDK 21 configurado en `JAVA_HOME` y Docker Desktop encendido.

## 1. Obtener el proyecto

Si ya tienes el repositorio, pasa al punto 2. En PowerShell:

```powershell
git clone -b dev-andre https://github.com/FASBELS/NonnoApp.git
cd NonnoApp
```

## 2. Preparar y arrancar Docker

Ejecuta desde `NonnoApp`. Esto genera las claves locales solo si todavía no existe `.env`:

```powershell
if (!(Test-Path .env)) {
    @("NONNO_DB_PASSWORD=$([guid]::NewGuid().ToString('N'))",
      "NONNO_JWT_SECRET=$([guid]::NewGuid().ToString('N'))$([guid]::NewGuid().ToString('N'))") |
        Set-Content .env -Encoding ascii
}
.\gradlew.bat :backend:installDist
docker compose up -d --build --wait
```

Comprueba `http://127.0.0.1:8088/health/ready`: debe mostrar **ready**. Docker inicia también PostgreSQL y sus migraciones. Conserva el `.env` existente si ya tienes datos.

## 3. Ejecutar en Android Studio

1. Abre la carpeta **NonnoApp** y pulsa **Sync Now** si aparece el aviso de Gradle. Espera a que termine.
   Para ver todas las carpetas dentro de esa raíz, selecciona **Project** en el desplegable del panel izquierdo. La vista **Android** agrupa los módulos y no refleja la jerarquía del disco.
2. Enciende un emulador en **Device Manager** o conecta un celular con depuración USB.
3. En la terminal del proyecto ejecuta:

   ```powershell
   adb devices
   adb reverse tcp:8088 tcp:8088
   ```

4. Selecciona **app** y el dispositivo; pulsa **▶ Run** o **Shift + F10**. Si Run está gris, comprueba que la sincronización haya terminado.
5. Usa **Crear cuenta** para registrar un adulto mayor y un voluntario. Autoriza ubicación y busca en la misma zona para probar solicitudes.

Repite `adb reverse` cuando reinicies el dispositivo. Si hay varios conectados, usa `adb -s ID_DEL_DISPOSITIVO reverse tcp:8088 tcp:8088`. Mantén Docker activo mientras usas la app.

Para probar solo **Emergencia**, instala la APK y entra desde la bienvenida. Este módulo funciona sin Docker, sin iniciar sesión y sin datos móviles. Para el envío real necesitas servicio celular y una SIM activa. Sigue la [guía de pruebas físicas](docs/emergencia/PRUEBA_SMS.md).

## 4. Detener

```powershell
docker compose stop
```

Los datos se conservan. Para volver a iniciar, ejecuta `docker compose up -d --wait`. Pruebas, trazas y respaldos: [guía del integrante 5](docs/INTEGRANTE_5.md).
