package com.example.nonnoapp.emergency.telephony

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.SmsMessage
import com.example.nonnoapp.features.emergency.EmergencyContainer
import com.example.nonnoapp.features.emergency.data.PersistentAlertEngine
import com.example.nonnoapp.features.emergency.telephony.SmsReport
import com.example.nonnoapp.features.emergency.telephony.SmsReportKind
import kotlinx.coroutines.launch

class SmsResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val uri = intent.data ?: return
        if (uri.scheme != "nonno-sms" || uri.authority != "result") return
        val allPaths = uri.pathSegments
        val owner = if (allPaths.size == 4) allPaths.first()
            else EmergencyContainer.legacyOwner(context) ?: return
        val paths = if (allPaths.size == 4) allPaths.drop(1) else allPaths
        if (paths.size != 3) return
        val token = paths[0]
        val part = paths[1].toIntOrNull()?.takeIf { it >= 0 } ?: return
        val kind = runCatching { SmsReportKind.valueOf(paths[2]) }.getOrNull() ?: return
        val success =
            if (kind == SmsReportKind.SENT) resultCode == Activity.RESULT_OK
            else deliveryResult(intent) ?: return
        val pending = goAsync()
        EmergencyContainer.applicationScope.launch {
            try {
                (EmergencyContainer.from(context, owner).alertEngine as? PersistentAlertEngine)?.report(
                    SmsReport(token, part, kind, success),
                )
            } finally {
                pending.finish()
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun deliveryResult(intent: Intent): Boolean? {
        val pdu = intent.getByteArrayExtra("pdu") ?: return null
        val format = intent.getStringExtra("format")
        val sms =
            runCatching {
                if (format != null) SmsMessage.createFromPdu(pdu, format)
                else SmsMessage.createFromPdu(pdu)
            }
                .getOrNull() ?: return null
        if (!sms.isStatusReportMessage) return null
        return deliveryOutcome(format, sms.status)
    }
}

internal fun deliveryOutcome(format: String?, status: Int): Boolean? =
    when (format) {
        "3gpp" ->
            when {
                status == 0 -> true
                status in 64..255 -> false
                else -> null
            }
        "3gpp2" -> {
            val errorClass = (status ushr 24) and 3
            val code = (status ushr 16) and 255
            when {
                errorClass == 0 && code == 2 -> true
                errorClass == 3 -> false
                else -> null
            }
        }
        else -> null
    }
