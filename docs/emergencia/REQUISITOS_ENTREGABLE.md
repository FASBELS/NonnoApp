# Requisitos del Entregable 2 - Módulo de Emergencia

## Números Oficiales (RF03)
La aplicación debe incluir acceso rápido a los siguientes números de emergencia oficiales en Perú:
- SAMU: 106
- PNP (Policía Nacional): 105
- Bomberos: 116
- Defensa Civil: 115

**Regla de marcado:** La aplicación NO debe llamar automáticamente a estos números oficiales. Debe abrir el marcador del teléfono (`ACTION_DIAL`) con el número ya escrito, para que el usuario confirme la llamada manualmente.

## Reglas de Envío de SMS (RF03 / RF04 / RF14)
- El SMS se envía utilizando la línea del dispositivo y los datos guardados localmente.
- Los destinatarios son contactos habilitados dentro de grupos seleccionados.
- **Sin escalamiento:** Todos los seleccionados reciben la alerta al mismo tiempo. No se espera a que uno conteste para avisar al siguiente.
- **Sin duplicados:** Si un número está en varios grupos seleccionados, solo debe recibir un mensaje por activación.
- **Reintentos:** Ante un error de envío, la app debe ofrecer reintentar el envío *solo* a los destinatarios fallidos, no reenviar a todos.
- La aplicación no detecta si el contacto leyó el mensaje o si está ayudando, solo muestra el estado del envío (enviado, error).