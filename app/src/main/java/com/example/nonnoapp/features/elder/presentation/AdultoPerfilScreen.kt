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
                OutlinedButton(
                    onClick = onVolver,
                    enabled = !ocupado,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = forma,
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                ) {
                    Text("←", modifier = Modifier.clearAndSetSemantics {})
                    Spacer(Modifier.width(8.dp))
                    Text("Volver")
                }
                Spacer(Modifier.height(24.dp))
                Text(
                    "Mi perfil",
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineLarge,
                )
                Spacer(Modifier.height(20.dp))
                Text("Puedes cambiar tu nombre, correo y la ubicación de tu hogar.")
                Spacer(Modifier.height(32.dp))
                OutlinedTextField(
                    value = nombre,
                    onValueChange = onNombre,
                    label = { Text("Nombre") },
                    enabled = !ocupado,
                    singleLine = true,
                    modifier = campo,
                )
                Spacer(Modifier.height(20.dp))
                OutlinedTextField(
                    value = correo,
                    onValueChange = onCorreo,
                    label = { Text("Correo electrónico") },
                    enabled = !ocupado,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = campo,
                )
                Spacer(Modifier.height(20.dp))
                OutlinedButton(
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
                    Text(
                        error,
                        Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.error,
                    )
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
                if (ocupado) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
                HorizontalDivider(Modifier.padding(top = 32.dp, bottom = 24.dp))
                OutlinedButton(
                    onClick = onCerrarSesion,
                    enabled = !ocupado,
                    modifier = boton,
                    shape = forma,
                    border = BorderStroke(1.dp, if (ocupado) MaterialTheme.colorScheme.outlineVariant else ApoyoColors.Destructivo),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color(0xFFFFF7F7),
                        contentColor = ApoyoColors.Destructivo,
                    ),
                ) {
                    Text("Cerrar sesión")
                }
            }
        }
    }
}
