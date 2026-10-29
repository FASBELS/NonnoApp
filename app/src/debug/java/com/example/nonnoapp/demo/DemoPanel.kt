package com.example.nonnoapp.demo

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.nonnoapp.R
import com.example.nonnoapp.feature.adultomayor.data.toEntity
import com.example.nonnoapp.feature.adultomayor.domain.*
import com.example.nonnoapp.feature.adultomayor.presentation.AdultoMayorViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.platform.LocalContext
import android.content.Intent

@Composable
fun DemoPanel(deps: DemoDependencies, vm: AdultoMayorViewModel) {
    var abierto by remember { mutableStateOf(false) }
    var borrar by remember { mutableStateOf(false) }
    var ocupado by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    fun ejecutar(block: suspend () -> Unit) {
        if (ocupado) return
        ocupado = true
        scope.launch {
            try { withContext(Dispatchers.IO) { block() }; vm.mensaje(R.string.adulto_demo_listo) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { vm.mensaje(R.string.adulto_error_accion) }
            finally { ocupado = false }
        }
    }
    TextButton(onClick = { abierto = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text(stringResource(R.string.adulto_opciones_prueba)) }
    if (!deps.esSync) TextButton(onClick = { context.startActivity(Intent(context, AdultoMayorDemoActivity::class.java).putExtra("sync", true)) }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text(stringResource(R.string.adulto_demo_sync)) }
    else Text(stringResource(R.string.adulto_demo_sync_explicacion))
    if (abierto) AlertDialog(
        onDismissRequest = { if (!ocupado) abierto = false },
        title = { Text(stringResource(R.string.adulto_opciones_prueba)) },
        text = { Column {
            TextButton(enabled = !ocupado, onClick = { ejecutar { cargarSemillas(deps) } }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text(stringResource(R.string.adulto_demo_cargar)) }
            TextButton(enabled = !ocupado, onClick = { deps.repository.fallarProximoGuardado = true; abierto = false; vm.mensaje(R.string.adulto_demo_listo) }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text(stringResource(R.string.adulto_demo_error)) }
            if (!deps.esSync) TextButton(enabled = !ocupado, onClick = { borrar = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text(stringResource(R.string.adulto_demo_vaciar)) }
        } },
        confirmButton = { TextButton(enabled = !ocupado, onClick = { abierto = false }, modifier = Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.adulto_cerrar)) } },
    )
    if (borrar) AlertDialog(
        onDismissRequest = { borrar = false },
        title = { Text(stringResource(R.string.adulto_demo_confirmar_vaciar)) },
        text = { Text(stringResource(R.string.adulto_demo_confirmar_texto)) },
        confirmButton = { TextButton(onClick = {
            borrar = false
            ejecutar {
                deps.dao.borrarDemo()
                // Only this demo's private audio directory, never a shared directory.
                deps.directorio.listFiles()?.filter { it.isFile && it.extension == "m4a" }?.forEach { it.delete() }
            }
        }, modifier = Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.adulto_demo_borrar)) } },
        dismissButton = { TextButton(onClick = { borrar = false }, modifier = Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.adulto_cerrar)) } },
    )
}

@Composable
fun DemoAceptarButton(deps: DemoDependencies, vm: AdultoMayorViewModel, solicitud: Solicitud) {
    val scope = rememberCoroutineScope()
    var ocupado by remember { mutableStateOf(false) }
    if (deps.esSync && solicitud.serverId != null && solicitud.estadoServidor == EstadoSolicitud.PENDIENTE) {
        TextButton(enabled = !ocupado, onClick = {
            ocupado = true
            scope.launch {
                try {
                    deps.app.fakeRemote.cambiarEstado(com.example.nonnoapp.feature.adultomayor.data.sync.SesionAdulto(DemoDependencies.OWNER, "demo-only"), solicitud.serverId, EstadoSolicitud.ACEPTADA)
                    vm.refrescar()
                } finally { ocupado = false }
            }
        }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text(stringResource(R.string.adulto_demo_sync_aceptar)) }
    }
    if (solicitud.origen == OrigenSolicitud.DEMO && (solicitud.estadoServidor == null || solicitud.estadoServidor == EstadoSolicitud.PENDIENTE)) {
        TextButton(enabled = !ocupado, onClick = {
            ocupado = true
            scope.launch {
                try { deps.dao.aceptarDemo(solicitud.id); vm.mensaje(R.string.adulto_demo_listo) }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { vm.mensaje(R.string.adulto_error_accion) }
                finally { ocupado = false }
            }
        }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text(stringResource(R.string.adulto_demo_aceptar)) }
    }
}

private suspend fun cargarSemillas(deps: DemoDependencies) {
    val estados = listOf(null, EstadoSolicitud.PENDIENTE, EstadoSolicitud.ACEPTADA, EstadoSolicitud.FINALIZADA, EstadoSolicitud.CANCELADA)
    val descripciones = listOf("Ayuda para comprar frutas de prueba.", "Recoger un pedido de medicamentos de prueba.", "Acompañamiento para un paseo de prueba.", "Orientación para un trámite de prueba.", "Otro apoyo de prueba cancelado.")
    estados.forEachIndexed { index, estado ->
        deps.dao.insertar(Solicitud(
            "demo-${index + 1}", "demo-operacion-${index + 1}", DemoDependencies.OWNER,
            CategoriaAyuda.entries[index], descripciones[index], "Punto de encuentro de prueba A", true, null,
            estado, if (estado == null) EstadoSincronizacion.PENDIENTE_LOCAL else EstadoSincronizacion.SIMULADA,
            OrigenSolicitud.DEMO, 1_792_800_000_000L + index * 60_000L,
        ).toEntity())
    }
}
