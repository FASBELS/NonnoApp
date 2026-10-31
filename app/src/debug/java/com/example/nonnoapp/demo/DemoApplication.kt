package com.example.nonnoapp.demo

import android.app.Application
import androidx.room.Room
import com.example.nonnoapp.core.database.NonnoDatabase
import com.example.nonnoapp.feature.adultomayor.data.sync.*
import com.example.nonnoapp.feature.adultomayor.integration.AdultoMayorRuntime
import java.io.File

class DemoApplication : com.example.nonnoapp.NonnoApplication() {
    val syncDatabase by lazy { Room.databaseBuilder(this, NonnoDatabase::class.java, "nonno_anthony_sync_demo.db").addMigrations(NonnoDatabase.MIGRATION_1_2).build() }
    val fakeRemote by lazy { DemoRemote(this) }
    val syncRuntime by lazy { AdultoMayorRuntime(this, syncDatabase, DemoDependencies.OWNER,
        ProveedorSesion { SesionAdulto(DemoDependencies.OWNER, "demo-only-never-sent") }, fakeRemote,
        File(filesDir, "anthony_sync_demo/audio"), simulado = true) }
    override fun sincronizadorAdulto(owner: String): SincronizadorSolicitudes? =
        if (owner == DemoDependencies.OWNER) syncRuntime.motor else super.sincronizadorAdulto(owner)
}
