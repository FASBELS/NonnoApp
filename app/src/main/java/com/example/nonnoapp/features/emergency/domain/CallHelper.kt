package com.example.nonnoapp.features.emergency.domain

interface CallHelper {

    val officialNumbers: List<NumeroOficial>

    fun dial(telefono: String): ResultadoLlamada
    fun callPrimary(telefono: String): ResultadoLlamada = dial(telefono)

    fun dialOfficial(numeroId: String): ResultadoLlamada
}
