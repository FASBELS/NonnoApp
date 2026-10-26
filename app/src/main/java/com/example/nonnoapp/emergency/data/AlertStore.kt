package com.example.nonnoapp.emergency.data

import com.example.nonnoapp.emergency.domain.*
import com.example.nonnoapp.emergency.telephony.*
import kotlinx.coroutines.flow.Flow

data class EmergencySetup(val configuration: ConfiguracionAlerta?, val contacts: List<ContactoEmergencia>, val groups: List<GrupoContacto>)
data class PreparedAlert(val alert: AlertaLocal, val dispatches: List<SmsDispatch>, val deadline: Long)

/** Atomic reservations and callback updates must survive process death in production. */
interface AlertStore {
    val history: Flow<List<AlertaLocal>>
    val activeAlertId: Flow<String?>
    suspend fun setup(): EmergencySetup
    suspend fun find(alertId: String): AlertaLocal?
    suspend fun reserve(value: PreparedAlert, retry: Boolean): FalloValidacion?
    suspend fun report(value: SmsReport)
    suspend fun fail(token: String, reason: String)
    suspend fun expire(now: Long)
}
