# Contrato interno de Emergencia — v2 (Entregable 2)

Registro histórico del contrato v2 que se entregó al equipo de UI, con las firmas y los simuladores de esa etapa. El código vigente está en `com.example.nonnoapp.features.emergency` y usa `EmergencyContainer.from(context)`; las fábricas `fake()`, `local(...)` y los simuladores de abajo ya se retiraron. Consultar [README.md](README.md) para el uso actual y `features/emergency/domain/` para las firmas vigentes.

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
`from(context)` usa Room, el motor SMS persistente, SIM y ACTION_DIAL reales; expone `demonstration == false`.
`fake()` sigue usando exclusivamente los cuatro `Fake*` y expone `demonstration == true`.
En las previews y pantallas de demostración UI debe mostrar «Demostración: no se enviarán SMS ni se realizarán llamadas».

Las colecciones del repositorio son `Flow`; recogerlas con el ciclo de vida de la pantalla.
`AlertEngine.state` y `SimLineProvider.state` son `StateFlow` de solo lectura.
Invocar las operaciones suspendidas desde `viewModelScope` u otro scope del consumidor.
El motor no solicita permisos ni muestra pantallas: devuelve resultados tipados que UI representa.
No se necesita sesión, red, Retrofit, GPS ni backend.

## Semántica de datos

- UI genera IDs estables, no vacíos (por ejemplo `UUID.randomUUID().toString()`). Guardar un ID existente lo actualiza.
- Según `REQUISITOS_ENTREGABLE.md`, `ContactoEmergencia.seleccionado` habilita al contacto, pero solo recibe SMS si también pertenece a algún grupo seleccionado. `selectedEmergencyRecipients` aplica esta regla y deduplica por teléfono normalizado; motor y contador UI usan la misma función. Marcar solo un contacto o incluir un contacto deshabilitado en un grupo no basta.
- El contacto principal es opcional e independiente de la selección SMS. UI recoge `primaryContact` y pasa su teléfono a `CallHelper.dial`.
- Borrar un contacto lo retira de todos los grupos y limpia el principal si corresponde. Borrar un grupo no borra sus contactos. Borrar IDs inexistentes es idempotente.
- Los grupos solo admiten IDs de contactos existentes. Los mocks rechazan IDs/nombres/teléfonos vacíos. Room acepta celulares peruanos de nueve dígitos que empiezan en 9 o números internacionales explícitos (+ u 00); almacena el formato internacional para deduplicación. No se infieren prefijos de teléfonos fijos.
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

UI solicita `SEND_SMS`; `READ_PHONE_STATE` es opcional para enumerar SIM.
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
En producción, fallar una parte de un SMS multipartes hace fallar al destinatario cuando terminan los resultados de envío de todas sus partes (o vence el plazo). Los mocks de UI simulan el resultado agregado y no dividen mensajes.
La alerta real fija la suscripción usada al activar, incluso cuando la configuración utiliza la línea predeterminada. El reintento usa esa misma suscripción, no cambia de SIM silenciosamente.
Sin resultados de envío tras 120 segundos se registra ERROR con aviso de resultado desconocido; se recupera al abrir/activar y periódicamente mientras vive el proceso. Reintentar ese caso es manual y puede duplicar un SMS que se hubiera enviado. No se reenvía automáticamente tras reiniciar.

## Llamadas y números oficiales

`CallHelper.dial` abre `ACTION_DIAL` en el adaptador real: el usuario confirma la llamada en el marcador; no requiere `CALL_PHONE`.
`FakeCallHelper` solo devuelve `Simulada` y guarda `lastDialed` para pruebas; no abre aplicaciones.
`officialNumbers` contiene PNP 105, SAMU 106, Defensa Civil 115 y Bomberos 116, según el archivo de requisitos. Son accesos al marcador, sin envío SMS ni llamadas automáticas.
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
    /** Official dialer shortcuts from REQUISITOS_ENTREGABLE.md. */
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
| `telephony/FakeCallHelper.kt` | `lastDialed`, respuestas `Simulada` y catálogo oficial inyectable. Las fábricas de preview incluyen los cuatro números del entregable. |
| `EmergencyContainer.kt` | `from(context)` compartido y `fake()` independiente. Expone interfaces y la marca `demonstration`. |

### Escenario mínimo, sin dispositivo ni permisos reales

Este código se ejecuta en una coroutine y exclusivamente con la fábrica fake. El teléfono es un dato de prueba que nunca se pasa a telefonía real.

```kotlin
val container = EmergencyContainer.fake()
val repo = container.repository
val fakeLines = container.simLineProvider as FakeSimLineProvider
val fakeEngine = container.alertEngine as FakeAlertEngine

repo.saveContact(ContactoEmergencia("demo-contacto", "Contacto de prueba", "+51999111222", true))
repo.saveGroup(GrupoContacto("demo-grupo", "Grupo de prueba", setOf("demo-contacto"), true))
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

## Adaptadores reales e integración

La UI depende de `domain/` y de las propiedades de `EmergencyContainer`, sin importar `Fake*` fuera de previews/pruebas.
Las firmas de dominio se conservan. `from(context)` entrega `RoomEmergencyRepository`, `PersistentAlertEngine`, `AndroidSimLineProvider` y `AndroidCallHelper`.
El widget y `EmergencyActivity` consumen el mismo contenedor. La actividad mínima resuelve permisos y configuración de prueba sin sesión; el equipo de UI puede conectar su ruta sin alterar el motor.
El proveedor usa el layout `emergency_widget` de Antigravity. Toda su superficie abre `EmergencyActivity`, que muestra la misma pantalla Compose del menú y consume cada petición del widget una sola vez durante recreaciones de actividad.
El historial de demostración y las SIM ficticias no se migran como resultados de telefonía real.

Para ejecutar el motor real con transporte falso en emulador, usar `EmergencyContainer.local(context, FakeSmsGateway(), fakeLines)`. Esta fábrica no reemplaza el singleton y separa los datos simulados en `nonno-emergency-simulated.db`. Ambos archivos Room viven en `noBackupFilesDir`; no se respaldan automáticamente ni se borran al cerrar sesión.
`FakeSmsGateway.dispatched` captura las partes; inyectar reportes con `(container.alertEngine as PersistentAlertEngine).report(SmsReport(token, indice, SmsReportKind.SENT, true))`. La fábrica `fake()` de UI mantiene su comportamiento original.

Para consolidar Room, incorporar las ocho entidades de `EmergencyDatabase` y el DAO en la base común y migrar los datos desde `nonno-emergency.db` preservando IDs, historial, partes y reserva activa. No usar migración destructiva ni sustituir la base independiente hasta acordar y probar esa migración.
