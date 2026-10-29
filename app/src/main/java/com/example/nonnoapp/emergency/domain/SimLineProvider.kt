package com.example.nonnoapp.emergency.domain

import kotlinx.coroutines.flow.StateFlow

interface SimLineProvider {
    val state: StateFlow<EstadoLineas>
    /** Call again after returning from permissions/settings or changing the SIM. */
    suspend fun refresh()
}
