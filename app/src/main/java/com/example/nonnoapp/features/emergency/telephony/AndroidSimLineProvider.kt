package com.example.nonnoapp.features.emergency.telephony

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import com.example.nonnoapp.features.emergency.domain.EstadoLineas
import com.example.nonnoapp.features.emergency.domain.SimLine
import com.example.nonnoapp.features.emergency.domain.SimLineProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class AndroidSimLineProvider(context: Context) : SimLineProvider {
    private val context = context.applicationContext
    private val mutable = MutableStateFlow(EstadoLineas())
    override val state = mutable.asStateFlow()

    override suspend fun refresh() {
        val sms = granted(Manifest.permission.SEND_SMS)
        val read = granted(Manifest.permission.READ_PHONE_STATE)

        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)) {
            mutable.value =
                EstadoLineas(
                    permisoSmsConcedido = sms,
                    permisoLeerLineasConcedido = read,
                    motivo = "Este dispositivo no ofrece telefonía móvil.",
                )
            return
        }
        val defaultId = SubscriptionManager.getDefaultSmsSubscriptionId()
        val defaultValid =
            defaultId >= 0 && defaultId != SubscriptionManager.DEFAULT_SUBSCRIPTION_ID
        if (!read) {
            mutable.value =
                EstadoLineas(
                    permisoSmsConcedido = sms,
                    lineaPredeterminadaDisponible = defaultValid,
                    motivo =
                        "Sin permiso para listar SIM. Solo se puede usar la línea SMS predeterminada del sistema.",
                )
            return
        }
        try {
            val manager = context.getSystemService(SubscriptionManager::class.java)
            val lines =
                manager?.activeSubscriptionInfoList.orEmpty().map {
                    SimLine(
                        it.subscriptionId,
                        it.displayName?.toString().orEmpty().ifBlank {
                            "SIM ${it.simSlotIndex + 1}"
                        },
                        it.subscriptionId == defaultId,
                    )
                }
            mutable.value =
                EstadoLineas(
                    lines,
                    sms,
                    true,
                    lines.any { it.subscriptionId == defaultId },
                    if (lines.isEmpty()) "No hay una línea SMS activa." else null,
                )
        } catch (_: SecurityException) {
            mutable.value =
                EstadoLineas(
                    permisoSmsConcedido = sms,
                    lineaPredeterminadaDisponible = defaultValid,
                    motivo =
                        "Se revocó el permiso para listar SIM. Revisa la línea predeterminada.",
                )
        } catch (_: UnsupportedOperationException) {
            mutable.value =
                EstadoLineas(
                    permisoSmsConcedido = sms,
                    motivo = "No se pueden consultar líneas SMS en este equipo.",
                )
        }
    }

    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
