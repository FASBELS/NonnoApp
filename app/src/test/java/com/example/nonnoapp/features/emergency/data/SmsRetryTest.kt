package com.example.nonnoapp.features.emergency.data

import com.example.nonnoapp.features.emergency.domain.AlertaLocal
import com.example.nonnoapp.features.emergency.domain.ContactoEmergencia
import com.example.nonnoapp.features.emergency.domain.EstadoLineas
import com.example.nonnoapp.features.emergency.domain.FalloValidacion
import com.example.nonnoapp.features.emergency.domain.OrigenAlerta
import com.example.nonnoapp.features.emergency.domain.ResultadoActivacion
import com.example.nonnoapp.features.emergency.domain.SimLineProvider
import com.example.nonnoapp.features.emergency.telephony.SmsDispatch
import com.example.nonnoapp.features.emergency.telephony.SmsGateway
import com.example.nonnoapp.features.emergency.telephony.SmsReport
import com.example.nonnoapp.features.emergency.telephony.SmsReportKind
import java.util.Collections
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsRetryTest {
    private class FakeStore : AlertStore {
        override val history = MutableStateFlow<List<AlertaLocal>>(emptyList())
        override val activeAlertId = MutableStateFlow<String?>(null)
        val reports: MutableList<SmsReport> = Collections.synchronizedList(mutableListOf())
        val failures: MutableList<Pair<String, String>> = Collections.synchronizedList(mutableListOf())

        override suspend fun setup() = EmergencySetup(null, emptyList(), emptyList())
        override suspend fun find(alertId: String): AlertaLocal? = null
        override suspend fun reserve(value: PreparedAlert, retry: Boolean): FalloValidacion? = null
        override suspend fun report(value: SmsReport) { reports += value }
        override suspend fun recordSubmission(token: String) = Unit
        override suspend fun fail(token: String, reason: String) { failures += token to reason }
        override suspend fun expire(now: Long) = Unit
    }

    private class FakeGateway(
        private val delegated: Boolean = false,
        private val blocked: String? = null,
    ) : SmsGateway {
        val sends: MutableList<SmsDispatch> = Collections.synchronizedList(mutableListOf())
        override fun resolveSubscriptionId(configured: Int?) = 1
        override fun divideMessage(message: String, subscriptionId: Int) = listOf(message)
        override suspend fun send(dispatch: SmsDispatch) { sends += dispatch }
        override fun delegatesSending() = delegated
        override fun blockingReason() = blocked
    }

    private object Lines : SimLineProvider {
        override val state = MutableStateFlow(EstadoLineas(permisoSmsConcedido = true, lineaPredeterminadaDisponible = true))
        override suspend fun refresh() = Unit
    }

    private fun engine(store: FakeStore, gateway: FakeGateway, scope: CoroutineScope) =
        PersistentAlertEngine(
            store, gateway, Lines, scope,
            syncedRecipients = { listOf(ContactoEmergencia("c1", "Ana", "+51999999999")) },
            syncedSettings = { EmergencySettings("Ayuda", "Puerta") },
            retryDelayMillis = 10,
        )

    private suspend fun waitFor(condition: () -> Boolean) =
        withTimeout(3_000) { while (!condition()) delay(10) }

    private fun failure(token: String) =
        SmsReport(token, 0, SmsReportKind.SENT, false, "módem", retryable = true)

    @Test
    fun radioFailureIsRetriedExactlyOnceThenReported() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val store = FakeStore()
        val gateway = FakeGateway()
        val engine = engine(store, gateway, scope)
        assertTrue(engine.activate(OrigenAlerta.PANTALLA) is ResultadoActivacion.Iniciada)
        waitFor { gateway.sends.size == 1 }
        val token = gateway.sends.single().token

        engine.report(failure(token))
        waitFor { gateway.sends.size == 2 }
        assertTrue(store.reports.isEmpty())

        engine.report(failure(token))
        delay(100)
        assertEquals(2, gateway.sends.size)
        assertEquals(1, store.reports.size)
        scope.cancel()
    }

    @Test
    fun delegatedSendIsNeverRepeated() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val store = FakeStore()
        val gateway = FakeGateway(delegated = true)
        val engine = engine(store, gateway, scope)
        engine.activate(OrigenAlerta.PANTALLA)
        waitFor { gateway.sends.size == 1 }
        engine.report(failure(gateway.sends.single().token))
        delay(100)
        assertEquals(1, gateway.sends.size)
        assertEquals(1, store.reports.size)
        scope.cancel()
    }

    @Test
    fun noSignalFailsWithoutSendingAnything() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val store = FakeStore()
        val gateway = FakeGateway(delegated = true, blocked = "Sin señal")
        val engine = engine(store, gateway, scope)
        engine.activate(OrigenAlerta.PANTALLA)
        waitFor { store.failures.size == 1 }
        assertTrue(gateway.sends.isEmpty())
        assertEquals("Sin señal", store.failures.single().second)
        scope.cancel()
    }
}
