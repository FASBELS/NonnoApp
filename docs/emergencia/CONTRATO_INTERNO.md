# Contrato interno de Emergencia — v1

Paquete: `com.example.nonnoapp.emergency`, junto a `volunteer/` y `maps/`.
Las firmas Kotlin reproducidas abajo son la API que consume el equipo de UI.
Los archivos de `domain/` son la fuente de verdad; cualquier cambio debe actualizar este contrato antes de integrar.

## Dependencias y entrada para UI

```kotlin
val container = EmergencyContainer.from(context)
val repository: EmergencyRepository = container.repository
val engine: AlertEngine = container.alertEngine
val lines: SimLineProvider = container.simLineProvider
val calls: CallHelper = container.callHelper
```

`from(context)` devuelve la misma instancia dentro del proceso. No conserva el contexto recibido.
`EmergencyContainer.fake()` crea una instancia independiente para previews y pruebas; conservarla con `remember` o en el propietario del ViewModel.
Ambas fábricas usan exclusivamente `Fake*` en esta entrega y exponen `demonstration == true`.
UI debe mostrar «Demostración: no se enviarán SMS ni se realizarán llamadas».

Las colecciones del repositorio son `Flow`; recogerlas con el ciclo de vida de la pantalla.
`AlertEngine.state` y `SimLineProvider.state` son `StateFlow` de solo lectura.
Invocar las operaciones suspendidas desde `viewModelScope` u otro scope del consumidor.
El motor no solicita permisos ni muestra pantallas: devuelve resultados tipados que UI representa.
No se necesita sesión, red, Retrofit, GPS ni backend.

## Semántica de datos

- UI genera IDs estables, no vacíos (por ejemplo `UUID.randomUUID().toString()`). Guardar un ID existente lo actualiza.
- `ContactoEmergencia.seleccionado` incluye directamente al contacto. Un grupo seleccionado incluye todos sus miembros. Se toma la unión; no se duplica un destinatario por aparecer en varios grupos.
- El contacto principal es opcional e independiente de la selección SMS. UI recoge `primaryContact` y pasa su teléfono a `CallHelper.dial`.
- Borrar un contacto lo retira de todos los grupos y limpia el principal si corresponde. Borrar un grupo no borra sus contactos. Borrar IDs inexistentes es idempotente.
- Los grupos solo admiten IDs de contactos existentes. Los mocks rechazan IDs/nombres/teléfonos vacíos; la validación telefónica completa corresponde a la futura implementación real.
- Se permite guardar configuración incompleta como borrador. `activate` decide si puede enviarse.
- `subscriptionId == null` representa la línea SMS predeterminada del sistema. Un ID explícito no cambia silenciosamente de línea.
- `historial` (`history`) se ordena de más reciente a más antiguo. Cada alerta guarda una copia de mensaje, domicilio, línea y destinatarios: editar/borrar contactos no reescribe activaciones anteriores.
- Los mocks solo conservan memoria durante el proceso. La persistencia Room y la prevención de duplicados tras reiniciar pertenecen a la implementación real.

## Activación, permisos y estados

`activate(origen)` devuelve `Iniciada(alertaId)` o `Rechazada(fallo)`.
La prioridad de validación es alerta en curso, configuración/destinatarios, permiso SMS y línea.
Un rechazo no crea historial ni sustituye la alerta visible. UI debe representar el resultado devuelto además de recoger `state`.
`Iniciada` significa que comenzó el procesamiento; no acredita envío ni entrega.

| Fallo tipado | Acción esperada de UI |
|---|---|
| `FaltaConfiguracion(motivos)` | Abrir configuración/contactos según los campos faltantes. |
| `FaltaPermiso(permiso)` | Explicar y solicitar `SEND_SMS`; manejar denegación y retorno desde Ajustes. |
| `SinLinea(subscriptionId)` | Mostrar línea no disponible y permitir revisar la configuración. |
| `AlertaYaActiva(alertaId)` | Mostrar la alerta existente sin activar otra. |
| `AlertaNoEncontrada(alertaId)` | Actualizar historial; no reintentar un ID inexistente. |
| `SinDestinatariosFallidos` | Deshabilitar reintento cuando no hay errores. |

UI solicita `SEND_SMS`; en la futura telefonía real `READ_PHONE_STATE` será opcional para enumerar SIM.
Después de permisos o cambios de SIM llamar a `SimLineProvider.refresh()`.
`EstadoLineas.motivo` comunica por qué no se enumeran líneas; denegar lectura no equivale automáticamente a impedir usar la línea predeterminada.
Los mocks nunca inspeccionan permisos Android: los escenarios se configuran mediante `FakeSimLineProvider.simulate`.

| Estado por destinatario | Significado |
|---|---|
| `EN_PROCESO` | Envío/resultado pendiente; bloquea una segunda activación. |
| `ENVIADO` | El resultado de envío fue favorable. No confirma recepción. |
| `ERROR` | Falló el envío; es candidato a reintento manual. |
| `ENTREGA_REPORTADA` | El operador informó entrega. No significa asistencia confirmada. |

`retryFailed(alertaId)` reutiliza el ID y la copia de destinatarios/mensaje/línea del historial.
Solo cambia `ERROR` a `EN_PROCESO`, incrementa `intento` y limpia su error.
Conserva destinatarios exitosos y sus intentos. Revalida permiso/línea y rechaza si otra alerta sigue en proceso.
En producción, fallar una parte de un SMS multipartes hará fallar al destinatario; los mocks simulan el resultado agregado y no dividen mensajes.

## Llamadas y números oficiales

`CallHelper.dial` queda definido para abrir `ACTION_DIAL` en el adaptador real: el usuario confirma la llamada en el marcador; no requiere `CALL_PHONE`.
`FakeCallHelper` solo devuelve `Simulada` y guarda `lastDialed` para pruebas; no abre aplicaciones.
`officialNumbers` está vacío hasta recibir los números del Entregable 2. No se incorporan números supuestos.
`dialOfficial` devuelve `NoDisponible` si el ID no existe.

## Firmas exactas

### EmergencyModels.kt

```kotlin
package com.example.nonnoapp.emergency.domain

data class ContactoEmergencia(
    val id: String,
    val nombre: String,
    val telefono: String,
    val seleccionado: Boolean = false,
)

data class GrupoContacto(
    val id: String,
    val nombre: String,
    val contactoIds: Set<String> = emptySet(),
    val seleccionado: Boolean = false,
)

/** A null subscription uses the system default SMS line. No GPS is requested. */
data class ConfiguracionAlerta(
    val mensaje: String,
    val referenciaDomicilio: String,
    val subscriptionId: Int? = null,
)

enum class OrigenAlerta { PANTALLA, WIDGET, PRUEBA }
enum class EstadoDestinatario { EN_PROCESO, ENVIADO, ERROR, ENTREGA_REPORTADA }

/** Immutable recipient snapshot: subsequent contact edits do not rewrite history. */
data class ResultadoDestinatario(
    val id: String,
    val nombre: String,
    val telefono: String,
    val estado: EstadoDestinatario = EstadoDestinatario.EN_PROCESO,
    val intento: Int = 1,
    val error: String? = null,
)

data class AlertaLocal(
    val id: String,
    val creadaEnEpochMillis: Long,
    val origen: OrigenAlerta,
    val mensaje: String,
    val referenciaDomicilio: String,
    val subscriptionId: Int?,
    val destinatarios: List<ResultadoDestinatario>,
) {
    val enProceso: Boolean
        get() = destinatarios.any { it.estado == EstadoDestinatario.EN_PROCESO }
}

/** ENVIADO is a send report; ENTREGA_REPORTADA is not confirmation of assistance. */
data class EstadoAlerta(val alerta: AlertaLocal? = null, val demostracion: Boolean = false)

enum class MotivoConfiguracion { MENSAJE_VACIO, DOMICILIO_VACIO, SIN_DESTINATARIOS }

sealed interface FalloValidacion {
    data class FaltaConfiguracion(val motivos: Set<MotivoConfiguracion>) : FalloValidacion
    data class FaltaPermiso(val permiso: String) : FalloValidacion
    data class SinLinea(val subscriptionId: Int?) : FalloValidacion
    data class AlertaYaActiva(val alertaId: String) : FalloValidacion
    data class AlertaNoEncontrada(val alertaId: String) : FalloValidacion
    data object SinDestinatariosFallidos : FalloValidacion
}

sealed interface ResultadoActivacion {
    data class Iniciada(val alertaId: String) : ResultadoActivacion
    data class Rechazada(val fallo: FalloValidacion) : ResultadoActivacion
}

sealed interface ResultadoEdicion {
    data object Guardado : ResultadoEdicion
    data class Rechazado(val motivo: String) : ResultadoEdicion
}

data class SimLine(val subscriptionId: Int, val nombre: String, val predeterminada: Boolean)

data class EstadoLineas(
    val lineas: List<SimLine> = emptyList(),
    val permisoSmsConcedido: Boolean = false,
    val permisoLeerLineasConcedido: Boolean = false,
    val lineaPredeterminadaDisponible: Boolean = false,
    val motivo: String? = null,
)

data class NumeroOficial(val id: String, val nombre: String, val telefono: String)

sealed interface ResultadoLlamada {
    data object MarcadorAbierto : ResultadoLlamada
    data class Simulada(val telefono: String) : ResultadoLlamada
    data class NoDisponible(val motivo: String) : ResultadoLlamada
}

```

### EmergencyRepository.kt

```kotlin
package com.example.nonnoapp.emergency.domain

import kotlinx.coroutines.flow.Flow

interface EmergencyRepository {
    val contacts: Flow<List<ContactoEmergencia>>
    val groups: Flow<List<GrupoContacto>>
    val primaryContact: Flow<ContactoEmergencia?>
    val configuration: Flow<ConfiguracionAlerta?>
    val history: Flow<List<AlertaLocal>>

    /** Caller supplies a stable, nonblank ID. Saving an existing ID updates it. */
    suspend fun saveContact(contact: ContactoEmergencia): ResultadoEdicion
    suspend fun deleteContact(contactId: String): ResultadoEdicion
    suspend fun saveGroup(group: GrupoContacto): ResultadoEdicion
    suspend fun deleteGroup(groupId: String): ResultadoEdicion
    suspend fun setPrimaryContact(contactId: String?): ResultadoEdicion
    suspend fun saveConfiguration(configuration: ConfiguracionAlerta): ResultadoEdicion
}

```

### AlertEngine.kt

```kotlin
package com.example.nonnoapp.emergency.domain

import kotlinx.coroutines.flow.StateFlow

interface AlertEngine {
    val state: StateFlow<EstadoAlerta>
    suspend fun activate(origen: OrigenAlerta): ResultadoActivacion
    suspend fun retryFailed(alertaId: String): ResultadoActivacion
}

```

### SimLineProvider.kt

```kotlin
package com.example.nonnoapp.emergency.domain

import kotlinx.coroutines.flow.StateFlow

interface SimLineProvider {
    val state: StateFlow<EstadoLineas>
    /** Call again after returning from permissions/settings or changing the SIM. */
    suspend fun refresh()
}

```

### CallHelper.kt

```kotlin
package com.example.nonnoapp.emergency.domain

interface CallHelper {
    /** Supplied from the approved deliverable. Empty until that source is available. */
    val officialNumbers: List<NumeroOficial>
    /** Production adapter opens ACTION_DIAL; caller provides the primary contact number. */
    fun dial(telefono: String): ResultadoLlamada
    fun dialOfficial(numeroId: String): ResultadoLlamada
}

```
## Implementaciones falsas disponibles

| Clase y archivo, relativo a `emergency/` | Control para UI/pruebas |
|---|---|
| `data/FakeEmergencyRepository.kt` | CRUD local, grupos, principal, configuración e historial observable. Inicialmente vacío. |
| `data/FakeAlertEngine.kt` | `activate`, `retryFailed` y `simulateRecipientResult(destinatarioId, estado, error = null)`. |
| `telephony/FakeSimLineProvider.kt` | `simulate(EstadoLineas)`; `refresh()` conserva el escenario simulado. |
| `telephony/FakeCallHelper.kt` | `lastDialed`, respuestas `Simulada` y catálogo oficial inyectable, vacío por defecto. |
| `EmergencyContainer.kt` | `from(context)` compartido y `fake()` independiente. Expone interfaces y la marca `demonstration`. |

### Escenario mínimo, sin dispositivo ni permisos reales

Este código se ejecuta en una coroutine. Los textos entre ángulos son datos ficticios de UI, nunca números que se envíen a telefonía.

```kotlin
val container = EmergencyContainer.fake()
val repo = container.repository
val fakeLines = container.simLineProvider as FakeSimLineProvider
val fakeEngine = container.alertEngine as FakeAlertEngine

repo.saveContact(ContactoEmergencia("demo-contacto", "Contacto de prueba", "<telefono-ficticio>", true))
repo.setPrimaryContact("demo-contacto")
repo.saveConfiguration(ConfiguracionAlerta("Necesito ayuda", "Referencia de domicilio de prueba"))
fakeLines.simulate(EstadoLineas(
    permisoSmsConcedido = true,
    lineaPredeterminadaDisponible = true,
))
val started = fakeEngine.activate(OrigenAlerta.PANTALLA) as ResultadoActivacion.Iniciada
// Hasta simular un resultado, permanece EN_PROCESO y bloquea activaciones adicionales.
fakeEngine.simulateRecipientResult("demo-contacto", EstadoDestinatario.ERROR, "Sin servicio (simulado)")
fakeEngine.retryFailed(started.alertaId)
fakeEngine.simulateRecipientResult("demo-contacto", EstadoDestinatario.ENVIADO)
fakeEngine.simulateRecipientResult("demo-contacto", EstadoDestinatario.ENTREGA_REPORTADA)
```

Imports del ejemplo: `com.example.nonnoapp.emergency.EmergencyContainer`, `com.example.nonnoapp.emergency.domain.*`, `com.example.nonnoapp.emergency.data.FakeAlertEngine` y `com.example.nonnoapp.emergency.telephony.FakeSimLineProvider`.

Para simular falta de permiso: `fakeLines.simulate(EstadoLineas())`.
Para simular permiso sin línea: `fakeLines.simulate(EstadoLineas(permisoSmsConcedido = true))`.
Para simular doble activación: llamar a `activate` dos veces sin completar los resultados de la primera.
Para simular fallo parcial: configurar varios contactos, terminar uno con `ENVIADO` y otro con `ERROR`, y ejecutar `retryFailed`.
La transición de `ENVIADO` a `ENTREGA_REPORTADA` es explícita; no hay temporizador que invente entrega.

## Sustitución futura de adaptadores

La UI depende de `domain/` y de las propiedades de `EmergencyContainer`, sin importar `Fake*` fuera de previews/pruebas.
La fábrica sustituirá las dependencias por Room, motor SMS, proveedor SIM y llamadas reales conservando las firmas.
El widget y `EmergencyActivity` consumirán el mismo contenedor; si falla validación, llevarán al flujo de resolución de UI.
La persistencia de alerta activa, normalización telefónica, SMS multipartes, callbacks Android, widget y envío real quedan fuera de este contrato con mocks.
El historial de demostración y las SIM ficticias no se migran como resultados de telefonía real.