package com.example.nonnoapp.feature.adultomayor

import com.example.nonnoapp.feature.adultomayor.recordatorios.RecordatorioValidator
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class RecordatorioValidatorTest {
    private val zona = ZoneId.of("America/Lima")
    private val ahora = Instant.parse("2026-10-27T10:00:00Z").toEpochMilli()
    private val futura = LocalDateTime.of(2026, 10, 28, 15, 0)
    @Test fun admiteTituloYFechaFutura() { assertNull(RecordatorioValidator.validar("Cita con el médico", futura, ahora, zona)) }
    @Test fun rechazaTituloVacio() { assertNotNull(RecordatorioValidator.validar("   ", futura, ahora, zona)) }
    @Test fun rechazaTituloLargo() { assertNotNull(RecordatorioValidator.validar("a".repeat(101), futura, ahora, zona)) }
    @Test fun rechazaControles() { assertNotNull(RecordatorioValidator.validar("Cita\nMédico", futura, ahora, zona)) }
    @Test fun rechazaFechaPasada() { assertNotNull(RecordatorioValidator.validar("Cita", futura.minusDays(2), ahora, zona)) }
    @Test fun rechazaInstanteActual() { assertNotNull(RecordatorioValidator.validar("Cita", LocalDateTime.ofInstant(Instant.ofEpochMilli(ahora), zona), ahora, zona)) }
    @Test fun rechazaHoraInexistentePorCambioDeHorario() {
        assertNotNull(RecordatorioValidator.validar("Cita", LocalDateTime.of(2027, 3, 14, 2, 30), ahora, ZoneId.of("America/New_York")))
    }
}
