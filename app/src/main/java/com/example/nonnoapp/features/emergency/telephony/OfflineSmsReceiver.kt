package com.example.nonnoapp.features.emergency.telephony

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.example.nonnoapp.NonnoApplication
import com.example.nonnoapp.features.emergency.EmergencyContainer
import com.example.nonnoapp.features.emergency.domain.normalizeEmergencyPhone
import kotlinx.coroutines.launch
import java.io.IOException

internal const val OFFLINE_SMS_PREFS = "nonno_offline_sms"

internal fun matchesOfflineSms(body: String, sender: String, allowed: Collection<String>): Boolean {
    val number = normalizeEmergencyPhone(sender) ?: return false
    return number in allowed && body.lineSequence().firstOrNull() == SMS_ALERT_HEADER &&
        body.lineSequence().drop(1).any { it.isNotBlank() }
}

// El manifiesto exige BROADCAST_SMS al emisor. No se consulta ni guarda la bandeja.
class OfflineSmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val app = context.applicationContext as NonnoApplication
        val user = app.sessions.remembered()?.user ?: return
        if (user.role != "VOLUNTEER") return
        val messages = runCatching { Telephony.Sms.Intents.getMessagesFromIntent(intent) }
            .getOrNull() ?: return
        val sender = messages.firstOrNull()?.originatingAddress ?: return
        if (messages.any { it.originatingAddress != sender || it.messageBody == null }) return
        val body = messages.joinToString("") { it.messageBody }
        if (!body.startsWith(SMS_ALERT_HEADER)) return
        val pending = goAsync()
        EmergencyContainer.applicationScope.launch {
            try {
                val remote = app.emergencyRemote(user.id)
                remote.loadCache()
                val prefs = app.getSharedPreferences(OFFLINE_SMS_PREFS, Context.MODE_PRIVATE)
                val allowed = remote.contacts.value.contacts.mapNotNull {
                    prefs.getString("${user.id}/${it.id}", null)
                }
                if (matchesOfflineSms(body, sender, allowed)) {
                    remote.checkSession()
                    showOfflineSmsAlarm(app, sender, body)
                }
            } catch (_: IOException) {
                // Sin sesión o sin vínculos verificables, el SMS queda en Mensajes.
            } finally {
                pending.finish()
            }
        }
    }
}
