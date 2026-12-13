package com.example.nonnoapp.features.emergency.telephony

import android.content.Context
import androidx.work.*
import com.example.nonnoapp.NonnoApplication
import com.example.nonnoapp.core.network.CommunityApiException
import com.example.nonnoapp.features.emergency.EmergencyContainer
import com.example.nonnoapp.features.emergency.data.*
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.withTimeoutOrNull

internal fun enqueueOfflineBackup(app: Context, owner: String, alertId: String) {
    // Solo identificadores. El mensaje y los teléfonos permanecen en la base local de la cuenta.
    val work = OneTimeWorkRequestBuilder<OfflineBackupWorker>()
        .setInputData(workDataOf("owner" to owner, "alert" to alertId))
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .setBackoffCriteria(BackoffPolicy.LINEAR, 10, TimeUnit.SECONDS)
        .build()
    try {
        WorkManager.getInstance(app).enqueueUniqueWork("offline-backup-$owner", ExistingWorkPolicy.REPLACE, work)
    } catch (_: IllegalStateException) {
        android.util.Log.w("NonnoSms", "Respaldo por internet no disponible")
    }
}

class OfflineBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val owner = inputData.getString("owner") ?: return Result.failure()
        val id = inputData.getString("alert") ?: return Result.failure()
        val app = applicationContext as NonnoApplication
        if (app.sessions.remembered()?.user?.let { it.id == owner && it.role == "ELDER" } != true)
            return Result.success()
        val container = EmergencyContainer.from(app, owner)
        val engine = container.alertEngine as PersistentAlertEngine
        val alert = engine.findAlert(id) ?: return Result.success()
        val remote = container.remote
        val timeLeft = ALERT_INTERVAL_MS - (System.currentTimeMillis() - alert.creadaEnEpochMillis)
        if (timeLeft !in 1..ALERT_INTERVAL_MS) return Result.success()
        fun retryIfFresh() = if (runAttemptCount < 3 && timeLeft > 10_000) Result.retry() else Result.success()
        if (!remote.hasAlertInternet()) return retryIfFresh()
        return try {
            withTimeoutOrNull(minOf(timeLeft, 6_000L)) {
                remote.refresh()
                val current = engine.findAlert(id) ?: return@withTimeoutOrNull Result.success()
                if (!canRecoverOnline(current, remote.contacts.value, System.currentTimeMillis()))
                    return@withTimeoutOrNull Result.success()
                remote.checkSession()
                // Solo la alarma de la app. Nunca volver a solicitar SMS ni obtener ubicación.
                remote.postOfflineBackup(id)
                Result.success()
            } ?: retryIfFresh()
        } catch (e: CommunityApiException) {
            if (e.status >= 500) retryIfFresh() else Result.success()
        } catch (_: IOException) {
            retryIfFresh()
        }
    }
}
