package com.example.nonnoapp.features.emergency.domain

import kotlinx.coroutines.flow.StateFlow

interface SimLineProvider {
    val state: StateFlow<EstadoLineas>

    suspend fun refresh()
}
