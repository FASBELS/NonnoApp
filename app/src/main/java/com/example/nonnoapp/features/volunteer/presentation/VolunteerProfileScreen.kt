package com.example.nonnoapp.features.volunteer.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
                Modifier.fillMaxWidth().padding(start = 8.dp, end = 24.dp, top = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(onClick = onBack, enabled = !busy) { Text("← Volver") }
                Text("Mi perfil", style = MaterialTheme.typography.titleLarge)
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(color = colors.primaryContainer, shape = CircleShape, modifier = Modifier.size(64.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(displayName.trim().take(1).uppercase().ifEmpty { "V" }, fontSize = 28.sp, color = colors.primary)
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            displayName, style = MaterialTheme.typography.titleMedium,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                        Text("Voluntario", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    }
                }
                Surface(
                    shape = VolunteerControlShape,
                    border = BorderStroke(1.dp, colors.outlineVariant),
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                        Text("Datos personales", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = name, onValueChange = onNameChange,
                            label = { Text("Nombre") }, singleLine = true,
                            enabled = !busy, isError = !validName,
                            supportingText = if (!validName) ({ Text("Escribe un nombre de 1 a 120 caracteres.") }) else null,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Correo electrónico", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                            Text(email, style = MaterialTheme.typography.bodyLarge)
                        }
                        error?.let { Text(it, color = colors.error, style = MaterialTheme.typography.bodyMedium) }
                        Button(
                            onClick = onSave,
                            enabled = validName && !busy && name.trim() != displayName.trim(),
                            shape = VolunteerControlShape,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) { Text(if (busy) "Guardando…" else "Guardar cambios") }
                    }
                }
                OutlinedButton(
                    onClick = onTrustedContacts, enabled = !busy,
                    shape = VolunteerControlShape,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text("Voluntario / Contacto") }
                OutlinedButton(
                    onClick = onLogout, enabled = !busy,
                    shape = VolunteerControlShape, border = BorderStroke(1.dp, colors.outlineVariant),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.error),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text("Cerrar sesión") }
            }
        }
    }
}
