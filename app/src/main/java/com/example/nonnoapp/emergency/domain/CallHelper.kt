package com.example.nonnoapp.emergency.domain

interface CallHelper {
    /** Supplied from the approved deliverable. Empty until that source is available. */
    val officialNumbers: List<NumeroOficial>
    /** Production adapter opens ACTION_DIAL; caller provides the primary contact number. */
    fun dial(telefono: String): ResultadoLlamada
    fun dialOfficial(numeroId: String): ResultadoLlamada
}
