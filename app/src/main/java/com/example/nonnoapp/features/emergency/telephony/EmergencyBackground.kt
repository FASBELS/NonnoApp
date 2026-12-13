package com.example.nonnoapp.features.emergency.telephony

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.nonnoapp.NonnoApplication
import com.example.nonnoapp.core.network.CommunityApiException
import com.example.nonnoapp.core.network.registerPushIfConfigured
import com.example.nonnoapp.features.emergency.data.ReceivedAlerts
import com.example.nonnoapp.features.emergency.data.isActive
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

fun enqueueIncomingEmergency(app: NonnoApplication, owner: String, id: String, highPriority: Boolean) {
    val alert = runCatching { UUID.fromString(id).toString() }.getOrNull() ?: return
    WorkManager.getInstance(app).enqueueUniqueWork(
        "emergency-incoming-$owner-$alert", ExistingWorkPolicy.KEEP,
        OneTimeWorkRequestBuilder<EmergencyIncomingWorker>()
            .setInputData(workDataOf("owner" to owner, "alert" to alert))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
            .apply {
                if (highPriority && Build.VERSION.SDK_INT >= 31)
                    setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            }.build(),
    )
}

/** One persistent sync on startup/reboot; FCM wakes the app for subsequent alerts. */
fun enqueueEmergencyRecovery(app: NonnoApplication) {
    val owner = app.sessions.remembered()?.user?.id ?: return
    WorkManager.getInstance(app).enqueueUniqueWork(
        "emergency-recovery-$owner", ExistingWorkPolicy.KEEP,
        OneTimeWorkRequestBuilder<EmergencyRecoveryWorker>()
            .setInputData(workDataOf("owner" to owner))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
            .build(),
    )
}

class EmergencyBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val manager = android.appwidget.AppWidgetManager.getInstance(context)
            val widget = com.example.nonnoapp.emergency.widget.EmergencyAlertWidget()
            val ids = manager.getAppWidgetIds(android.content.ComponentName(context, widget.javaClass))
            if (ids.isNotEmpty()) widget.onUpdate(context, manager, ids)
        }
        enqueueEmergencyRecovery(context.applicationContext as NonnoApplication)
    }
}

class EmergencyIncomingWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val owner = inputData.getString("owner") ?: return Result.failure()
        val alert = inputData.getString("alert") ?: return Result.failure()
        val app = applicationContext as NonnoApplication
        if (app.sessions.remembered()?.user?.let { it.id == owner && it.role == "VOLUNTEER" } != true) return Result.failure()
        return try {
            showEmergencyNotification(app, owner, alert)
            Result.success()
        } catch (e: CommunityApiException) {
            if ((e.status == 429 || e.status >= 500) && runAttemptCount < 3) Result.retry() else Result.failure()
        } catch (_: IOException) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}

class EmergencyRecoveryWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val owner = inputData.getString("owner") ?: return Result.failure()
        val app = applicationContext as NonnoApplication
        if (app.sessions.remembered()?.user?.id != owner) return Result.failure()
        return try {
            val session = app.api.renewSession()?.takeIf { it.user.id == owner } ?: return Result.failure()
            registerPushIfConfigured(app)
            if (session.user.role == "VOLUNTEER") {
                val remote = app.emergencyRemote(owner)
                val store = ReceivedAlerts(app, owner)
                remote.refreshInbox()
                    .filter { it.isActive() && !it.confirmed && !store.wasPresented(it.id) }
                    .groupBy { it.elderId ?: it.name }
                    .values.mapNotNull { rows -> rows.maxByOrNull { it.time } }
                    .forEach { publishEmergencyNotification(app, owner, it) }
            }
            Result.success()
        } catch (e: CommunityApiException) {
            if ((e.status == 429 || e.status >= 500) && runAttemptCount < 5) Result.retry() else Result.failure()
        } catch (_: IOException) {
            if (runAttemptCount < 5) Result.retry() else Result.failure()
        }
    }
}
