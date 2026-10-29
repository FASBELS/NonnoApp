package com.example.nonnoapp.feature.adultomayor

import com.example.nonnoapp.feature.adultomayor.data.*
import com.example.nonnoapp.feature.adultomayor.domain.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class LocalSolicitudesRepositoryTest {
    private val dao = MemoryDao()
    private val repo = LocalSolicitudesRepository(dao, "owner")
    private fun input() = NuevaSolicitud("owner", CategoriaAyuda.ALIMENTOS, "Necesito ayuda para comprar frutas.", "Parque principal", true)

    @Test fun reintentoNoDuplica() = runTest {
        val primera = repo.crear(input(), "operation-1")
        assertEquals(primera.id, repo.crear(input(), "operation-1").id)
        assertEquals(1, dao.rows.value.size)
    }
    @Test fun mismaOperacionConOtroContenidoSeRechaza() = runTest {
        repo.crear(input(), "operation-1")
        try { repo.crear(input().copy(referencia = "Otra ubicación diferente"), "operation-1"); fail() }
        catch (_: IllegalStateException) { }
        assertEquals("Parque principal", dao.rows.value.single().referencia)
    }
    @Test fun datosLocalesNoSePresentanComoRecibidos() = runTest {
        val result = repo.crear(input(), "operation-1")
        assertNull(result.estadoServidor)
        assertEquals(EstadoSincronizacion.PENDIENTE_LOCAL, result.sincronizacion)
    }
    @Test fun descripcionSeNormalizaSinCambiarContenido() = runTest {
        val result = repo.crear(input().copy(descripcion = "  Necesito ayuda para comprar frutas.  "), "operation-1")
        assertEquals(input().descripcion, result.descripcion)
    }
    @Test fun propietarioDistintoNoPuedeCrear() = runTest {
        try { repo.crear(input().copy(propietarioId = "otro"), "operation-1"); fail() }
        catch (_: IllegalArgumentException) { }
        assertTrue(dao.rows.value.isEmpty())
    }
    @Test fun datosInvalidosNuncaLleganAlDao() = runTest {
        try { repo.crear(input().copy(consentimiento = false), "operation-1"); fail() }
        catch (_: IllegalArgumentException) { }
        assertTrue(dao.rows.value.isEmpty())
    }

    /** Test double for repository behavior; actual SQL is checked by SolicitudDaoTest. */
    private class MemoryDao : SolicitudDao {
        val rows = MutableStateFlow<List<SolicitudEntity>>(emptyList())
        override fun observar(owner: String) = rows.map { list -> list.filter { it.propietarioId == owner } }
        override suspend fun porOperacion(operationId: String) = rows.value.find { it.operationId == operationId }
        override suspend fun porId(id: String) = rows.value.find { it.id == id }
        override suspend fun insertar(entity: SolicitudEntity): Long {
            if (rows.value.any { it.id == entity.id || it.operationId == entity.operationId }) return -1
            rows.value = rows.value + entity
            return rows.value.size.toLong()
        }
        override suspend fun cancelar(id: String, estado: String): Int = error("Not used by these cases")
        override suspend fun finalizarDemo(id: String): Int = error("Not used by these cases")
        override suspend fun aceptarDemo(id: String): Int = error("Not used by these cases")
        override suspend fun borrarDemo() { rows.value = rows.value.filter { it.origen != "DEMO" } }
        override suspend fun pendientes(owner: String, limite: Int): List<SolicitudEntity> = error("Not used")
        override suspend fun reclamar(id: String, owner: String): Int = error("Not used")
        override suspend fun guardarAudioRemoto(id: String, owner: String, audioId: String) { error("Not used") }
        override suspend fun errorSync(id: String, owner: String, estado: String, error: String) { error("Not used") }
        override suspend fun confirmarRemota(id: String, owner: String, serverId: String, estado: String, sync: String, fecha: Long): Int = error("Not used")
        override suspend fun audioLocal(id: String, owner: String, archivo: String, duracion: Long) { error("Not used") }
    }
}
