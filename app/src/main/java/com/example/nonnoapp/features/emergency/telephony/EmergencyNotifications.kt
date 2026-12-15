package com.example.nonnoapp.features.emergency.telephony

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.nonnoapp.NonnoApplication
import com.example.nonnoapp.R
import com.example.nonnoapp.core.network.CommunityApiException
import java.io.IOException
import java.util.UUID
import com.example.nonnoapp.features.emergency.data.ReceivedAlert
import com.example.nonnoapp.features.emergency.data.ReceivedAlerts
import com.example.nonnoapp.features.emergency.data.isActive

/** Encabezado fijo de los SMS de alerta: permite reconocerlos sin internet en el teléfono que los recibe. */
const val SMS_ALERT_HEADER = "NONNO ALERTA DE EMERGENCIA"

/** Alarma local a partir de un SMS recibido, sin internet. */
fun showOfflineSmsAlarm(app: NonnoApplication, sender: String, body: String) {
    if (Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) return
    val manager = NotificationManagerCompat.from(app)
    if (!manager.areNotificationsEnabled()) return
    val channel = emergencyChannel(app)
    val text = body.substringAfter(SMS_ALERT_HEADER).trim().ifBlank { "Un adulto mayor pidió ayuda." }
    val call = Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:$sender"))
    val notice = NotificationCompat.Builder(app, channel)
        .setSmallIcon(R.drawable.adulto_agenda)
        .setContentTitle("Alerta de emergencia (SMS) · $sender")
        .setContentText(text)
        .setStyle(NotificationCompat.BigTextStyle().bigText(text))
        .setCategory(NotificationCompat.CATEGORY_ALARM)
        .setPriority(NotificationCompat.PRIORITY_MAX)
        .setSound(sirenUri(app), AudioManager.STREAM_ALARM)
        .setVibrate(vibration)
        .setAutoCancel(true)
        .setTimeoutAfter(5 * 60_000L)
        .setContentIntent(PendingIntent.getActivity(app, sender.hashCode(), call, PendingIntent.FLAG_IMMUTABLE))
        .addAction(0, "Llamar", PendingIntent.getActivity(app, sender.hashCode() + 1, call, PendingIntent.FLAG_IMMUTABLE))
    try { manager.notify("sms-$sender", 2, notice.build()) } catch (_: SecurityException) {}
}

private const val LEGACY_CHANNEL = "nonno_emergency_required_v1"
internal const val EMERGENCY_CHANNEL = "nonno_emergency_siren_v2"
private val vibration = longArrayOf(0, 650, 250, 650, 250, 650, 500, 650, 250, 650, 250, 650)

private fun sirenUri(app: NonnoApplication) =
    Uri.parse("android.resource://${app.packageName}/raw/nonno_auxilio")

internal fun emergencyActionIntent(app: NonnoApplication, owner: String, alert: String, action: String): PendingIntent =
    PendingIntent.getBroadcast(
        app, 0,
        Intent(app, EmergencyActionReceiver::class.java).setAction(action)
            .setData(android.net.Uri.parse("nonno://emergency-response/$owner/$alert/$action"))
            .putExtra("owner", owner).putExtra("alert", alert),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

private fun emergencyChannel(app: NonnoApplication): String {
    if (Build.VERSION.SDK_INT < 26) return EMERGENCY_CHANNEL
    val manager = app.getSystemService(NotificationManager::class.java)
    if (manager.getNotificationChannel(EMERGENCY_CHANNEL) != null) return EMERGENCY_CHANNEL
    // Mantén las alertas silenciadas si el usuario desactivó el canal anterior.
    if (manager.getNotificationChannel(LEGACY_CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE)
        return LEGACY_CHANNEL
    manager.createNotificationChannel(
        NotificationChannel(EMERGENCY_CHANNEL, "¡AUXILIO! · Sirena", NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(sirenUri(app), AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            vibrationPattern = vibration
            enableVibration(true)
        },
    )
    return EMERGENCY_CHANNEL
}

private fun emergencyNotice(app: NonnoApplication, owner: String, alert: String): NotificationCompat.Builder {
    val notice = NotificationCompat.Builder(app, emergencyChannel(app))
        .setSmallIcon(R.drawable.adulto_agenda)
        .setContentTitle("Alerta de emergencia de NONNO")
        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
    app.packageManager.getLaunchIntentForPackage(app.packageName)?.let { intent ->
        intent.putExtra("emergency_alert", alert).putExtra("emergency_owner", owner)
        intent.data = android.net.Uri.parse("nonno://emergency/$alert")
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        notice.setContentIntent(PendingIntent.getActivity(
            app, alert.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        ))
    }
    return notice
}

internal fun NotificationCompat.Builder.emergencyActions(app: NonnoApplication, owner: String, alert: String) =
    addAction(0, "Recibido", emergencyActionIntent(app, owner, alert, EmergencyActionReceiver.RECEIVED))
        .addAction(0, "Voy en camino", emergencyActionIntent(app, owner, alert, EmergencyActionReceiver.ON_THE_WAY))

/** Corta la alarma de inmediato: cancelar la notificación detiene su sonido y vibración. */
fun silenceEmergencyAlarm(app: NonnoApplication, alert: String) {
    NotificationManagerCompat.from(app).cancel(alert, 1)
}

internal fun showEmergencyResponseStatus(
    app: NonnoApplication, owner: String, alert: String, message: String, retry: Boolean = false,
) {
    if (app.sessions.remembered()?.user?.let { it.id == owner && it.role == "VOLUNTEER" } != true) return
    val notice = emergencyNotice(app, owner, alert)
        .setContentText(message).setStyle(NotificationCompat.BigTextStyle().bigText(message))
        .setSilent(true).setOnlyAlertOnce(true).setAutoCancel(true).setTimeoutAfter(5 * 60_000L)
    if (retry) notice.emergencyActions(app, owner, alert)
    try { NotificationManagerCompat.from(app).notify(alert, 1, notice.build()) }
    catch (_: SecurityException) { }
}

fun showEmergencyResponseNotification(app: NonnoApplication, owner: String, alert: String, confirmed: Boolean) {
    if (app.sessions.remembered()?.user?.let { it.id == owner && it.role == "VOLUNTEER" } != true) return
    val message = if (confirmed) "Confirmaste que vas en camino. Avisamos al adulto mayor."
        else "Marcaste la alerta como recibida. Puedes confirmar si vas en camino."
    val notice = emergencyNotice(app, owner, alert)
        .setContentText(message).setStyle(NotificationCompat.BigTextStyle().bigText(message))
        .setSilent(true).setOnlyAlertOnce(true).setAutoCancel(true).setTimeoutAfter(5 * 60_000L)
    if (!confirmed) notice.addAction(0, "Voy en camino",
        emergencyActionIntent(app, owner, alert, EmergencyActionReceiver.ON_THE_WAY))
    try { NotificationManagerCompat.from(app).notify(alert, 1, notice.build()) }
    catch (_: SecurityException) { }
}

suspend fun showEmergencyNotification(app: NonnoApplication, owner: String, id: String) {
    val alert = runCatching { UUID.fromString(id).toString() }.getOrNull() ?: return
    // Verify the creation time at the server; delayed pushes never restart the lifetime.
    val incoming = app.emergencyRemote(owner).refreshInbox().firstOrNull { it.id == alert } ?: return
    publishEmergencyNotification(app, owner, incoming)
}

internal fun publishEmergencyNotification(app: NonnoApplication, owner: String, incoming: ReceivedAlert) {
    if (!incoming.isActive() || incoming.confirmed || ReceivedAlerts(app, owner).wasPresented(incoming.id)) return
    showVerifiedEmergencyNotification(app, owner, incoming.id, incoming.name,
        incoming.time + com.example.nonnoapp.features.emergency.data.EMERGENCY_ALERT_LIFETIME_MILLIS)
}

private fun showVerifiedEmergencyNotification(app: NonnoApplication, owner: String, alert: String, elderName: String?, expiresAt: Long) {
    val remaining = expiresAt - System.currentTimeMillis()
    if (remaining <= 0 || app.sessions.remembered()?.user?.id != owner) return
    app.pushChanges.tryEmit("emergency:$alert")
    val manager = NotificationManagerCompat.from(app)
    if (!manager.areNotificationsEnabled()) return
    if (android.os.Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
    ) return
    val notificationManager = app.getSystemService(NotificationManager::class.java)
    if (android.os.Build.VERSION.SDK_INT >= 26) {
        if (notificationManager.getNotificationChannel(emergencyChannel(app)).importance == NotificationManager.IMPORTANCE_NONE)
            return
        if (notificationManager.activeNotifications.any { it.tag == alert }) return
    }
    val notice = emergencyNotice(app, owner, alert)
        .setContentText("${elderName?.takeIf { it.isNotBlank() } ?: "Un adulto mayor vinculado"} pidió ayuda. Ponte en contacto.")
        .setCategory(NotificationCompat.CATEGORY_ALARM)
        .setPriority(NotificationCompat.PRIORITY_MAX)
        .setSound(sirenUri(app), AudioManager.STREAM_ALARM)
        .setVibrate(vibration)
        .setOnlyAlertOnce(true)
        .setAutoCancel(true)
        .setTimeoutAfter(minOf(5 * 60_000L, remaining))
        .emergencyActions(app, owner, alert)
    try {
        manager.notify(alert, 1, notice.build())
        WorkManager.getInstance(app).enqueueUniqueWork(
            "emergency-received-$alert",
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<EmergencyReceivedWorker>()
                .setInputData(workDataOf("owner" to owner, "alert" to alert))
                .apply {
                    if (android.os.Build.VERSION.SDK_INT >= 31)
                        setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                }
                .build(),
        )
    } catch (_: SecurityException) {
        // Android may revoke notification permission at any time.
    }
}

fun showEmergencyConfirmationNotification(app: NonnoApplication, owner: String, id: String, volunteerName: String?) {
    val alert = runCatching { UUID.fromString(id).toString() }.getOrNull() ?: return
    app.pushChanges.tryEmit("emergency-confirmed:$alert")
    if (Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) return
    val manager = NotificationManagerCompat.from(app)
    if (!manager.areNotificationsEnabled()) return
    val channelId = "nonno_emergency_confirmed"
    if (Build.VERSION.SDK_INT >= 26) {
        app.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(channelId, "Contacto en camino", NotificationManager.IMPORTANCE_HIGH))
    }
    val name = volunteerName?.takeIf(String::isNotBlank) ?: "Tu contacto de confianza"
    val intent = app.packageManager.getLaunchIntentForPackage(app.packageName)?.apply {
        data = android.net.Uri.parse("nonno://emergency-confirmed/$alert")
        addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
    val notice = NotificationCompat.Builder(app, channelId)
        .setSmallIcon(R.drawable.adulto_agenda)
        .setContentTitle("Contacto de camino")
        .setContentText("$name recibió tu alerta y confirmó que va en camino.")
        .setStyle(NotificationCompat.BigTextStyle().bigText("$name recibió tu alerta y confirmó que va en camino."))
        .setCategory(NotificationCompat.CATEGORY_MESSAGE)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        .setAutoCancel(true)
        .apply {
            if (intent != null) setContentIntent(PendingIntent.getActivity(
                app, alert.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ))
        }
        .build()
    try { manager.notify(alert.hashCode(), notice) } catch (_: SecurityException) {}
}

class EmergencyReceivedWorker(context: Context, parameters: WorkerParameters) :
    CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val owner = inputData.getString("owner") ?: return Result.failure()
        val alert = inputData.getString("alert") ?: return Result.failure()
        val app = applicationContext as NonnoApplication
        return try {
            app.emergencyRemote(owner).acknowledge(alert)
            Result.success()
        } catch (_: CommunityApiException) {
            Result.failure()
        } catch (_: IOException) {
            if (runAttemptCount == 0) Result.retry() else Result.failure()
        }
    }
}
