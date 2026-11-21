# Plan de implementación de NONNO para cinco integrantes

## 1. Objetivo y organización

Implementar NONNO como aplicación Android nativa en Kotlin, con API Ktor y PostgreSQL en un VPS. El producto incluirá ayuda comunitaria con internet y un módulo local de emergencia mediante SMS.

El proyecto parte de la plantilla inicial de Jetpack Compose. La distribución considera cinco integrantes con disponibilidad equivalente, identificados como **Integrante 1 a 5**.

### Asignación de nombres y guía individual

| Integrante | Nombre |
|---|---|
| 1 | Fabio |
| 2 | Anthony |
| 3 | Juan |
| 4 | Adrian |
| 5 | Andre |

El trabajo actual se centra en **Anthony — Integrante 2**. Su [guía paso a paso](integrante-2-anthony/README.md) detalla archivos, dependencias, integración y la meta de un primer 50% demostrable con datos de prueba. Las imágenes de sus interfaces se colocan en [referencias del Integrante 2](referencias/integrante-2-anthony/README.md). Esa meta no indica que el código ya esté implementado.

Cada persona será responsable de implementar, probar, documentar e integrar su bloque. La equidad se evaluará por complejidad, esfuerzo y riesgos técnicos, no por cantidad de pantallas.

| Integrante | Responsabilidad principal | Entrega central |
|---|---|---|
| 1 | Base Android, identidad y perfiles | Aplicación navegable con registro, autenticación y perfiles |
| 2 | Experiencia del adulto mayor | Solicitudes accesibles, voz y funcionamiento sin conexión |
| 3 | Experiencia del voluntario | Mapa, aceptación de tareas, calificaciones y avisos |
| 4 | Emergencia local | Contactos, widget y alertas SMS con respaldo por llamada |
| 5 | Plataforma comunitaria e infraestructura | API de solicitudes, persistencia, eventos y servidor operativo |

## 2. Responsabilidades por integrante

### Integrante 1 — Base de la aplicación, identidad y perfiles

**Tecnologías:** Kotlin, Compose, Material 3, Navigation Compose, ViewModel, Retrofit y Ktor con JWT.

**Trabajo asignado:**

- Preparar la estructura Android por funcionalidades, con presentación, dominio y datos.
- Configurar navegación, contenedor de dependencias, cliente Retrofit y tratamiento común de errores.
- Crear componentes accesibles compartidos: botones, formularios, confirmaciones y estados de carga, error y vacío.
- Implementar registro, inicio y cierre de sesión, selección de rol y edición del perfil.
- Implementar en Ktor las rutas, servicios y repositorios de usuarios, autenticación y perfiles.
- Proteger contraseñas mediante hash y comprobar permisos por rol y propietario.
- Incorporar consentimiento de datos y ubicación, información declarativa de verificación y reporte básico de incidentes.
- Preparar compilación de desarrollo, configuración por ambiente y procedimiento de APK firmada, con secretos fuera del repositorio.

**Límites de responsabilidad:**

- Define la navegación y los componentes compartidos; cada compañero implementa sus propias pantallas.
- Define el manejo de sesión de la API. Una sesión vencida no debe bloquear la emergencia local ya configurada.

**Criterio de cierre:** ambos roles pueden registrarse, autenticarse y acceder a su navegación; las operaciones privadas rechazan usuarios no autorizados.

### Integrante 2 — Solicitudes del adulto mayor, voz y sincronización

**Tecnologías:** Kotlin, Compose, ViewModel, Room, Retrofit, Coroutines, Flow, WorkManager, TextToSpeech, SpeechRecognizer y APIs de audio.

**Trabajo asignado:**

- Implementar inicio del adulto mayor, creación de ayuda, agenda/listado y detalle de sus solicitudes.
- Permitir seleccionar categoría, descripción y ubicación con consentimiento.
- Incorporar texto, dictado y notas de voz con grabación, reproducción previa, repetición y eliminación.
- Implementar lectura de mensajes mediante TextToSpeech y alternativa textual cuando la voz no esté disponible.
- Implementar consulta de estados, cancelación y finalización utilizando la API del Integrante 5.
- Guardar solicitudes localmente y sincronizarlas con WorkManager cuando regrese internet.
- Diferenciar claramente una operación pendiente de sincronización de una solicitud confirmada por el servidor.
- Generar identificadores de operación estables para que los reintentos no dupliquen solicitudes.
- Implementar también el servicio Ktor de carga y consulta autorizada de notas de voz y fotos de perfil, con límites de tamaño y almacenamiento privado.

**Límites de responsabilidad:**

- Es propietario del almacenamiento local de solicitudes; el almacenamiento de emergencia corresponde al Integrante 4.
- Coordina la declaración de Room con el Integrante 4 para evitar migraciones incompatibles.
- Las reglas definitivas de transición de estados se ejecutan en el servidor.

**Criterio de cierre:** una solicitud puede crearse con texto o audio, permanecer pendiente sin internet y sincronizarse una sola vez; posteriormente puede consultarse, cancelarse o finalizarse.

### Integrante 3 — Voluntarios, mapa, calificaciones y avisos

**Tecnologías:** Kotlin, Compose, Google Maps SDK, Fused Location Provider, Retrofit, Firebase Cloud Messaging, WebSockets y Ktor.

**Trabajo asignado:**

- Implementar inicio del voluntario, lista de solicitudes cercanas, mapa, filtros y detalle.
- Solicitar permisos de ubicación y ofrecer una vista de lista cuando el mapa o la ubicación no estén disponibles.
- Implementar aceptar y descartar solicitudes. Descartar afecta únicamente la vista del voluntario.
- Implementar consulta de tareas asignadas y actualización de sus estados.
- Implementar en Ktor la búsqueda geográfica y el descarte por voluntario, sobre los contratos acordados con el Integrante 5.
- Aplicar ubicación aproximada antes de aceptar y acceso al detalle únicamente para las partes autorizadas.
- Implementar calificaciones de extremo a extremo: formulario del adulto mayor, visualización y API.
- Implementar registro de dispositivos, servicio servidor de FCM y recepción Android de notificaciones.
- Implementar el cliente Android de eventos WebSocket y recuperación del estado mediante REST tras una reconexión.
- Implementar recordatorios de solicitudes pendientes con intervalo configurable y contenido accesible.

**Límites de responsabilidad:**

- El servidor del Integrante 5 decide quién obtiene una solicitud; la interfaz no puede asignarla por sí sola.
- Las notificaciones y los eventos actualizan la experiencia, pero el estado persistido en la API es la referencia.
- La presentación de verificación debe indicar su carácter declarativo.

**Criterio de cierre:** el voluntario encuentra solicitudes, acepta una disponible y recibe sus cambios; el adulto mayor puede calificar únicamente servicios finalizados que le pertenecen.

### Integrante 4 — Contactos, widget y emergencia mediante SMS

**Tecnologías:** Kotlin, Compose, Room, AppWidget con RemoteViews, SmsManager e intents del marcador.

**Trabajo asignado:**

- Implementar contactos de emergencia, grupos, selección de destinatarios y contacto principal.
- Configurar mensaje de alerta y línea de SMS en teléfonos con múltiples SIM.
- Guardar contactos y configuración íntegramente en el dispositivo.
- Implementar un widget que abra directamente la pantalla de emergencia e inicie el aviso con un toque cuando estén listos los destinatarios, el mensaje, el domicilio, el permiso de SMS y la línea.
- Validar configuración, permiso y línea disponible antes de enviar.
- Eliminar destinatarios repetidos y gestionar mensajes de varios segmentos.
- Mostrar resultados por destinatario: en proceso, enviado, error y entrega reportada cuando exista.
- Implementar reintentos manuales solo para destinatarios fallidos y prevención de activaciones duplicadas.
- Mantener disponibles llamadas individuales al contacto principal y accesos a los números oficiales definidos en el entregable.
- Conservar historial local de activaciones y resultados.
- Verificar el permiso `SEND_SMS` con la instalación real de la APK y documentar los dispositivos probados.

**Límites de responsabilidad:**

- El módulo funciona sin internet, sin backend y sin sesión activa después de configurarse.
- Requiere cobertura, línea habilitada y saldo o plan compatible.
- No incluye lectura de SMS, confirmación automática de asistencia, llamadas simultáneas ni escalamiento entre grupos.
- El texto utiliza una referencia de domicilio guardada; no espera obtener GPS al activarse.

**Criterio de cierre:** desde un teléfono real y sin internet se pueden activar SMS a contactos únicos, observar errores y utilizar el respaldo por llamada.

Registrar la validación de la APK de la entrega en la [matriz de dispositivos](emergencia/MATRIZ_DISPOSITIVOS.md). En la prueba sin Wi-Fi ni datos móviles, el teléfono debe conservar servicio celular.

### Integrante 5 — API de solicitudes, datos e infraestructura

**Tecnologías:** Kotlin/JVM, Ktor, PostgreSQL, Exposed, WebSockets, Gradle Kotlin DSL, VPS y Nginx con TLS.

**Trabajo asignado:**

- Crear el módulo backend y su organización Routes → Services → Repositories.
- Preparar conexión PostgreSQL, migraciones versionadas y ejecución de pruebas con base de datos de prueba.
- Implementar creación, consulta, aceptación, cancelación y finalización de solicitudes.
- Validar en servidor las transiciones: pendiente → aceptada → finalizada; cancelación desde pendiente o aceptada.
- Garantizar aceptación atómica: dos voluntarios concurrentes no pueden obtener la misma solicitud.
- Implementar idempotencia mediante identificadores de operación para creación y reintentos.
- Aplicar autorización y visibilidad de datos en cada operación comunitaria.
- Implementar el canal servidor de WebSockets y emitir eventos después de persistir los cambios.
- Conectar esos eventos con el servicio de notificaciones del Integrante 3.
- Desplegar Ktor, PostgreSQL y almacenamiento privado en el VPS.
- Configurar HTTPS, variables de entorno, logs sin datos sensibles, comprobación de salud, respaldos y restauración.

**Límites de responsabilidad:**

- Proporciona la estructura y los mecanismos de migración; los integrantes 1, 2 y 3 implementan las tablas y servicios de sus propios dominios.
- No concentra todas las pruebas ni toda la integración: cada integrante entrega su bloque validado.

**Criterio de cierre:** el servidor procesa solicitudes con autorización, evita asignaciones dobles y duplicados, y funciona mediante HTTPS con un respaldo restaurable.

## 3. Contratos y coordinación técnica

Antes del desarrollo paralelo, los cinco integrantes cerrarán los contratos mínimos y ejemplos de peticiones, respuestas y errores.

| Contrato | Responsable | Consumidores |
|---|---|---|
| Autenticación, usuarios y perfiles | Integrante 1 | Todos los módulos conectados |
| Archivos privados y referencias multimedia | Integrante 2 | Integrantes 1, 3 y 5 |
| Búsqueda cercana, descartes y calificaciones | Integrante 3 | Android y backend |
| Configuración y resultados locales de emergencia | Integrante 4 | Módulo de emergencia |
| Solicitudes, estados e identificadores de operación | Integrante 5 | Integrantes 2 y 3 |
| Eventos de solicitudes | Integrante 5, servidor; Integrante 3, cliente | Pantallas de ambos roles |
| Dispositivos y notificaciones push | Integrante 3 | Servicios del Integrante 5 |

**Reglas compartidas:**

- Mantener un módulo Android `app` organizado por funcionalidades y un módulo JVM `backend`.
- Utilizar MVVM y Repository en Android; DTO separados de entidades de persistencia.
- Compartir la especificación de API; evitar dependencias Android en el backend.
- Usar Kotlin para aplicación y servidor. SQL, configuración del VPS y archivos de despliegue complementan el proyecto.
- Mantener las versiones actuales salvo incompatibilidad comprobada; las nuevas dependencias deben validarse conjuntamente con Gradle y el SDK del proyecto.
- No acceder a PostgreSQL desde Android. Firebase se utiliza para push; los archivos privados residen en el VPS.
- Cada integrante desarrolla con repositorios simulados hasta disponer de la API correspondiente.
- Todos entregan código, pruebas, documentación de uso y evidencia de integración. Ninguna persona queda dedicada exclusivamente a documentación o pruebas.

## 4. Ejecución en paralelo, primeras entregas y dependencias

### 4.1 Forma de trabajo

**Los cinco integrantes empiezan en paralelo. No se espera a que una persona termine todo su bloque para que otra comience.** Primero se comparten bases e interfaces pequeñas; después se conectan funcionalidades ejecutables de forma progresiva.

Las etapas siguientes indican orden de integración, no semanas ni barreras para todo el equipo. Cada integrante puede avanzar a su siguiente tarea cuando sus dependencias concretas estén disponibles. Mientras una implementación externa no esté lista, utiliza una implementación simulada del contrato acordado.

### 4.2 Qué debe entregar primero cada integrante

Estas entregas se realizan al inicio y tienen prioridad sobre completar todas las funciones del bloque.

| Integrante | Primera entrega concreta | A quién desbloquea | Qué desarrolla en paralelo sin esperar |
|---|---|---|---|
| 1 | Base Android compilable con navegación por rol, puntos de entrada para cada funcionalidad, cliente HTTP e interfaz de sesión; contrato de autenticación y perfiles | 2, 3 y 4 pueden conectar pantallas; 5 puede integrar autorización | Componentes accesibles, formularios y lógica de identidad sobre repositorios simulados |
| 2 | Contrato Android de solicitudes, modelos de presentación, repositorio simulado con estados y contrato de archivos privados; propuesta inicial de entidades Room de solicitudes | 3 reutiliza estados y modelos acordados; 5 alinea la API; 1 conoce cómo cargar fotos | Formulario por texto, lista, grabación y reproducción; especificación de persistencia y sincronización |
| 3 | Contratos de búsqueda cercana, descarte, calificación y dispositivos; ejemplos de notificación; interfaz del cliente de eventos y mapa con solicitudes simuladas | 2 conoce cómo abrir calificaciones y recibir cambios; 5 conoce cómo conectar eventos con FCM | Lista, detalle, mapa, permisos y configuración de Maps/FCM |
| 4 | Prueba mínima de un SMS real con la APK instalada y permisos; contrato de configuración e historial local; punto de entrada de emergencia | Todo el equipo confirma viabilidad; 1 incorpora el acceso; 2 coordina Room | Configuración de contactos, grupos, mensaje, estados y pruebas locales de telefonía |
| 5 | Base Ktor ejecutable con comprobación de salud, PostgreSQL de desarrollo, mecanismo de migraciones y contrato del ciclo de solicitudes y eventos | 1, 2 y 3 pueden añadir sus servicios y conectar clientes | Reglas de estados, aceptación atómica e idempotencia con repositorios de prueba |

**Cierre de la primera entrega:** las bases Android y Ktor compilan; los contratos contienen ejemplos de éxito y error; cada pantalla tiene un responsable y una ruta; existe evidencia de la prueba SMS. Si esta última falla, se revisa inmediatamente la viabilidad del dispositivo o instalador; los otros bloques pueden continuar.

### 4.3 Contratos mínimos para evitar esperas y retrabajo

Los responsables consolidarán los acuerdos en la documentación de cada módulo durante la primera etapa. La guía actual de solicitudes está en `backend/README.md`; los demás contratos se documentarán cuando sus servicios existan.

- **Integrantes 1 y 5:** formato de credenciales y usuario autenticado, identificación de roles, propagación del JWT y errores de sesión o permisos. Las pruebas aisladas pueden simular identidad; la integración conectada debe validar autenticación real.
- **Integrantes 2, 3 y 5:** campos mínimos de solicitud, categorías, representación de ubicación, identificadores, estados y operaciones disponibles por rol. `Pendiente de sincronización` es una condición local; no se confunde con el estado `pendiente` confirmado por el servidor.
- **Integrantes 2 y 5:** identificador de operación y respuesta al repetir una creación; referencia del archivo de audio, carga previa a crear la solicitud y conservación local para reintentos. El backend valida que la referencia multimedia pertenezca al usuario autorizado.
- **Integrantes 3 y 5:** consultas cercanas, conflicto cuando otra persona ya aceptó, eventos posteriores a la confirmación en base de datos e interfaz del servicio FCM. El cliente recupera el estado real mediante REST al reconectar.
- **Integrantes 2 y 3:** entrada al formulario de calificación y publicación de cambios observables mediante Flow para refrescar las pantallas. El Integrante 3 entrega el servicio común de avisos; el 2 incorpora su uso y la lectura de contenido con TextToSpeech en el flujo del adulto mayor.
- **Integrantes 1, 2 y 4:** navegación hacia emergencia sin exigir sesión, acceso a dependencias locales y esquema Room. El Integrante 2 consolida la declaración de base de datos y sus migraciones Android; el 4 entrega entidades y DAO de emergencia. Cerrar sesión no elimina la configuración de emergencia.

Los ejemplos de contrato son la referencia tanto de las implementaciones simuladas como de las reales. Si cambia un contrato, su responsable actualiza los ejemplos y coordina la adaptación con sus consumidores antes de integrar el cambio.

### 4.4 Tabla resumen de trabajo en paralelo

Cada fila representa trabajo que los cinco realizan durante la misma etapa. Las celdas describen entregas parciales, no la finalización completa del bloque.

| Etapa | Integrante 1 | Integrante 2 | Integrante 3 | Integrante 4 | Integrante 5 |
|---|---|---|---|---|---|
| **1. Bases y viabilidad** | Base Android, navegación, sesión y contrato de identidad | Contrato de solicitudes, repositorio simulado y diseño Room | Contratos de voluntarios, mapa simulado y configuración Maps/FCM | Prueba SMS real, contrato local y entrada de emergencia | Base Ktor, PostgreSQL, migraciones y contrato de solicitudes |
| **2. Funciones independientes** | Registro, acceso y perfiles con su API | Solicitudes por texto/voz, caché y API de archivos | Lista/mapa, búsqueda y descarte, formulario/API de calificaciones | Contactos, grupos, selección de SIM, widget e historial | Crear/consultar solicitudes, autorización, estados y aceptación atómica |
| **3. Primera integración real** | Integrar identidad con Ktor y probar acceso por roles | Conectar crear/consultar/cancelar/finalizar y archivos con API real | Conectar búsqueda/aceptación y tareas asignadas; integrar calificaciones | Conectar navegación/widget y verificar emergencia sin sesión ni internet | Integrar servicios de 1–3 y probar el ciclo comunitario completo |
| **4. Confiabilidad y avisos** | Manejar sesión vencida, privacidad y permisos; preparar firma | Sincronización WorkManager, reintentos idempotentes y lectura por voz | Integrar FCM, cliente WebSocket, reconexión REST y recordatorios | Fallos por destinatario, reintentos, duplicados y pruebas de SIM | Eventos WebSocket, concurrencia, idempotencia y despliegue de prueba |
| **5. Piloto y entrega** | APK firmada, guía de instalación y revisión del bloque 2 | Usabilidad del adulto mayor y revisión del bloque 3 | Pruebas de voluntarios/avisos y revisión del bloque 4 | Matriz de dispositivos/SMS y revisión del bloque 5 | HTTPS, respaldo/restauración, rendimiento y revisión del bloque 1 |

### 4.5 Dependencias reales y alternativa mientras se espera

| Trabajo que se quiere conectar | Entrega necesaria | Responsables de integrarlo | Mientras esa entrega no esté lista |
|---|---|---|---|
| Pantallas dentro de la aplicación | Navegación y contenedor de dependencias del 1 | 1 con 2, 3 y 4 | Cada propietario construye sus composables y ViewModel con dependencias explícitas y datos simulados |
| Servicios de usuarios, archivos y voluntarios | Base Ktor y mecanismo de migraciones del 5 | 5 con 1, 2 y 3 | Cada propietario desarrolla reglas y repositorios de su dominio contra interfaces de prueba |
| Operaciones comunitarias autenticadas | API de identidad del 1 y validación integrada con el 5 | 1 y 5; después 2 y 3 | Clientes con repositorios simulados; sin simular autenticación en la entrega real |
| Solicitudes del adulto mayor | Operaciones del 5 y servicio de archivos del 2 para audio | 2 y 5 | Completar primero el flujo textual local, grabación, caché y cola de sincronización |
| Consulta y aceptación del voluntario | API de solicitudes del 5 y búsqueda del 3 | 3 y 5 | Lista/mapa con datos simulados y estados de aceptación, conflicto y error |
| Avisos de cambios | Eventos del 5 y servicio FCM/cliente de eventos del 3 | 3 y 5, con consumo del 2 | Consultar manualmente mediante REST; probar avisos con eventos simulados |
| Calificación después de finalizar | Finalización del 5 y API/formulario de calificación del 3 | 2 y 3, con validación del 5 | Probar formulario con una solicitud finalizada de prueba |
| Widget y emergencia | Configuración local, telefonía y permisos del 4 | 4, con acceso Android del 1 | Desarrollar y probar localmente; no requiere terminar ninguna API |

### 4.6 Orden de integración y criterios de avance

1. **Base compartida:** integrar bases Android/Ktor y contratos pequeños. El Integrante 1 coordina configuración Android; el 5, la del backend. Cada integrante confirma que puede compilar y ejecutar lo que necesita.
2. **Identidad:** los integrantes 1 y 5 validan un usuario de cada rol contra una operación protegida. Los demás continúan sus pantallas y pruebas aisladas mientras tanto.
3. **Solicitud textual:** los integrantes 2 y 5 conectan crear y consultar una solicitud real. La primera integración no espera a terminar audio, mapa o notificaciones.
4. **Atención por voluntario:** los integrantes 3 y 5 conectan búsqueda y aceptación; con el 2 validan que el adulto mayor vea el nuevo estado y pueda cancelar o finalizar. Después se integra la calificación.
5. **Voz y conectividad:** los integrantes 2 y 5 verifican audio y reintentos sin duplicación; los integrantes 3 y 5 conectan eventos y notificaciones; el 2 comprueba su efecto en las pantallas del adulto mayor.
6. **Emergencia independiente:** el 4 integra el widget con el 1 desde que exista la base Android. Sus pruebas reales transcurren durante las etapas anteriores y no esperan al flujo comunitario.
7. **Piloto:** el 5 publica el servidor de prueba; el 1 genera la APK firmada; todos validan sus bloques contra esa misma versión. La entrega final exige aprobar los casos críticos de la sección 5.

### 4.7 Reglas para trabajar sin conflictos

- Preparar un repositorio Git compartido antes de comenzar el trabajo paralelo; la carpeta inspeccionada todavía no tiene repositorio inicializado. Trabajar con ramas por tarea y cambios pequeños revisados, manteniendo la rama principal compilable.
- El Integrante 1 consolida cambios de Gradle raíz, catálogo de versiones, configuración Android y navegación principal. El 5 mantiene la configuración del módulo backend. Los demás proponen los cambios compartidos que necesita su funcionalidad, evitando editar simultáneamente esos archivos.
- Cada integrante mantiene sus pantallas, ViewModel, repositorios y servicios propios. El Integrante 3 implementa también el formulario de calificación y el servicio de eventos compartido; el 2 los incorpora sin duplicarlos.
- Cada propietario escribe las migraciones de sus tablas del servidor; el 5 coordina su orden y ejecución. En Android, el 2 consolida las migraciones Room y el 4 verifica que preserven contactos e historial.
- Una entrega parcial incluye código ejecutable, ejemplos de uso y pruebas del comportamiento entregado. Una pantalla que solo funciona con datos simulados se identifica explícitamente y no cuenta como integración completa.
- Hacer una coordinación breve diaria para comunicar contratos disponibles, cambios y bloqueos. Revisar integración y carga al cerrar cada etapa; no dejar las conexiones entre bloques para el final.
- Si una dependencia se retrasa, su consumidor avanza con el contrato simulado y las pruebas de su bloque. Si cambia la viabilidad técnica, como el permiso SMS, se revisa el impacto con todo el equipo.
- Reasignar tareas auxiliares cuando un bloque concentre más esfuerzo del previsto, manteniendo un único propietario por contrato. Cada integrante conserva responsabilidad sobre las pruebas e integración de lo que entrega.

## 5. Validación y definición de terminado

Cada integrante implementará pruebas de su dominio y revisará el bloque de otro integrante: **1 → 2 → 3 → 4 → 5 → 1**.

La entrega completa debe demostrar:

- Registro de ambos roles y rechazo de operaciones ajenas o no autorizadas.
- Solicitudes por texto y audio, con denegación de permisos y alternativa textual.
- Creación sin conexión y sincronización posterior sin duplicados.
- Aceptación concurrente por dos voluntarios con un único ganador.
- Cancelación, finalización y calificación bajo las reglas del servidor.
- Ubicación limitada según autorización y archivos privados inaccesibles para terceros.
- Actualización mediante eventos y recuperación REST cuando fallen eventos o push.
- Emergencia sin internet y sin sesión, con destinatarios repetidos, fallos, reintentos y múltiples SIM cuando haya equipo disponible.
- Interfaz con texto ampliado, TalkBack, controles grandes y pruebas con adultos mayores o participantes representativos.
- Respuesta habitual del backend menor a dos segundos bajo condiciones de prueba registradas.
- Instalación de APK firmada, permisos SMS comprobados y restauración de un respaldo del VPS.

Quedan fuera del prototipo pagos, seguros, revisión oficial de antecedentes, conferencias telefónicas, confirmación automática de respuestas SMS y disponibilidad garantizada de voluntarios.

## Referencias

- [Entregable 1 — NONNO](<../../Entregables/ENTREGABLE 1 - NONNO - GRUPO 04 (1).pdf>): idea general, objetivos, accesibilidad, privacidad y alcance.
- [Entregable 2 — NONNO](<../../Entregables/PROYECTO NONNO - ENTREGABLE 2 (1).pdf>): requisitos, stack, arquitectura, flujos comunitarios y emergencia local.
