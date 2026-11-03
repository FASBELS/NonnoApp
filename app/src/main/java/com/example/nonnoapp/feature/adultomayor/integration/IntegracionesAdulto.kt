package com.example.nonnoapp.feature.adultomayor.integration

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** Navigation and push/WebSocket events stay owned by the corresponding team modules. */
data class IntegracionesAdulto(
    val onCalificar: ((String) -> Unit)? = null,
    val onEmergencia: (() -> Unit)? = null,
    val onSincronizar: (() -> Unit)? = null,
    val cambiosSolicitud: Flow<String> = emptyFlow(),
    val onReportar: ((String) -> Unit)? = null,
)
