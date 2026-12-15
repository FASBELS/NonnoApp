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

// Permite enseñar los estados antes del despliegue. Nunca habilita el alta.
private fun previewIdentity(dni: String) = when (dni) {
    "00000001" -> DemoIdentity("Carlos Ramírez Torres", false, false, false)
    "00000002" -> DemoIdentity("Lucía Mendoza Flores", false, false, false)
    "00000003" -> DemoIdentity("Andrés Vega Ruiz", false, true, false)
    "00000004" -> DemoIdentity("Mariana López Díaz", true, false, false)
    "00000005" -> DemoIdentity("Diego Ramos Pérez", false, true, true)
    else -> null
}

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
    Text("Simulación con datos ficticios · Usa del 00000001 al 00000005.",
        Modifier.fillMaxWidth().padding(vertical = 12.dp), style = MaterialTheme.typography.bodyMedium)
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
                error = "Usa solo un DNI ficticio de la demostración."
            } else {
                busy = true
                error = null
                scope.launch {
                    try {
                        val result = lookup(dni)
                        found = true
                        onResult(dni to result, false)
                    } catch (e: IOException) {
                        val local = previewIdentity(dni)
                        if (e is CommunityApiException && e.status != 404) {
                            error = e.message
                        } else if (local == null) {
                            error = "DNI no encontrado. Revisa el número."
                        } else {
                            found = true
                            onResult(dni to local, true)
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
            Text("Antecedentes simulados", style = MaterialTheme.typography.titleMedium)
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
                preview -> "Sin antecedentes en la simulación"
                else -> "Puedes continuar el registro"
            }, fontWeight = FontWeight.Bold,
                color = if (result.approved) success else MaterialTheme.colorScheme.error)
            if (preview) Text("Vista previa local. Para crear la cuenta, conecta con el servidor actualizado y vuelve a verificar.",
                style = MaterialTheme.typography.bodyMedium)
        }
    }
}
