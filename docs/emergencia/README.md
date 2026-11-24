# Emergencias de NONNO

El adulto mayor abre **Emergencia** desde **¿Qué necesitas?** después de iniciar sesión. Android también ofrece los widgets **Alerta de emergencia** y **Llamadas de emergencia**. Ambos funcionan con la sesión recordada del adulto mayor.

## Preparación

1. El adulto mayor registra su DNI en **Emergencia → Preparar mi ayuda → Personas de confianza**. Si su cuenta todavía no tiene celular, puede registrarlo allí.
2. En su perfil, el voluntario abre **Voluntario / Contacto** e ingresa ambos DNI y su celular. NONNO envía un código al celular del adulto mayor. El código vence a los diez minutos y admite cinco intentos.
3. El adulto mayor comparte el código si acepta el vínculo. El voluntario lo escribe en NONNO y el contacto aparece en ambas cuentas.
4. El adulto mayor puede elegir un contacto principal o quitar un vínculo. NONNO sincroniza los números y el principal cuando dispone de internet.
5. En **Preparar mi ayuda**, configurar el mensaje y la referencia para SMS y habilitar el permiso de SMS. El mensaje y la referencia de una cuenta vinculada se guardan en el backend y se copian al dispositivo. El permiso y la SIM se eligen en cada teléfono.

Los tres modos de alarma se gestionan en **Voluntario / Contacto**. Android controla las notificaciones de la app, el volumen y las excepciones de No molestar.

## Activación y respaldo

El botón **Pedir ayuda** confirma el aviso. El widget de alertas lo inicia al tocar **Enviar alerta**. NONNO intenta contactar al backend por internet. Si la red o el backend fallan, usa el respaldo por SMS. Si el backend creó el aviso, NONNO espera hasta 25 segundos y usa SMS para los contactos sin acuse conocido. Los acuses indican que Android publicó la notificación. La llamada o la asistencia quedan a cargo de la persona.

El respaldo usa los números de la última sincronización y necesita SIM, señal, permiso de SMS y un plan compatible. Una activación que cambia de red puede llegar por ambos canales.

**Avisos anteriores** conserva los intentos SMS y distingue envío, entrega reportada y error. Los reintentos manuales reutilizan el mensaje y la SIM de ese intento. Si el resultado quedó sin confirmar, el SMS podría haber salido.

## Llamadas

**Llamar al contacto** en el widget inicia la llamada cuando Android concede el permiso. Si se deniega, abre el marcador para confirmación. **Servicios de emergencia** abre la lista e intenta iniciar la llamada al contacto principal con el permiso concedido. Android puede poner la pantalla de llamada en primer plano. Al volver a NONNO, la lista queda abierta.

Los servicios oficiales abren el marcador para confirmar la llamada. El operador decide si permite una segunda llamada cuando ya hay una en curso. Usar números de prueba durante la validación.

## Backend y sesión

Flyway aplica las migraciones V9 y V10. El backend almacena los DNI como claves HMAC, los vínculos verificados, el contacto principal, la configuración y los acuses. Las copias de cada migración deben permanecer idénticas.

Configurar `NONNO_EMERGENCY_KEY` con una clave persistente. Para verificar por SMS, usar `NONNO_TWILIO_ACCOUNT`, `NONNO_TWILIO_TOKEN` y `NONNO_TWILIO_MESSAGING_SERVICE`. Para la alarma remota se necesitan `NONNO_FCM_SERVICE_ACCOUNT` y las propiedades `nonno.firebase*` de la app.

La copia local de contactos y el historial SMS están separados por cuenta. La app restaura la cuenta recordada y renueva el acceso cuando se conecta. La credencial de renovación vence a los 90 días o al revocar la sesión. Las instalaciones que conservan una sesión del sistema anterior adquieren la nueva credencial al iniciar sesión con el backend actualizado.

## Compilar y probar

```powershell
.\gradlew.bat :app:assembleDebug :app:lintDebug
.\gradlew.bat :backend:installDist
.\gradlew.bat :app:connectedDebugAndroidTest
```

Con una base PostgreSQL local desechable cuyo nombre termine en `_qa`, configurar `NONNO_QA_JDBC`, `NONNO_QA_USER` y `NONNO_QA_PASSWORD`, y ejecutar `.\gradlew.bat :backend:verifyEmergency`. La prueba aplica todas las migraciones y usa transportes simulados. Usar una base nueva en cada ejecución.

Las pruebas Android cubren la sesión guardada, el motor SMS con una SIM simulada, los canales de alarma y el registro de widgets. Conceder el permiso de notificaciones a la app de prueba en Android 13 o posterior para ejecutar el caso de los canales.

Para la prueba de la interfaz con backend local, usar un usuario Android de pruebas con SMS denegado y cuentas de prueba ya vinculadas. Designar al voluntario como principal, guardar mensaje y domicilio, y mantener FCM deshabilitado en ese backend para comprobar el respaldo. La clase `EmergencyNavigationTest` recibe el correo del adulto mayor en `emergencyQaElder`, el correo del voluntario en `emergencyQaVolunteer` y su contraseña de prueba común en `emergencyQaPassword` como argumentos de instrumentación. El caso de voluntario usa un adulto mayor de prueba llamado `QA elder`.

La APK queda en `app/build/outputs/apk/debug/app-debug.apk`. La prueba completa requiere dos Android con NONNO instalado, un backend de pruebas con FCM y un servicio SMS habilitado. Probar recepción con la pantalla bloqueada, sin internet en cada equipo y con los permisos denegados. Registrar los resultados físicos en la [matriz de dispositivos](MATRIZ_DISPOSITIVOS.md).
