package com.example.nonnoapp.app.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.nonnoapp.core.network.CommunityApi
import com.example.nonnoapp.core.network.CommunityApiException
import java.io.IOException
import kotlinx.coroutines.launch

@Composable
internal fun EmailCodeDialog(
    email: String,
    api: CommunityApi,
    demoDni: String? = null,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var code by remember(email) { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (demoDni == null) "Verifica tu correo" else "Verifica el correo del DNI") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(email)
                Text(if (sent) "Revisa tu bandeja de entrada y el correo no deseado. El código vence en 10 minutos."
                    else "Solicita un código o escribe el último que recibiste.")
                OutlinedButton(enabled = !sending, onClick = {
                    sending = true
                    error = null
                    scope.launch {
                        try {
                            api.sendEmailCode(email, demoDni)
                            code = ""
                            sent = true
                        } catch (e: IOException) {
                            error = when ((e as? CommunityApiException)?.status) {
                                403 -> "El correo no corresponde al DNI de prueba. Vuelve al formulario y corrígelo."
                                404 -> "El servicio de verificación no está disponible. Revisa la versión del servidor."
                                503 -> "No se pudo enviar el código. Revisa la configuración del correo con el administrador."
                                429 -> "Espera un minuto antes de pedir otro código."
                                400 -> "Revisa la dirección de correo."
                                else -> "No pudimos enviar el código. Inténtalo más tarde."
                            }
                        } finally {
                            sending = false
                        }
                    }
                }) { Text(if (sending) "Enviando…" else if (sent) "Reenviar código" else "Enviar código") }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.filter { c -> c in '0'..'9' }.take(6) },
                    label = { Text("Código de 6 dígitos") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        },
        confirmButton = {
            Button(enabled = code.length == 6 && !sending, onClick = { onConfirm(code) }) {
                Text("Verificar")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Volver") } },
    )
}
