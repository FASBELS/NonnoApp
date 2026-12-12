package com.example.nonnoapp.features.elder.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.nonnoapp.R

@Composable
internal fun AdultoPerfilScreen(
    nombre: String,
    correo: String,
    correoRequerido: Boolean,
    ocupado: Boolean,
    error: String?,
    casaLista: Boolean,
    onNombre: (String) -> Unit,
    onCorreo: (String) -> Unit,
    onVolver: () -> Unit,
    onCasa: () -> Unit,
    onGuardar: () -> Unit,
    onCerrarSesion: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { if (!ocupado) onVolver() }
    val forma = RoundedCornerShape(16.dp)
    val boton = Modifier.fillMaxWidth().heightIn(min = 56.dp)
    val campo = Modifier.fillMaxWidth().heightIn(min = 64.dp)

    Scaffold(modifier = modifier, containerColor = Color.White) { insets ->
        Box(
            Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets),
            contentAlignment = Alignment.TopCenter,
        ) {
            AdultoMayorBackdrop(Modifier.matchParentSize())
            Column(
                Modifier.widthIn(max = 600.dp).fillMaxSize().imePadding()
                    .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 24.dp),
            ) {
                androidx.compose.foundation.layout.Row(
                    Modifier.padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        "Mi perfil",
                        Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.headlineLarge,
                    )
                    com.example.nonnoapp.core.ui.components.BackButton(onVolver, enabled = !ocupado, alignEnd = false)
                }
                Spacer(Modifier.height(20.dp))
                com.example.nonnoapp.core.ui.components.AccountPhotoEditor(controlShape = forma, controlMinHeight = 56.dp)
                Text("Puedes cambiar tu nombre, correo y la ubicación de tu hogar.")
                Spacer(Modifier.height(32.dp))
                OutlinedTextField(
                    value = nombre,
                    onValueChange = onNombre,
                    label = { Text("Nombre") },
                    enabled = !ocupado,
                    singleLine = false, maxLines = 3,
                    modifier = campo,
                )
                Spacer(Modifier.height(20.dp))
                OutlinedTextField(
                    value = correo,
                    onValueChange = onCorreo,
                    label = { Text("Correo electrónico") },
                    enabled = !ocupado,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = false, maxLines = 3,
                    modifier = campo,
                )
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = onCasa,
                    enabled = casaLista && !ocupado,
                    modifier = boton,
                    shape = forma,
                    border = BorderStroke(1.dp, if (casaLista && !ocupado) ApoyoColors.Principal else MaterialTheme.colorScheme.outlineVariant),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                ) {
                    Text(stringResource(R.string.adulto_casa_configurar))
                }
                if (error != null) {
                    com.example.nonnoapp.core.ui.components.SystemNotice(error)
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onGuardar,
                    enabled = !ocupado && nombre.isNotBlank() && (!correoRequerido || correo.isNotBlank()),
                    modifier = boton,
                    shape = forma,
                ) {
                    Text("Guardar")
                }
                if (ocupado) androidx.compose.foundation.layout.Spacer(Modifier.size(0.dp))
                HorizontalDivider(Modifier.padding(top = 32.dp, bottom = 24.dp))
                Button(
                    onClick = onCerrarSesion,
                    enabled = !ocupado,
                    modifier = boton,
                    shape = forma,
                    colors = com.example.nonnoapp.core.ui.components.nonnoDestructiveButtonColors(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(painterResource(R.drawable.ic_logout), contentDescription = null)
                        Text("Cerrar sesión")
                    }
                }
            }
        }
    }
}
