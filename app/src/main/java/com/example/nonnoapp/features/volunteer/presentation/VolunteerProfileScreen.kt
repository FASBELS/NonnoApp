package com.example.nonnoapp.features.volunteer.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.painterResource
import com.example.nonnoapp.R

@Composable
internal fun VolunteerProfileScreen(
    displayName: String,
    name: String,
    email: String,
    busy: Boolean,
    error: String?,
    onTrustedContacts: () -> Unit,
    onNameChange: (String) -> Unit,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val validName = name.trim().length in 1..120
    BackHandler { if (!busy) onBack() }
    Surface(modifier.fillMaxSize(), color = colors.surface) {
        Column {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 80.dp).padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                VolunteerBack(onBack, enabled = !busy)
                Text("Mi perfil", style = MaterialTheme.typography.titleLarge)
            }
            if (busy) androidx.compose.foundation.layout.Spacer(Modifier.size(0.dp))
            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            displayName, style = MaterialTheme.typography.titleMedium,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                        Text("Voluntario", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
                com.example.nonnoapp.core.ui.components.AccountPhotoEditor(controlShape = VolunteerControlShape, controlMinHeight = 48.dp)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, colors.outlineVariant),
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                        Text("Datos personales", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = name, onValueChange = onNameChange,
                            label = { Text("Nombre") }, singleLine = false, maxLines = 3,
                            enabled = !busy, isError = !validName,
                            supportingText = if (!validName) ({ Text("Escribe un nombre de 1 a 120 caracteres.") }) else null,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                            shape = VolunteerFieldShape, colors = volunteerFieldColors(),
                            textStyle = MaterialTheme.typography.bodyLarge,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Correo electrónico", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                            Text(email, style = MaterialTheme.typography.bodyMedium)
                        }
                        error?.let { com.example.nonnoapp.core.ui.components.SystemNotice(it) }
                        Button(
                            onClick = onSave,
                            enabled = validName && !busy && name.trim() != displayName.trim(),
                            colors = volunteerButtonColors(),
                            shape = VolunteerControlShape,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) { Text(if (busy) "Guardando…" else "Guardar cambios") }
                    }
                }
                OutlinedButton(
                    onClick = onTrustedContacts, enabled = !busy,
                    shape = VolunteerControlShape, border = volunteerOutline(!busy),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text("Voluntario / Contacto") }
                Button(
                    onClick = onLogout, enabled = !busy,
                    shape = VolunteerControlShape,
                    colors = com.example.nonnoapp.core.ui.components.nonnoDestructiveButtonColors(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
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
