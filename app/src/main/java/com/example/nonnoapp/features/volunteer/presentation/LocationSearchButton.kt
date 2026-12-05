package com.example.nonnoapp.features.volunteer.presentation

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.nonnoapp.features.volunteer.domain.SearchArea
import com.example.nonnoapp.features.volunteer.location.currentVolunteerLocation
import com.example.nonnoapp.features.volunteer.location.hasVolunteerLocationPermission
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun LocationSearchButton(
    enabled: Boolean,
    compact: Boolean = false,
    pickerLayout: Boolean = false,
    onRequest: () -> Unit = {},
    onLocation: (SearchArea) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var locating by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var needsSettings by remember { mutableStateOf(false) }
    fun locate() {
        if (locating) return
        scope.launch {
            locating = true
            needsSettings = false
            message = "Buscando tu ubicación…"
            try {
                val location = currentVolunteerLocation(context)
                if (location == null) {
                    needsSettings = true
                    message =
                        "No se pudo obtener tu ubicación. Actívala en el teléfono o elige una zona en el mapa."
                } else {
                    onLocation(SearchArea(location.latitude, location.longitude))
                    message =
                        if (location.accuracy > 1000) "Se está usando una ubicación aproximada."
                        else if (pickerLayout) null else "Ubicación actualizada."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                message = "No se pudo obtener la ubicación. Puedes usar el mapa o la lista."
            } finally {
                locating = false
            }
        }
    }
    val permissions =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            granted ->
            if (granted.values.any { it }) locate()
            else {
                needsSettings = true
                message =
                    "Ubicación no autorizada. Puedes elegir el lugar con el pin del mapa. Si el permiso está bloqueado, actívalo en Ajustes > Aplicaciones > NONNO."
            }
        }
    val requestLocation: () -> Unit = {
        onRequest()
        if (hasVolunteerLocationPermission(context)) locate()
        else
            permissions.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
    }
    val label = if (locating) "Buscando ubicación…" else "Usar mi ubicación"
    if (compact) {
        TextButton(onClick = requestLocation, enabled = enabled && !locating) { Text(label) }
    } else {
        OutlinedButton(
            onClick = requestLocation,
            enabled = enabled && !locating,
            modifier = Modifier.fillMaxWidth().then(
                Modifier.heightIn(min = if (pickerLayout) 56.dp else 48.dp),
            ),
            shape = VolunteerControlShape,
            border = if (pickerLayout) ButtonDefaults.outlinedButtonBorder(enabled && !locating)
                else volunteerOutline(enabled && !locating),
        ) {
            if (pickerLayout) Text(label, style = MaterialTheme.typography.labelLarge)
            else Text(label)
        }
    }
    message?.let {
        com.example.nonnoapp.core.ui.components.SystemNotice(it)
        if (!pickerLayout || needsSettings) {
            TextButton(
                onClick = { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) },
            ) {
                Text("Abrir ajustes de ubicación")
            }
        }
    }
}
