package com.example.nonnoapp.features.elder.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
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
    consentimiento: (Boolean) -> Unit,
    onUbicacion: () -> Unit,
    casa: CasaGuardada?,
    onMiCasa: (CasaGuardada) -> Unit,
    onUbicacionActual: () -> Unit,
    falloUbicacionActual: Boolean,
    onConfigurarCasa: (() -> Unit)?,
    permisoUbicacionDenegado: Boolean,
    permisoUbicacionEnAjustes: Boolean,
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
                        Text(
                            if (ui.grabando) "Grabando…"
                            else if (form.notaVoz != null) "Verifica tu grabación"
                            else "Grabar solicitud",
                            color =
                                if (ui.grabando) MaterialTheme.colorScheme.error else AzulGrabacion,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                        if (form.notaVoz == null || ui.grabando) {
                            Button(
                                onClick = if (ui.grabando) onDetener else onGrabar,
                                enabled = !ui.guardando,
                                shape = CircleShape,
                                contentPadding = PaddingValues(24.dp),
                                modifier = Modifier.size(112.dp),
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor =
                                            if (ui.grabando) Color(0xFFBB252B) else AzulGrabacion,
                                        contentColor = Color.White,
                                    ),
                            ) {
                                Icon(
                                    painterResource(R.drawable.adulto_microfono),
                                    if (ui.grabando) "Detener grabación" else "Grabar solicitud",
                                    Modifier.size(58.dp),
                                )
                            }
                            if (ui.grabando)
                                Text(
                                    "0:${ui.segundos.toString().padStart(2, '0')}",
                                    fontSize = 26.sp,
                                )
                            Text(
                                if (ui.grabando) "Presiona nuevamente para detener"
                                else "Presiona para grabar tu solicitud",
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                "Hasta 1 minuto",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Button(
                                onClick = onEscuchar,
                                enabled = !ui.guardando,
                                shape = CircleShape,
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = AzulGrabacion,
                                        contentColor = Color.White,
                                    ),
                                contentPadding = PaddingValues(24.dp),
                                modifier = Modifier.size(112.dp),
                            ) {
                                Icon(
                                    painterResource(R.drawable.adulto_escuchar),
                                    if (ui.reproduciendo) "Detener la grabación"
                                    else "Escuchar la grabación",
                                    Modifier.size(64.dp),
                                )
                            }
                            Text(
                                if (ui.reproduciendo) "Escuchando tu solicitud…"
                                else "Escúchala antes de enviarla.",
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center,
                            )
                            OutlinedButton(
                                onClick = onEscuchar,
                                enabled = !ui.guardando,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                            ) {
                                Text(
                                    if (ui.reproduciendo) "Detener audio"
                                    else "Reproducir audio · ${form.notaVoz.duracionMs / 1000} s",
                                    textAlign = TextAlign.Center,
                                )
                            }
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
                        modifier = Modifier.semantics { heading() },
                    )
                    Column(
                        Modifier.fillMaxWidth().selectableGroup(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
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
                    Row(
                        Modifier.fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .toggleable(
                                form.consentimiento,
                                enabled = !ui.guardando,
                                role = Role.Checkbox,
                                onValueChange = consentimiento,
                            )
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                            Checkbox(checked = form.consentimiento, onCheckedChange = null)
                        }
                        Text(
                            stringResource(
                                if (form.enCasa) R.string.adulto_casa_consentimiento
                                else R.string.adulto_consentimiento,
                            ),
                            Modifier.weight(1f).padding(top = 8.dp),
                        )
                    }
                    ErrorTexto(ui.errores.consentimiento)
                    ErrorTexto(ui.errores.referencia)
                    if (localizando)
                        Text(
                            "Obteniendo ubicación…",
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    else if (form.enCasa && form.consentimiento)
                        Text(
                            stringResource(R.string.adulto_casa_ubicacion_lista),
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    else if (!form.enCasa && form.latitud != null && form.longitud != null)
                        Text(stringResource(R.string.adulto_ubicacion_lista))
                    else if (form.consentimiento) {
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
                            val accion =
                                when {
                                    permisoUbicacionEnAjustes -> R.string.adulto_ajustes_permiso_ubicacion
                                    permisoUbicacionDenegado -> R.string.adulto_conceder_permiso_ubicacion
                                    else -> R.string.adulto_reintentar_ubicacion
                                }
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
                if (localizando) {
                    Text(
                        "Obteniendo ubicación. Espera un momento para enviar.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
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
                TextButton(
                    onClick = volver,
                    enabled = !ui.guardando,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                ) {
                    Text("Volver")
                }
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
        color = if (seleccionada) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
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
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RadioButton(selected = seleccionada, onClick = null, enabled = habilitada)
            Column(Modifier.weight(1f)) {
                Text(titulo, style = MaterialTheme.typography.titleMedium)
                if (detalle.isNotBlank()) Text(detalle, style = MaterialTheme.typography.bodyMedium)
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
