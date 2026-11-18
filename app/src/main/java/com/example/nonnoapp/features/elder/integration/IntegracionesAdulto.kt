package com.example.nonnoapp.features.elder.integration

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

data class IntegracionesAdulto(
    val onPerfil: (() -> Unit)? = null,
    val onCalificar: ((String) -> Unit)? = null,
    val onEmergencia: (() -> Unit)? = null,
    val onSincronizar: (() -> Unit)? = null,
    val cambiosSolicitud: Flow<String> = emptyFlow(),
)
