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
            android.util.Log.i("NonnoSms", "División local por restricción de telefonía")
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
            delegatingSmsApp(context)?.let {
                android.util.Log.w("NonnoSms", "SMS cedido a $it: SENT solo acredita la cesión")
            }
            if (dispatch.parts.size == 1) {
                sms.sendTextMessage(dispatch.telefono, null, dispatch.parts.single(), sent.single(), delivered.single())
            } else {
                sms.sendMultipartTextMessage(dispatch.telefono, null, ArrayList(dispatch.parts), sent, delivered)
            }
            android.util.Log.i("NonnoSms", "Solicitud devuelta por SmsManager")
            Unit
        }

    override fun delegatesSending(): Boolean = delegatingSmsApp(context) != null

    // Android 17+ cede el SMS a la app predeterminada si implementa
    // AlternativeMessageTransportService (Google Mensajes). Esa app acepta aunque no
    // haya red, Android devuelve SENT=OK al instante y su envío posterior falla sin
    // avisar a NONNO. Una app normal no puede forzar la vía directa
    // (sendTextMessageWithoutPersisting exige privilegios), así que si no hay
    // internet ni señal móvil utilizable se informa el fallo en vez de un falso éxito.
    override fun blockingReason(): String? {
        if (!delegatesSending() || hasInternet()) return null
        val level = signalLevel() ?: return null
        if (level > 0) return null
        android.util.Log.w("NonnoSms", "Sin señal móvil utilizable; SMS no intentado")
        return "Sin señal móvil suficiente para enviar SMS. Llama a tu contacto."
    }

    private fun hasInternet(): Boolean {
        val cm = context.getSystemService(android.net.ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun signalLevel(): Int? {
        if (Build.VERSION.SDK_INT < 28) return null
        val tm = context.getSystemService(android.telephony.TelephonyManager::class.java) ?: return null
        return runCatching { tm.signalStrength?.level }.getOrNull()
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

// Solo si la SIM no permite consultar divideMessage. GSM 03.38 usa dos
// septetos para los caracteres de extensión. UCS-2 se mide en unidades UTF-16.
private const val GSM_BASIC =
    "@£\$¥èéùìòÇ\nØø\rÅåΔ_ΦΓΛΩΠΨΣΘΞÆæßÉ !\"#¤%&'()*+,-./0123456789:;<=>?" +
        "¡ABCDEFGHIJKLMNOPQRSTUVWXYZÄÖÑÜ§¿abcdefghijklmnopqrstuvwxyzäöñüà"
private const val GSM_EXTENDED = "\u000c^{}\\[~]|€"

internal fun splitForSms(message: String): List<String> {
    if (message.isEmpty()) return emptyList()
    val gsm = message.all { it in GSM_BASIC || it in GSM_EXTENDED }
    val units = if (gsm) message.length + message.count { it in GSM_EXTENDED } else message.length
    if (units <= (if (gsm) 160 else 70)) return listOf(message)
    val limit = if (gsm) 153 else 67
    return buildList {
        var start = 0
        var used = 0
        var index = 0
        while (index < message.length) {
            val width = Character.charCount(message.codePointAt(index))
            val cost = if (gsm && message[index] in GSM_EXTENDED) 2 else width
            if (used + cost > limit) {
                add(message.substring(start, index))
                start = index
                used = 0
            }
            used += cost
            index += width
        }
        add(message.substring(start))
    }
}

/**
 * Paquete de la app SMS predeterminada si acepta envíos cedidos por Android 17+
 * (AlternativeMessageTransportService). En ese caso SENT solo indica cesión.
 */
fun delegatingSmsApp(context: Context): String? {
    if (Build.VERSION.SDK_INT < 37) return null
    val pkg = android.provider.Telephony.Sms.getDefaultSmsPackage(context) ?: return null
    val intent = Intent("android.service.messaging.AlternativeMessageTransportService").setPackage(pkg)
    return pkg.takeIf { context.packageManager.queryIntentServices(intent, 0).isNotEmpty() }
}
