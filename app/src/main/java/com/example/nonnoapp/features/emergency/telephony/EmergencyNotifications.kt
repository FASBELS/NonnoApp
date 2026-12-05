package com.example.nonnoapp.features.emergency.telephony

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import com.example.nonnoapp.features.emergency.data.isActive

enum class EmergencyAlarmMode(val label: String, val sound: Boolean, val vibration: Boolean) {
    BOTH("Sonido y vibración", true, true),
    SOUND("Solo sonido", true, false),
    VIBRATION("Solo vibración", false, true),
}

private val vibration = longArrayOf(0, 650, 250, 650, 250, 650)

fun alarmMode(context: Context, owner: String): EmergencyAlarmMode {
    val saved = context.getSharedPreferences("nonno_emergency_alarm", Context.MODE_PRIVATE)
        .getString(owner, null)
    return EmergencyAlarmMode.entries.firstOrNull { it.name == saved } ?: EmergencyAlarmMode.BOTH
}

fun saveAlarmMode(context: Context, owner: String, mode: EmergencyAlarmMode) {
    context.getSharedPreferences("nonno_emergency_alarm", Context.MODE_PRIVATE)
        .edit().putString(owner, mode.name).apply()
}

fun showEmergencyNotification(app: NonnoApplication, owner: String, id: String, elderName: String?) {
    val alert = runCatching { UUID.fromString(id).toString() }.getOrNull() ?: return
    // Verify the creation time at the server; delayed pushes never restart the lifetime.
    app.backgroundScope.launch {
        repeat(3) {
            try {
                val incoming = app.emergencyRemote(owner).refreshInbox().firstOrNull { it.id == alert }
                if (incoming != null && incoming.isActive()) {
                    showVerifiedEmergencyNotification(app, owner, alert, incoming.name,
                        incoming.time + com.example.nonnoapp.features.emergency.data.EMERGENCY_ALERT_LIFETIME_MILLIS)
                }
                return@launch
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { kotlinx.coroutines.delay(2000) }
        }
    }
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
    val mode = alarmMode(app, owner)
    val channelId = "nonno_emergency_${mode.name.lowercase()}"
    val ringtone = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
    val notificationManager = app.getSystemService(NotificationManager::class.java)
    if (android.os.Build.VERSION.SDK_INT >= 26) {
        notificationManager.createNotificationChannel(
            NotificationChannel(channelId, "Emergencias · ${mode.label}", NotificationManager.IMPORTANCE_HIGH)
                .apply {
                    setSound(
                        ringtone.takeIf { mode.sound },
                        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
                    )
                    if (mode.vibration) vibrationPattern = vibration
                    enableVibration(mode.vibration)
                },
        )
        if (notificationManager.getNotificationChannel(channelId).importance == NotificationManager.IMPORTANCE_NONE)
            return
        if (notificationManager.activeNotifications.any { it.tag == alert }) return
    }
    val notice = NotificationCompat.Builder(app, channelId)
        .setSmallIcon(R.drawable.adulto_agenda)
        .setContentTitle("Alerta de emergencia de NONNO")
        .setContentText("${elderName?.takeIf { it.isNotBlank() } ?: "Un adulto mayor vinculado"} pidió ayuda. Ponte en contacto.")
        .setCategory(NotificationCompat.CATEGORY_ALARM)
        .setPriority(NotificationCompat.PRIORITY_MAX)
        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        .setSound(ringtone.takeIf { mode.sound })
        .setVibrate(vibration.takeIf { mode.vibration })
        .setOnlyAlertOnce(true)
        .setAutoCancel(true)
        .setTimeoutAfter(minOf(5 * 60_000L, remaining))
    app.packageManager.getLaunchIntentForPackage(app.packageName)?.let { intent ->
        intent.putExtra("emergency_alert", alert).putExtra("emergency_owner", owner)
        intent.data = android.net.Uri.parse("nonno://emergency/$alert")
        notice.setContentIntent(
            PendingIntent.getActivity(app, alert.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
        )
    }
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
