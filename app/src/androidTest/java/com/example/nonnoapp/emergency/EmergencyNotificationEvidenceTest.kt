package com.example.nonnoapp.emergency

import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.example.nonnoapp.MainActivity
import com.example.nonnoapp.NonnoApplication
import com.example.nonnoapp.core.network.ApiEnvironment
import com.example.nonnoapp.core.network.RestClient
import com.example.nonnoapp.core.network.registerPushIfConfigured
import com.example.nonnoapp.core.session.AccountSession
import com.example.nonnoapp.features.emergency.data.SentEmergencyAlert
import com.example.nonnoapp.features.emergency.data.ReceivedAlerts
import com.google.gson.Gson
import java.io.File
import java.io.FileInputStream
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Opt-in QA: two linked accounts on an isolated backend with real FCM credentials. */
@RunWith(AndroidJUnit4::class)
class EmergencyNotificationEvidenceTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as NonnoApplication
    private val manager = app.getSystemService(NotificationManager::class.java)
    private val gson = Gson()

    private data class Fixtures(val elder: AccountSession, val volunteer: AccountSession)

    private fun fixtures(): Fixtures {
        val text = instrumentation.uiAutomation.executeShellCommand("cat /data/local/tmp/nonno-alert-fixtures.json").use {
            FileInputStream(it.fileDescriptor).bufferedReader().readText()
        }
        return gson.fromJson(text, Fixtures::class.java)
    }

    @Test
    fun prepareVolunteerForBackgroundAndRebootEvidence() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("emergencyBackgroundPrepare") == "true")
        check(android.os.Process.myUserHandle().hashCode() != 0)
        val session = fixtures().volunteer
        check(session.user.fullName == "Contacto de prueba")
        app.sessions.save(session)
        withTimeout(60_000) { registerPushIfConfigured(app) }
        instrumentation.startActivitySync(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        dismissConsent()
        shell("input keyevent KEYCODE_HOME")
        // Keep the remembered test session: the host will kill this process and reboot the device.
    }

    @Test
    fun realPushQuickResponsesAndLatestSentAlert() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("emergencyEvidence") == "true")
        check(android.os.Process.myUserHandle().hashCode() != 0) { "Use an isolated emulator user." }
        val fixtures = fixtures()
        check(fixtures.elder.user.fullName == "Adulto de prueba")
        check(fixtures.volunteer.user.fullName == "Contacto de prueba")
        app.sessions.save(fixtures.volunteer)
        withTimeout(60_000) { registerPushIfConfigured(app) }
        val store = ReceivedAlerts(app, fixtures.volunteer.user.id)
        store.consumeRequestedOpen()
        app.emergencyRemote(fixtures.volunteer.user.id).refreshInbox().forEach { store.markPresented(it.id) }
        manager.cancelAll()
        val elderApi = RestClient(ApiEnvironment.baseUrl, app.client) { fixtures.elder.token }
        val alertId = UUID.randomUUID().toString()
        instrumentation.startActivitySync(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        try {
            dismissConsent()
            tap("Mi perfil")
            tap("Voluntario / Contacto")
            awaitText("Alertas de emergencia")
            assertTrue(compose.onAllNodesWithText("Solo vibración").fetchSemanticsNodes().isEmpty())
            compose.onNodeWithText("Las alertas de emergencia usan siempre sonido y vibración. Puedes responder «Recibido» o «Voy en camino» desde la notificación.").performScrollTo()
            capture("01-contacto-sin-selector.png")
            shell("input keyevent KEYCODE_HOME")
            elderApi.request("POST", "/v1/emergency/alerts", """{"id":"$alertId"}""")
            val notification = awaitNotification(alertId) { it.actions?.size == 2 }
            assertEquals(listOf("Recibido", "Voy en camino"), notification.actions.map { it.title.toString() })
            val channel = manager.getNotificationChannel(notification.channelId)
            assertNotNull(channel.sound)
            assertTrue(channel.shouldVibrate())
            assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.importance)
            shell("cmd statusbar expand-notifications")
            awaitNativeText("Alerta de emergencia de NONNO")
            SystemClock.sleep(1000)
            capture("02-notificacion-real-fcm.png")

            notification.actions[0].actionIntent.send()
            val received = awaitNotification(alertId) { text(it).startsWith("Marcaste") }
            assertEquals(listOf("Voy en camino"), received.actions.map { it.title.toString() })
            SystemClock.sleep(800)
            capture("03-respuesta-recibido.png")
            shell("cmd statusbar collapse")
            notification.contentIntent.send()
            awaitText("Confirmar · Voy en camino")
            capture("04-confirmacion-dentro-app.png")
            shell("input keyevent KEYCODE_HOME")
            received.actions.single().actionIntent.send()
            awaitNotification(alertId) { text(it).startsWith("Confirmaste") }
            val sent = gson.fromJson(elderApi.request("GET", "/v1/emergency/sent-alerts"), Array<SentEmergencyAlert>::class.java)
                .first { it.id == alertId }
            assertTrue(sent.contacts.single().received)
            assertTrue(sent.contacts.single().confirmed)
            shell("cmd statusbar expand-notifications")
            SystemClock.sleep(1000)
            capture("05-respuesta-voy-en-camino.png")
            shell("cmd statusbar collapse")
            notification.contentIntent.send()
            awaitText("Confirmaste que vas en camino. Tu contacto recibió el aviso.")
            capture("06-confirmacion-registrada.png")
            finishActivities()

            app.sessions.save(fixtures.elder)
            val elderActivity = instrumentation.startActivitySync(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            dismissConsent()
            tap("Emergencias")
            awaitText("Última alerta enviada")
            awaitText("Contacto de prueba: Confirmó que va en camino")
            capture("07-adulto-ultima-alerta.png")
            instrumentation.runOnMainSync { elderActivity.recreate() }
            awaitText("Última alerta enviada")
            awaitText("Contacto de prueba: Confirmó que va en camino")
            capture("08-alerta-tras-reabrir.png")
        } finally {
            finishActivities()
            manager.cancel(alertId, 1)
            app.closeLocalSession()
        }
    }

    private fun text(notification: Notification) = notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString()

    private fun finishActivities() {
        instrumentation.runOnMainSync {
            val monitor = ActivityLifecycleMonitorRegistry.getInstance()
            Stage.entries.flatMap { monitor.getActivitiesInStage(it) }.toSet().forEach { it.finish() }
        }
        instrumentation.waitForIdleSync()
    }

    private fun awaitNotification(id: String, matches: (Notification) -> Boolean): Notification {
        val deadline = SystemClock.uptimeMillis() + 60_000
        do {
            manager.activeNotifications.firstOrNull { it.tag == id && matches(it.notification) }?.let { return it.notification }
            SystemClock.sleep(200)
        } while (SystemClock.uptimeMillis() < deadline)
        throw AssertionError("Notification did not reach the expected state; inspect FCM and WorkManager logs.")
    }

    private fun dismissConsent() {
        compose.waitUntil(30_000) {
            compose.onAllNodesWithText("Ahora no").fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText("Mi perfil").fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText("Emergencias").fetchSemanticsNodes().isNotEmpty()
        }
        if (compose.onAllNodesWithText("Ahora no").fetchSemanticsNodes().isNotEmpty()) tap("Ahora no")
    }

    private fun awaitText(text: String) {
        compose.waitUntil(30_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun tap(text: String) { awaitText(text); compose.onNodeWithText(text).performClick() }

    private fun shell(command: String) {
        instrumentation.uiAutomation.executeShellCommand(command).use { FileInputStream(it.fileDescriptor).readBytes() }
    }

    private fun awaitNativeText(text: String) {
        fun contains(node: android.view.accessibility.AccessibilityNodeInfo?): Boolean {
            if (node == null) return false
            if (node.text?.contains(text) == true) return true
            return (0 until node.childCount).any { contains(node.getChild(it)) }
        }
        val deadline = SystemClock.uptimeMillis() + 20_000
        while (SystemClock.uptimeMillis() < deadline) {
            if (contains(instrumentation.uiAutomation.rootInActiveWindow)) return
            SystemClock.sleep(200)
        }
        throw AssertionError("The emergency notification was not visible in the Android notification shade.")
    }

    private fun capture(name: String) {
        val directory = File(app.filesDir, "alert-evidence").apply { mkdirs() }
        val bitmap = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        File(directory, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }
}
