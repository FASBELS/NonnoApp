package com.example.nonnoapp.feature.adultomayor.data.sync

import android.content.Context
import androidx.work.*
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import java.io.IOException

/** The team's Application provides a persistent-session-backed runtime, including after process restart. */
interface ProveedorSincronizacionAdulto { fun sincronizadorAdulto(owner: String): SincronizadorSolicitudes? }

class SincronizarSolicitudesWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val owner = inputData.getString("owner")?.takeIf { it.isNotBlank() } ?: return Result.failure()
        val motor = (applicationContext as? ProveedorSincronizacionAdulto)?.sincronizadorAdulto(owner) ?: return Result.failure()
        return try {
            val result = motor.ejecutar(owner)
            if (result.reintentar) Result.retry() else Result.success()
        } catch (e: CancellationException) { throw e }
        catch (_: IOException) { Result.retry() }
    }
}

class SincronizacionScheduler(context: Context) {
    private val work = WorkManager.getInstance(context.applicationContext)
    fun programar(owner: String) {
        require(owner.isNotBlank())
        val request = OneTimeWorkRequestBuilder<SincronizarSolicitudesWorker>()
            .setInputData(workDataOf("owner" to owner))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS).build()
        // APPEND_OR_REPLACE avoids losing a newly saved request while another batch finishes.
        work.enqueueUniqueWork("adulto-sync-$owner", ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }
    fun cancelar(owner: String) { work.cancelUniqueWork("adulto-sync-$owner") }
}
