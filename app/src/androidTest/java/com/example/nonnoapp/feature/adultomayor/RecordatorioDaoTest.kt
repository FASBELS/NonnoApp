package com.example.nonnoapp.feature.adultomayor

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.nonnoapp.feature.adultomayor.recordatorios.*
import kotlinx.coroutines.test.runTest
import org.junit.*
import org.junit.Assert.*

class RecordatorioDaoTest {
    private lateinit var db: AgendaDatabase
    private val row = Recordatorio("r1", "owner", "Cita", "2026-10-27T15:00", 1000)
    @Before fun abrir() { db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, AgendaDatabase::class.java).build() }
    @After fun cerrar() { db.close() }
    @Test fun edicionConservaIdentificadorYNoDuplica() = runTest {
        db.recordatorios().guardar(row)
        db.recordatorios().guardar(row.copy(titulo = "Cita nueva", instante = 2000))
        assertEquals(1, db.recordatorios().todos("owner").size)
        assertEquals("Cita nueva", db.recordatorios().buscar("r1", "owner")!!.titulo)
    }
    @Test fun alarmaViejaNoReclamaRecordatorioReprogramado() = runTest {
        db.recordatorios().guardar(row.copy(instante = 2000))
        assertEquals(0, db.recordatorios().reclamar("r1", "owner", 1000, 3000))
        assertEquals(1, db.recordatorios().reclamar("r1", "owner", 2000, 3000))
        assertEquals(0, db.recordatorios().reclamar("r1", "owner", 2000, 3000))
    }
    @Test fun noAnunciaAntesDeHoraNiMezclaPropietarios() = runTest {
        db.recordatorios().guardar(row)
        assertEquals(0, db.recordatorios().reclamar("r1", "owner", 1000, 999))
        assertNull(db.recordatorios().buscar("r1", "otro"))
        db.recordatorios().eliminar("r1", "otro")
        assertNotNull(db.recordatorios().buscar("r1", "owner"))
    }
    @Test fun eliminadaNoPuedeDispararse() = runTest {
        db.recordatorios().guardar(row)
        db.recordatorios().eliminar("r1", "owner")
        assertEquals(0, db.recordatorios().reclamar("r1", "owner", 1000, 2000))
    }
}
