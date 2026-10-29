package com.example.nonnoapp.feature.adultomayor

import com.example.nonnoapp.feature.adultomayor.domain.*
import org.junit.Assert.*
import org.junit.Test

class SolicitudValidatorTest {
    private fun valida() = NuevaSolicitud("demo", CategoriaAyuda.ALIMENTOS, "Necesito ayuda para comprar frutas.", "Parque principal", true)

    @Test fun aceptaSolicitudPorTexto() { assertTrue(SolicitudValidator.validar(valida()).esValido) }
    @Test fun categoriaEsObligatoria() { assertEquals(ErrorCampo.CATEGORIA_REQUERIDA, SolicitudValidator.validar(valida().copy(categoria = null)).categoria) }
    @Test fun espaciosNoSonDescripcion() { assertEquals(ErrorCampo.DESCRIPCION_REQUERIDA, SolicitudValidator.validar(valida().copy(descripcion = " \n ")).descripcion) }
    @Test fun descripcionCortaExplicaComoCorregir() { assertEquals(ErrorCampo.DESCRIPCION_CORTA, SolicitudValidator.validar(valida().copy(descripcion = "Ayuda")).descripcion) }
    @Test fun descripcionTieneLimite() { assertEquals(ErrorCampo.DESCRIPCION_LARGA, SolicitudValidator.validar(valida().copy(descripcion = "x".repeat(1001))).descripcion) }
    @Test fun descripcionEnElLimiteEsValida() { assertTrue(SolicitudValidator.validar(valida().copy(descripcion = "x".repeat(1000))).esValido) }
    @Test fun aceptaAudioSinTexto() { assertTrue(SolicitudValidator.validar(valida().copy(descripcion = "", notaVoz = NotaVoz("nota_01.m4a", 5000))).esValido) }
    @Test fun aceptaAudioYTexto() { assertTrue(SolicitudValidator.validar(valida().copy(notaVoz = NotaVoz("nota_01.m4a", 5000))).esValido) }
    @Test fun rechazaAudioVacio() { assertEquals(ErrorCampo.AUDIO_INVALIDO, SolicitudValidator.validar(valida().copy(notaVoz = NotaVoz("nota.m4a", 0))).descripcion) }
    @Test fun rechazaAudioDemasiadoLargo() { assertEquals(ErrorCampo.AUDIO_INVALIDO, SolicitudValidator.validar(valida().copy(notaVoz = NotaVoz("nota.m4a", 60001))).descripcion) }
    @Test fun aceptaLimitesDeDuracion() { listOf(1000L, 60000L).forEach { assertTrue(SolicitudValidator.validar(valida().copy(notaVoz = NotaVoz("nota.m4a", it))).esValido) } }
    @Test fun rechazaRutasFueraDeAlmacenamiento() { assertEquals(ErrorCampo.AUDIO_INVALIDO, SolicitudValidator.validar(valida().copy(notaVoz = NotaVoz("../privado.m4a", 5000))).descripcion) }
    @Test fun referenciaNoPuedeSerSoloEspacios() { assertEquals(ErrorCampo.REFERENCIA_REQUERIDA, SolicitudValidator.validar(valida().copy(referencia = "  ")).referencia) }
    @Test fun coordenadasPermitenEnviarSinReferenciaEscrita() {
        assertTrue(SolicitudValidator.validar(valida().copy(referencia = "", latitud = -12.0464, longitud = -77.0428)).esValido)
    }
    @Test fun coordenadasIncompletasNoSustituyenLaReferencia() {
        assertFalse(SolicitudValidator.validar(valida().copy(referencia = "", latitud = -12.0464)).esValido)
    }
    @Test fun coordenadasInvalidasNoSustituyenLaReferencia() {
        assertFalse(SolicitudValidator.validar(valida().copy(referencia = "", latitud = Double.NaN, longitud = -77.0428)).esValido)
    }
    @Test fun referenciaDemasiadoCorta() { assertEquals(ErrorCampo.REFERENCIA_CORTA, SolicitudValidator.validar(valida().copy(referencia = "aquí")).referencia) }
    @Test fun referenciaTieneLimite() { assertEquals(ErrorCampo.REFERENCIA_LARGA, SolicitudValidator.validar(valida().copy(referencia = "x".repeat(201))).referencia) }
    @Test fun consentimientoNoSeAsume() { assertEquals(ErrorCampo.CONSENTIMIENTO_REQUERIDO, SolicitudValidator.validar(valida().copy(consentimiento = false)).consentimiento) }
    @Test fun aceptaAcentosYTextoMultilinea() { assertTrue(SolicitudValidator.validar(valida().copy(descripcion = "Necesito compañía.\n¿Podrían ayudarme?")).esValido) }
    @Test fun rechazaControlesNoVisibles() { assertEquals(ErrorCampo.TEXTO_INVALIDO, SolicitudValidator.validar(valida().copy(descripcion = "Necesito\u0000 ayuda")).descripcion) }
    @Test fun pendienteNoSePuedeFinalizar() { assertFalse(solicitud(EstadoSolicitud.PENDIENTE).puedeFinalizar) }
    @Test fun aceptadaPermiteCancelarYFinalizar() { val s = solicitud(EstadoSolicitud.ACEPTADA); assertTrue(s.puedeFinalizar); assertTrue(s.puedeCancelar) }
    @Test fun estadosTerminalesNoPermitenAcciones() { listOf(EstadoSolicitud.FINALIZADA, EstadoSolicitud.CANCELADA).forEach { val s = solicitud(it); assertFalse(s.puedeCancelar); assertFalse(s.puedeFinalizar); assertTrue(s.esHistorial) } }
    @Test fun pendienteLocalNoImplicaEstadoServidor() { val s = solicitud(null); assertNull(s.estadoServidor); assertFalse(s.puedeFinalizar); assertTrue(s.puedeCancelar) }
    @Test fun noCancelaLocalMientrasPuedeEstarseCreandoEnServidor() {
        assertFalse(solicitud(null).copy(sincronizacion = EstadoSincronizacion.EN_PROCESO).puedeCancelar)
    }
    @Test fun respuestaPerdidaRequiereReconciliarAntesDeCancelarLocal() {
        assertFalse(solicitud(null).copy(sincronizacion = EstadoSincronizacion.ERROR_REINTENTABLE).puedeCancelar)
    }

    private fun solicitud(estado: EstadoSolicitud?) = Solicitud("1", "op1", "demo", CategoriaAyuda.COMPANIA,
        "Acompañamiento de prueba", "Parque principal", true, null, estado,
        EstadoSincronizacion.SIMULADA, OrigenSolicitud.DEMO, 0)
}
