<div align="center">

<img src="app/src/main/res/drawable/logo_nonno.png" alt="Logo de NONNO" width="120">

# NONNO

**Ayuda comunitaria entre adultos mayores y voluntarios cercanos.**

![Android](https://img.shields.io/badge/Android-Jetpack%20Compose-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-JVM-7F52FF?logo=kotlin&logoColor=white)
![Ktor](https://img.shields.io/badge/API-Ktor-087CFA)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-Flyway-4169E1?logo=postgresql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)

[Funcionalidades](#funcionalidades) · [Ejecutar en local](#ejecutar-en-local) · [Desplegar](#desplegar)

</div>

Los adultos mayores publican solicitudes de ayuda y los voluntarios las aceptan y acompañan.

> [!IMPORTANT]
> La alerta SOS se envía por SMS desde el teléfono, así que funciona sin sesión y sin conexión al servidor.

| Capa | Tecnología |
|---|---|
| App móvil | Android · Kotlin · Jetpack Compose |
| API | Kotlin/JVM · Ktor · JWT |
| Datos | PostgreSQL · migraciones Flyway |
| Infraestructura | Docker Compose · VPS o AWS EC2 |
| Notificaciones | Firebase Cloud Messaging (opcional) |

## Funcionalidades

- Registro e inicio de sesión con rol de adulto mayor o voluntario, foto de perfil y consentimiento de datos.
- Solicitudes de ayuda con ubicación, descubrimiento por cercanía y seguimiento en tiempo real (WebSocket).
- Calificaciones, reportes y descarte de solicitudes.
- Contactos de emergencia y alerta SOS por SMS, con ubicación.
- Archivos privados (fotos) validados y servidos por un servicio dedicado.
- Notificaciones push (requiere configurar FCM).

## Estructura

```
NonnoApp/
├── app/             Aplicación Android: pantallas Compose, red y almacenamiento local
├── backend/         API Ktor: identidad, solicitudes, voluntariado, eventos, emergencias
│   └── deploy/      Docker Compose y guía de despliegue en VPS
├── files-service/   Validación, almacenamiento y acceso a archivos privados
├── sql/             Copia de las migraciones que usa Docker
├── aws/             Configuración de despliegue en AWS
└── scripts/         Empaquetado, respaldo y restauración
```

## Requisitos

- JDK 21
- Android Studio con Android SDK 37
- Docker Desktop
- Un dispositivo Android o un emulador con `adb`

## Ejecutar en local

1. **Configura las variables.** Copia `.env.example` a `.env` y completa las claves.

   > [!CAUTION]
   > No subas `.env*`, `local.properties`, `keystore.properties` ni claves de firma. Tampoco pongas credenciales ni datos personales en el código, en las pruebas ni en capturas.

2. **Levanta el backend y la base de datos** desde la raíz del proyecto:

   ```powershell
   .\gradlew.bat :backend:installDist
   docker compose up -d --build --wait
   ```

   Comprueba que `http://127.0.0.1:8088/health/ready` responde `ready`.

3. **Conecta el dispositivo al backend local:**

   ```powershell
   adb devices
   adb -s ID_DEL_DISPOSITIVO reverse tcp:8088 tcp:8088
   ```

   > [!TIP]
   > Repite `adb reverse` cada vez que reinicies o cambies de dispositivo.

4. **Ejecuta la app:** en Android Studio, abre `NonnoApp`, elige la configuración `app` y el dispositivo, y pulsa **Run**.

## Compilar y comprobar

```powershell
.\gradlew.bat :app:assembleDebug     # APK de depuración
.\gradlew.bat :app:lintDebug         # análisis de Android Lint
.\gradlew.bat :backend:installDist   # backend listo para Docker
.\gradlew.bat :backend:build         # compila y empaqueta el backend
```

## Desplegar

Genera el paquete del servidor:

```powershell
.\scripts\package-vps.ps1   # VPS genérico
.\scripts\package-aws.ps1   # AWS EC2
```

El ZIP queda en `local/releases` y contiene el backend compilado, las migraciones y la configuración de Docker. Las claves y los datos locales no se incluyen. El servidor solo necesita Docker y Compose; los pasos están en [`backend/deploy/README.md`](backend/deploy/README.md) y [`aws/README.md`](aws/README.md).

> [!NOTE]
> TLS, la firma del APK de distribución y FCM se configuran aparte de este entorno local.
