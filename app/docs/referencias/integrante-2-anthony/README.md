# Referencias de interfaces — Anthony, Integrante 2

Coloca aquí las imágenes de las interfaces del adulto mayor. Estas carpetas ya están creadas y se versionan gracias a sus archivos `.gitkeep`.

| Carpeta | Qué colocar | Prioridad para el primer 50% |
|---|---|---|
| `01-inicio/` | Inicio del adulto mayor, accesos principales y jerarquía | Alta |
| `02-nueva-solicitud/` | Categoría, descripción, ubicación/referencia y confirmación | Alta |
| `03-mis-solicitudes/` | Agenda/listado, filtros y estado vacío | Alta |
| `04-detalle/` | Detalle pendiente/aceptada/finalizada/cancelada | Alta |
| `05-nota-de-voz/` | Control grabar/detener/escuchar/repetir y permisos | Alta |
| `06-estados-y-dialogos/` | Cancelar, finalizar, error, carga, consentimiento y pendiente local | Alta |

Si una imagen representa varias pantallas, colócala una vez e indica en las notas qué partes corresponden a cada flujo. No es necesario duplicarla. El calendario avanzado, login, mapa del voluntario, perfil y emergencia pertenecen a otros bloques; pueden usarse como contexto visual sin trasladar su implementación a Anthony.

## Formato y nombres

- Preferir `.png`, `.jpg` o `.webp` legibles; evitar imágenes gigantes de tableros completos cuando basta una captura de pantalla.
- Nombre sugerido: `nueva-solicitud-v01.png`, `detalle-aceptada-v01.png`.
- Acompañar la imagen con un `.md` del mismo nombre, por ejemplo `nueva-solicitud-v01.md`.
- Incluir origen de la referencia, qué se debe respetar, cambios solicitados, navegación y qué ocurre al tocar cada acción.
- Usar datos ficticios. No colocar tokens, direcciones, teléfonos personales ni capturas con información privada.
- Las referencias guían el diseño; no se añaden como imágenes de fondo en `android/src/main/res` para simular una pantalla funcional.
- No colocar estas referencias dentro de `tmp/`, que está pensado para archivos temporales ignorados por Git.

## Plantilla de notas por referencia

```text
Pantalla:
Archivo de imagen:
Origen de la referencia:
Qué conservar:
Qué cambiar:
Acción principal y destino:
Acción de volver:
Comportamiento sin datos:
Comportamiento al cargar o fallar:
Texto ampliado y lectura accesible:
```

No necesitas completar todas las referencias para empezar con modelos y persistencia. Antes de ajustar visualmente una pantalla, revisar su imagen y sus notas. Si todavía no hay referencia, construir un esquema funcional sencillo y documentar las decisiones visuales provisionales.

Guía de implementación: [Anthony — Integrante 2](../../integrante-2-anthony/README.md).
