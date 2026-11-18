package com.example.nonnoapp.features.elder.integration

import android.content.Context
import com.example.nonnoapp.core.database.NonnoDatabase
import com.example.nonnoapp.features.elder.data.LocalSolicitudesRepository
import com.example.nonnoapp.features.elder.data.RepositorioConSincronizacion
import com.example.nonnoapp.features.elder.data.sync.ProveedorSesion
import com.example.nonnoapp.features.elder.data.sync.RoomSyncStore
import com.example.nonnoapp.features.elder.data.sync.SincronizacionScheduler
import com.example.nonnoapp.features.elder.data.sync.SincronizadorSolicitudes
import com.example.nonnoapp.features.elder.data.sync.SolicitudesRemotas
import com.example.nonnoapp.features.elder.reminders.RecordatoriosRepository
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AdultoMayorRuntime(
    context: Context,
    database: NonnoDatabase,
    val owner: String,
    sesiones: ProveedorSesion,
    val remoto: SolicitudesRemotas,
    val audioDir: File,
) {
    private val appContext = context.applicationContext
    private val agendaScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val recordatorios = RecordatoriosRepository(appContext, owner)

    init {
        require(owner.isNotBlank())
        require(audioDir.exists() || audioDir.mkdirs())
    }

    val scheduler = SincronizacionScheduler(context)
    val motor =
        SincronizadorSolicitudes(
            RoomSyncStore(database.solicitudes()),
            remoto,
            sesiones,
            audioDir,
        )
    val repository =
        RepositorioConSincronizacion(
            LocalSolicitudesRepository(database.solicitudes(), owner),
            database.solicitudes(),
            owner,
            sesiones,
            remoto,
            { scheduler.programar(owner) },
            audioDir,
        )

    fun reanudar() {
        scheduler.programar(owner)
    }

    fun cerrarSesion() {
        scheduler.cancelar(owner)
        agendaScope.launch { RecordatoriosRepository.cerrarSesion(appContext, owner) }
    }
}
