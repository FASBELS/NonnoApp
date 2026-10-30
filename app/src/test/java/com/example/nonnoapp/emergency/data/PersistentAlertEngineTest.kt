package com.example.nonnoapp.emergency.data

import androidx.room.Room
import com.example.nonnoapp.emergency.domain.*
import com.example.nonnoapp.emergency.telephony.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PersistentAlertEngineTest {
    private lateinit var db: EmergencyDatabase
    private lateinit var repository: RoomEmergencyRepository
    private lateinit var store: RoomAlertStore
    private lateinit var engine: PersistentAlertEngine
    private lateinit var scope: CoroutineScope
    private lateinit var lines: FakeSimLineProvider
    private lateinit var gateway: FakeSmsGateway
    private var clock = 1_000L

    @Before fun create() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), EmergencyDatabase::class.java).build()
        repository = RoomEmergencyRepository(db)
        store = RoomAlertStore(db)
        gateway = FakeSmsGateway(segmentLength = 20)
        lines = FakeSimLineProvider(EstadoLineas(listOf(SimLine(1, "SIM de prueba", true)), true, true, true))
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        engine = PersistentAlertEngine(store, gateway, lines, scope, now = { clock })
    }

    @After fun close() = runBlocking {
        scope.coroutineContext.job.cancelAndJoin()
        db.close()
    }

    private suspend fun configure() {
        assertEquals(ResultadoEdicion.Guardado, repository.saveContact(ContactoEmergencia("a", "Ana", "999111222", true)))
        repository.saveGroup(GrupoContacto("enabled", "Grupo habilitado", setOf("a"), true))
        repository.saveConfiguration(ConfiguracionAlerta("Necesito ayuda por favor", "Puerta azul junto al parque"))
    }

    private suspend fun dispatched(count: Int): List<SmsDispatch> {
        withTimeout(10_000) { while (gateway.dispatched.size < count) delay(10) }
        return gateway.dispatched.toList()
    }

    private suspend fun sent(dispatch: SmsDispatch, failedPart: Int? = null) {
        dispatch.parts.indices.forEach { engine.report(SmsReport(dispatch.token, it, SmsReportKind.SENT, it != failedPart)) }
    }

    @Test fun validatesConfigurationPermissionAndLineWithoutCreatingHistory() = runBlocking {
        assertTrue((engine.activate(OrigenAlerta.PANTALLA) as ResultadoActivacion.Rechazada).fallo is FalloValidacion.FaltaConfiguracion)
        configure()
        lines.simulate(EstadoLineas())
        assertTrue((engine.activate(OrigenAlerta.PANTALLA) as ResultadoActivacion.Rechazada).fallo is FalloValidacion.FaltaPermiso)
        lines.simulate(EstadoLineas(permisoSmsConcedido = true))
        assertTrue((engine.activate(OrigenAlerta.PANTALLA) as ResultadoActivacion.Rechazada).fallo is FalloValidacion.SinLinea)
        assertTrue(repository.history.first().isEmpty())
        assertTrue(gateway.dispatched.isEmpty())
    }

    @Test fun normalizesAndDeduplicatesContactsAcrossSelectedGroups() = runBlocking {
        configure()
        repository.saveContact(ContactoEmergencia("duplicate", "Ana duplicada", "+51 999 111 222", true))
        repository.saveContact(ContactoEmergencia("b", "Bruno", "988333444", true))
        repository.saveGroup(GrupoContacto("g", "Familia", setOf("a", "duplicate", "b"), true))
        repository.saveGroup(GrupoContacto("g2", "Amigos", setOf("a", "b"), true))
        assertTrue(engine.activate(OrigenAlerta.WIDGET) is ResultadoActivacion.Iniciada)
        val requests = dispatched(2)
        assertEquals(setOf("+51999111222", "+51988333444"), requests.map { it.telefono }.toSet())
        assertEquals(2, requests.size)
        assertTrue(requests.all { it.parts.size > 1 && it.parts.joinToString("").contains("Puerta azul") })
    }

    @Test fun multipartFailureWaitsForAllPartsAndRetryOnlyTouchesFailedRecipients() = runBlocking {
        configure()
        repository.saveContact(ContactoEmergencia("b", "Bruno", "988333444", true))
        repository.saveGroup(GrupoContacto("enabled", "Grupo habilitado", setOf("a", "b"), true))
        val id = (engine.activate(OrigenAlerta.PANTALLA) as ResultadoActivacion.Iniciada).alertaId
        val requests = dispatched(2)
        val ana = requests.single { it.telefono == "+51999111222" }
        val bruno = requests.single { it.telefono != ana.telefono }
        engine.report(SmsReport(ana.token, 0, SmsReportKind.SENT, false))
        assertEquals(EstadoDestinatario.EN_PROCESO, store.find(id)!!.destinatarios.single { it.id == "a" }.estado)
        sent(bruno)
        ana.parts.indices.drop(1).forEach { engine.report(SmsReport(ana.token, it, SmsReportKind.SENT, true)) }
        assertEquals(EstadoDestinatario.ERROR, store.find(id)!!.destinatarios.single { it.id == "a" }.estado)
        assertNull(store.activeAlertId.first())
        assertTrue(engine.retryFailed(id) is ResultadoActivacion.Iniciada)
        val retry = dispatched(3).last()
        assertEquals(ana.telefono, retry.telefono)
        assertNotEquals(ana.token, retry.token)
        // A stale callback from attempt one cannot resolve attempt two.
        engine.report(SmsReport(ana.token, 0, SmsReportKind.SENT, true))
        assertEquals(EstadoDestinatario.EN_PROCESO, store.find(id)!!.destinatarios.single { it.id == "a" }.estado)
        sent(retry)
        val result = store.find(id)!!.destinatarios
        assertEquals(2, result.single { it.id == "a" }.intento)
        assertEquals(1, result.single { it.id == "b" }.intento)
        assertTrue(result.all { it.estado == EstadoDestinatario.ENVIADO })
    }

    @Test fun deliveryRequiresEveryPartAndHandlesReportsBeforeSentCallbacks() = runBlocking {
        configure()
        val id = (engine.activate(OrigenAlerta.PANTALLA) as ResultadoActivacion.Iniciada).alertaId
        val request = dispatched(1).single()
        request.parts.indices.forEach { engine.report(SmsReport(request.token, it, SmsReportKind.DELIVERY, true)) }
        assertEquals(EstadoDestinatario.EN_PROCESO, store.find(id)!!.destinatarios.single().estado)
        sent(request)
        assertEquals(EstadoDestinatario.ENTREGA_REPORTADA, store.find(id)!!.destinatarios.single().estado)
        assertNull(store.activeAlertId.first())
    }

    @Test fun twoEnginesCompeteForOnePersistentReservation() = runBlocking {
        configure()
        val another = PersistentAlertEngine(RoomAlertStore(db), gateway, lines, scope, now = { clock })
        val results = listOf(async(Dispatchers.Default) { engine.activate(OrigenAlerta.PANTALLA) },
            async(Dispatchers.Default) { another.activate(OrigenAlerta.WIDGET) }).awaitAll()
        assertEquals(1, results.count { it is ResultadoActivacion.Iniciada })
        assertTrue((results.single { it is ResultadoActivacion.Rechazada } as ResultadoActivacion.Rechazada).fallo is FalloValidacion.AlertaYaActiva)
        assertEquals(1, repository.history.first().size)
        assertEquals(1, dispatched(1).size)
    }

    @Test fun timeoutUnlocksWithoutAutomaticResendAndLateSuccessCannotEraseUncertainty() = runBlocking {
        configure()
        val id = (engine.activate(OrigenAlerta.PANTALLA) as ResultadoActivacion.Iniciada).alertaId
        val request = dispatched(1).single()
        clock += 120_001
        store.expire(clock)
        assertNull(store.activeAlertId.first())
        assertEquals(EstadoDestinatario.ERROR, store.find(id)!!.destinatarios.single().estado)
        sent(request)
        assertEquals(EstadoDestinatario.ERROR, store.find(id)!!.destinatarios.single().estado)
        assertEquals(1, gateway.dispatched.size)
    }

    @Test fun gatewayExceptionBecomesAnErrorInHistory() = runBlocking {
        configure()
        gateway.failFor = setOf("+51999111222")
        val id = (engine.activate(OrigenAlerta.PANTALLA) as ResultadoActivacion.Iniciada).alertaId
        withTimeout(10_000) { while (store.find(id)!!.enProceso) delay(10) }
        assertEquals(EstadoDestinatario.ERROR, store.find(id)!!.destinatarios.single().estado)
        assertNull(store.activeAlertId.first())
    }

    @Test fun dispatchesAnotherRecipientWithoutWaitingForTheFirst() = runBlocking {
        configure()
        repository.saveContact(ContactoEmergencia("b", "Bruno", "988333444", true))
        repository.saveGroup(GrupoContacto("enabled", "Grupo habilitado", setOf("a", "b"), true))
        val firstStarted = CompletableDeferred<Unit>()
        val secondStarted = CompletableDeferred<Unit>()
        val releaseFirst = CompletableDeferred<Unit>()
        val transport = object : SmsGateway by gateway {
            override suspend fun send(dispatch: SmsDispatch) {
                if (dispatch.telefono == "+51999111222") {
                    firstStarted.complete(Unit)
                    releaseFirst.await()
                } else secondStarted.complete(Unit)
            }
        }
        val parallel = PersistentAlertEngine(store, transport, lines, scope, now = { clock })
        assertTrue(parallel.activate(OrigenAlerta.PANTALLA) is ResultadoActivacion.Iniciada)
        withTimeout(5_000) { firstStarted.await(); secondStarted.await() }
        assertFalse(releaseFirst.isCompleted)
        releaseFirst.complete(Unit)
        Unit
    }

    @Test fun contactsAndMembershipDeletionPreserveAlertSnapshots() = runBlocking {
        configure()
        repository.setPrimaryContact("a")
        repository.saveGroup(GrupoContacto("g", "Familia", setOf("a"), true))
        val id = (engine.activate(OrigenAlerta.PANTALLA) as ResultadoActivacion.Iniciada).alertaId
        dispatched(1)
        repository.deleteContact("a")
        assertNull(repository.primaryContact.first())
        assertTrue(repository.groups.first().all { it.contactoIds.isEmpty() })
        assertEquals("Ana", store.find(id)!!.destinatarios.single().nombre)
        assertEquals("+51999111222", store.find(id)!!.destinatarios.single().telefono)
    }

    @Test fun databaseReopenRetainsConfigurationHistoryAndActiveLock() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val name = "emergency-test-${java.util.UUID.randomUUID()}.db"
        var diskDb = Room.databaseBuilder(context, EmergencyDatabase::class.java, name).build()
        try {
            val diskRepo = RoomEmergencyRepository(diskDb)
            diskRepo.saveContact(ContactoEmergencia("disk", "Contacto", "999111222", true))
            diskRepo.saveConfiguration(ConfiguracionAlerta("Ayuda", "Referencia"))
            val diskStore = RoomAlertStore(diskDb)
            val alert = AlertaLocal("disk-alert", clock, OrigenAlerta.WIDGET, "Ayuda", "Referencia", 1,
                listOf(ResultadoDestinatario("disk", "Contacto", "+51999111222")))
            assertNull(diskStore.reserve(PreparedAlert(alert, listOf(SmsDispatch("disk-token", "+51999111222", 1, listOf("Ayuda"))), clock + 120_000), false))
            diskDb.close()
            diskDb = Room.databaseBuilder(context, EmergencyDatabase::class.java, name).build()
            val restored = RoomAlertStore(diskDb)
            assertEquals("Referencia", RoomEmergencyRepository(diskDb).configuration.first()!!.referenciaDomicilio)
            assertEquals("disk-alert", restored.activeAlertId.first())
            assertEquals(EstadoDestinatario.EN_PROCESO, restored.find("disk-alert")!!.destinatarios.single().estado)
            val other = PersistentAlertEngine(restored, gateway, lines, scope, now = { clock })
            assertTrue((other.activate(OrigenAlerta.PANTALLA) as ResultadoActivacion.Rechazada).fallo is FalloValidacion.AlertaYaActiva)
            scope.coroutineContext.job.cancelAndJoin()
        } finally { diskDb.close(); context.deleteDatabase(name) }
    }
}
