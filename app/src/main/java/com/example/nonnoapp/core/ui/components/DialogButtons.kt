package com.example.nonnoapp.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// Estándar de los diálogos de confirmación de NONNO:
// acción positiva en azul y acción negativa o de cancelar en rojo, ambas con texto blanco.
// En «salir sin guardar», salir es la acción roja y seguir editando la azul.
val NonnoDialogBlue = Color(0xFF1F6FD9)
val NonnoDialogBlueBorder = Color(0xFF1557B0)
val NonnoDialogRed = Color(0xFFC62828)
val NonnoDialogRedBorder = Color(0xFF9E1F1F)

@Composable
fun NonnoConfirmButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) = Button(
    onClick = onClick,
    modifier = modifier.heightIn(min = NonnoDialogButtonHeight),
    enabled = enabled,
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, NonnoDialogBlueBorder),
    colors = ButtonDefaults.buttonColors(containerColor = NonnoDialogBlue, contentColor = Color.White),
    content = { androidx.compose.material3.ProvideTextStyle(NonnoDialogButtonText) { content() } },
)

@Composable
fun NonnoCancelButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) = Button(
    onClick = onClick,
    modifier = modifier.heightIn(min = NonnoDialogButtonHeight),
    enabled = enabled,
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, NonnoDialogRedBorder),
    colors = ButtonDefaults.buttonColors(containerColor = NonnoDialogRed, contentColor = Color.White),
    content = { androidx.compose.material3.ProvideTextStyle(NonnoDialogButtonText) { content() } },
)

val NonnoDialogButtonHeight = 56.dp
val NonnoDialogButtonText = androidx.compose.ui.text.TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold)

/**
 * Diálogo de confirmación estándar: título, mensaje corto y dos botones apilados a lo
 * ancho. [destructive] solo para «salir sin guardar» y equivalentes: la acción de salir
 * va en rojo y la de quedarse en azul.
 */
@Composable
fun NonnoConfirmDialog(
    title: String,
    message: String?,
    confirmText: String,
    onConfirm: () -> Unit,
    dismissText: String = "Cancelar",
    onDismiss: () -> Unit,
    destructive: Boolean = false,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(title, Modifier.semantics { heading() }, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, lineHeight = 30.sp)
                if (!message.isNullOrBlank()) Text(message, fontSize = 18.sp, lineHeight = 26.sp)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val label: @Composable (String) -> Unit = { Text(it) }
                    if (destructive) {
                        NonnoConfirmButton(onDismiss, Modifier.fillMaxWidth()) { label(dismissText) }
                        NonnoCancelButton(onConfirm, Modifier.fillMaxWidth()) { label(confirmText) }
                    } else {
                        NonnoConfirmButton(onConfirm, Modifier.fillMaxWidth()) { label(confirmText) }
                        NonnoCancelButton(onDismiss, Modifier.fillMaxWidth()) { label(dismissText) }
                    }
                }
            }
        }
    }
}

/** Aviso estándar de un solo botón: título, mensaje corto y «Entendido». */
@Composable
fun NonnoNoticeDialog(
    title: String,
    message: String?,
    onDismiss: () -> Unit,
    buttonText: String = "Entendido",
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(title, Modifier.semantics { heading() }, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, lineHeight = 30.sp)
                if (!message.isNullOrBlank()) Text(message, fontSize = 18.sp, lineHeight = 26.sp)
                NonnoConfirmButton(onDismiss, Modifier.fillMaxWidth()) { Text(buttonText) }
            }
        }
    }
}
