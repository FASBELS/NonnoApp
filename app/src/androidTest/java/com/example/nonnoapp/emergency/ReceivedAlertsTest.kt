package com.example.nonnoapp.emergency

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.nonnoapp.features.emergency.data.ReceivedAlert
import com.example.nonnoapp.features.emergency.data.ReceivedAlerts
import com.example.nonnoapp.features.emergency.data.isActive
import com.example.nonnoapp.features.emergency.data.EMERGENCY_ALERT_LIFETIME_MILLIS
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReceivedAlertsTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun alertExpiresExactlyOneHourAfterCreation() {
        val created = 10_000L
        val alert = ReceivedAlert("expiry", "Contacto", created)
        assertTrue(alert.isActive(created))
        assertTrue(alert.isActive(created + EMERGENCY_ALERT_LIFETIME_MILLIS - 1))
        assertFalse(alert.isActive(created + EMERGENCY_ALERT_LIFETIME_MILLIS))
        assertFalse(alert.isActive(created + EMERGENCY_ALERT_LIFETIME_MILLIS + 1))
    }

    @Test
    fun recentAlertIsNotLostWhenThePhoneClockIsOneSecondBehind() {
        val alert = ReceivedAlert("clock-skew", "Contacto", 100_000L)
        assertTrue(alert.isActive(99_000L))
        assertFalse(alert.isActive(39_999L))
    }

    @Test
    fun reloadingSavedAlertDoesNotRestartItsLifetime() {
        val owner = "alert-expiry-test-${UUID.randomUUID()}"
        try {
            ReceivedAlerts(context, owner).merge(listOf(ReceivedAlert("expired", "Contacto", 100)))
            assertFalse(ReceivedAlerts(context, owner).alerts.value.single()
                .isActive(100 + EMERGENCY_ALERT_LIFETIME_MILLIS))
        } finally {
            context.getSharedPreferences("received-alerts-$owner", 0).edit().clear().commit()
        }
    }

    @Test
    fun notificationAlertIdSurvivesProcessRecreationUntilOpened() {
        val owner = "alert-open-test-${UUID.randomUUID()}"
        val id = UUID.randomUUID().toString()
        try {
            ReceivedAlerts(context, owner).requestOpen(id)

            val recreatedStore = ReceivedAlerts(context, owner)
            assertEquals(id, recreatedStore.consumeRequestedOpen())
            assertNull(recreatedStore.consumeRequestedOpen())
        } finally {
            context.getSharedPreferences("received-alerts-$owner", 0).edit().clear().commit()
        }
    }

    @Test
    fun inboxKeepsTheNewestAlertFirst() {
        val owner = "alert-order-test-${UUID.randomUUID()}"
        val store = ReceivedAlerts(context, owner)
        try {
            store.merge(listOf(
                ReceivedAlert("older", "Contacto A", 100),
                ReceivedAlert("newest", "Contacto B", 300),
                ReceivedAlert("middle", "Contacto A", 200),
            ))

            assertEquals(listOf("newest", "middle", "older"), store.alerts.value.map { it.id })
        } finally {
            context.getSharedPreferences("received-alerts-$owner", 0).edit().clear().commit()
        }
    }

    @Test
    fun presentedAlertIsRememberedAndWillNotInterruptAgain() {
        val owner = "alert-presented-test-${UUID.randomUUID()}"
        val id = UUID.randomUUID().toString()
        try {
            val store = ReceivedAlerts(context, owner)
            assertEquals(false, store.wasPresented(id))
            store.markPresented(id)
            assertEquals(true, ReceivedAlerts(context, owner).wasPresented(id))
            ReceivedAlerts(context, owner).markPresented(id)
            assertEquals(true, store.wasPresented(id))
        } finally {
            context.getSharedPreferences("received-alerts-$owner", 0).edit().clear().commit()
        }
    }
}
