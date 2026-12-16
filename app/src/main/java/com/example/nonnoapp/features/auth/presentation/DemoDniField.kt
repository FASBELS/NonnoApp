package com.example.nonnoapp.features.auth.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.nonnoapp.core.network.CommunityApiException
import com.example.nonnoapp.core.network.DemoIdentity
import java.io.IOException
import kotlinx.coroutines.launch

private val success = Color(0xFF107337)

@Composable
internal fun DemoDniField(
    lookup: suspend (String) -> DemoIdentity,
    onResult: (Pair<String, DemoIdentity>?, Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var dni by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var found by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val demoNumber = dni.matches(Regex("0000000[0-9]"))
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = dni,
            onValueChange = { value ->
                dni = value.filter { it in '0'..'9' }.take(8)
                error = null
            },
            readOnly = busy || found,
            isError = error != null,
            label = { Text("DNI") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f),
        )
        Button(enabled = !busy && dni.length == 8, onClick = {
            if (found) {
                found = false
                dni = ""
                onResult(null, false)
            } else if (!demoNumber) {
                error = "DNI no encontrado. Revisa el número."
            } else {
                busy = true
                error = null
                scope.launch {
                    try {
                        val result = lookup(dni)
                        onResult(dni to result, false)
                        if (result.approved) found = true else dni = ""
                    } catch (e: IOException) {
                        error = when {
                            e is CommunityApiException && e.status == 404 -> "DNI no encontrado. Revisa el número."
                            e is CommunityApiException -> e.message
                            else -> "No pudimos verificar el DNI. Revisa tu conexión."
                        }
                    } finally {
                        busy = false
                    }
                }
            }
        }) { Text(if (busy) "Buscando…" else if (found) "Cambiar" else "Verificar") }
    }
    Text(error ?: if (found) "✓ DNI encontrado" else "Ingresa los 8 dígitos del DNI.",
        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        color = if (error != null) MaterialTheme.colorScheme.error else if (found) success else LocalContentColor.current,
        style = MaterialTheme.typography.bodyMedium)
}

@Composable
internal fun DemoBackground(result: DemoIdentity, preview: Boolean) {
    OutlinedCard(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Antecedentes", style = MaterialTheme.typography.titleMedium)
            for ((label, flag) in listOf("Policiales" to result.policiales,
                "Penales" to result.penales, "Judiciales" to result.judiciales)) {
                HorizontalDivider()
                Row(Modifier.fillMaxWidth()) {
                    Text(label, Modifier.weight(1f))
                    Text(if (flag) "⚠ Con registro" else "✓ Sin registro",
                        color = if (flag) MaterialTheme.colorScheme.error else success)
                }
            }
            Text(when {
                !result.approved -> "Registro no aprobado"
                else -> "Puedes continuar el registro"
            }, fontWeight = FontWeight.Bold,
                color = if (result.approved) success else MaterialTheme.colorScheme.error)
        }
    }
}
