package com.example.nonnoapp.features.emergency.telephony

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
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
    app.packageManager.getLaunchIntentForPackage(app.packageName)?.let { intent ->
        notice.setContentIntent(
            PendingIntent.getActivity(app, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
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
