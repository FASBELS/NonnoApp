package com.example.nonnoapp.emergency

import android.app.Notification
import android.app.NotificationManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.nonnoapp.NonnoApplication
import com.example.nonnoapp.features.emergency.sendAlert
import kotlinx.coroutines.flow.first
import com.example.nonnoapp.core.session.Account
import com.example.nonnoapp.core.session.AccountSession
import com.example.nonnoapp.core.session.SessionStore
import com.example.nonnoapp.features.emergency.data.EmergencyDatabase
import com.example.nonnoapp.features.emergency.data.EmergencySettings
import com.example.nonnoapp.features.emergency.data.PersistentAlertEngine
import com.example.nonnoapp.features.emergency.data.RoomAlertStore
import com.example.nonnoapp.features.emergency.domain.ContactoEmergencia
import com.example.nonnoapp.features.emergency.domain.EstadoDestinatario
import com.example.nonnoapp.features.emergency.domain.EstadoLineas
import com.example.nonnoapp.features.emergency.domain.FalloValidacion
import com.example.nonnoapp.features.emergency.domain.OrigenAlerta
import com.example.nonnoapp.features.emergency.domain.ResultadoActivacion
import com.example.nonnoapp.features.emergency.domain.SimLineProvider
import com.example.nonnoapp.features.emergency.telephony.AndroidCallHelper
import com.example.nonnoapp.features.emergency.telephony.SmsDispatch
import com.example.nonnoapp.features.emergency.telephony.SmsGateway
import com.example.nonnoapp.features.emergency.telephony.SmsReport
import com.example.nonnoapp.features.emergency.telephony.SmsReportKind
import com.example.nonnoapp.features.emergency.telephony.showEmergencyNotification
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody

@RunWith(AndroidJUnit4::class)
class EmergencyFlowTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as NonnoApplication

    @Test
    fun backupTargetsOnlyUnconfirmedContactsAndPreservesTheOriginalRetry() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(app, EmergencyDatabase::class.java).build()
        val lifecycle = SupervisorJob()
        val scope = CoroutineScope(lifecycle + Dispatchers.IO)
        val sends = Channel<SmsDispatch>(Channel.UNLIMITED)
        val store = RoomAlertStore(db)
        val lines = TestLines()
        val first = ContactoEmergencia("one", "Uno", "+51900000001", true)
        val second = ContactoEmergencia("two", "Dos", "+51900000002", true)
        val third = ContactoEmergencia("three", "Tres", "+51900000003", true)
        var contacts = listOf(first, second, third)
        val engine = PersistentAlertEngine(
            store, RecordingGateway(sends), lines, scope,
            syncedRecipients = { contacts },
            syncedSettings = { EmergencySettings("Necesito ayuda", "Referencia de prueba") },
        )
        try {
            assertEquals(
                ResultadoActivacion.Rechazada(FalloValidacion.FaltaPermiso("android.permission.SEND_SMS")),
                engine.activate(OrigenAlerta.WIDGET, setOf(first.id)),
            )
            assertTrue(sends.tryReceive().isFailure)
            lines.state.value = EstadoLineas(permisoSmsConcedido = true)
            assertEquals(
                ResultadoActivacion.Rechazada(FalloValidacion.SinLinea(null)),
                engine.activate(OrigenAlerta.WIDGET, setOf(first.id)),
            )
            lines.state.value = EstadoLineas(permisoSmsConcedido = true, lineaPredeterminadaDisponible = true)
            val alert = engine.activate(OrigenAlerta.WIDGET, setOf(first.id)) as ResultadoActivacion.Iniciada
            val dispatches = withTimeout(5_000) { List(2) { sends.receive() } }.associateBy { it.telefono }
            assertEquals(setOf(second.telefono, third.telefono), dispatches.keys)
            assertTrue(sends.tryReceive().isFailure)
            assertEquals(
                ResultadoActivacion.Rechazada(FalloValidacion.AlertaYaActiva(alert.alertaId)),
                engine.activate(OrigenAlerta.PANTALLA),
            )
            fun report(contact: ContactoEmergencia, success: Boolean) =
                SmsReport(dispatches.getValue(contact.telefono).token, 0, SmsReportKind.SENT, success)
            engine.report(report(second, true))
            engine.report(report(third, false))
            val saved = requireNotNull(store.find(alert.alertaId))
            assertEquals(OrigenAlerta.WIDGET, saved.origen)
            assertEquals(EstadoDestinatario.ENVIADO, saved.destinatarios.first { it.id == second.id }.estado)
            assertEquals(EstadoDestinatario.ERROR, saved.destinatarios.first { it.id == third.id }.estado)
            contacts = listOf(first)
            assertEquals(ResultadoActivacion.Iniciada(alert.alertaId), engine.retryFailed(alert.alertaId))
            val retry = withTimeout(5_000) { sends.receive() }
            assertEquals(third.telefono, retry.telefono)
            assertEquals(7, retry.subscriptionId)
            assertEquals(listOf("NONNO ALERTA DE EMERGENCIA\nNecesito ayuda\nReferencia: Referencia de prueba"), retry.parts)
            assertEquals(dispatches.getValue(third.telefono).parts, retry.parts)
            assertTrue(sends.tryReceive().isFailure)
        } finally {
            lifecycle.cancelAndJoin()
            db.close()
        }
    }

    @Test
    fun bothRolesKeepTheirRememberedSessionAcrossStoreRecreation() {
        val namespace = "emergency-qa-${UUID.randomUUID()}"
        val context = object : ContextWrapper(app) {
            override fun getSharedPreferences(name: String, mode: Int) =
                baseContext.getSharedPreferences("$namespace-$name", mode)
        }
        for (role in listOf("ELDER", "VOLUNTEER")) {
            val now = System.currentTimeMillis()
            val session = AccountSession(
                token = "test-access",
                expiresAt = now - 1_000,
                user = Account(UUID.randomUUID().toString(), role, "QA", null, null),
                refreshToken = "test-refresh",
                refreshExpiresAt = now + 120_000,
            )
            SessionStore(context).save(session)
            val reopened = SessionStore(context)
            assertNull(reopened.current())
            assertEquals(session, reopened.remembered())
            reopened.clear()
            assertNull(SessionStore(context).remembered())
        }
    }

    @Test
    fun widgetsAreRegisteredAndTheirEntryActivityIsPrivate() {
        if (Build.VERSION.SDK_INT < 26) return
        val providers = requireNotNull(AppWidgetManager.getInstance(app))
            .getInstalledProvidersForPackage(app.packageName, android.os.Process.myUserHandle())
        val types = providers.map { it.provider.shortClassName }.toSet()
        assertTrue(".emergency.widget.EmergencyAlertWidget" in types)
        assertTrue(".emergency.widget.EmergencyCallsWidget" in types)
        assertFalse(app.packageManager.getActivityInfo(ComponentName(app, EmergencyActivity::class.java), 0).exported)
        assertFalse(app.packageManager.getReceiverInfo(
            ComponentName(app, "com.example.nonnoapp.features.emergency.telephony.EmergencyBootReceiver"), 0,
        ).exported)
    }

    @Test
    fun callPermissionAppliesOnlyToTheTrustedContact() {
        val opened = mutableListOf<Intent>()
        var allowed = false
        val context = object : ContextWrapper(app) {
            override fun getApplicationContext(): Context = this
            override fun checkPermission(permission: String, pid: Int, uid: Int): Int =
                if (allowed) PackageManager.PERMISSION_GRANTED else PackageManager.PERMISSION_DENIED

            override fun startActivity(intent: Intent) {
                opened.add(intent)
            }
        }
        val calls = AndroidCallHelper(context)
        calls.callPrimary("+51900000001")
        assertEquals(Intent.ACTION_DIAL, opened.single().action)
        assertEquals("+51900000001", opened.single().data?.schemeSpecificPart)
        allowed = true
        calls.callPrimary("+51900000001")
        assertEquals(Intent.ACTION_CALL, opened.last().action)
        calls.dialOfficial(calls.officialNumbers.first().id)
        assertEquals(Intent.ACTION_DIAL, opened.last().action)
        val started = opened.size
        calls.callPrimary("105")
        assertEquals(started, opened.size)
    }

    @Test
    fun alarmAlwaysUsesSoundAndVibrationAndOffersQuickResponses() {
        if (Build.VERSION.SDK_INT < 26) return
        val manager = app.getSystemService(NotificationManager::class.java)
        val permission = android.Manifest.permission.POST_NOTIFICATIONS
        assumeTrue(Build.VERSION.SDK_INT < 33 || app.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED)
        for (legacyMode in listOf("BOTH", "SOUND", "VIBRATION")) {
            val owner = UUID.randomUUID().toString()
            val alert = UUID.randomUUID().toString()
            val testApp = object : NonnoApplication() {
                override val client = OkHttpClient.Builder().addInterceptor { chain ->
                    assertEquals("/v1/emergency/inbox", chain.request().url.encodedPath)
                    val body = """[{"id":"$alert","name":"Contacto de prueba","time":${System.currentTimeMillis()}}]"""
                    Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                        .code(200).message("OK").body(body.toResponseBody("application/json".toMediaType())).build()
                }.build()
                override fun getSharedPreferences(name: String, mode: Int) =
                    app.getSharedPreferences("notification-test-$owner-$name", mode)
                fun attach() { attachBaseContext(app) }
            }.apply { attach() }
            testApp.sessions.save(AccountSession(
                "notification-test", System.currentTimeMillis() + 60_000,
                Account(owner, "VOLUNTEER", "Prueba", null, null),
            ))
            testApp.getSharedPreferences("nonno_emergency_alarm", Context.MODE_PRIVATE)
                .edit().putString(owner, legacyMode).commit()
            try {
                runBlocking { showEmergencyNotification(testApp, owner, alert) }
                val posted = awaitNotification(manager, alert)
                val channel = manager.getNotificationChannel(posted.channelId)
                assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.importance)
                assertNotNull(channel.sound)
                assertTrue(channel.shouldVibrate())
                assertEquals(listOf("Recibido", "Voy en camino"), posted.actions.map { it.title.toString() })
                assertTrue(posted.extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains("Contacto de prueba"))
            } finally {
                manager.cancel(alert, 1)
                testApp.backgroundScope.cancel()
                testApp.sessions.clear()
                testApp.getSharedPreferences("nonno_emergency_alarm", Context.MODE_PRIVATE).edit().clear().commit()
                testApp.getSharedPreferences("received-alerts-$owner", Context.MODE_PRIVATE).edit().clear().commit()
            }
        }
    }

    // Solo en un emulador desechable. Inyectar un SMS desde la consola tras SMS_FIXTURE_READY.
    @Test fun offlineSmsFromLinkedNumberPostsAlarm() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("simulateSms") == "true")
        assumeTrue(Build.FINGERPRINT.contains("emulator") || Build.MODEL.contains("sdk_gphone"))
        assumeTrue(app.sessions.session.value == null)
        val owner = UUID.randomUUID().toString()
        val elder = UUID.randomUUID().toString()
        val number = "+51900000001"
        val manager = app.getSystemService(NotificationManager::class.java)
        val file = java.io.File(app.noBackupFilesDir, "contacts-$owner.json")
        val prefs = app.getSharedPreferences("nonno_offline_sms", 0)
        try {
            file.writeText("""{"identityRegistered":true,"contacts":[{"id":"$elder","name":"Prueba"}]}""")
            prefs.edit().putString("$owner/$elder", number).commit()
            app.sessions.save(AccountSession("test", System.currentTimeMillis() + 60_000,
                Account(owner, "VOLUNTEER", "Prueba", null, null)))
            android.util.Log.i("NonnoSms", "SMS_FIXTURE_READY")
            val notification = awaitNotification(manager, "sms-$number")
            assertEquals(Notification.CATEGORY_ALARM, notification.category)
            assertEquals("Prueba\nReferencia: Puerta", notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
        } finally {
            manager.cancel("sms-$number", 2)
            prefs.edit().remove("$owner/$elder").commit()
            file.delete()
            app.sessions.clear()
        }
    }

    @Test fun emulatorOfflineSendThroughAndroid() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("simulateSms") == "true")
        assumeTrue(Build.MODEL.startsWith("sdk_gphone") && Build.HARDWARE.startsWith("ranchu"))
        assumeTrue(app.sessions.session.value == null)
        val owner = UUID.randomUUID().toString()
        val file = java.io.File(app.noBackupFilesDir, "contacts-$owner.json")
        try {
            file.writeText("""{"identityRegistered":true,"contacts":[{"id":"one","name":"Prueba","phone":"+51900000001"}],"settings":{"message":"Necesito ayuda","address":"Puerta de prueba"}}""")
            app.sessions.save(AccountSession("test", System.currentTimeMillis() + 90_000,
                Account(owner, "ELDER", "Prueba", null, null)))
            val container = com.example.nonnoapp.features.emergency.EmergencyContainer.from(app, owner)
            assertFalse(container.remote.hasAlertInternet())
            runBlocking {
                val outcome = container.sendAlert(OrigenAlerta.WIDGET)
                assertTrue(outcome.message, outcome.accepted)
                assertFalse(container.sendAlert(OrigenAlerta.PANTALLA).accepted)
                val alert = withTimeout(30_000) {
                    container.alertEngine.state.first { it.alerta?.enProceso == false }.alerta!!
                }
                assertEquals("NONNO ALERTA DE EMERGENCIA\nNecesito ayuda\nReferencia: Puerta de prueba", alert.smsBody())
                val dest = alert.destinatarios.single()
                assertTrue(dest.error, dest.estado in setOf(EstadoDestinatario.ENVIADO, EstadoDestinatario.ENTREGA_REPORTADA))
            }
        } finally {
            file.delete()
            app.sessions.clear()
        }
    }

    @Test fun manualDraftOnlyOpensOneConversation() {
        val body = "NONNO ALERTA DE EMERGENCIA\nAyuda\nReferencia: Puerta"
        val draft = com.example.nonnoapp.features.emergency.presentation.messageDraft("+51900000001", body)
        assertEquals(Intent.ACTION_SENDTO, draft.action)
        assertEquals("smsto", draft.data?.scheme)
        assertEquals("+51900000001", draft.data?.schemeSpecificPart)
        assertEquals(body, draft.getStringExtra("sms_body"))
        assertNull(draft.component)
    }

    @Test fun backupPostsOriginalIdToServerWithoutSendingAnotherSms() = runBlocking {
        val owner = UUID.randomUUID().toString()
        val id = UUID.randomUUID().toString()
        val paths = mutableListOf<String>()
        val testApp = object : NonnoApplication() {
            override val client = OkHttpClient.Builder().addInterceptor { chain ->
                val req = chain.request()
                paths.add(req.method + " " + req.url.encodedPath)
                val response = if (req.method == "GET") {
                    """{"identityRegistered":true,"contacts":[{"id":"one","name":"Prueba","phone":"900000001"}]}"""
                } else {
                    val buffer = okio.Buffer()
                    requireNotNull(req.body).writeTo(buffer)
                    assertEquals("""{"id":"$id"}""", buffer.readUtf8())
                    """{"recipients":1,"received":0,"receivedIds":[]}"""
                }
                Response.Builder().request(req).protocol(Protocol.HTTP_1_1)
                    .code(200).message("OK").body(response.toResponseBody("application/json".toMediaType())).build()
            }.build()
            override fun getSharedPreferences(name: String, mode: Int) =
                app.getSharedPreferences("backup-test-$owner-$name", mode)
            fun attach() { attachBaseContext(app) }
        }.apply { attach() }
        testApp.sessions.save(AccountSession("test", System.currentTimeMillis() + 120_000,
            Account(owner, "ELDER", "Prueba", null, null)))
        try {
            val remote = testApp.emergencyRemote(owner)
            remote.refresh()
            remote.postOfflineBackup(id)
            assertEquals(listOf("GET /v1/emergency/contacts", "POST /v1/emergency/alerts"), paths)
            assertEquals(0, remote.remainingSeconds())
            testApp.sessions.clear()
            try {
                remote.postOfflineBackup(id)
                fail("A signed-out account cannot post alerts")
            } catch (_: com.example.nonnoapp.core.network.CommunityApiException) {
                assertEquals(2, paths.size)
            }
        } finally {
            testApp.sessions.clear()
            testApp.backgroundScope.cancel()
            java.io.File(app.noBackupFilesDir, "contacts-$owner.json").delete()
        }
        Unit
    }

    private fun awaitNotification(manager: NotificationManager, tag: String): Notification {
        val deadline = SystemClock.uptimeMillis() + 15_000
        do {
            manager.activeNotifications.firstOrNull { it.tag == tag }?.let { return it.notification }
            SystemClock.sleep(50)
        } while (SystemClock.uptimeMillis() < deadline)
        throw AssertionError("Android did not publish the emergency notification.")
    }

    private class TestLines : SimLineProvider {
        override val state = MutableStateFlow(EstadoLineas())
        override suspend fun refresh() = Unit
    }

    private class RecordingGateway(private val sends: Channel<SmsDispatch>) : SmsGateway {
        override fun resolveSubscriptionId(configured: Int?) = configured ?: 7
        override fun divideMessage(message: String, subscriptionId: Int) = listOf(message)
        override suspend fun send(dispatch: SmsDispatch) = sends.send(dispatch)
    }
}
