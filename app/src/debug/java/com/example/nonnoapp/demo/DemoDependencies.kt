package com.example.nonnoapp.demo

import android.content.Context
import androidx.room.Room
import com.example.nonnoapp.core.database.NonnoDatabase
import com.example.nonnoapp.feature.adultomayor.audio.AndroidAudioController
import com.example.nonnoapp.feature.adultomayor.data.LocalSolicitudesRepository
import com.example.nonnoapp.feature.adultomayor.domain.*
import java.io.File
import java.io.IOException

class DemoDependencies(context: Context, val esSync: Boolean = false) {
    companion object { const val OWNER = "demo-adulto-001" }
    private val appContext = context.applicationContext
    val app = context.applicationContext as DemoApplication
    val directorio = if (esSync) app.syncRuntime.audioDir else File(context.filesDir, "anthony_demo/audio")
    val database = if (esSync) app.syncDatabase else Room.databaseBuilder(context.applicationContext, NonnoDatabase::class.java, "nonno_anthony_demo.db").addMigrations(NonnoDatabase.MIGRATION_1_2).build()
    val dao = database.solicitudes()
    val repository = DemoRepository(if (esSync) app.syncRuntime.repository else LocalSolicitudesRepository(dao, OWNER))
    fun audio() = AndroidAudioController(appContext, directorio)
    fun cerrar() { if (!esSync) database.close() }
}

class DemoRepository(private val delegate: SolicitudesRepository) : SolicitudesRepository by delegate {
    var fallarProximoGuardado = false
    override suspend fun crear(input: NuevaSolicitud, operationId: String): Solicitud {
        if (fallarProximoGuardado) { fallarProximoGuardado = false; throw IOException("Error simulado") }
        return delegate.crear(input, operationId)
    }
}
