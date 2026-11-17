package com.example.nonnoapp.feature.adultomayor.data.sync

import android.content.Context
import androidx.work.*
import com.example.nonnoapp.features.elder.data.sync.ProveedorSincronizacionAdulto
import java.io.IOException
import kotlinx.coroutines.CancellationException

class SincronizarSolicitudesWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val owner =
            inputData.getString("owner")?.takeIf { it.isNotBlank() } ?: return Result.failure()
        val motor =
            (applicationContext as? ProveedorSincronizacionAdulto)?.sincronizadorAdulto(owner)
                ?: return Result.failure()
        return try {
            val result = motor.ejecutar(owner)
            if (result.reintentar) Result.retry() else Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            Result.retry()
        }
    }
}
