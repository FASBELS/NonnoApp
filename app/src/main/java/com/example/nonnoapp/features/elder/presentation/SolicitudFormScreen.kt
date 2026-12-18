package com.example.nonnoapp.features.elder.presentation

import androidx.compose.material3.RadioButtonDefaults

import androidx.compose.foundation.BorderStroke

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nonnoapp.R
import com.example.nonnoapp.features.elder.data.CasaGuardada
import com.example.nonnoapp.features.elder.domain.ErrorCampo
import com.example.nonnoapp.features.elder.domain.SolicitudValidator

internal val AzulGrabacion = ApoyoColors.Principal
internal val AccionPrincipal = ApoyoColors.Confirmar
internal val AzulAgenda = ApoyoColors.Principal

@Composable
internal fun SolicitudFormScreen(
    ui: EstadoUi,
    descripcion: (String) -> Unit,
    enviar: () -> Unit,
    onGrabar: () -> Unit,
    onDetener: () -> Unit,
    onEscuchar: () -> Unit,
    onUbicacion: () -> Unit,
    casa: CasaGuardada?,
    onMiCasa: (CasaGuardada) -> Unit,
    onUbicacionActual: () -> Unit,
    falloUbicacionActual: Boolean,
    onConfigurarCasa: (() -> Unit)?,
    permisoUbicacionDenegado: Boolean,
    localizando: Boolean,
    onCancelar: () -> Unit,
    volver: () -> Unit,
) {
    val form = ui.formulario
    var escribir by
        rememberSaveable(form.categoria) { mutableStateOf(form.descripcion.isNotBlank()) }
    val lista = rememberLazyListState()
    LaunchedEffect(ui.intentosValidacion) {
        if (ui.validacionActiva && !ui.errores.esValido) {
            if (ui.errores.descripcion != null || ui.errores.categoria != null)
                lista.animateScrollToItem(0)
            else if (lista.layoutInfo.totalItemsCount > 0)
                lista.animateScrollToItem(lista.layoutInfo.totalItemsCount - 1)
        }
    }
    Column(Modifier.widthIn(max = 600.dp).fillMaxSize().imePadding()) {
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            state = lista,
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                Text(
                    "Solicitar ayuda · " +
                        stringResource(form.categoria?.label() ?: R.string.adulto_categoria),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() },
                )
            }
            item { Text("Si nadie acepta tu solicitud en 2 horas, se cancelará automáticamente y recibirás un aviso.") }
            item {
                Card(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors =
                        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(3.dp),
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val escuchar = form.notaVoz != null && !ui.grabando
                        Text(
                            when {
                                ui.grabando -> "Grabando…"
                                ui.reproduciendo -> "Reproduciendo…"
                                escuchar -> "Verifica tu grabación"
                                else -> "Grabar solicitud"
                            },
                            fontSize = 26.sp,
                            lineHeight = 32.sp,
                            textAlign = TextAlign.Center,
                            color = if (ui.grabando) MaterialTheme.colorScheme.error else AzulGrabacion,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                        Button(
                            onClick = when {
                                ui.grabando -> onDetener
                                escuchar -> onEscuchar
                                else -> onGrabar
                            },
                            enabled = !ui.guardando,
                            shape = CircleShape,
                            contentPadding = PaddingValues(24.dp),
                            modifier = Modifier.size(152.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (ui.grabando) Color(0xFFBB252B) else AzulGrabacion,
                                contentColor = Color.White,
                            ),
                        ) {
                            Icon(
                                painterResource(if (escuchar) R.drawable.adulto_escuchar else R.drawable.adulto_microfono),
                                when {
                                    ui.grabando -> "Detener grabación"
                                    ui.reproduciendo -> "Detener audio"
                                    escuchar -> "Escuchar la grabación"
                                    else -> "Grabar solicitud"
                                },
                                Modifier.size(84.dp),
                            )
                        }
                        ErrorTexto(ui.errores.descripcion)
                    }
                }
            }
            if (!ui.grabando) {
                if (form.notaVoz != null)
                    item {
                        OutlinedButton(
                            onClick = onGrabar,
                            enabled = !ui.guardando,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                        ) {
                            Text("Volver a grabar")
                        }
                    }
                if (form.notaVoz == null)
                    item {
                        OutlinedButton(
                            onClick = { escribir = !escribir },
                            enabled = !ui.guardando,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                        ) {
                            Text(if (escribir) "Ocultar texto" else "Escribir solicitud")
                        }
                        if (form.descripcion.isNotBlank() && !escribir)
                            Text(
                                "Tu texto se conserva. Puedes volver a editarlo.",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                    }
                if (escribir && form.notaVoz == null)
                    item {
                        OutlinedTextField(
                            value = form.descripcion,
                            onValueChange = descripcion,
                            enabled = !ui.guardando,
                            label = { Text("¿Qué ayuda necesitas?") },
                            placeholder = {
                                Text("Por ejemplo: necesito ayuda para comprar frutas.")
                            },
                            minLines = 4,
                            textStyle = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.fillMaxWidth(),
                            isError = ui.errores.descripcion != null,
                            keyboardOptions =
                                KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            supportingText = {
                                Column {
                                    Text("Puedes escribir tu solicitud en lugar de grabarla.")
                                    Text(
                                        "${form.descripcion.length}/${SolicitudValidator.MAX_DESCRIPCION}",
                                    )
                                    ErrorTexto(ui.errores.descripcion)
                                }
                            },
                        )
                    }
                item {
                    Text(
                        stringResource(R.string.adulto_ubicacion_elegir),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() }.padding(bottom = 12.dp),
                    )
                    Column(
                        Modifier.fillMaxWidth().selectableGroup(),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        if (casa != null || form.enCasa) {
                            OpcionDeUbicacion(
                                titulo = stringResource(R.string.adulto_mi_casa),
                                detalle = if (form.enCasa) form.referencia else casa?.referencia.orEmpty(),
                                seleccionada = form.enCasa,
                                habilitada = casa != null && !ui.guardando,
                                onClick = { casa?.let(onMiCasa) },
                            )
                        }
                        OpcionDeUbicacion(
                            titulo = stringResource(R.string.adulto_ubicacion_actual),
                            seleccionada = !form.enCasa,
                            habilitada = !ui.guardando,
                            onClick = onUbicacionActual,
                        )
                    }
                    if (casa == null && !form.enCasa && onConfigurarCasa != null) {
                        OutlinedButton(
                            onClick = onConfigurarCasa,
                            enabled = !ui.guardando,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        ) { Text(stringResource(R.string.adulto_casa_configurar)) }
                    }
                    ErrorTexto(ui.errores.referencia)
                    if (!localizando && !form.enCasa && form.latitud == null) {
                        if (falloUbicacionActual) {
                            Text(
                                stringResource(
                                    if (casa == null) R.string.adulto_ubicacion_no_obtenida
                                    else R.string.adulto_ubicacion_no_obtenida_con_casa,
                                ),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.semantics {
                                    liveRegion = LiveRegionMode.Assertive
                                },
                            )
                        }
                        if (permisoUbicacionDenegado) {
                            Text(
                                stringResource(
                                    if (casa == null) R.string.adulto_permiso_ubicacion_denegado
                                    else R.string.adulto_permiso_ubicacion_denegado_con_casa,
                                ),
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                        TextButton(
                            onClick = onUbicacion,
                            enabled = !ui.guardando,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                        ) {
                            val accion = if (permisoUbicacionDenegado) R.string.adulto_ajustes_permiso_ubicacion
                                else R.string.adulto_reintentar_ubicacion
                            Text(stringResource(accion))
                        }
                    }
                }
            }
        }
        Surface(color = Color.Transparent) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (localizando) androidx.compose.foundation.layout.Spacer(Modifier.size(0.dp))
                if (ui.grabando) {
                    Button(
                        onClick = onCancelar,
                        shape = RoundedCornerShape(16.dp),
                        colors = coloresCancelar(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                    ) {
                        Text("Cancelar grabación")
                    }
                } else {
                    Button(
                        onClick = enviar,
                        enabled = !ui.guardando && !localizando,
                        shape = RoundedCornerShape(12.dp),
                        colors = coloresConfirmar(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                    ) {
                        Text(if (ui.guardando) "Guardando…" else "Enviar solicitud")
                    }
                }
                com.example.nonnoapp.core.ui.components.BackButton(
                    volver, Modifier.fillMaxWidth(), enabled = !ui.guardando, alignEnd = false,
                )
            }
        }
    }
}

@Composable
private fun OpcionDeUbicacion(
    titulo: String,
    detalle: String = "",
    seleccionada: Boolean,
    habilitada: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (seleccionada) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surface,
        contentColor = if (seleccionada) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(
            if (seleccionada) 3.dp else 2.dp,
            if (seleccionada) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        ),
    ) {
        Row(
            Modifier.fillMaxWidth()
                .heightIn(min = 64.dp)
                .selectable(
                    selected = seleccionada,
                    enabled = habilitada,
                    role = Role.RadioButton,
                    onClick = onClick,
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RadioButton(
                selected = seleccionada,
                onClick = null,
                enabled = habilitada,
                colors = RadioButtonDefaults.colors(
                    selectedColor = MaterialTheme.colorScheme.primary,
                    unselectedColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (detalle.isNotBlank()) Text(detalle, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
internal fun ErrorTexto(error: ErrorCampo?) {
    error?.let {
        Text(
            stringResource(it.label()),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
