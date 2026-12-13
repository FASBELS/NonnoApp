package com.example.nonnoapp.features.emergency.data

import com.example.nonnoapp.features.emergency.domain.AlertaLocal
import com.example.nonnoapp.features.emergency.domain.EstadoDestinatario
import com.example.nonnoapp.features.emergency.domain.normalizeEmergencyPhone

internal const val ALERT_INTERVAL_MS = 60_000L

internal fun canRecoverOnline(alert: AlertaLocal, roster: TrustedContacts, now: Long): Boolean {
    if (now - alert.creadaEnEpochMillis !in 0 until ALERT_INTERVAL_MS || !roster.identityRegistered) return false
    if (alert.destinatarios.isEmpty() || alert.destinatarios.size != roster.contacts.size) return false
    // La API avisa a todos los vinculados. No ampliar el grupo ni repetir una entrega confirmada.
    return alert.destinatarios.all { dest ->
        dest.estado != EstadoDestinatario.ENTREGA_REPORTADA && roster.contacts.any {
            it.id == dest.id && it.phone?.let(::normalizeEmergencyPhone) == dest.telefono
        }
    }
}

internal fun usePush(wifi: Boolean, cellular: Boolean, validated: Boolean) = validated && (wifi || cellular)

internal fun remainingAlertSeconds(last: Long, now: Long): Int {
    val elapsed = now - last
    if (last <= 0 || elapsed !in 0 until ALERT_INTERVAL_MS) return 0
    return ((ALERT_INTERVAL_MS - elapsed + 999) / 1000).toInt()
}
