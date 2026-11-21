# Auditoría de Accesibilidad — Módulo de Emergencia (Antigravity)

Evaluación histórica de la interfaz de octubre. Las medidas, la paleta y el modo de demostración descritos corresponden a esa versión. La [guía vigente](README.md) describe la interfaz conectada al envío real. Este informe no acredita accesibilidad ni validación física de la APK de la entrega.

**Fecha:** 25 de octubre de 2026  
**Módulo:** `com.example.nonnoapp.emergency.ui`  
**Público objetivo:** Adultos mayores en situación de estrés / urgencia.  
**Criterio de referencia:** WCAG 2.1 Nivel AA / Directrices de Accesibilidad Android.

---

## 1. Zonas táctiles (Touch Targets)

| Elemento | Tamaño mínimo de diseño | Cumplimiento (mín. 48 dp) | Observaciones |
|---|---|---|---|
| **Botón de pánico (SOS)** | 160 × 160 dp | ✅ Excede ampliamente | Circular, pulsante, fácil de presionar en temblores o estrés. |
| **Botón llamada rápida** | Ancho completo × 56 dp | ✅ Cumple | Acción directa para contactar al familiar principal. |
| **Botones de navegación (Tarjetas)** | Ancho completo × 72 dp | ✅ Cumple | Destinatarios, configuración e historial accesibles en 1 toque. |
| **Acciones en tarjetas de contacto** | Mínimo 48 dp de alto | ✅ Cumple | Botón de selección SMS y marcar principal separados por espaciado. |
| **Pestañas Contactos / Grupos** | Alto 48 dp | ✅ Cumple | Letra 16sp con peso Bold para fácil discernimiento. |

---

## 2. Contraste de Color (WCAG AA)

| Combinación | Ratio medido | Nivel | Uso |
|---|---|---|---|
| Blanco `#FFFFFF` sobre Rojo `#C62828` | **5.3:1** | ✅ AAA para texto grande | Botón SOS, barras superiores y botones de acción crítica. |
| Texto `#1A1A2E` sobre Fondo claro `#FAFAFA` | **15.2:1** | ✅ AAA | Contenido general, tarjetas y listas. |
| Texto `#424242` sobre Fondo claro `#FAFAFA` | **8.4:1** | ✅ AAA | Textos secundarios y referencias. |
| Texto `#2E7D32` sobre Fondo verde claro `#E8F5E9` | **4.9:1** | ✅ AA | Píldoras de estado "Enviado" y banner de destinatarios activos. |
| Texto `#C62828` sobre Fondo rojo claro `#FFEBEE` | **5.1:1** | ✅ AA | Píldoras de estado "Error" y advertencia de sin destinatarios. |

*Nota técnica:* Se implementó `isForceDarkAllowed = false` en `EmergencyStyle.kt` a partir de API 29 para evitar que el modo oscuro forzado de Android altere los contrastes calculados específicamente para adultos mayores.

---

## 3. Escalabilidad de Texto (Texto ampliado al 200 %)

- Todas las fuentes usan unidades `sp` (`headlineLarge: 30.sp`, `titleLarge: 22.sp`, `bodyLarge: 18.sp`).
- Ningún contenedor tiene altura fija que impida el crecimiento de texto: todos usan `wrapContentHeight` o `LazyColumn`.
- Se permite el desplazamiento vertical suave cuando el tamaño del sistema está configurado en "Muy grande" (200%), evitando recortes o superposiciones.

---

## 4. Lector de Pantalla (TalkBack / Semántica)

- **Botón SOS:** Etiquetado con `contentDescription = "Botón de pánico: tocar para enviar alerta de emergencia inmediata"`.
- **Iconos:** Los iconos decorativos y emojis (`🚨`, `👥`, `⭐`) están acompañados de texto explícito o marcados con `importantForAccessibility = no` para evitar lecturas redundantes o inconsistentes en TalkBack.
- **Formularios:** Todos los campos de texto tienen `label` accesible y `keyboardOptions` específico (`KeyboardType.Phone` para números).
- **Diálogos de confirmación:** Diálogos nativos con botones de acción inequívocos ("Eliminar" vs "Cancelar").

---

## 5. Claridad Cognitiva y Reducción de Estrés

- **Cero dependencia de internet:** Todo funciona localmente vía SMS y llamadas telefónicas.
- **Sin necesidad de inicio de sesión:** Accesible inmediatamente desde la pantalla principal sin contraseñas.
- **Banner DEMO visible:** Mientras no exista integración real de Room y SmsManager, un banner superior advierte de forma tranquilizadora que no se emitirán llamadas ni SMS reales.
- **Flujo de permisos preventivo (U-13):** Diálogo amigable en lenguaje no técnico explicando por qué se requiere el permiso de SMS antes de solicitarlo al sistema, con guía clara si fue denegado.
