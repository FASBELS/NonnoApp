package com.example.nonnoapp.feature.adultomayor

import com.example.nonnoapp.feature.adultomayor.data.remote.*
import com.example.nonnoapp.feature.adultomayor.data.sync.*
import com.example.nonnoapp.feature.adultomayor.domain.*
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class RetrofitSolicitudesTest {
    private lateinit var server: MockWebServer
    private lateinit var remote: RetrofitSolicitudesRemotas
    private val session = SesionAdulto("owner", "test-only-token")
    @Before fun preparar() {
        server = MockWebServer(); server.start()
        remote = RetrofitSolicitudesRemotas(Retrofit.Builder().baseUrl(server.url("/"))
            .addConverterFactory(GsonConverterFactory.create()).build().create(SolicitudesApi::class.java))
    }
    @After fun cerrar() { server.shutdown() }
    @Test fun crearEnviaIdempotenciaPeroNoPropietarioInventado() = runTest {
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody("""{"id":"s1","operationId":"op1","propietarioId":"owner","categoria":"ALIMENTOS","descripcion":"Necesito comprar frutas","referencia":"Parque principal","consentimiento":true,"estado":"PENDIENTE","creadaEn":10,"actualizadaEn":20}"""))
        remote.crear(session, Solicitud("l1", "op1", "owner", CategoriaAyuda.ALIMENTOS, "Necesito comprar frutas", "Parque principal", true, null, null, EstadoSincronizacion.PENDIENTE_LOCAL, OrigenSolicitud.LOCAL, 10), null)
        val request = server.takeRequest()
        assertEquals("Bearer test-only-token", request.getHeader("Authorization"))
        val body = request.body.readUtf8()
        assertTrue(body.contains("op1")); assertFalse(body.contains("propietarioId"))
    }
    @Test fun consulta404PermiteCreacionPosterior() = runTest {
        server.enqueue(MockResponse().setResponseCode(404))
        assertNull(remote.porOperacion(session, "op1"))
    }
    @Test fun error401ExigeSesion() = runTest {
        server.enqueue(MockResponse().setResponseCode(401))
        try { remote.listar(session); fail() } catch (e: FalloRemoto) { assertEquals(TipoFalloRemoto.SESION, e.tipo) }
    }
    @Test fun error503PermiteReintento() = runTest {
        server.enqueue(MockResponse().setResponseCode(503))
        try { remote.listar(session); fail() } catch (e: FalloRemoto) { assertEquals(TipoFalloRemoto.TEMPORAL, e.tipo) }
    }
}
