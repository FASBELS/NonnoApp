package com.example.nonnoapp.features.auth.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import com.example.nonnoapp.core.ui.components.NonnoCancelButton
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.painterResource
import com.example.nonnoapp.R
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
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

// Interacción visual local. La autorización del registro sigue a cargo del servidor.
@Composable
private fun FingerprintDialog(dni: String, name: String, onDismiss: () -> Unit, onComplete: () -> Unit) {
    var done by remember(dni) { mutableStateOf(false) }
    LaunchedEffect(done) {
        if (done) {
            kotlinx.coroutines.delay(900)
            onComplete()
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.padding(20.dp).widthIn(max = 480.dp).fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Confirma tus datos", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(name, style = MaterialTheme.typography.titleMedium)
                Text("DNI  $dni", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                FingerprintButton(dni, done) { done = true }
                NonnoCancelButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text("Cancelar")
                }
            }
        }
    }
}

@Composable
private fun FingerprintButton(dni: String, done: Boolean, onComplete: () -> Unit) {
    var running by remember(dni) { mutableStateOf(false) }
    val progress = remember(dni) { androidx.compose.animation.core.Animatable(0f) }
    val holdMillis = 1200
    LaunchedEffect(running) {
        progress.snapTo(0f)
        if (running) {
            progress.animateTo(1f, androidx.compose.animation.core.tween(
                holdMillis, easing = androidx.compose.animation.core.LinearEasing
            ))
        }
    }
    val tint = if (done) Color.White else MaterialTheme.colorScheme.onPrimary
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = if (done) success else MaterialTheme.colorScheme.primary),
        modifier = Modifier.fillMaxWidth()
            .semantics(mergeDescendants = true) {
                role = Role.Button
                if (!done) onClick(label = "Confirmar mis datos") {
                    onComplete()
                    true
                }
            }
            .pointerInput(dni, done) {
                if (!done) detectTapGestures(onPress = {
                    running = true
                    try {
                        if (withTimeoutOrNull(holdMillis.toLong()) { tryAwaitRelease() } == null) {
                            onComplete()
                        }
                    } finally {
                        running = false
                    }
                })
            },
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(90.dp), contentAlignment = Alignment.Center) {
                if (done) Text("\u2713", color = tint, fontSize = 54.sp)
                else Icon(painterResource(R.drawable.ic_fingerprint),
                    contentDescription = null, modifier = Modifier.size(80.dp), tint = tint)
                if (running) Canvas(Modifier.fillMaxSize()) {
                    drawArc(tint, -90f, 360f * progress.value, false,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                    val y = size.height * progress.value
                    drawLine(tint.copy(alpha = 0.3f), Offset(0f, y), Offset(size.width, y), 10.dp.toPx(), StrokeCap.Round)
                    drawLine(tint, Offset(0f, y), Offset(size.width, y), 3.dp.toPx(), StrokeCap.Round)
                }
            }
            Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                Text(when {
                    done -> "Datos confirmados"
                    running -> "Sigue presionando…"
                    else -> "Mantén pulsada la huella"
                }, style = MaterialTheme.typography.titleMedium, color = tint)
            }
        }
    }
}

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
    var pending by remember { mutableStateOf<DemoIdentity?>(null) }
    pending?.let { identity ->
        FingerprintDialog(dni, identity.nombre, onDismiss = { pending = null }) {
            pending = null
            found = true
            onResult(dni to identity, false)
        }
    }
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
            readOnly = busy || found || pending != null,
            isError = error != null,
            label = { Text("DNI") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f),
        )
        Button(enabled = !busy && pending == null && dni.length == 8, onClick = {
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
                        if (result.approved) {
                            pending = result
                        } else {
                            onResult(dni to result, false)
                            dni = ""
                        }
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
