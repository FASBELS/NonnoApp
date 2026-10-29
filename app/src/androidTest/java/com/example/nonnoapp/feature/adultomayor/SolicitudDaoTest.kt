package com.example.nonnoapp.feature.adultomayor

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.nonnoapp.core.database.NonnoDatabase
import com.example.nonnoapp.feature.adultomayor.data.LocalSolicitudesRepository
import com.example.nonnoapp.feature.adultomayor.domain.*
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class SolicitudDaoTest {
    private lateinit var db: NonnoDatabase
    private lateinit var repo: LocalSolicitudesRepository
    @Before fun preparar() {
        db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, NonnoDatabase::class.java).build()
        repo = LocalSolicitudesRepository(db.solicitudes(), "owner")
    }
    @After fun cerrar() { db.close() }
    private fun input() = NuevaSolicitud("owner", CategoriaAyuda.ALIMENTOS, "Necesito ayuda para comprar frutas", "Parque principal", true)

    @Test fun reintentoConservaMismaSolicitud() = runTest {
        val primera = repo.crear(input(), "op-1")
        val segunda = repo.crear(input(), "op-1")
        assertEquals(primera.id, segunda.id)
    }
    @Test fun cambioDeContenidoConMismaOperacionEsConflicto() = runTest {
        repo.crear(input(), "op-1")
        try { repo.crear(input().copy(descripcion = "Descripción diferente para otra tarea"), "op-1"); fail("No debe aceptar otros datos") }
        catch (_: IllegalStateException) { }
    }
    @Test fun cancelarLocalNoPermiteFinalizar() = runTest {
        val s = repo.crear(input(), "op-1")
        repo.cancelar(s.id)
        assertEquals("CANCELADA", db.solicitudes().porId(s.id)?.estadoServidor)
        try { repo.finalizar(s.id); fail("No puede finalizar una cancelada") } catch (_: IllegalStateException) { }
    }
    @Test fun noAceptaOtroPropietario() = runTest {
        try { repo.crear(input().copy(propietarioId = "otro"), "op-1"); fail("Debe aislar usuarios") }
        catch (_: IllegalArgumentException) { }
    }
}
