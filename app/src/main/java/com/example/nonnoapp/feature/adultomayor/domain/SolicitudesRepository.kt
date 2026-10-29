package com.example.nonnoapp.feature.adultomayor.domain

import kotlinx.coroutines.flow.Flow

interface SolicitudesRepository {
    suspend fun refrescar() {}
    suspend fun recuperarAudio(id: String): NotaVoz? = null
    fun observar(propietarioId: String): Flow<List<Solicitud>>
    suspend fun crear(input: NuevaSolicitud, operationId: String): Solicitud
    suspend fun cancelar(id: String)
    suspend fun finalizar(id: String)
}
