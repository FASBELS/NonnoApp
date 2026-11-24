package com.example.nonnoapp.features.emergency.telephony

import android.content.ActivityNotFoundException
import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.example.nonnoapp.features.emergency.domain.CallHelper
import com.example.nonnoapp.features.emergency.domain.NumeroOficial
import com.example.nonnoapp.features.emergency.domain.PERU_EMERGENCY_NUMBERS
import com.example.nonnoapp.features.emergency.domain.ResultadoLlamada
import com.example.nonnoapp.features.emergency.domain.normalizeEmergencyPhone

class AndroidCallHelper(context: Context, numbers: List<NumeroOficial> = PERU_EMERGENCY_NUMBERS) :
    CallHelper {
    private val context = context.applicationContext
    override val officialNumbers = numbers.toList()

    override fun dial(telefono: String): ResultadoLlamada {

        val number =
            normalizeEmergencyPhone(telefono)
                ?: officialNumbers
                    .find { it.telefono == telefono }
                    ?.telefono
                    ?.takeIf { it.matches(Regex("[0-9]{2,6}")) }
                ?: return ResultadoLlamada.NoDisponible("El número de teléfono no es válido.")
        return try {
            context.startActivity(
                Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            ResultadoLlamada.MarcadorAbierto
        } catch (_: ActivityNotFoundException) {
            ResultadoLlamada.NoDisponible("Este dispositivo no tiene un marcador disponible.")
        } catch (_: SecurityException) {
            ResultadoLlamada.NoDisponible("No se pudo abrir el marcador.")
        }
    }

    override fun dialOfficial(numeroId: String): ResultadoLlamada =
        officialNumbers.find { it.id == numeroId }?.let { dial(it.telefono) }
            ?: ResultadoLlamada.NoDisponible("Número oficial no configurado.")

    override fun callPrimary(telefono: String): ResultadoLlamada {
        val number = normalizeEmergencyPhone(telefono)
            ?: return ResultadoLlamada.NoDisponible("El número del contacto principal no es válido.")
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) !=
            PackageManager.PERMISSION_GRANTED
        ) return dial(number)
        return try {
            context.startActivity(
                Intent(Intent.ACTION_CALL, Uri.fromParts("tel", number, null))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            ResultadoLlamada.MarcadorAbierto
        } catch (_: ActivityNotFoundException) {
            dial(number)
        } catch (_: SecurityException) {
            dial(number)
        }
    }
}
