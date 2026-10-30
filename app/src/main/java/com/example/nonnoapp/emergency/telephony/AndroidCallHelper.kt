package com.example.nonnoapp.emergency.telephony

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.nonnoapp.emergency.domain.*

class AndroidCallHelper(context: Context, numbers: List<NumeroOficial> = PERU_EMERGENCY_NUMBERS) : CallHelper {
    private val context = context.applicationContext
    override val officialNumbers = numbers.toList()

    override fun dial(telefono: String): ResultadoLlamada {
        // Official short numbers may be injected only from the approved deliverable.
        val number = normalizeEmergencyPhone(telefono) ?: officialNumbers.find { it.telefono == telefono }
            ?.telefono?.takeIf { it.matches(Regex("[0-9]{2,6}")) }
            ?: return ResultadoLlamada.NoDisponible("El número de teléfono no es válido.")
        return try {
            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            ResultadoLlamada.MarcadorAbierto
        } catch (_: ActivityNotFoundException) {
            ResultadoLlamada.NoDisponible("Este dispositivo no tiene un marcador disponible.")
        } catch (_: SecurityException) {
            ResultadoLlamada.NoDisponible("No se pudo abrir el marcador.")
        }
    }

    override fun dialOfficial(numeroId: String): ResultadoLlamada = officialNumbers.find { it.id == numeroId }
        ?.let { dial(it.telefono) } ?: ResultadoLlamada.NoDisponible("Número oficial no configurado.")
}
