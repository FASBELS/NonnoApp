package com.example.nonnoapp.features.emergency.telephony

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import com.example.nonnoapp.emergency.telephony.SmsResultReceiver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AndroidSmsGateway(context: Context, private val owner: String) : SmsGateway {
    private val context = context.applicationContext

    override fun resolveSubscriptionId(configured: Int?): Int? =
        (configured ?: SubscriptionManager.getDefaultSmsSubscriptionId()).takeIf {
            it >= 0 && it != SubscriptionManager.DEFAULT_SUBSCRIPTION_ID
        }

    @Suppress("DEPRECATION")
    private fun manager(subscriptionId: Int): SmsManager =
        if (Build.VERSION.SDK_INT >= 31) {
            requireNotNull(context.getSystemService(SmsManager::class.java))
                .createForSubscriptionId(subscriptionId)
        } else SmsManager.getSmsManagerForSubscriptionId(subscriptionId)

    override fun divideMessage(message: String, subscriptionId: Int): List<String> =
        try {
            manager(subscriptionId).divideMessage(message)
        } catch (_: SecurityException) {
            // En Android reciente divideMessage pide READ_PHONE_STATE. Sin él, se parte a mano:
            // 67 caracteres por parte (UCS-2, admite tildes y ñ) para que el SMS siempre salga.
            splitForSms(message)
        }

    override suspend fun send(dispatch: SmsDispatch) =
        withContext(Dispatchers.IO) {
            check(
                ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) ==
                    PackageManager.PERMISSION_GRANTED,
            ) {
                "Falta permiso SEND_SMS"
            }
            require(dispatch.parts.isNotEmpty())
            val sent =
                ArrayList(
                    dispatch.parts.indices.map { callback(dispatch.token, it, SmsReportKind.SENT) },
                )
            val delivered =
                ArrayList(
                    dispatch.parts.indices.map {
                        callback(dispatch.token, it, SmsReportKind.DELIVERY)
                    },
                )

            val sms = manager(dispatch.subscriptionId)
            android.util.Log.i("NonnoSms", "Solicitud a Android, partes=${dispatch.parts.size}")
            // Misma ruta que 8ff0b01, incluso para un único segmento.
            sms.sendMultipartTextMessage(
                dispatch.telefono,
                null,
                ArrayList(dispatch.parts),
                sent,
                delivered,
            )
            android.util.Log.i("NonnoSms", "Solicitud devuelta por SmsManager")
            Unit
        }

    private fun callback(token: String, part: Int, kind: SmsReportKind): PendingIntent {
        val intent =
            Intent(context, SmsResultReceiver::class.java)
                .setAction("${context.packageName}.emergency.${kind.name}")
                .setData(
                    Uri.Builder()
                        .scheme("nonno-sms")
                        .authority("result")
                        .appendPath(owner)
                        .appendPath(token)
                        .appendPath(part.toString())
                        .appendPath(kind.name)
                        .build(),
                )

        val flags =
            PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
        return PendingIntent.getBroadcast(context, 0, intent, flags)
    }
}

internal fun splitForSms(message: String, size: Int = 67): List<String> =
    if (message.isEmpty()) emptyList() else message.chunked(size)
