package com.example.nonnoapp.feature.adultomayor

import android.content.Context
import android.content.ContextWrapper
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.ListenableWorker
import androidx.work.workDataOf
import androidx.work.testing.TestListenableWorkerBuilder
import com.example.nonnoapp.core.database.NonnoDatabase
import com.example.nonnoapp.demo.DemoRemote
import com.example.nonnoapp.feature.adultomayor.data.LocalSolicitudesRepository
import com.example.nonnoapp.feature.adultomayor.data.sync.*
import com.example.nonnoapp.feature.adultomayor.domain.*
import java.util.UUID
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class SyncWorkerTest {
    @Test fun workerUsaRoomYTransporteSimuladoSinDuplicar() = runTest {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val owner = "test-${UUID.randomUUID()}"
        val operation = UUID.randomUUID().toString()
        val db = Room.inMemoryDatabaseBuilder(context, NonnoDatabase::class.java).build()
        try {
            val repository = LocalSolicitudesRepository(db.solicitudes(), owner)
            val saved = repository.crear(NuevaSolicitud(owner, CategoriaAyuda.ALIMENTOS, "Necesito ayuda para comprar frutas", "Parque principal", true), operation)
            val remote = DemoRemote(context)
            val motor = SincronizadorSolicitudes(RoomSyncStore(db.solicitudes(), simulado = true), remote,
                ProveedorSesion { SesionAdulto(owner, "instrumented-test-only") }, context.cacheDir)
            val wrapper = object : ContextWrapper(context), ProveedorSincronizacionAdulto {
                override fun getApplicationContext(): Context = this
                override fun sincronizadorAdulto(owner: String) = motor
            }
            suspend fun ejecutar() = TestListenableWorkerBuilder<SincronizarSolicitudesWorker>(wrapper)
                .setInputData(workDataOf("owner" to owner)).build().doWork()
            assertEquals(ListenableWorker.Result.success(), ejecutar())
            assertNotNull(db.solicitudes().porId(saved.id)?.serverId)
            assertEquals("SIMULADA", db.solicitudes().porId(saved.id)?.sincronizacion)
            assertEquals(ListenableWorker.Result.success(), ejecutar())
            assertEquals(1, remote.listar(SesionAdulto(owner, "test-only")).size)
        } finally {
            db.close()
            context.getSharedPreferences("anthony_sync_fake_server", Context.MODE_PRIVATE).edit().remove("request-$owner-$operation").commit()
        }
    }
}
