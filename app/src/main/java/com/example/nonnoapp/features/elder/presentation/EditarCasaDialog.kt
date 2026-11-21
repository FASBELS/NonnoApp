package com.example.nonnoapp.features.elder.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.nonnoapp.R
import com.example.nonnoapp.core.maps.MapPoint
import com.example.nonnoapp.features.elder.data.CasaGuardada
import com.example.nonnoapp.features.elder.domain.SolicitudValidator
import com.example.nonnoapp.features.volunteer.domain.PlaceSearchRepository
import com.example.nonnoapp.features.volunteer.domain.SearchArea
import com.example.nonnoapp.features.volunteer.presentation.LocationPickerDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun EditarCasaDialog(
    casa: CasaGuardada?,
    buscador: PlaceSearchRepository,
    onCerrar: () -> Unit,
    onGuardar: suspend (CasaGuardada) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var latitud by rememberSaveable { mutableStateOf(casa?.punto?.latitude) }
    var longitud by rememberSaveable { mutableStateOf(casa?.punto?.longitude) }
    var referencia by rememberSaveable { mutableStateOf(casa?.referencia.orEmpty()) }
    var mostrarMapa by rememberSaveable { mutableStateOf(false) }
    var guardando by remember { mutableStateOf(false) }
    var fallo by remember { mutableStateOf(false) }
    val punto = latitud?.let { lat -> longitud?.let { lon -> MapPoint(lat, lon) } }
    val errorReferencia = SolicitudValidator.validarReferenciaOpcional(referencia)

    if (mostrarMapa) {
        LocationPickerDialog(
            initialPoint = punto?.let { SearchArea(it.latitude, it.longitude) }
                ?: SearchArea(-12.0464, -77.0428),
            onDismiss = { mostrarMapa = false },
            onConfirm = {
                latitud = it.latitude
                longitud = it.longitude
                mostrarMapa = false
            },
            placeSearchRepository = buscador,
            title = stringResource(R.string.adulto_casa_elegir_ubicacion),
            instructions = stringResource(R.string.adulto_casa_mapa_ayuda),
            confirmLabel = stringResource(R.string.adulto_casa_usar_punto),
            requirePointSelection = punto == null,
            homeLayout = true,
            backdrop = { AdultoMayorBackdrop(showIllustrations = false) },
            cancelButton = { onClick ->
                Button(
                    onClick = onClick,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = coloresCancelar(),
                ) {
                    Text(
                        stringResource(R.string.adulto_casa_cancelar),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            },
        )
    } else {
        Dialog(
            onDismissRequest = { if (!guardando) onCerrar() },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        stringResource(R.string.adulto_mi_casa),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        stringResource(R.string.adulto_casa_ayuda),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedButton(
                        onClick = { mostrarMapa = true },
                        enabled = !guardando,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                    ) {
                        Text(
                            stringResource(
                                if (punto == null) R.string.adulto_casa_elegir_mapa
                                else R.string.adulto_casa_cambiar_punto,
                            ),
                        )
                    }
                    if (punto != null) {
                        Text(
                            stringResource(R.string.adulto_casa_punto_elegido),
                            color = ApoyoColors.Confirmar,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    OutlinedTextField(
                        value = referencia,
                        onValueChange = {
                            referencia = it.take(SolicitudValidator.MAX_REFERENCIA)
                            fallo = false
                        },
                        label = { Text(stringResource(R.string.adulto_casa_referencia)) },
                        singleLine = true,
                        enabled = !guardando,
                        isError = errorReferencia != null,
                        supportingText = if (errorReferencia != null) {
                            { ErrorTexto(errorReferencia) }
                        } else null,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (fallo) {
                        Text(
                            stringResource(R.string.adulto_casa_error),
                            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                    Button(
                        onClick = onCerrar,
                        enabled = !guardando,
                        shape = RoundedCornerShape(16.dp),
                        colors = coloresCancelar(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    ) { Text(stringResource(R.string.adulto_casa_cancelar)) }
                    Button(
                        enabled = punto != null && errorReferencia == null && !guardando,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        onClick = {
                            if (punto != null && !guardando) {
                                guardando = true
                                fallo = false
                                scope.launch {
                                    try {
                                        onGuardar(CasaGuardada(punto, referencia.trim()))
                                        onCerrar()
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (_: Exception) {
                                        fallo = true
                                    } finally {
                                        guardando = false
                                    }
                                }
                            }
                        },
                    ) { Text(stringResource(R.string.adulto_casa_guardar)) }
                }
            }
        }
    }
}
