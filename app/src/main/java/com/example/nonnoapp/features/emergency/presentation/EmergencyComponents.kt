package com.example.nonnoapp.features.emergency.presentation

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

internal enum class EmergencySymbol {
    BACK,
    NEXT,
    BELL,
    PHONE,
    PEOPLE,
    MESSAGE,
    HISTORY,
    LOCATION,
    CONTACT,
    GROUP,
    ADD_PERSON,
    HOME,
    DEVICE,
    CHECK,
}

private val emergencySymbols =
    EmergencySymbol.entries.associateWith { symbol ->
        ImageVector.Builder(
                symbol.name,
                24.dp,
                24.dp,
                24f,
                24f,
                autoMirror = symbol == EmergencySymbol.BACK || symbol == EmergencySymbol.NEXT,
            )
            .apply {
                path(
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = 1.7f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    when (symbol) {
                        EmergencySymbol.BACK -> {
                            moveTo(15f, 5f)
                            lineTo(8f, 12f)
                            lineTo(15f, 19f)
                        }
                        EmergencySymbol.NEXT -> {
                            moveTo(9f, 5f)
                            lineTo(16f, 12f)
                            lineTo(9f, 19f)
                        }
                        EmergencySymbol.BELL -> {
                            moveTo(4f, 17f)
                            quadTo(6f, 15f, 6f, 11f)
                            lineTo(6f, 9f)
                            quadTo(6f, 5f, 10f, 4f)
                            quadTo(12f, 1f, 14f, 4f)
                            quadTo(18f, 5f, 18f, 9f)
                            lineTo(18f, 11f)
                            quadTo(18f, 15f, 20f, 17f)
                            close()
                            moveTo(10f, 20f)
                            quadTo(12f, 23f, 14f, 20f)
                        }
                        EmergencySymbol.PHONE -> {
                            moveTo(7f, 3f)
                            lineTo(4f, 3f)
                            quadTo(2f, 3f, 3f, 8f)
                            quadTo(6f, 18f, 16f, 21f)
                            quadTo(21f, 22f, 21f, 19f)
                            lineTo(21f, 16f)
                            lineTo(16f, 14f)
                            lineTo(14f, 17f)
                            quadTo(9f, 15f, 7f, 10f)
                            lineTo(10f, 8f)
                            close()
                        }
                        EmergencySymbol.PEOPLE -> {
                            moveTo(15f, 7f)
                            arcTo(4f, 4f, 0f, true, true, 7f, 7f)
                            arcTo(4f, 4f, 0f, true, true, 15f, 7f)
                            close()
                            moveTo(3f, 21f)
                            lineTo(3f, 19f)
                            quadTo(3f, 13f, 11f, 13f)
                            quadTo(19f, 13f, 19f, 19f)
                            lineTo(19f, 21f)
                            moveTo(19f, 4f)
                            quadTo(24f, 7f, 19f, 10f)
                        }
                        EmergencySymbol.MESSAGE -> {
                            moveTo(4f, 3f)
                            lineTo(20f, 3f)
                            quadTo(22f, 3f, 22f, 5f)
                            lineTo(22f, 15f)
                            quadTo(22f, 17f, 20f, 17f)
                            lineTo(9f, 17f)
                            lineTo(3f, 21f)
                            lineTo(3f, 5f)
                            quadTo(3f, 3f, 4f, 3f)
                            close()
                            moveTo(7f, 8f)
                            lineTo(18f, 8f)
                            moveTo(7f, 12f)
                            lineTo(15f, 12f)
                        }
                        EmergencySymbol.HISTORY -> {
                            moveTo(4f, 8f)
                            arcTo(9f, 9f, 0f, true, true, 4f, 16f)
                            moveTo(4f, 3f)
                            lineTo(4f, 8f)
                            lineTo(9f, 8f)
                            moveTo(12f, 7f)
                            lineTo(12f, 12f)
                            lineTo(16f, 14f)
                        }
                        EmergencySymbol.LOCATION -> {
                            moveTo(12f, 22f)
                            quadTo(3f, 13f, 4f, 8f)
                            quadTo(5f, 2f, 12f, 2f)
                            quadTo(19f, 2f, 20f, 8f)
                            quadTo(21f, 13f, 12f, 22f)
                            close()
                            moveTo(15f, 9f)
                            arcTo(3f, 3f, 0f, true, true, 9f, 9f)
                            arcTo(3f, 3f, 0f, true, true, 15f, 9f)
                            close()
                        }
                        EmergencySymbol.CONTACT, EmergencySymbol.ADD_PERSON -> {
                            moveTo(14f, 7f)
                            arcTo(4f, 4f, 0f, true, true, 6f, 7f)
                            arcTo(4f, 4f, 0f, true, true, 14f, 7f)
                            moveTo(2f, 21f)
                            lineTo(2f, 19f)
                            quadTo(2f, 14f, 10f, 14f)
                            quadTo(18f, 14f, 18f, 19f)
                            lineTo(18f, 21f)
                            if (symbol == EmergencySymbol.ADD_PERSON) {
                                moveTo(20f, 6f); lineTo(20f, 12f)
                                moveTo(17f, 9f); lineTo(23f, 9f)
                            }
                        }
                        EmergencySymbol.GROUP -> {
                            moveTo(13f, 7f)
                            arcTo(3.5f, 3.5f, 0f, true, true, 6f, 7f)
                            arcTo(3.5f, 3.5f, 0f, true, true, 13f, 7f)
                            moveTo(2f, 21f); lineTo(2f, 19f)
                            quadTo(2f, 14f, 9.5f, 14f)
                            quadTo(17f, 14f, 17f, 19f); lineTo(17f, 21f)
                            moveTo(17f, 4f); quadTo(23f, 7f, 17f, 10f)
                            moveTo(19f, 14f); quadTo(23f, 15f, 23f, 20f)
                        }
                        EmergencySymbol.HOME -> {
                            moveTo(2f, 11f); lineTo(12f, 3f); lineTo(22f, 11f)
                            moveTo(5f, 9f); lineTo(5f, 21f); lineTo(10f, 21f)
                            lineTo(10f, 14f); lineTo(14f, 14f); lineTo(14f, 21f)
                            lineTo(19f, 21f); lineTo(19f, 9f)
                        }
                        EmergencySymbol.DEVICE -> {
                            moveTo(7f, 2f); lineTo(17f, 2f); lineTo(18f, 3f)
                            lineTo(18f, 21f); lineTo(17f, 22f); lineTo(7f, 22f)
                            lineTo(6f, 21f); lineTo(6f, 3f); close()
                            moveTo(10f, 18f); lineTo(14f, 18f)
                        }
                        EmergencySymbol.CHECK -> {
                            moveTo(5f, 12f); lineTo(10f, 17f); lineTo(20f, 6f)
                        }
                    }
                }
            }
            .build()
    }

@Composable
internal fun EmergencyIcon(
    symbol: EmergencySymbol,
    modifier: Modifier = Modifier,
    tint: Color = EmergencyTextSecondary,
) {
    Icon(
        emergencySymbols.getValue(symbol),
        contentDescription = null,
        modifier = modifier.size(24.dp),
        tint = tint,
    )
}

@Composable
internal fun EmergencyTopBar(title: String, onBack: (() -> Unit)?) {
    // Título y "Volver" en la misma fila, nivelados arriba.
    androidx.compose.foundation.layout.Row(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp).padding(top = 24.dp, bottom = 12.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, modifier = Modifier.weight(1f))
        if (onBack != null) {
            com.example.nonnoapp.core.ui.components.BackButton(onBack, alignEnd = false)
        }
    }
}

@Composable
internal fun EmergencyActionRow(
    symbol: EmergencySymbol,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
) {
    Surface(onClick = onClick, color = Color.Transparent, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier.size(48.dp).background(EmergencyBlueLight, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                EmergencyIcon(symbol, Modifier.size(28.dp), tint = EmergencyBlue)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                )
                if (subtitle != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = EmergencyTextSecondary,
                    )
                }
            }
            EmergencyIcon(EmergencySymbol.NEXT, Modifier.size(18.dp))
        }
    }
}

@Composable
internal fun EmergencyEmptyState(symbol: EmergencySymbol, title: String, message: String) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        EmergencyIcon(symbol, Modifier.size(32.dp))
        Spacer(Modifier.height(20.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text(message, style = MaterialTheme.typography.bodyLarge, color = EmergencyTextSecondary)
    }
}

@Composable
internal fun EmergencyFormError(message: String) {
    Text(
        message,
        color = EmergencyRed,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
internal fun rememberEmergencyExit(
    dirty: Boolean,
    saving: Boolean,
    onExit: () -> Unit,
    onSaveAndExit: () -> Unit,
): () -> Unit {
    var confirmExit by rememberSaveable { mutableStateOf(false) }
    val requestExit: () -> Unit = {
        if (!saving) {
            if (dirty) confirmExit = true else onExit()
        }
    }
    BackHandler(enabled = dirty || saving, onBack = requestExit)
    if (confirmExit) {
        Dialog(onDismissRequest = { confirmExit = false }) {
            Surface(shape = RoundedCornerShape(24.dp), color = EmergencyWhite, modifier = Modifier.widthIn(max = 420.dp)) {
                Column(
                    Modifier.fillMaxWidth()
                        .heightIn(max = 600.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text("¿Guardar los cambios?", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, lineHeight = 30.sp)
                    Text(
                        "Tienes cambios sin guardar. Puedes guardarlos, descartarlos o seguir editando.",
                        fontSize = 18.sp, lineHeight = 26.sp,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        com.example.nonnoapp.core.ui.components.NonnoConfirmButton(
                            onClick = {
                                confirmExit = false
                                onSaveAndExit()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Guardar y salir", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) }
                        com.example.nonnoapp.core.ui.components.NonnoConfirmButton(
                            onClick = { confirmExit = false },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Seguir editando", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) }
                        com.example.nonnoapp.core.ui.components.NonnoCancelButton(
                            onClick = {
                                confirmExit = false
                                onExit()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Descartar cambios", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }
    }
    return requestExit
}
