package com.example.nonnoapp.emergency.telephony

import android.Manifest
import android.os.Build
import android.telephony.SmsManager
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24, 34])
class AndroidSmsGatewayTest {
    @Suppress("DEPRECATION")
    @Test fun multipartUsesSelectedSubscriptionAndDistinctExplicitCallbacks() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app).grantPermissions(Manifest.permission.SEND_SMS)
        val gateway = AndroidSmsGateway(app)
        val manager = if (Build.VERSION.SDK_INT >= 31) app.getSystemService(SmsManager::class.java).createForSubscriptionId(3)
            else SmsManager.getSmsManagerForSubscriptionId(3)
        gateway.send(SmsDispatch("attempt-one", "+51999111222", 3, listOf("Parte uno", "Parte dos")))
        val captured = requireNotNull(shadowOf(manager).lastSentMultipartTextMessageParams)
        assertEquals("+51999111222", captured.destinationAddress)
        assertEquals(2, captured.parts.size)
        assertEquals(2, captured.sentIntents.size)
        assertEquals(2, captured.deliveryIntents.size)
        val callbacks = captured.sentIntents + captured.deliveryIntents
        assertEquals(4, callbacks.map { shadowOf(it).savedIntent.data }.toSet().size)
        callbacks.forEach {
            val intent = shadowOf(it).savedIntent
            assertEquals(SmsResultReceiver::class.java.name, intent.component!!.className)
            assertFalse(shadowOf(it).isImmutable)
            assertFalse(intent.data.toString().contains("999111222"))
        }
        gateway.send(SmsDispatch("attempt-two", "+51999111222", 3, listOf("Reintento")))
        val next = requireNotNull(shadowOf(manager).lastSentMultipartTextMessageParams)
        assertNotEquals(shadowOf(captured.sentIntents[0]).savedIntent.data, shadowOf(next.sentIntents[0]).savedIntent.data)
    }
}
