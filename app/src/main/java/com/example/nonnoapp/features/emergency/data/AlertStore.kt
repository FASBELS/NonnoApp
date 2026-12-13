package com.example.nonnoapp.features.emergency.data

import com.example.nonnoapp.features.emergency.domain.AlertaLocal
import com.example.nonnoapp.features.emergency.domain.ConfiguracionAlerta
import com.example.nonnoapp.features.emergency.domain.ContactoEmergencia
import com.example.nonnoapp.features.emergency.domain.FalloValidacion
import com.example.nonnoapp.features.emergency.domain.GrupoContacto
import com.example.nonnoapp.features.emergency.telephony.SmsDispatch
import com.example.nonnoapp.features.emergency.telephony.SmsReport
import kotlinx.coroutines.flow.Flow

data class EmergencySetup(
    val configuration: ConfiguracionAlerta?,
    val contacts: List<ContactoEmergencia>,
    val groups: List<GrupoContacto>,
)

data class PreparedAlert(
    val alert: AlertaLocal,
    val dispatches: List<SmsDispatch>,
    val deadline: Long,
)

interface AlertStore {
    val history: Flow<List<AlertaLocal>>
    val activeAlertId: Flow<String?>

    suspend fun setup(): EmergencySetup

    suspend fun find(alertId: String): AlertaLocal?

    suspend fun reserve(value: PreparedAlert, retry: Boolean): FalloValidacion?

    suspend fun report(value: SmsReport)

    suspend fun recordSubmission(token: String)

    suspend fun fail(token: String, reason: String)

    suspend fun expire(now: Long)
}
