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
import com.example.nonnoapp.emergency.domain.OrigenAlerta
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.CircularProgressIndicator
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel

/**
 * Top-level composable for the emergency module. Manages internal navigation
 * between home, contacts, config, and history screens via [EmergencySection].
 *
 * Receives the [EmergencyContainer] and owns the [EmergencyViewModel] lifecycle.
 * The container is expected to come from [EmergencyContainer.from] in production
 * or [EmergencyContainer.fake] for previews.
 */
@Composable
fun EmergencyScreen(container: EmergencyContainer, modifier: Modifier = Modifier, activationRequest: String? = null) {
    val viewModel: EmergencyViewModel = viewModel(key = "emergency-${System.identityHashCode(container)}", factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = EmergencyViewModel(container) as T
    })
    val state by viewModel.uiState.collectAsState()
    var section by rememberSaveable { mutableStateOf(EmergencySection.HOME) }
    val snackbarHostState = remember { SnackbarHostState() }
    var handledWidgetRequest by rememberSaveable { mutableStateOf<String?>(null) }
    val resolution by viewModel.resolution.collectAsState()
    val smsPermissionRequired by viewModel.smsPermissionRequired.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val simPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.refreshLines() }

    BackHandler(enabled = section != EmergencySection.HOME) { section = EmergencySection.HOME }
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshLines() }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(resolution) {
        resolution?.let { section = it; viewModel.consumeResolution() }
    }
    LaunchedEffect(activationRequest) {
        if (activationRequest != null && handledWidgetRequest != activationRequest) {
            handledWidgetRequest = activationRequest
            viewModel.activateAlert(OrigenAlerta.WIDGET)
        }
    }

    // Show feedback as snackbar
    LaunchedEffect(state.feedback) {
        state.feedback?.let {
            snackbarHostState.showSnackbar(it, duration = SnackbarDuration.Short)
            viewModel.clearFeedback()
        }
    }

    EmergencyAppearance {
        Box(modifier = modifier.fillMaxSize()) {
            if (!state.isLoaded) CircularProgressIndicator(Modifier.align(Alignment.Center)) else when (section) {
                EmergencySection.HOME -> EmergencyHomeScreen(
                    state = state,
                    onActivate = { viewModel.activateAlert() },
                    onRetry = { viewModel.retryFailed(it) },
                    onDialPrimary = { viewModel.dialPrimaryContact() },
                    onNavigate = { section = it },
                    onDialOfficial = { viewModel.dialOfficial(it) },
                    requestSmsPermission = smsPermissionRequired,
                    onPermissionPromptShown = { viewModel.consumePermissionRequest() },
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
                    onRequestSimPermission = { simPermission.launch(android.Manifest.permission.READ_PHONE_STATE) },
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
