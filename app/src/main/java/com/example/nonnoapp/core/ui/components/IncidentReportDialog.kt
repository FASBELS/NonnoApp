package com.example.nonnoapp.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

@Composable
fun IncidentReportDialog(
    requestId: String,
    sending: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSubmit: (reason: String, description: String) -> Unit
) {
    var reason by rememberSaveable(requestId) {
        mutableStateOf("OTHER")
    }
    var description by rememberSaveable(requestId) {
        mutableStateOf("")
    }
    var submitted by rememberSaveable(requestId) {
        mutableStateOf(false)
    }

    val descriptionInvalid = description.trim().isEmpty()

    AlertDialog(
        onDismissRequest = {
            if (!sending) onDismiss()
        },
        title = {
            Text("Reportar un problema")
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Describe un problema relacionado con esta solicitud. " +
                            "Este reporte no envía una alerta de emergencia."
                )

                Text(
                    text = "Motivo",
                    style = MaterialTheme.typography.titleSmall
                )

                val reasons = listOf(
                    "SAFETY" to "Problema de seguridad",
                    "MISCONDUCT" to "Conducta inapropiada",
                    "OTHER" to "Otro problema"
                )

                reasons.forEach { (value, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = reason == value,
                                enabled = !sending,
                                role = Role.RadioButton,
                                onClick = { reason = value }
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = reason == value,
                            onClick = null,
                            enabled = !sending
                        )
                        Text(label)
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = {
                        if (it.length <= 2000) description = it
                    },
                    label = {
                        Text("Describe lo ocurrido")
                    },
                    enabled = !sending,
                    minLines = 3,
                    maxLines = 6,
                    isError = submitted && descriptionInvalid,
                    supportingText = {
                        Text(
                            if (submitted && descriptionInvalid) {
                                "Escribe una descripción"
                            } else {
                                "${description.length}/2000 caracteres"
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                if (error != null) {
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (sending) {
                    CircularProgressIndicator()
                    Text("Enviando reporte…")
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !sending,
                onClick = {
                    submitted = true

                    if (!descriptionInvalid) {
                        onSubmit(reason, description.trim())
                    }
                }
            ) {
                Text("Enviar reporte")
            }
        },
        dismissButton = {
            TextButton(
                enabled = !sending,
                onClick = onDismiss
            ) {
                Text("Cancelar")
            }
        }
    )
}