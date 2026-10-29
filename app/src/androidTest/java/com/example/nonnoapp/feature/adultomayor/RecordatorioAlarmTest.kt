package com.example.nonnoapp.feature.adultomayor

import androidx.test.platform.app.InstrumentationRegistry
import com.example.nonnoapp.feature.adultomayor.recordatorios.*
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import java.time.LocalDateTime

class RecordatorioAlarmTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val owner = "alarm-test-owner"
    private var anterior: String? = null
    @Before fun activar() = runBlocking {
        anterior = RecordatoriosRepository.propietarioActivo(context)
        RecordatoriosRepository(context, owner).activar()
    }
    @After fun limpiar() = runBlocking {
        val repo = RecordatoriosRepository(context, owner)
        AgendaDatabase.obtener(context).recordatorios().todos(owner).forEach { repo.eliminar(it.id) }
        RecordatoriosRepository.cerrarSesion(context, owner)
        anterior?.let { RecordatoriosRepository(context, it).activar() }
        Unit
    }
    @Test fun alarmaRealReclamaUnaSolaVezElRecordatorio() = runBlocking {
        Assume.assumeTrue("Requiere permiso de alarmas exactas", ProgramadorRecordatorios(context).exactasPermitidas())
        val repo = RecordatoriosRepository(context, owner)
        val row = repo.guardar(null, "Recordatorio instrumental", LocalDateTime.now().plusSeconds(3))
        val dao = AgendaDatabase.obtener(context).recordatorios()
        withTimeout(20_000) { while (dao.buscar(row.id, owner)?.avisado != true) delay(200) }
        assertEquals(0, dao.reclamar(row.id, owner, row.instante, System.currentTimeMillis()))
    }
    @Test fun eliminarCancelaElAvisoProgramado() = runBlocking {
        val repo = RecordatoriosRepository(context, owner)
        val row = repo.guardar(null, "No debe anunciarse", LocalDateTime.now().plusSeconds(3))
        repo.eliminar(row.id)
        delay(4000)
        assertNull(AgendaDatabase.obtener(context).recordatorios().buscar(row.id, owner))
    }
}
