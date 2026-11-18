package com.example.nonnoapp.features.emergency.data

import androidx.room.withTransaction
import com.example.nonnoapp.features.emergency.domain.EstadoDestinatario
import com.example.nonnoapp.features.emergency.domain.FalloValidacion
import com.example.nonnoapp.features.emergency.telephony.SmsReport
import com.example.nonnoapp.features.emergency.telephony.SmsReportKind
import kotlinx.coroutines.flow.map

class RoomAlertStore(private val db: EmergencyDatabase) : AlertStore {
    private val dao = db.dao()
    override val history = dao.history().map { rows -> rows.map { it.toDomain() } }
    override val activeAlertId = dao.observeActive()

    override suspend fun setup(): EmergencySetup = db.withTransaction {
        EmergencySetup(
            dao.configurationSnapshot()?.toDomain(),
            dao.contactSnapshot().map { it.toDomain() },
            dao.groupSnapshot().map { it.toDomain() },
        )
    }

    override suspend fun find(alertId: String) = dao.alert(alertId)?.toDomain()

    override suspend fun reserve(value: PreparedAlert, retry: Boolean): FalloValidacion? =
        db.withTransaction {
            dao.active()?.let {
                return@withTransaction FalloValidacion.AlertaYaActiva(it.alertId)
            }
            val alert = value.alert
            if (retry) {
                val old =
                    dao.alert(alert.id)
                        ?: return@withTransaction FalloValidacion.AlertaNoEncontrada(alert.id)
                val failed = old.results.filter { it.state == EstadoDestinatario.ERROR.name }
                val retried =
                    alert.destinatarios.filter { it.estado == EstadoDestinatario.EN_PROCESO }
                if (
                    failed.isEmpty() ||
                        failed.map { it.id }.toSet() != retried.map { it.id }.toSet() ||
                        failed.any { previous ->
                            retried.none {
                                it.id == previous.id && it.intento == previous.attempt + 1
                            }
                        }
                ) {
                    return@withTransaction FalloValidacion.SinDestinatariosFallidos
                }
                failed.forEach { dao.deleteParts(it.token) }
            } else {
                dao.insertAlert(
                    AlertEntity(
                        alert.id,
                        alert.creadaEnEpochMillis,
                        alert.origen.name,
                        alert.mensaje,
                        alert.referenciaDomicilio,
                        alert.subscriptionId,
                    ),
                )
            }
            for (dispatch in value.dispatches) {
                val recipient =
                    alert.destinatarios.single {
                        it.telefono == dispatch.telefono &&
                            it.estado == EstadoDestinatario.EN_PROCESO
                    }
                dao.saveRecipient(
                    RecipientEntity(
                        alert.id,
                        recipient.id,
                        recipient.nombre,
                        recipient.telefono,
                        recipient.estado.name,
                        recipient.intento,
                        null,
                        dispatch.token,
                        value.deadline,
                    ),
                )
                dao.saveParts(
                    dispatch.parts.mapIndexed { index, text ->
                        PartEntity(dispatch.token, index, text)
                    },
                )
            }
            dao.insertActive(ActiveEntity(alertId = alert.id))
            null
        }

    override suspend fun report(value: SmsReport) = db.withTransaction {
        val recipient = dao.recipient(value.token) ?: return@withTransaction
        val parts = dao.parts(value.token)
        val part = parts.find { it.partIndex == value.partIndex } ?: return@withTransaction
        val current = if (value.kind == SmsReportKind.SENT) part.sent else part.delivered
        if (current != 0) return@withTransaction
        val status = if (value.success) 1 else -1
        val updated =
            if (value.kind == SmsReportKind.SENT) part.copy(sent = status)
            else part.copy(delivered = status)
        dao.saveParts(listOf(updated))
        val all = parts.map { if (it.partIndex == updated.partIndex) updated else it }
        val state =
            when {
                all.any { it.sent == 0 } -> EstadoDestinatario.EN_PROCESO
                all.any { it.sent < 0 || it.delivered < 0 } -> EstadoDestinatario.ERROR
                all.all { it.delivered > 0 } -> EstadoDestinatario.ENTREGA_REPORTADA
                else -> EstadoDestinatario.ENVIADO
            }
        dao.saveRecipient(
            recipient.copy(
                state = state.name,
                error =
                    if (state == EstadoDestinatario.ERROR)
                        "El operador informó un fallo de envío o entrega."
                    else null,
            ),
        )
        releaseIfFinished(recipient.alertId)
    }

    override suspend fun fail(token: String, reason: String) = db.withTransaction {
        val recipient = dao.recipient(token) ?: return@withTransaction
        dao.saveParts(dao.parts(token).map { if (it.sent == 0) it.copy(sent = -1) else it })
        dao.saveRecipient(recipient.copy(state = EstadoDestinatario.ERROR.name, error = reason))
        releaseIfFinished(recipient.alertId)
    }

    override suspend fun expire(now: Long) = db.withTransaction {
        val expired = dao.expired(now)
        for (recipient in expired) {
            dao.saveParts(
                dao.parts(recipient.token).map { if (it.sent == 0) it.copy(sent = -1) else it },
            )
            dao.saveRecipient(
                recipient.copy(
                    state = EstadoDestinatario.ERROR.name,
                    error =
                        "No se recibió resultado de envío. Revisa antes de reintentar: podría duplicar un SMS.",
                ),
            )
        }
        dao.active()?.let { releaseIfFinished(it.alertId) }
        Unit
    }

    private suspend fun releaseIfFinished(alertId: String) {
        if (
            dao.active()?.alertId == alertId &&
                dao.alert(alertId)?.results?.none {
                    it.state == EstadoDestinatario.EN_PROCESO.name
                } == true
        ) {
            dao.clearActive()
        }
    }
}
