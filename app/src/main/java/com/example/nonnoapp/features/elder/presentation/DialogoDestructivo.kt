package com.example.nonnoapp.features.elder.presentation

import androidx.compose.runtime.Composable
import com.example.nonnoapp.core.ui.components.NonnoConfirmDialog

// salida=true: salir o descartar en rojo y seguir editando en azul (excepción del estándar).
// salida=false: confirmación normal, acción en azul y cancelar en rojo.
@Composable
internal fun DialogoDestructivo(
    titulo: String,
    mensaje: String,
    conservar: String,
    confirmar: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    salida: Boolean = true,
) = NonnoConfirmDialog(
    title = titulo,
    message = mensaje,
    confirmText = confirmar,
    onConfirm = onConfirm,
    dismissText = conservar,
    onDismiss = onDismiss,
    destructive = salida,
)
