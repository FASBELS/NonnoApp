package com.example.nonnoapp.emergency.ui

import androidx.compose.animation.*
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import com.example.nonnoapp.emergency.EmergencyContainer

/**
 * Top-level composable for the emergency module. Manages internal navigation
 * between home, contacts, config, and history screens via [EmergencySection].
 *
 * Receives the [EmergencyContainer] and owns the [EmergencyViewModel] lifecycle.
 * The container is expected to come from [EmergencyContainer.from] in production
 * or [EmergencyContainer.fake] for previews.
 */
@Composable
fun EmergencyScreen(container: EmergencyContainer, modifier: Modifier = Modifier) {
    val viewModel = remember(container) { EmergencyViewModel(container) }
    val state by viewModel.uiState.collectAsState()
    var section by rememberSaveable { mutableStateOf(EmergencySection.HOME) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Show feedback as snackbar
    LaunchedEffect(state.feedback) {
        state.feedback?.let {
            snackbarHostState.showSnackbar(it, duration = SnackbarDuration.Short)
            viewModel.clearFeedback()
        }
    }

    EmergencyAppearance {
        Box(modifier = modifier.fillMaxSize()) {
            when (section) {
                EmergencySection.HOME -> EmergencyHomeScreen(
                    state = state,
                    onActivate = { viewModel.activateAlert() },
                    onRetry = { viewModel.retryFailed(it) },
                    onDialPrimary = { viewModel.dialPrimaryContact() },
                    onNavigate = { section = it },
                )

                EmergencySection.CONTACTS, EmergencySection.ADD_CONTACT -> EmergencyContactsScreen(
                    contacts = state.contacts,
                    groups = state.groups,
                    primaryContact = state.primaryContact,
                    onSaveContact = { nombre, telefono, sel, id -> viewModel.saveContact(nombre, telefono, sel, id) },
                    onDeleteContact = { viewModel.deleteContact(it) },
                    onSetPrimaryContact = { viewModel.setPrimaryContact(it) },
                    onSaveGroup = { nombre, memberIds, sel, id -> viewModel.saveGroup(nombre, memberIds, sel, id) },
                    onDeleteGroup = { viewModel.deleteGroup(it) },
                    onBack = { section = EmergencySection.HOME },
                )

                EmergencySection.CONFIG -> EmergencyConfigScreen(
                    currentConfig = state.configuration,
                    lineState = state.lineState,
                    onSave = { msg, dom, sub -> viewModel.saveConfiguration(msg, dom, sub) },
                    onBack = { section = EmergencySection.HOME },
                )

                EmergencySection.HISTORY -> EmergencyHistoryScreen(
                    history = state.history,
                    onRetry = { viewModel.retryFailed(it) },
                    onBack = { section = EmergencySection.HOME },
                )

                EmergencySection.ALERT_DETAIL -> {
                    // For now redirects to home; detailed alert view can be added later.
                    section = EmergencySection.HOME
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp),
            )
        }
    }
}
