package com.example.nonnoapp.features.elder.presentation

import com.example.nonnoapp.core.ui.components.NonnoCancelButton
import com.example.nonnoapp.core.ui.components.NonnoConfirmButton

import com.example.nonnoapp.core.ui.components.screenMotion

import android.Manifest
import android.app.Activity
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.nonnoapp.R
import com.example.nonnoapp.core.ui.components.AccountProfileIdentity
import com.example.nonnoapp.features.elder.data.CasaGuardada
import com.example.nonnoapp.features.elder.domain.CategoriaAyuda
import com.example.nonnoapp.features.elder.domain.EstadoSincronizacion
import com.example.nonnoapp.features.elder.domain.EstadoSolicitud
import com.example.nonnoapp.features.elder.domain.NotaVoz
import com.example.nonnoapp.features.elder.domain.Solicitud
import com.example.nonnoapp.features.elder.integration.IntegracionesAdulto
import com.example.nonnoapp.features.elder.integration.UbicacionApoyo
import com.example.nonnoapp.features.emergency.presentation.EmergencyIcon
import com.example.nonnoapp.features.emergency.presentation.EmergencySymbol
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun AdultoMayorRoute(
    viewModel: AdultoMayorViewModel,
    nombre: String,
    integraciones: IntegracionesAdulto = IntegracionesAdulto(),
    casa: CasaGuardada? = null,
    onConfigurarCasa: (() -> Unit)? = null,
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val solicitudes by viewModel.solicitudes.collectAsStateWithLifecycle()
    val recordatorios by viewModel.recordatorios.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val activity = remember(context) {
        generateSequence(context) { (it as? ContextWrapper)?.baseContext }
            .filterIsInstance<Activity>()
            .firstOrNull()
    }
    val scope = rememberCoroutineScope()
    var localizando by remember { mutableStateOf(false) }
    var ubicacionJob by remember { mutableStateOf<Job?>(null) }
    var falloUbicacionActual by rememberSaveable { mutableStateOf(false) }
    var permisoDenegado by rememberSaveable { mutableStateOf(false) }
    var ofrecerAjustes by rememberSaveable { mutableStateOf(false) }
    fun tienePermisoUbicacion() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED

    fun obtenerUbicacion() {
        val form = viewModel.ui.value.formulario
        if (!form.consentimiento || form.enCasa || localizando) return
        val borrador = viewModel.borradorId
        falloUbicacionActual = false
        localizando = true
        ubicacionJob = scope.launch {
            try {
                val lugar = UbicacionApoyo(context).obtenerParaSolicitud()
                val actual = viewModel.ui.value.formulario
                if (viewModel.borradorId == borrador && actual.consentimiento && !actual.enCasa) {
                    if (lugar == null) {
                        falloUbicacionActual = true
                        viewModel.mensaje(
                            if (casa == null) R.string.adulto_ubicacion_error
                            else R.string.adulto_ubicacion_error_con_casa,
                        )
                    } else {
                        falloUbicacionActual = false
                        viewModel.ubicacion(lugar.first, lugar.second)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                val actual = viewModel.ui.value.formulario
                if (viewModel.borradorId == borrador && actual.consentimiento && !actual.enCasa) {
                    falloUbicacionActual = true
                    viewModel.mensaje(
                        if (casa == null) R.string.adulto_ubicacion_error
                        else R.string.adulto_ubicacion_error_con_casa,
                    )
                }
            } finally {
                localizando = false
            }
        }
    }
    var salirEditor by remember { mutableStateOf(false) }
    fun volver() {
        if (ui.pantalla == Pantalla.EDITAR_RECORDATORIO) {
            if (!ui.recordatorioGuardando) salirEditor = true
        } else viewModel.volver()
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val microfono =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permitido
            ->
            if (permitido && viewModel.ui.value.pantalla == Pantalla.FORMULARIO)
                viewModel.comenzarGrabacion()
            else if (!permitido) viewModel.mensaje(R.string.adulto_permiso_microfono)
        }
    val ubicacion =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permisos ->
            permisoDenegado = !tienePermisoUbicacion()
            ofrecerAjustes =
                permisoDenegado && permisos.isNotEmpty() &&
                    activity?.let {
                        !ActivityCompat.shouldShowRequestPermissionRationale(
                            it,
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                        ) && !ActivityCompat.shouldShowRequestPermissionRationale(
                            it,
                            Manifest.permission.ACCESS_FINE_LOCATION,
                        )
                    } == true
            if (!permisoDenegado) obtenerUbicacion()
        }
    val ajustesUbicacion =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (tienePermisoUbicacion()) {
                permisoDenegado = false
                ofrecerAjustes = false
                obtenerUbicacion()
            }
        }
    fun solicitarUbicacion() {
        if (viewModel.ui.value.formulario.enCasa) return
        falloUbicacionActual = false
        if (tienePermisoUbicacion()) {
            permisoDenegado = false
            ofrecerAjustes = false
            obtenerUbicacion()
        } else if (ofrecerAjustes) {
            ajustesUbicacion.launch(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null),
                ),
            )
        } else {
            ubicacion.launch(
                arrayOf(
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                ),
            )
        }
    }
    LaunchedEffect(ui.pantalla, ui.formulario.consentimiento, ui.formulario.enCasa) {
        if (
            !ui.formulario.consentimiento ||
                ui.formulario.enCasa ||
                ui.pantalla !in setOf(Pantalla.FORMULARIO, Pantalla.REVISION)
        ) {
            ubicacionJob?.cancel()
            localizando = false
        }
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_STOP) viewModel.alIrAlFondo()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) {
        if (integraciones.onSincronizar != null) {
            integraciones.onSincronizar.invoke()
            viewModel.refrescar()
        }
    }
    // Estados de las solicitudes en vivo aunque la notificación push no llegue.
    LaunchedEffect(lifecycle) {
        if (integraciones.onSincronizar == null) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                kotlinx.coroutines.delay(8_000)
                viewModel.refrescarSilencioso()
            }
        }
    }
    LaunchedEffect(integraciones.cambiosSolicitud) {
        integraciones.cambiosSolicitud.collect { viewModel.cambioRemoto(it) }
    }
    val mensaje = ui.mensaje?.let { stringResource(it) }
    LaunchedEffect(ui.mensaje, mensaje) {
        mensaje?.let { texto ->
            snackbar.showSnackbar(texto, duration = SnackbarDuration.Long)
            viewModel.mensajeMostrado()
        }
    }
    BackHandler(enabled = ui.pantalla != Pantalla.INICIO) { volver() }
    AdultoMayorTheme {
        Scaffold(
            snackbarHost = { com.example.nonnoapp.core.ui.components.SystemNoticeHost(snackbar) },
            containerColor = Color.White,
        ) { padding
            ->
            Box(
                Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding),
                contentAlignment = Alignment.TopCenter,
            ) {
                AdultoMayorBackdrop(Modifier.matchParentSize())
                Column(Modifier.fillMaxSize()) {
                    if (ui.pantalla != Pantalla.INICIO) {
                        Row(
                            Modifier.fillMaxWidth()
                                .heightIn(min = 96.dp)
                                .padding(start = 16.dp, end = 16.dp, top = 28.dp, bottom = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Saludo(
                                nombre,
                                Modifier.weight(1f).clickable { integraciones.onPerfil?.invoke() },
                            )
                            if (
                                ui.pantalla == Pantalla.FORMULARIO ||
                                    ui.pantalla == Pantalla.REVISION
                            ) {
                                AgendaButton(
                                    viewModel::agendaDesdeSolicitud,
                                    !ui.guardando && !ui.grabando,
                                )
                            } else
                                com.example.nonnoapp.core.ui.components.BackButton(
                                    onClick = { volver() },
                                    enabled = !ui.guardando && !ui.recordatorioGuardando,
                                    alignEnd = false,
                                )
                        }
                    }
                    Box(
                        Modifier.weight(1f).fillMaxWidth().screenMotion(ui.pantalla),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        when (ui.pantalla) {
                            Pantalla.INICIO ->
                                InicioAdultoMayorScreen(
                                    nombre,
                                    viewModel::nueva,
                                    viewModel::agenda,
                                    perfil = { integraciones.onPerfil?.invoke() },
                                ) {
                                    integraciones.onEmergencia?.let { action ->
                                        Button(
                                            onClick = action,
                                            modifier =
                                                Modifier.fillMaxWidth().heightIn(min = 64.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.error,
                                                contentColor = MaterialTheme.colorScheme.onError,
                                            ),
                                        ) {
                                            EmergencyIcon(
                                                EmergencySymbol.BELL,
                                                Modifier.size(28.dp),
                                                tint = MaterialTheme.colorScheme.onError,
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Text(
                                                stringResource(R.string.adulto_emergencia),
                                                style = MaterialTheme.typography.titleMedium,
                                            )
                                        }
                                    }
                                }
                            Pantalla.FORMULARIO,
                            Pantalla.REVISION ->
                                SolicitudFormScreen(
                                    ui,
                                    viewModel::descripcion,
                                    viewModel::guardar,
                                    onGrabar = {
                                        if (
                                            ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.RECORD_AUDIO,
                                            ) == PackageManager.PERMISSION_GRANTED
                                        )
                                            viewModel.comenzarGrabacion()
                                        else microfono.launch(Manifest.permission.RECORD_AUDIO)
                                    },
                                    onDetener = viewModel::terminarGrabacion,
                                    onEscuchar = {
                                        ui.formulario.notaVoz?.let(viewModel::reproducir)
                                    },
                                    consentimiento = { permitido ->
                                        viewModel.consentimiento(permitido)
                                        if (permitido && !ui.formulario.enCasa) solicitarUbicacion()
                                    },
                                    onUbicacion = ::solicitarUbicacion,
                                    casa = casa,
                                    onMiCasa = viewModel::usarMiCasa,
                                    onUbicacionActual = viewModel::usarUbicacionActual,
                                    falloUbicacionActual = falloUbicacionActual,
                                    onConfigurarCasa = onConfigurarCasa,
                                    permisoUbicacionDenegado = permisoDenegado,
                                    permisoUbicacionEnAjustes = ofrecerAjustes,
                                    localizando = localizando && !ui.formulario.enCasa,
                                    onCancelar = viewModel::cancelarGrabacion,
                                    volver = ::volver,
                                )
                            Pantalla.AGENDA ->
                                AgendaMenuScreen(
                                    viewModel::recordatorios,
                                    viewModel::solicitudesGuardadas,
                                )
                            Pantalla.RECORDATORIOS ->
                                RecordatoriosScreen(
                                    recordatorios,
                                    viewModel.recordatoriosDisponibles,
                                    ui.errorRecordatorio,
                                    { viewModel.editarRecordatorio(null) },
                                    viewModel::editarRecordatorio,
                                    viewModel::eliminarRecordatorio,
                                    viewModel::recordatorios,
                                )
                            Pantalla.EDITAR_RECORDATORIO ->
                                RecordatorioEditorScreen(
                                    recordatorios.find { it.id == ui.recordatorioId },
                                    ui.recordatorioId != null,
                                    ui,
                                    viewModel::guardarRecordatorio,
                                    ::volver,
                                )
                            Pantalla.SOLICITUDES ->
                                AgendaScreen(
                                    ui,
                                    solicitudes,
                                    viewModel::detalle,
                                    { viewModel.inicio() },
                                    viewModel::cargar,
                                )
                            Pantalla.GUARDADA ->
                                SolicitudGuardadaScreen(
                                    solicitudes.find { it.id == ui.seleccionId },
                                    viewModel::inicio,
                                    { ui.seleccionId?.let(viewModel::detalleDesdeGuardada) },
                                )
                            Pantalla.DETALLE ->
                                DetalleScreen(
                                    solicitudes.find { it.id == ui.seleccionId },
                                    ui,
                                    viewModel::solicitudesGuardadas,
                                    { viewModel.pedirConfirmacion(Confirmacion.CANCELAR) },
                                    { viewModel.pedirConfirmacion(Confirmacion.FINALIZAR) },
                                    viewModel::reproducir,
                                    integraciones.onCalificar,
                                    viewModel::escucharRemoto,
                                )
                        }
                    }
                }
            }
        }
        if (salirEditor)
            DialogoDestructivo(
                titulo = "¿Salir sin guardar?",
                mensaje = "Los cambios de este recordatorio no se guardarán.",
                conservar = "Seguir editando",
                confirmar = "Salir sin guardar",
                onDismiss = { salirEditor = false },
                onConfirm = {
                    salirEditor = false
                    viewModel.volver()
                },
            )
        ui.confirmacion?.let { accion ->
            val titulo =
                when (accion) {
                    Confirmacion.SALIR -> R.string.adulto_confirmar_salir
                    Confirmacion.CANCELAR -> R.string.adulto_confirmar_cancelar
                    Confirmacion.FINALIZAR -> R.string.adulto_confirmar_finalizar
                }
            val texto =
                when (accion) {
                    Confirmacion.SALIR -> R.string.adulto_confirmar_salir_texto
                    Confirmacion.CANCELAR -> R.string.adulto_confirmar_cancelar_texto
                    Confirmacion.FINALIZAR -> R.string.adulto_confirmar_finalizar_texto
                }
            val confirmar =
                when (accion) {
                    Confirmacion.SALIR -> R.string.adulto_si_salir
                    Confirmacion.CANCELAR -> R.string.adulto_si_cancelar
                    Confirmacion.FINALIZAR -> R.string.adulto_si_finalizar
                }
            if (accion != Confirmacion.FINALIZAR) {
                DialogoDestructivo(
                    titulo = stringResource(titulo),
                    mensaje = stringResource(texto),
                    conservar = stringResource(R.string.adulto_seguir_editando),
                    confirmar = stringResource(confirmar),
                    onDismiss = viewModel::cerrarConfirmacion,
                    onConfirm = viewModel::confirmar,
                )
            } else AlertDialog(
                onDismissRequest = viewModel::cerrarConfirmacion,
                title = { Text(stringResource(titulo)) },
                text = { Text(stringResource(texto)) },
                confirmButton = {
                    NonnoConfirmButton(
                        onClick = viewModel::confirmar,
                        modifier = Modifier.heightIn(min = 56.dp),
                    ) {
                        Text(stringResource(confirmar))
                    }
                },
                dismissButton = {
                    NonnoCancelButton(
                        onClick = viewModel::cerrarConfirmacion,
                        modifier = Modifier.heightIn(min = 56.dp),
                    ) {
                        Text(stringResource(R.string.adulto_seguir_editando))
                    }
                },
            )
        }
    }
}

@Composable
internal fun InicioAdultoMayorScreen(
    nombre: String,
    elegir: (CategoriaAyuda) -> Unit,
    agenda: () -> Unit,
    perfil: () -> Unit = {},
    opciones: (@Composable () -> Unit)? = null,
) {
    BoxWithConstraints(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
        val unaColumna = maxWidth < 340.dp || LocalDensity.current.fontScale > 1.3f
        val separacion = 20.dp
        val margen = 24.dp
        val separacionCabecera = 0.dp
        val alturaAgenda = 54.dp
        val alturaTitulo = 40.dp
        val alturaOtraAyuda = 72.dp
        val alturaOpciones = 64.dp
        val espacioFijo =
            margen + alturaAgenda + separacionCabecera + alturaTitulo +
                alturaOtraAyuda + separacion * (if (opciones == null) 5 else 6) +
                (if (opciones == null) margen else alturaOpciones)
        val alturaTarjeta = ((maxHeight - espacioFijo) / 2).coerceIn(148.dp, 240.dp)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = margen,
                top = margen,
                end = margen,
                bottom = margen,
            ),
            verticalArrangement = Arrangement.spacedBy(separacion),
        ) {
            item {
                if (unaColumna)
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Saludo(nombre, Modifier.clickable(onClick = perfil))
                        AgendaButton(agenda)
                    }
                else
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Saludo(nombre, Modifier.weight(1f).clickable(onClick = perfil))
                        Spacer(Modifier.width(8.dp))
                        AgendaButton(agenda)
                    }
            }
            item {
                Column(
                    Modifier.padding(top = separacionCabecera),
                    verticalArrangement = Arrangement.spacedBy(separacion),
                ) {
                    Text(
                        stringResource(R.string.adulto_que_necesitas),
                        Modifier.heightIn(min = alturaTitulo).semantics { heading() },
                        style = MaterialTheme.typography.headlineLarge,
                    )
                }
            }
            items(CategoriaAyuda.entries.take(4).chunked(if (unaColumna) 1 else 2)) { fila ->
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    fila.forEach { categoria ->
                        Card(
                            onClick = { elegir(categoria) },
                            modifier =
                                Modifier.weight(1f)
                                    .fillMaxHeight()
                                    .heightIn(min = if (unaColumna) 112.dp else alturaTarjeta),
                            colors =
                                CardDefaults.cardColors(
                                    containerColor = categoria.color(),
                                    contentColor = Color.White,
                                ),
                            shape = RoundedCornerShape(20.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        ) {
                            if (unaColumna)
                                Row(
                                    Modifier.fillMaxSize().padding(20.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                                ) {
                                    Icon(
                                        painterResource(categoria.icon()),
                                        null,
                                        Modifier.size(52.dp),
                                        tint = Color.Unspecified,
                                    )
                                    Text(
                                        stringResource(categoria.label()),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                }
                            else
                                Column(
                                    Modifier.fillMaxSize().padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Icon(
                                        painterResource(categoria.icon()),
                                        null,
                                        Modifier.size(64.dp),
                                        tint = Color.Unspecified,
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    Text(
                                        stringResource(categoria.label()),
                                        style = MaterialTheme.typography.titleMedium,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                        }
                    }
                }
            }
            item {
                Button(
                    onClick = { elegir(CategoriaAyuda.OTRO) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = alturaOtraAyuda),
                    shape = RoundedCornerShape(18.dp),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = ApoyoColors.Otro,
                            contentColor = Color.White,
                        ),
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Text(stringResource(R.string.adulto_otro), textAlign = TextAlign.Center)
                }
            }
            if (opciones != null) item { opciones() }
        }
    }
}

@Composable
private fun Saludo(nombre: String, modifier: Modifier = Modifier) {
    AccountProfileIdentity(nombre, modifier)
}

@Composable
private fun AgendaButton(agenda: () -> Unit, enabled: Boolean = true) {
    FilledTonalButton(
        onClick = agenda,
        enabled = enabled,
        modifier = Modifier.heightIn(min = 54.dp),
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        colors =
            ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
    ) {
        Icon(painterResource(R.drawable.adulto_agenda), null, Modifier.size(26.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.adulto_agenda))
    }
}

@Composable
internal fun ContenidoDatos(form: Formulario, reproduciendo: Boolean, escuchar: () -> Unit) {
    Text(
        stringResource(form.categoria?.label() ?: R.string.adulto_categoria),
        style = MaterialTheme.typography.titleLarge,
    )
    if (form.descripcion.isNotBlank()) Dato(R.string.adulto_descripcion, form.descripcion.trim())
    form.notaVoz?.let { nota ->
        Text(stringResource(R.string.adulto_audio_duracion, (nota.duracionMs / 1000).toInt()))
        OutlinedButton(onClick = escuchar, Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Text(
                stringResource(
                    if (reproduciendo) R.string.adulto_parar_audio else R.string.adulto_escuchar,
                ),
            )
        }
    }
    if (form.referencia.isNotBlank()) Dato(R.string.adulto_referencia, form.referencia.trim())
}

@Composable
private fun Dato(label: Int, valor: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(label), style = MaterialTheme.typography.titleMedium)
        Text(valor)
    }
}

@Composable
private fun AgendaScreen(
    ui: EstadoUi,
    solicitudes: List<Solicitud>,
    detalle: (String) -> Unit,
    crear: () -> Unit,
    reintentar: () -> Unit,
) {
    var historial by rememberSaveable { mutableStateOf(false) }
    val visibles = solicitudes.filter { it.esHistorial == historial }
    LazyColumn(
        Modifier.widthIn(max = 600.dp).fillMaxSize(),
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                "Mis solicitudes",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.adulto_agenda_ayuda))
        }
        item {
            Surface(color = Color(0xFFEAF3FC), shape = RoundedCornerShape(18.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(false to R.string.adulto_activas, true to R.string.adulto_historial)
                        .forEach { (tab, label) ->
                            TextButton(
                                onClick = { historial = tab },
                                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors =
                                    ButtonDefaults.textButtonColors(
                                        containerColor =
                                            if (historial == tab) ApoyoColors.Principal
                                            else Color.Transparent,
                                        contentColor =
                                            if (historial == tab) Color.White
                                            else ApoyoColors.Principal,
                                    ),
                            ) {
                                Text(stringResource(label))
                            }
                        }
                }
            }
        }
        when {
            ui.cargando ->
                item {
                    androidx.compose.foundation.layout.Spacer(Modifier.size(0.dp))
                    Text(stringResource(R.string.adulto_cargando))
                }
            ui.errorLectura ->
                item {
                    Text(stringResource(R.string.adulto_error_carga))
                    Button(onClick = reintentar, modifier = Modifier.heightIn(min = 56.dp)) {
                        Text(stringResource(R.string.adulto_reintentar))
                    }
                }
            visibles.isEmpty() ->
                item {
                    Text(
                        stringResource(
                            if (historial) R.string.adulto_historial_vacio
                            else R.string.adulto_sin_solicitudes,
                        ),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        stringResource(R.string.adulto_sin_solicitudes_ayuda),
                        Modifier.padding(vertical = 12.dp),
                    )
                    Button(
                        onClick = crear,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                    ) {
                        Text(stringResource(R.string.adulto_crear_primera))
                    }
                }
            else ->
                items(visibles, key = { it.id }) { solicitud ->
                    OutlinedCard(
                        onClick = { detalle(solicitud.id) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Column(
                            Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                stringResource(solicitud.categoria.label()),
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                solicitud.descripcion.ifBlank {
                                    stringResource(R.string.adulto_solo_audio)
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            EstadoSolicitudLabel(solicitud)
                            solicitud.serverId?.let { id ->
                                com.example.nonnoapp.core.ui.components.RequestPeoplePhotos(id, solicitud.estadoServidor?.name)
                            }
                            Text(
                                DateFormat.getDateTimeInstance(
                                        DateFormat.MEDIUM,
                                        DateFormat.SHORT,
                                        Locale.forLanguageTag("es-PE"),
                                    )
                                    .format(Date(solicitud.creadaEn)),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
        }
    }
}

@Composable
private fun EstadoSolicitudLabel(solicitud: Solicitud) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Text(
            stringResource(solicitud.estadoLabel()),
            Modifier.padding(horizontal = 12.dp, vertical = 16.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun DetalleScreen(
    solicitud: Solicitud?,
    ui: EstadoUi,
    agenda: () -> Unit,
    cancelar: () -> Unit,
    finalizar: () -> Unit,
    escuchar: (NotaVoz) -> Unit,
    calificar: ((String) -> Unit)?,
    descargarAudio: (String) -> Unit,
) {
    LazyColumn(
        Modifier.widthIn(max = 600.dp).fillMaxSize(),
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        if (solicitud == null)
            item {
                Text(
                    stringResource(
                        if (ui.cargando) R.string.adulto_cargando
                        else R.string.adulto_no_encontrada,
                    ),
                )
                TextButton(onClick = agenda, modifier = Modifier.heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.adulto_ver_agenda))
                }
            }
        else {
            item { EstadoSolicitudLabel(solicitud) }
            solicitud.serverId?.let { id ->
                item { com.example.nonnoapp.core.ui.components.RequestPeoplePhotos(id, solicitud.estadoServidor?.name) }
            }
            item {
                Text(
                    stringResource(
                        if (solicitud.sincronizacion == EstadoSincronizacion.CONFIRMADA)
                            R.string.adulto_confirmada
                        else R.string.adulto_detalle_local,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item {
                ContenidoDatos(
                    Formulario(
                        solicitud.categoria,
                        solicitud.descripcion,
                        solicitud.referencia,
                        solicitud.consentimiento,
                        solicitud.notaVoz,
                        solicitud.latitud,
                        solicitud.longitud,
                    ),
                    ui.reproduciendo,
                ) {
                    solicitud.notaVoz?.let(escuchar)
                }
            }
            if (solicitud.notaVoz == null && solicitud.audioRemotoId != null)
                item {
                    OutlinedButton(
                        onClick = { descargarAudio(solicitud.id) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    ) {
                        Text(stringResource(R.string.adulto_escuchar))
                    }
                }
            if (solicitud.puedeFinalizar)
                item {
                    Button(
                        onClick = finalizar,
                        colors = coloresConfirmar(),
                        enabled = !ui.guardando,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                    ) {
                        Text(stringResource(R.string.adulto_finalizar_solicitud))
                    }
                }
            if (solicitud.puedeCancelar)
                item {
                    Button(
                        onClick = cancelar,
                        colors = coloresCancelar(),
                        enabled = !ui.guardando,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
                    ) {
                        Text(stringResource(R.string.adulto_cancelar_solicitud))
                    }
                }
            if (solicitud.estadoServidor == EstadoSolicitud.FINALIZADA)
                item {
                    if (calificar != null && solicitud.serverId != null)
                        com.example.nonnoapp.core.ui.components.GivenRatingOrButton(solicitud.serverId) {
                            Button(
                                onClick = { calificar(solicitud.serverId) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                            ) {
                                Text(stringResource(R.string.adulto_calificar))
                            }
                        }
                    else
                        Text(
                            stringResource(R.string.adulto_calificacion_pendiente),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                }
        }
    }
}
