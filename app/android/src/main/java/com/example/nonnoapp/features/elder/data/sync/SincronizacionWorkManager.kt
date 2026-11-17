package com.example.nonnoapp.features.elder.data.sync

import android.content.Context
import androidx.work.*
import com.example.nonnoapp.feature.adultomayor.data.sync.SincronizarSolicitudesWorker
import java.util.concurrent.TimeUnit

interface ProveedorSincronizacionAdulto {
    fun sincronizadorAdulto(owner: String): SincronizadorSolicitudes?
}

class SincronizacionScheduler(context: Context) {
    private val work = WorkManager.getInstance(context.applicationContext)

    fun programar(owner: String) {
        require(owner.isNotBlank())
        val request =
            OneTimeWorkRequestBuilder<SincronizarSolicitudesWorker>()
                .setInputData(workDataOf("owner" to owner))
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(),
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()

        work.enqueueUniqueWork("adulto-sync-$owner", ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    fun cancelar(owner: String) {
        work.cancelUniqueWork("adulto-sync-$owner")
    }
}
