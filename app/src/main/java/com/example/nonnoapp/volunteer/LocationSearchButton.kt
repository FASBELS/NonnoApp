package com.example.nonnoapp.volunteer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun LocationSearchButton(enabled: Boolean, compact: Boolean = false, onLocation: (SearchArea) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var locating by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    fun locate() {
        if (locating) return
        scope.launch {
            locating = true
            message = "Buscando tu ubicación…"
            try {
                val location = currentVolunteerLocation(context)
                if (location == null) message = "No se pudo obtener tu ubicación. Actívala en el teléfono o elige una zona en el mapa."
                else {
                    onLocation(SearchArea(location.latitude, location.longitude))
                    message = if (location.accuracy > 1000) "Se está usando una ubicación aproximada." else "Ubicación actualizada."
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { message = "No se pudo obtener la ubicación. Puedes usar el mapa o la lista." }
            finally { locating = false }
        }
    }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) locate()
        else message = "Ubicación no autorizada. Puedes elegir el lugar con el pin del mapa. Si el permiso está bloqueado, actívalo en Ajustes > Aplicaciones > NONNO."
    }
    val requestLocation: () -> Unit = {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) locate()
        else permissions.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }
    val label = if (locating) "Buscando ubicación…" else "Usar mi ubicación"
    if (compact) {
        TextButton(onClick = requestLocation, enabled = enabled && !locating) { Text(label) }
    } else {
        OutlinedButton(onClick = requestLocation, enabled = enabled && !locating,
            modifier = Modifier.fillMaxWidth(), shape = VolunteerControlShape) { Text(label) }
    }
    message?.let {
        Text(it)
        TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }) { Text("Abrir ajustes de ubicación") }
    }
}
