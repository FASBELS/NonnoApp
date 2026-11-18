package com.example.nonnoapp.features.emergency.domain

interface CallHelper {

    val officialNumbers: List<NumeroOficial>

    fun dial(telefono: String): ResultadoLlamada

    fun dialOfficial(numeroId: String): ResultadoLlamada
}
