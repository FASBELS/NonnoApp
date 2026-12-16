package com.example.nonnoapp.features.emergency.presentation

import com.example.nonnoapp.core.ui.components.NonnoCancelButton
import com.example.nonnoapp.core.ui.components.NonnoConfirmButton

import com.example.nonnoapp.core.ui.components.screenMotion

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.nonnoapp.features.emergency.EmergencyContainer
import com.example.nonnoapp.features.emergency.domain.OrigenAlerta
import com.example.nonnoapp.features.elder.integration.UbicacionApoyo
import kotlinx.coroutines.launch

enum class EmergencyEntry { ALERT, CALL, SERVICES, CONTACTS }

data class EmergencyEntryRequest(val id: String, val entry: EmergencyEntry, val contactId: String? = null)

@Composable
fun EmergencyScreen(
    container: EmergencyContainer,
    owner: String,
    modifier: Modifier = Modifier,
    onExit: (() -> Unit)? = null,
    entryRequest: EmergencyEntryRequest? = null,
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
        if (target in setOf(EmergencySection.PREPARATION, EmergencySection.CONFIG, EmergencySection.MESSAGE, EmergencySection.ADDRESS, EmergencySection.PHONE)) {
            viewModel.resetConfigurationEdit()
        }
        backStack = backStack + section.name
        section = target
    }
    fun goBack() {
        section = backStack.lastOrNull()?.let { name ->
            EmergencySection.entries.firstOrNull { it.name == name } ?: EmergencySection.CONTACTS
        } ?: EmergencySection.HOME
        backStack = backStack.dropLast(1)
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val resolution by viewModel.resolution.collectAsState()
    val smsPermissionRequired by viewModel.smsPermissionRequired.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val simPermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            viewModel.refreshLines()
        }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var handledEntry by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCall by rememberSaveable { mutableStateOf<EmergencyEntry?>(null) }
    fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    fun activateWithLocation(origin: OrigenAlerta = OrigenAlerta.PANTALLA) {
        if (!viewModel.needsAlertLocation() || !state.trusted.settings?.address.isNullOrBlank()) {
            viewModel.activateAlert(origin)
        } else if (hasLocationPermission()) {
            scope.launch { viewModel.activateAlert(origin, UbicacionApoyo(context).obtenerParaEmergencia()) }
        } else {
            viewModel.activateAlert(origin)
        }
    }
    val callPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted || pendingCall == EmergencyEntry.CALL) {
            if (pendingCall != null) viewModel.dialPrimaryContact(direct = granted)
        }
        pendingCall = null
    }
    val callGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
        PackageManager.PERMISSION_GRANTED
    LaunchedEffect(entryRequest) {
        if (entryRequest == null || handledEntry == entryRequest.id) return@LaunchedEffect
        handledEntry = entryRequest.id
        when (entryRequest.entry) {
            EmergencyEntry.CONTACTS -> {
                section = EmergencySection.CONTACTS
                backStack = listOf(EmergencySection.HOME.name)
            }
            EmergencyEntry.ALERT -> {
                section = EmergencySection.HOME
                backStack = emptyList()
                activateWithLocation(OrigenAlerta.WIDGET)
            }
            EmergencyEntry.SERVICES -> {
                // Solo abre la lista de servicios de emergencia; no llama a nadie.
                section = EmergencySection.SERVICES
                backStack = emptyList()
            }
            EmergencyEntry.CALL -> {
                if (callGranted) viewModel.dialPrimaryContact(direct = true)
                else {
                    pendingCall = entryRequest.entry
                    callPermission.launch(Manifest.permission.CALL_PHONE)
                }
            }
        }
    }
    LaunchedEffect(container, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                try { container.remote.refresh() } catch (_: java.io.IOException) { }
                kotlinx.coroutines.delay(15_000)
            }
        }
    }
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
                    NonnoConfirmButton(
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
                    NonnoCancelButton(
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
                    androidx.compose.material3.Surface(
                        color = EmergencyRedSurface,
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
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
                Box(Modifier.weight(1f).screenMotion(section)) {
                    if (!state.isLoaded) androidx.compose.foundation.layout.Spacer(Modifier.size(0.dp))
                    else
                        when (section) {
                            EmergencySection.HOME ->
                                EmergencyHomeScreen(
                                    state = state,
                                    onActivate = { activateWithLocation() },
                                    onActivateSms = viewModel::resumeSmsFallback,
                                    onRetry = { viewModel.retryFailed(it) },
                                    onDialPrimary = { viewModel.dialPrimaryContact() },
                                    onNavigate = ::navigate,
                                    requestSmsPermission = smsPermissionRequired,
                                    onPermissionPromptShown = {
                                        viewModel.consumePermissionRequest()
                                    },
                                    onExit = onExit,
                                    onRefreshLines = viewModel::refreshLines,
                                )

                            EmergencySection.PREPARATION ->
                                EmergencyConfigScreen(
                                    title = "Preparar mi ayuda",
                                    header = { EmergencySetupHeader(state, ::navigate) },
                                    footer = {
                                        EmergencySetupFooter(
                                            state = state,
                                            onNavigate = ::navigate,
                                            onCheck = viewModel::checkConfiguration,
                                            checking = checking,
                                            checkMessage = checkMessage,
                                        )
                                    },
                                    currentConfig = state.configuration,
                                    lineState = state.lineState,
                                    onSave = { msg, dom, sub -> viewModel.saveConfiguration(msg, dom, sub) },
                                    onBack = ::goBack,
                                    saveState = configurationSaveState,
                                    onRequestSmsPermission = {
                                        setupSmsPermission.launch(Manifest.permission.SEND_SMS)
                                    },
                                    onRequestSimPermission = {
                                        simPermission.launch(android.Manifest.permission.READ_PHONE_STATE)
                                    },
                                )

                            EmergencySection.CONTACTS, EmergencySection.ADD_CONTACT ->
                                TrustedContactsScreen(
                                    container.remote,
                                    owner,
                                    volunteer = false,
                                    initialRequestId = entryRequest?.contactId,
                                    onBack = ::goBack,
                                    onLegacy = { navigate(EmergencySection.LEGACY_CONTACTS) },
                                    onEnableCalls = if (!callGranted)
                                        ({ callPermission.launch(Manifest.permission.CALL_PHONE) }) else null,
                                )

                            EmergencySection.SERVICES ->
                                EmergencyServicesScreen(state.officialNumbers, ::goBack, viewModel::dialOfficial)

                            EmergencySection.LEGACY_CONTACTS ->
                                key(section) {
                                    EmergencyContactsScreen(
                                        configuration = state.configuration,
                                        guided = true,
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
                com.example.nonnoapp.core.ui.components.SystemNoticeHost(
                    hostState = snackbarHostState,
                    modifier =
                        if (snackbarHostState.currentSnackbarData != null) Modifier.padding(16.dp)
                        else Modifier,
                )
            }
        }
    }
}
