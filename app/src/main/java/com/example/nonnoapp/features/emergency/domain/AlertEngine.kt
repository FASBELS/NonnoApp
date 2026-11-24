package com.example.nonnoapp.features.emergency.domain

import kotlinx.coroutines.flow.StateFlow

interface AlertEngine {
    val state: StateFlow<EstadoAlerta>

    suspend fun activate(
        origen: OrigenAlerta,
        confirmedRecipients: Set<String> = emptySet(),
    ): ResultadoActivacion

    suspend fun retryFailed(alertaId: String): ResultadoActivacion
}
