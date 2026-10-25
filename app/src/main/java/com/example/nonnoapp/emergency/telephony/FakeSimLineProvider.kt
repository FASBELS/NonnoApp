package com.example.nonnoapp.emergency.telephony

import com.example.nonnoapp.emergency.domain.EstadoLineas
import com.example.nonnoapp.emergency.domain.SimLineProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** No Android permission or SIM is inspected. Tests explicitly supply every scenario. */
class FakeSimLineProvider(initial: EstadoLineas = EstadoLineas()) : SimLineProvider {
    private val mutable = MutableStateFlow(initial)
    override val state = mutable.asStateFlow()
    override suspend fun refresh() = Unit
    fun simulate(value: EstadoLineas) { mutable.value = value.copy(lineas = value.lineas.toList()) }
}
