package com.example.nonnoapp.features.elder.presentation

import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.example.nonnoapp.R
import com.example.nonnoapp.core.ui.theme.Typography
import com.example.nonnoapp.core.ui.components.nonnoDestructiveButtonColors
import com.example.nonnoapp.features.elder.domain.CategoriaAyuda
import com.example.nonnoapp.features.elder.domain.ErrorCampo
import com.example.nonnoapp.features.elder.domain.EstadoSincronizacion
import com.example.nonnoapp.features.elder.domain.EstadoSolicitud
import com.example.nonnoapp.features.elder.domain.Solicitud

object ApoyoColors {
    val Alimentos = Color(0xFFA94E35)
    val Medicinas = Color(0xFF464D82)
    val Servicios = Color(0xFF357448)
    val Compania = Color(0xFF876A09)
    val Otro = Color(0xFF256C80)
    val Principal = Color(0xFF1761AD)
    val Confirmar = com.example.nonnoapp.core.ui.components.NonnoDialogBlue
    val FondoExito = Color(0xFFE8F5E9)
    val Destructivo = com.example.nonnoapp.core.ui.components.NonnoDialogRed
}

@Composable
internal fun coloresConfirmar() =
    ButtonDefaults.buttonColors(containerColor = ApoyoColors.Confirmar, contentColor = Color.White)

@Composable
internal fun coloresCancelar() =
    nonnoDestructiveButtonColors()

@Composable
fun AdultoMayorTheme(content: @Composable () -> Unit) {
    val oscuro = false
    val view = LocalView.current
    if (!view.isInEditMode)
        SideEffect {
            val activity =
                generateSequence(view.context) { (it as? ContextWrapper)?.baseContext }
                    .filterIsInstance<Activity>()
                    .firstOrNull()
            activity?.window?.let { window ->
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !oscuro
                    isAppearanceLightNavigationBars = !oscuro
                }
            }
        }
    val colors =
        lightColorScheme(
            primary = ApoyoColors.Principal,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFE3EFFF),
            onPrimaryContainer = Color(0xFF14365D),
            secondary = Color(0xFF456078),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFEAF3FC),
            onSecondaryContainer = Color(0xFF102E5A),
            background = Color.White,
            onBackground = Color(0xFF102E5A),
            surface = Color.White,
            onSurface = Color(0xFF102E5A),
            surfaceVariant = Color(0xFFF0F7FD),
            onSurfaceVariant = Color(0xFF53617E),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xFFF7F9FC),
            surfaceContainer = Color(0xFFF0F4F8),
            surfaceContainerHigh = Color(0xFFE8EEF5),
            surfaceContainerHighest = Color(0xFFE0E8F1),
            surfaceTint = Color.Transparent,
            outline = Color(0xFF697887),
            outlineVariant = Color(0xFFDCE7F4),
            error = Color(0xFFB3261E),
            onError = Color.White,
        )
    MaterialTheme(
        colorScheme = colors,
        shapes =
            Shapes(
                small = RoundedCornerShape(12.dp),
                medium = RoundedCornerShape(16.dp),
                large = RoundedCornerShape(20.dp),
            ),
        typography =
            Typography(
                headlineLarge =
                    TextStyle(fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold),
                headlineMedium =
                    TextStyle(fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold),
                titleLarge =
                    TextStyle(fontSize = 26.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold),
                titleMedium =
                    TextStyle(
                        fontSize = 24.sp,
                        lineHeight = 33.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                bodyLarge = TextStyle(fontSize = 22.sp, lineHeight = 30.sp),
                bodyMedium = TextStyle(fontSize = 20.sp, lineHeight = 28.sp),
                bodySmall = TextStyle(fontSize = 18.sp, lineHeight = 26.sp),
                labelSmall = TextStyle(fontSize = 18.sp, lineHeight = 26.sp),
                labelMedium = TextStyle(fontSize = 18.sp, lineHeight = 26.sp),
                labelLarge =
                    TextStyle(
                        fontSize = 22.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
            ),
        content = content,
    )
}

fun CategoriaAyuda.label() =
    when (this) {
        CategoriaAyuda.ALIMENTOS -> R.string.adulto_alimentos
        CategoriaAyuda.MEDICINAS -> R.string.adulto_medicinas
        CategoriaAyuda.SERVICIOS -> R.string.adulto_servicios
        CategoriaAyuda.COMPANIA -> R.string.adulto_compania
        CategoriaAyuda.OTRO -> R.string.adulto_otro
    }

fun CategoriaAyuda.icon() =
    when (this) {
        CategoriaAyuda.ALIMENTOS -> R.drawable.adulto_alimentos
        CategoriaAyuda.MEDICINAS -> R.drawable.adulto_medicinas
        CategoriaAyuda.SERVICIOS -> R.drawable.adulto_servicios
        CategoriaAyuda.COMPANIA -> R.drawable.adulto_compania
        CategoriaAyuda.OTRO -> R.drawable.adulto_otro
    }

fun CategoriaAyuda.color() =
    when (this) {
        CategoriaAyuda.ALIMENTOS -> ApoyoColors.Alimentos
        CategoriaAyuda.MEDICINAS -> ApoyoColors.Medicinas
        CategoriaAyuda.SERVICIOS -> ApoyoColors.Servicios
        CategoriaAyuda.COMPANIA -> ApoyoColors.Compania
        CategoriaAyuda.OTRO -> ApoyoColors.Otro
    }

fun Solicitud.estadoLabel(): Int {
    if (!esHistorial)
        when (sincronizacion) {
            EstadoSincronizacion.EN_PROCESO -> return R.string.adulto_sync_proceso
            EstadoSincronizacion.ERROR_REINTENTABLE -> return R.string.adulto_sync_temporal
            EstadoSincronizacion.REQUIERE_SESION -> return R.string.adulto_sesion_requerida
            EstadoSincronizacion.ERROR_VALIDACION -> return R.string.adulto_sync_validacion
            else -> Unit
        }
    return when (estadoServidor) {
        null -> R.string.adulto_local_pendiente
        EstadoSolicitud.PENDIENTE -> R.string.adulto_pendiente
        EstadoSolicitud.ACEPTADA -> R.string.adulto_aceptada
        EstadoSolicitud.FINALIZADA -> R.string.adulto_finalizada
        EstadoSolicitud.CANCELADA -> R.string.adulto_cancelada
    }
}

fun ErrorCampo.label() =
    when (this) {
        ErrorCampo.UBICACION_REQUERIDA -> R.string.adulto_ubicacion_requerida
        ErrorCampo.CATEGORIA_REQUERIDA -> R.string.adulto_error_categoria
        ErrorCampo.DESCRIPCION_REQUERIDA -> R.string.adulto_error_descripcion
        ErrorCampo.DESCRIPCION_CORTA -> R.string.adulto_error_descripcion_corta
        ErrorCampo.DESCRIPCION_LARGA -> R.string.adulto_error_descripcion_larga
        ErrorCampo.REFERENCIA_REQUERIDA -> R.string.adulto_error_referencia
        ErrorCampo.REFERENCIA_CORTA -> R.string.adulto_error_referencia_corta
        ErrorCampo.REFERENCIA_LARGA -> R.string.adulto_error_referencia_larga
        ErrorCampo.CONSENTIMIENTO_REQUERIDO -> R.string.adulto_error_consentimiento
        ErrorCampo.TEXTO_INVALIDO -> R.string.adulto_error_texto
        ErrorCampo.AUDIO_INVALIDO -> R.string.adulto_error_audio
    }
