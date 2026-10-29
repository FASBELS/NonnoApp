package com.example.nonnoapp.feature.adultomayor.integration

import android.content.Context
import com.example.nonnoapp.core.database.NonnoDatabase
import com.example.nonnoapp.feature.adultomayor.data.*
import com.example.nonnoapp.feature.adultomayor.data.sync.*
import java.io.File
import com.example.nonnoapp.feature.adultomayor.recordatorios.RecordatoriosRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Host-owned composition root. Authentication, URL, OkHttp and Application remain team dependencies. */
class AdultoMayorRuntime(
    context: Context, database: NonnoDatabase, val owner: String,
    sesiones: ProveedorSesion, val remoto: SolicitudesRemotas,
    val audioDir: File, simulado: Boolean = false,
) {
    private val appContext = context.applicationContext
    private val agendaScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val recordatorios = RecordatoriosRepository(appContext, owner)
    init { require(owner.isNotBlank()); require(audioDir.exists() || audioDir.mkdirs()) }
    val scheduler = SincronizacionScheduler(context)
    val motor = SincronizadorSolicitudes(RoomSyncStore(database.solicitudes(), simulado), remoto, sesiones, audioDir)
    val repository = RepositorioConSincronizacion(LocalSolicitudesRepository(database.solicitudes(), owner),
        database.solicitudes(), owner, sesiones, remoto, { scheduler.programar(owner) }, simulado, audioDir)
    fun reanudar() { scheduler.programar(owner) }
    fun cerrarSesion() {
        scheduler.cancelar(owner)
        agendaScope.launch { RecordatoriosRepository.cerrarSesion(appContext, owner) }
    }
}
