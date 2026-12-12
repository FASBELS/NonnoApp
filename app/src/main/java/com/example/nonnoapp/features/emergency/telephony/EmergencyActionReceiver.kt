package com.example.nonnoapp.features.emergency.telephony

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.nonnoapp.NonnoApplication
import com.example.nonnoapp.core.network.CommunityApiException
import com.example.nonnoapp.features.emergency.data.ReceivedAlerts
import com.example.nonnoapp.features.emergency.data.isActive
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

class EmergencyActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action?.takeIf { it == RECEIVED || it == ON_THE_WAY } ?: return
        val owner = intent.getStringExtra("owner") ?: return
        val alert = intent.getStringExtra("alert")?.let { runCatching { UUID.fromString(it).toString() }.getOrNull() } ?: return
        val app = context.applicationContext as NonnoApplication
        if (app.sessions.remembered()?.user?.let { it.id == owner && it.role == "VOLUNTEER" } != true) return
        silenceEmergencyAlarm(app, alert)
        showEmergencyResponseStatus(app, owner, alert, "Enviando tu respuesta…")
        WorkManager.getInstance(app).enqueueUniqueWork(
            "emergency-response-$owner-$alert", ExistingWorkPolicy.APPEND_OR_REPLACE,
            OneTimeWorkRequestBuilder<EmergencyResponseWorker>()
                .setInputData(workDataOf("owner" to owner, "alert" to alert, "action" to action))
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
                .apply {
                    if (android.os.Build.VERSION.SDK_INT >= 31)
                        setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                }
                .build(),
        )
    }

    companion object {
        const val RECEIVED = "com.example.nonnoapp.EMERGENCY_RECEIVED"
        const val ON_THE_WAY = "com.example.nonnoapp.EMERGENCY_ON_THE_WAY"
    }
}

class EmergencyResponseWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val owner = inputData.getString("owner") ?: return Result.failure()
        val alert = inputData.getString("alert") ?: return Result.failure()
        val action = inputData.getString("action")
            ?.takeIf { it == EmergencyActionReceiver.RECEIVED || it == EmergencyActionReceiver.ON_THE_WAY }
            ?: return Result.failure()
        val app = applicationContext as NonnoApplication
        if (app.sessions.remembered()?.user?.let { it.id == owner && it.role == "VOLUNTEER" } != true) return Result.failure()
        val remote = app.emergencyRemote(owner)
        return try {
            val incoming = remote.refreshInbox().firstOrNull { it.id == alert && it.isActive() }
            if (incoming == null) {
                showEmergencyResponseStatus(app, owner, alert, "Esta alerta venció o ya no está disponible.")
                return Result.failure()
            }
            remote.acknowledge(alert)
            val confirmed = incoming.confirmed || action == EmergencyActionReceiver.ON_THE_WAY
            if (confirmed && !incoming.confirmed) remote.confirmOnTheWay(alert)
            remote.checkSession()
            val store = ReceivedAlerts(app, owner)
            if (confirmed) store.markConfirmed(alert)
            store.markPresented(alert)
            remote.updateInboxCache(store.alerts.value)
            app.pushChanges.tryEmit("emergency:$alert")
            showEmergencyResponseNotification(app, owner, alert, confirmed)
            Result.success()
        } catch (e: CommunityApiException) {
            if (e.status == 429 || e.status >= 500) retryOrFail(app, owner, alert)
            else {
                showEmergencyResponseStatus(app, owner, alert, "No pudimos enviar tu respuesta. Abre NONNO para revisar la alerta y tu sesión.")
                Result.failure()
            }
        } catch (_: IOException) {
            retryOrFail(app, owner, alert)
        }
    }

    private fun retryOrFail(app: NonnoApplication, owner: String, alert: String): Result {
        val retry = runAttemptCount < 3
        showEmergencyResponseStatus(app, owner, alert,
            if (retry) "No pudimos conectar. Reintentaremos enviar tu respuesta."
            else "No pudimos enviar tu respuesta. Revisa tu conexión y vuelve a intentarlo.",
            retry = !retry,
        )
        return if (retry) Result.retry() else Result.failure()
    }
}
