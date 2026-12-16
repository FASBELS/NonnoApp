package com.example.nonnoapp.features.emergency.presentation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Top of the single "Preparar mi ayuda" screen: progress and trusted people. */
@Composable
internal fun EmergencySetupHeader(
    state: EmergencyUiState,
    onNavigate: (EmergencySection) -> Unit,
) {
    val steps = state.preparationSteps()
    val completed = steps.count { it.complete }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            if (completed == steps.size) "✓ Tu ayuda está lista" else "$completed de ${steps.size} listos",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        LinearProgressIndicator(
            progress = { completed / steps.size.toFloat() },
            modifier = Modifier.fillMaxWidth().height(8.dp),
        )
    }
    val peopleReady = steps[0].complete
    val pending = state.trusted.pending.orEmpty().size
    Surface(color = EmergencyWhite, shape = RoundedCornerShape(16.dp)) {
        EmergencyActionRow(
            if (peopleReady) EmergencySymbol.CHECK else EmergencySymbol.CONTACT,
            "1 · Personas de confianza",
            when {
                pending > 0 -> "$pending por confirmar"
                peopleReady -> "Ver o añadir"
                else -> "Elige a quién avisar"
            },
        ) { onNavigate(EmergencySection.CONTACTS) }
    }
}

/** Bottom of the single "Preparar mi ayuda" screen: automatic dry-run check and help. */
@Composable
internal fun EmergencySetupFooter(
    state: EmergencyUiState,
    onNavigate: (EmergencySection) -> Unit,
    onCheck: () -> Unit,
    checking: Boolean,
    checkMessage: String?,
) {
    // Re-check on its own whenever the saved setup, the SIM state or the trusted people change.
    LaunchedEffect(state.configuration, state.lineState, state.trusted) { onCheck() }
    val ready = state.preparationSteps().all { it.complete }
    Surface(
        color = if (ready) EmergencyGreenLight else EmergencyAmberLight,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(
            if (checking && checkMessage == null) "Comprobando…" else checkMessage ?: "Comprobando…",
            style = MaterialTheme.typography.titleMedium,
            color = if (ready) EmergencyGreen else EmergencyAmber,
            modifier = Modifier.padding(16.dp),
        )
    }
    TextButton(
        onClick = { onNavigate(EmergencySection.HELP) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
    ) {
        Text("¿Necesitas ayuda?")
    }
}
