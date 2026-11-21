# Matriz de validación de Emergencia en teléfonos físicos

## Evidencia anterior

El usuario confirmó que el SOS funcionó en una prueba entre dos celulares. El [registro de Codex](REGISTRO_CODEX.md) recoge esa confirmación sin modelo, Android, operador ni APK identificados. La prueba es un antecedente y los resultados de esta entrega siguen pendientes.

## APK de la entrega

Completar tras instalar el archivo que se entregará. Copiar esta tabla por equipo o por configuración de SIM. Anotar los resultados observados y vincular evidencia sin incluir números de teléfono, direcciones ni mensajes personales.

| Fecha | Marca y modelo | Android / launcher | Operador y SIM | Instalador | Versión / commit / SHA-256 de la APK |
|---|---|---|---|---|---|
| — | — | — | — | — | — |

Seguir los pasos y criterios de [PRUEBA_SMS.md](PRUEBA_SMS.md). Usar **Aprobado**, **Falló**, **Bloqueado** o **Pendiente**. Registrar por separado el estado mostrado por NONNO y la recepción confirmada por el destinatario.

| Caso | Comprobación | Resultado | Observación o evidencia |
|---|---|---|---|
| P01 | Denegación, revocación y acceso a Ajustes | Pendiente | — |
| P02 | Concesión preventiva de SMS sin activar un aviso | Pendiente | — |
| S01 | Envío sin Wi-Fi ni datos móviles, con señal celular | Pendiente | — |
| S02 | Número repetido en grupos seleccionados | Pendiente | — |
| S03 | Mensaje de varias partes | Pendiente | — |
| F01 | Fallo real, bloqueo previo al envío o espera vencida | Pendiente | — |
| F02 | Reintento selectivo tras un fallo parcial | Pendiente | — |
| D01 | Selección explícita con dos SIM y línea retirada | Pendiente | Requiere dos SIM activas. |
| D02 | Línea predeterminada con permiso para listar SIM denegado | Pendiente | — |
| W01 | Instalación del widget, bloqueo por configuración y flujo de permiso | Pendiente | — |
| W02 | Envío desde widget, origen en historial y bloqueo de doble activación | Pendiente | — |
| L01 | Marcador del contacto principal y de servicios de emergencia | Pendiente | Verificar sin realizar llamadas a números oficiales. |
| H01 | Persistencia y reapertura sin reenvío automático | Pendiente | — |
