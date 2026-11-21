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
- **Sin escalamiento:** La app intenta enviar a todos los destinatarios elegibles en la misma activación. El envío a cada persona es independiente de la respuesta de las demás.
- **Sin duplicados:** Si un número está en varios grupos seleccionados, solo debe recibir un mensaje por activación.
- **Reintentos:** Ante un error de envío, la app debe ofrecer reintentar el envío *solo* a los destinatarios fallidos, no reenviar a todos.
- La app muestra el estado por destinatario (en proceso, enviado, error o entrega reportada cuando el operador la informa). La lectura del SMS y la asistencia quedan fuera de ese seguimiento.
