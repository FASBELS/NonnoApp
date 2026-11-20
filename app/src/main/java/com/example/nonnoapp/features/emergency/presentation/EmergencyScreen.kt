package com.example.nonnoapp.features.emergency.presentation

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.nonnoapp.features.emergency.EmergencyContainer
import com.example.nonnoapp.features.emergency.domain.OrigenAlerta

@Composable
fun EmergencyScreen(
    container: EmergencyContainer,
    modifier: Modifier = Modifier,
    activationRequest: String? = null,
    onExit: (() -> Unit)? = null,
) {
    val viewModel: EmergencyViewModel =
        viewModel(
            key = "emergency-${System.identityHashCode(container)}",
            factory =
                object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                        EmergencyViewModel(container) as T
                },
        )
    val state by viewModel.uiState.collectAsState()
    val contactSaveState by viewModel.contactEdit.collectAsState()
    val groupSaveState by viewModel.groupEdit.collectAsState()
    val configurationSaveState by viewModel.configurationEdit.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val checkMessage by viewModel.configurationCheck.collectAsState()
    val checking by viewModel.checking.collectAsState()
    var section by rememberSaveable { mutableStateOf(EmergencySection.HOME) }
    var backStack by rememberSaveable { mutableStateOf(emptyList<String>()) }
    fun navigate(target: EmergencySection) {
        if (section == target) return
        if (target in setOf(EmergencySection.CONFIG, EmergencySection.MESSAGE, EmergencySection.ADDRESS, EmergencySection.PHONE)) {
            viewModel.resetConfigurationEdit()
        }
        backStack = backStack + section.name
        section = target
    }
    fun goBack() {
        section = backStack.lastOrNull()?.let(EmergencySection::valueOf) ?: EmergencySection.HOME
        backStack = backStack.dropLast(1)
    }
    val snackbarHostState = remember { SnackbarHostState() }
    var handledWidgetRequest by rememberSaveable { mutableStateOf<String?>(null) }
    val resolution by viewModel.resolution.collectAsState()
    val smsPermissionRequired by viewModel.smsPermissionRequired.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val simPermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            viewModel.refreshLines()
        }

    val context = LocalContext.current
    var setupPermissionDenied by rememberSaveable { mutableStateOf(false) }
    val setupSmsPermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            viewModel.refreshLines()
            setupPermissionDenied = !it
        }
    BackHandler(enabled = section != EmergencySection.HOME) {
        goBack()
    }
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshLines()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(resolution) {
        resolution?.let {
            navigate(it)
            viewModel.consumeResolution()
        }
    }
    LaunchedEffect(activationRequest) {
        if (activationRequest != null && handledWidgetRequest != activationRequest) {
            handledWidgetRequest = activationRequest
            section = EmergencySection.HOME
            backStack = emptyList()
            viewModel.activateAlert(OrigenAlerta.WIDGET)
        }
    }

    LaunchedEffect(state.feedback, errorMessage) {
        state.feedback
            ?.takeIf { errorMessage == null }
            ?.let {
                snackbarHostState.showSnackbar(it, duration = SnackbarDuration.Short)
                viewModel.clearFeedback()
            }
    }

    EmergencyAppearance {
        if (setupPermissionDenied) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { setupPermissionDenied = false },
                title = { androidx.compose.material3.Text("Falta permitir los mensajes") },
                text = {
                    androidx.compose.material3.Text(
                        "Puedes activarlos en los ajustes de NONNO: entra a Permisos y luego a SMS. No se enviará ningún mensaje al hacerlo.",
                    )
                },
                confirmButton = {
                    androidx.compose.material3.Button(
                        onClick = {
                            setupPermissionDenied = false
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null),
                                ),
                            )
                        },
                    ) {
                        androidx.compose.material3.Text("Abrir ajustes")
                    }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(
                        onClick = { setupPermissionDenied = false },
                    ) {
                        androidx.compose.material3.Text("Ahora no")
                    }
                },
            )
        }
        Box(modifier = modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                errorMessage?.let { message ->
                    androidx.compose.material3.Surface(color = EmergencyRedSurface) {
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                        ) {
                            EmergencyFormError(message)
                            androidx.compose.material3.TextButton(
                                onClick = viewModel::dismissError,
                            ) {
                                androidx.compose.material3.Text("Entendido")
                            }
                        }
                    }
                }
                Box(Modifier.weight(1f)) {
                    if (!state.isLoaded) CircularProgressIndicator(Modifier.align(Alignment.Center))
                    else
                        when (section) {
                            EmergencySection.HOME ->
                                EmergencyHomeScreen(
                                    state = state,
                                    onActivate = { viewModel.activateAlert() },
                                    onRetry = { viewModel.retryFailed(it) },
                                    onDialPrimary = { viewModel.dialPrimaryContact() },
                                    onNavigate = ::navigate,
                                    onDialOfficial = { viewModel.dialOfficial(it) },
                                    requestSmsPermission = smsPermissionRequired,
                                    onPermissionPromptShown = {
                                        viewModel.consumePermissionRequest()
                                    },
                                    onExit = onExit,
                                    onRefreshLines = viewModel::refreshLines,
                                )

                            EmergencySection.PREPARATION ->
                                EmergencySetupScreen(
                                    state = state,
                                    onBack = ::goBack,
                                    onNavigate = ::navigate,
                                    onRequestSms = {
                                        setupSmsPermission.launch(Manifest.permission.SEND_SMS)
                                    },
                                    onCheck = viewModel::checkConfiguration,
                                    checking = checking,
                                    checkMessage = checkMessage,
                                )

                            EmergencySection.PEOPLE_MENU, EmergencySection.CONFIG_MENU ->
                                EmergencyMenuScreen(
                                    peopleMenu = section == EmergencySection.PEOPLE_MENU,
                                    state = state, onBack = ::goBack, onNavigate = ::navigate,
                                )

                            EmergencySection.CONTACTS, EmergencySection.GROUPS,
                            EmergencySection.ADD_CONTACT ->
                                key(section) {
                                    EmergencyContactsScreen(
                                        guided = true,
                                        initialTab = if (section == EmergencySection.GROUPS) 1 else 0,
                                        contacts = state.contacts,
                                        groups = state.groups,
                                        primaryContact = state.primaryContact,
                                        onSaveContact = { nombre, telefono, sel, id ->
                                            viewModel.saveContact(nombre, telefono, sel, id)
                                        },
                                        contactSaveState = contactSaveState,
                                        groupSaveState = groupSaveState,
                                        onResetContactSave = viewModel::resetContactEdit,
                                        onResetGroupSave = viewModel::resetGroupEdit,
                                        onDeleteContact = { viewModel.deleteContact(it) },
                                        onSetPrimaryContact = { viewModel.setPrimaryContact(it) },
                                        onSaveGroup = { nombre, memberIds, sel, id ->
                                            viewModel.saveGroup(nombre, memberIds, sel, id)
                                        },
                                        onDeleteGroup = { viewModel.deleteGroup(it) },
                                        onBack = ::goBack,
                                    )
                                }

                            EmergencySection.CONFIG, EmergencySection.MESSAGE,
                            EmergencySection.ADDRESS, EmergencySection.PHONE ->
                                key(section) {
                                    EmergencyConfigScreen(
                                        part = when (section) {
                                            EmergencySection.MESSAGE -> EmergencyConfigPart.MESSAGE
                                            EmergencySection.ADDRESS -> EmergencyConfigPart.ADDRESS
                                            EmergencySection.PHONE -> EmergencyConfigPart.PHONE
                                            else -> EmergencyConfigPart.ALL
                                        },
                                        currentConfig = state.configuration,
                                        lineState = state.lineState,
                                        onSave = { msg, dom, sub ->
                                            viewModel.saveConfiguration(msg, dom, sub)
                                        },
                                        onBack = ::goBack,
                                        saveState = configurationSaveState,
                                        onRequestSmsPermission = {
                                            setupSmsPermission.launch(Manifest.permission.SEND_SMS)
                                        },
                                        onRequestSimPermission = {
                                            simPermission.launch(
                                                android.Manifest.permission.READ_PHONE_STATE,
                                            )
                                        },
                                    )
                                }

                            EmergencySection.HISTORY ->
                                EmergencyHistoryScreen(
                                    history = state.history,
                                    onRetry = { viewModel.retryFailed(it) },
                                    onBack = ::goBack,
                                )

                            EmergencySection.HELP ->
                                EmergencyHelpScreen(
                                    state = state,
                                    onBack = ::goBack,
                                    onNavigate = ::navigate,
                                    onCheck = viewModel::checkConfiguration,
                                    checkMessage = checkMessage,
                                    checking = checking,
                                )
                            EmergencySection.ALERT_DETAIL -> {

                                section = EmergencySection.HOME
                            }
                        }
                }
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier =
                        if (snackbarHostState.currentSnackbarData != null) Modifier.padding(16.dp)
                        else Modifier,
                )
            }
        }
    }
}
