package com.example.nonnoapp.emergency.telephony

import com.example.nonnoapp.emergency.domain.CallHelper
import com.example.nonnoapp.emergency.domain.NumeroOficial
import com.example.nonnoapp.emergency.domain.ResultadoLlamada

/** Records a UI request only. It cannot launch a dialer or place a call. */
class FakeCallHelper(numbers: List<NumeroOficial> = emptyList()) : CallHelper {
    override val officialNumbers = numbers.toList()
    var lastDialed: String? = null
        private set

    override fun dial(telefono: String): ResultadoLlamada {
        if (telefono.isBlank()) return ResultadoLlamada.NoDisponible("Falta el número de teléfono.")
        lastDialed = telefono
        return ResultadoLlamada.Simulada(telefono)
    }

    override fun dialOfficial(numeroId: String): ResultadoLlamada =
        officialNumbers.find { it.id == numeroId }?.let { dial(it.telefono) }
            ?: ResultadoLlamada.NoDisponible("Número oficial no configurado.")
}
