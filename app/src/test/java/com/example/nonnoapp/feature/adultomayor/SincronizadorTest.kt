package com.example.nonnoapp.feature.adultomayor

import com.example.nonnoapp.feature.adultomayor.data.sync.*
import com.example.nonnoapp.feature.adultomayor.domain.*
import java.io.File
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SincronizadorTest {
    @get:Rule val temp = TemporaryFolder()
    private val sample = Solicitud("local1", "op1", "owner", CategoriaAyuda.ALIMENTOS, "Necesito comprar frutas", "Parque principal", true,
        null, null, EstadoSincronizacion.PENDIENTE_LOCAL, OrigenSolicitud.LOCAL, 10L)
    private var session: SesionAdulto? = SesionAdulto("owner", "test-only")
    private val store = MemoryStore(sample)
    private val remote = FakeRemote()
    private fun motor() = SincronizadorSolicitudes(store, remote, ProveedorSesion { session }, temp.root)

    @Test fun guardaSoloTrasConfirmacion() = runTest {
        assertEquals(1, motor().ejecutar("owner").enviadas)
        assertEquals("server1", store.row.serverId)
        assertEquals(EstadoSincronizacion.CONFIRMADA, store.row.sincronizacion)
    }
    @Test fun excluyeRegistrosDemo() = runTest {
        store.row = sample.copy(origen = OrigenSolicitud.DEMO)
        assertEquals(0, motor().ejecutar("owner").enviadas); assertEquals(0, remote.creates)
    }
    @Test fun sinSesionNoHacePeticiones() = runTest {
        session = null
        assertTrue(motor().ejecutar("owner").requiereSesion); assertEquals(0, remote.creates)
    }
    @Test fun otroUsuarioNoSincronizaDatosAjenos() = runTest {
        session = SesionAdulto("otro", "test-only")
        assertTrue(motor().ejecutar("owner").requiereSesion); assertEquals(0, remote.creates)
    }
    @Test fun recuperaOperacionYaConfirmadaSinDuplicarla() = runTest {
        remote.existing = remote.response(sample)
        assertEquals(1, motor().ejecutar("owner").enviadas); assertEquals(0, remote.creates)
    }
    @Test fun errorDeRedQuedaPendienteDeReintento() = runTest {
        remote.failure = IOException()
        assertTrue(motor().ejecutar("owner").reintentar)
        assertEquals(EstadoSincronizacion.ERROR_REINTENTABLE, store.row.sincronizacion); assertNull(store.row.serverId)
    }
    @Test fun error401NoSeReintentaEnBucle() = runTest {
        remote.failure = FalloRemoto(TipoFalloRemoto.SESION)
        val r = motor().ejecutar("owner")
        assertTrue(r.requiereSesion); assertFalse(r.reintentar)
        assertEquals(EstadoSincronizacion.REQUIERE_SESION, store.row.sincronizacion)
    }
    @Test fun validacionDelServidorRequiereCorreccion() = runTest {
        remote.failure = FalloRemoto(TipoFalloRemoto.VALIDACION)
        assertFalse(motor().ejecutar("owner").reintentar)
        assertEquals(EstadoSincronizacion.ERROR_VALIDACION, store.row.sincronizacion)
    }
    @Test fun respuestaDeOtroUsuarioSeRechaza() = runTest {
        remote.existing = remote.response(sample).copy(propietarioId = "otro")
        assertEquals(0, motor().ejecutar("owner").enviadas); assertNull(store.row.serverId)
    }
    @Test fun audioSeSubeAntesYSeConservaReferenciaParaReintento() = runTest {
        File(temp.root, "nota.m4a").writeBytes(byteArrayOf(1,2,3))
        store.row = sample.copy(notaVoz = NotaVoz("nota.m4a", 5000))
        remote.failCreateOnce = true
        assertTrue(motor().ejecutar("owner").reintentar)
        assertEquals("audio1", store.row.audioRemotoId)
        assertEquals(1, motor().ejecutar("owner").enviadas)
        assertEquals(1, remote.uploads)
    }
    @Test fun audioAusenteNoCreaSolicitudIncompleta() = runTest {
        store.row = sample.copy(notaVoz = NotaVoz("ausente.m4a", 5000))
        assertEquals(0, motor().ejecutar("owner").enviadas)
        assertEquals(EstadoSincronizacion.ERROR_VALIDACION, store.row.sincronizacion)
    }
    @Test fun reanudaOperacionInterrumpidaEnProceso() = runTest {
        store.row = sample.copy(sincronizacion = EstadoSincronizacion.EN_PROCESO)
        assertEquals(1, motor().ejecutar("owner").enviadas)
    }

    private class MemoryStore(var row: Solicitud) : SyncStore {
        override suspend fun pendientes(owner: String, limite: Int) = if (row.serverId == null) listOf(row) else emptyList()
        override suspend fun reclamar(solicitud: Solicitud): Boolean { row = row.copy(sincronizacion = EstadoSincronizacion.EN_PROCESO); return true }
        override suspend fun audioSubido(solicitud: Solicitud, audioId: String) { row = row.copy(audioRemotoId = audioId) }
        override suspend fun confirmar(solicitud: Solicitud, remota: SolicitudRemota) { row = row.copy(serverId = remota.id, estadoServidor = remota.estado, sincronizacion = EstadoSincronizacion.CONFIRMADA) }
        override suspend fun fallar(solicitud: Solicitud, estado: EstadoSincronizacion) { row = row.copy(sincronizacion = estado) }
    }
    private class FakeRemote : SolicitudesRemotas {
        var creates = 0; var uploads = 0; var existing: SolicitudRemota? = null; var failure: Exception? = null; var failCreateOnce = false
        fun response(s: Solicitud) = SolicitudRemota("server1", s.operationId, s.propietarioId, s.categoria, s.descripcion, s.referencia, true, EstadoSolicitud.PENDIENTE, 10, 20)
        override suspend fun porOperacion(sesion: SesionAdulto, operationId: String): SolicitudRemota? { failure?.let { throw it }; return existing }
        override suspend fun crear(sesion: SesionAdulto, solicitud: Solicitud, audioId: String?): SolicitudRemota {
            if (failCreateOnce) { failCreateOnce = false; throw IOException() }
            creates++; return response(solicitud)
        }
        override suspend fun subirAudio(sesion: SesionAdulto, operationId: String, archivo: File): String { uploads++; return "audio1" }
        override suspend fun cambiarEstado(sesion: SesionAdulto, serverId: String, estado: EstadoSolicitud): SolicitudRemota = error("Not used")
        override suspend fun listar(sesion: SesionAdulto) = emptyList<SolicitudRemota>()
        override suspend fun descargarAudio(sesion: SesionAdulto, audioId: String, destino: File) { error("Not used") }
    }
}
