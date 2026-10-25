@echo off
setlocal
cd /d "%~dp0"
if not defined ANDROID_HOME set "ANDROID_HOME=C:\Android\Sdk"
if not exist "%JAVA_HOME%\bin\jlink.exe" set "JAVA_HOME=%USERPROFILE%\.gradle\jdks\eclipse_adoptium-21-amd64-windows.2"
if not exist "%JAVA_HOME%\bin\jlink.exe" (
  echo Configura JAVA_HOME con la carpeta de un JDK 21 completo.
  pause
  exit /b 1
)
if not exist "%ANDROID_HOME%\platform-tools\adb.exe" (
  echo Configura ANDROID_HOME con la carpeta donde instalaste el SDK Android.
  pause
  exit /b 1
)
call "%ANDROID_HOME%\platform-tools\adb.exe" reverse tcp:8090 tcp:8090
if errorlevel 1 (
  echo Conecta un solo celular por USB, desbloquealo y autoriza la depuracion.
  pause
  exit /b 1
)
call gradlew.bat :app:installDebug :backend:installDist --console=plain
if errorlevel 1 (
  echo No se pudo completar la compilacion o instalacion. Revisa el error anterior.
  pause
  exit /b 1
)
set "NONNO_GEOCODING_CACHE_DIR=%~dp0backend\build\geocoding-cache"
echo.
echo Abre NONNO y entra en Elegir punto en el mapa para buscar una direccion.
echo Manten esta ventana abierta y el celular conectado por USB.
echo La PC necesita internet. Pulsa Ctrl+C para detener el buscador.
"%JAVA_HOME%\bin\java.exe" -cp "%~dp0backend\build\install\backend\lib\*" pe.nonno.backend.GeocodingDevServerKt
if errorlevel 1 (
  echo No se pudo iniciar el buscador. Comprueba que no haya otro servicio usando el puerto 8090 o la misma cache.
  pause
  exit /b 1
)
