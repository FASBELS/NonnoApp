package com.example.nonnoapp.emergency.domain

interface CallHelper {
    /** Official dialer shortcuts from REQUISITOS_ENTREGABLE.md. */
    val officialNumbers: List<NumeroOficial>
    /** Production adapter opens ACTION_DIAL; caller provides the primary contact number. */
    fun dial(telefono: String): ResultadoLlamada
    fun dialOfficial(numeroId: String): ResultadoLlamada
}
