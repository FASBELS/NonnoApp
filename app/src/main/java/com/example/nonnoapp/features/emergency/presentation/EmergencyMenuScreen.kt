package com.example.nonnoapp.features.emergency.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Short, labelled entry points; configuration actions never activate an alert. */
@Composable
internal fun EmergencyMenuScreen(
    state: EmergencyUiState,
    onBack: () -> Unit,
    onNavigate: (EmergencySection) -> Unit,
) {
    Column(
        Modifier.fillMaxSize().background(EmergencyBackground)
            .verticalScroll(rememberScrollState()),
    ) {
        EmergencyTopBar("Mensaje y domicilio", onBack)
        Surface(
            modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp),
            color = EmergencyWhite,
            shape = RoundedCornerShape(16.dp),
        ) {
            Column {
                EmergencyActionRow(
                    EmergencySymbol.MESSAGE,
                    "Mi mensaje de ayuda",
                    state.configuration?.mensaje?.takeIf { it.isNotBlank() }?.let { "Mensaje guardado" },
                ) { onNavigate(EmergencySection.MESSAGE) }
                HorizontalDivider(color = EmergencyOutline)
                EmergencyActionRow(
                    EmergencySymbol.HOME,
                    "Mi domicilio",
                    state.configuration?.referenciaDomicilio?.takeIf { it.isNotBlank() }?.let { "Domicilio guardado" },
                ) { onNavigate(EmergencySection.ADDRESS) }
            }
        }
    }
}
