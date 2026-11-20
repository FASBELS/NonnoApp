package com.example.nonnoapp.features.elder.presentation

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.nonnoapp.R
import com.example.nonnoapp.features.elder.domain.EstadoSincronizacion
import com.example.nonnoapp.features.elder.domain.Solicitud
import com.example.nonnoapp.features.elder.reminders.ProgramadorRecordatorios
import com.example.nonnoapp.features.elder.reminders.Recordatorio
import com.example.nonnoapp.features.elder.reminders.RecordatorioValidator
import com.example.nonnoapp.features.elder.reminders.fechaLegible
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
internal fun AgendaMenuScreen(recordatorios: () -> Unit, solicitudes: () -> Unit) {
    Column(
        Modifier.widthIn(max = 600.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Tu agenda", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Elige lo que quieres consultar.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AgendaTile(
            "Mis recordatorios",
            "Ver y crear mis recordatorios",
            R.drawable.adulto_agenda,
            recordatorios,
            ApoyoColors.Principal,
        )
        AgendaTile(
            "Solicitudes",
            "Consultar mis pedidos de ayuda",
            R.drawable.adulto_compania,
            solicitudes,
            ApoyoColors.Otro,
        )
    }
}

@Composable
private fun AgendaTile(titulo: String, ayuda: String, icon: Int, click: () -> Unit, color: Color) {
    OutlinedCard(
        onClick = click,
        shape = RoundedCornerShape(20.dp),
        colors =
            CardDefaults.outlinedCardColors(
                containerColor = color,
                contentColor = Color.White,
            ),
        modifier = Modifier.fillMaxWidth().heightIn(min = 176.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 176.dp).padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Transparent,
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(painterResource(icon), null, Modifier.size(56.dp), tint = Color.White)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(titulo, style = MaterialTheme.typography.titleLarge)
                Text(ayuda, style = MaterialTheme.typography.bodyMedium, color = Color.White)
            }
        }
    }
}

@Composable
internal fun RecordatoriosScreen(
    rows: List<Recordatorio>,
    disponible: Boolean,
    error: String?,
    crear: () -> Unit,
    editar: (String) -> Unit,
    eliminar: (String) -> Unit,
    restaurar: () -> Unit,
) {
    var borrar by remember { mutableStateOf<Recordatorio?>(null) }
    var ahora by remember(rows) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(rows) {
        while (true) {
            val actual = System.currentTimeMillis()
            ahora = actual
            val siguiente = rows.filter { it.puedeEditar(actual) }.minOfOrNull { it.instante }
                ?: break
            delay(siguiente - actual)
        }
    }
    val (pendientes, anteriores) = rows.partition { it.puedeEditar(ahora) }
    Box(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                Text(
                    "Mis recordatorios",
                    Modifier.fillMaxWidth().semantics { heading() },
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            item { PermisosAgenda(restaurar) }
            if (!disponible)
                item {
                    Text(
                        "Tu cuenta todavía no tiene conectada la agenda. Solicita la integración del módulo de recordatorios.",
                    )
                }
            error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
            if (rows.isEmpty() && disponible)
                item {
                    Text(
                        "Aún no tienes recordatorios",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        "Agrega una cita, una llamada o algo que quieras recordar.",
                        Modifier.padding(top = 8.dp),
                    )
                }
            items(pendientes, key = { it.id }) { row ->
                RecordatorioCard(row, { if (row.puedeEditar()) editar(row.id) }, { borrar = row })
            }
            if (anteriores.isNotEmpty())
                item {
                    Text(
                        "Recordatorios anteriores",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                }
            items(anteriores.sortedByDescending { it.instante }, key = { it.id }) { row ->
                RecordatorioCard(row, null, { borrar = row })
            }
        }
        if (disponible)
            ExtendedFloatingActionButton(
                onClick = crear,
                containerColor = ApoyoColors.Principal,
                contentColor = Color.White,
                shape = CircleShape,
                modifier = Modifier.align(Alignment.BottomEnd).padding(24.dp).heightIn(min = 64.dp),
            ) {
                Text(
                    "+  Agregar recordatorio",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.semantics { contentDescription = "Agregar recordatorio" },
                )
            }
    }
    borrar?.let { row ->
        DialogoDestructivo(
            titulo = "¿Eliminar recordatorio?",
            mensaje = "Se eliminará «${row.titulo}» y se cancelará su alarma.",
            conservar = "Conservar",
            confirmar = "Eliminar",
            onDismiss = { borrar = null },
            onConfirm = {
                eliminar(row.id)
                borrar = null
            },
        )
    }
}

@Composable
private fun RecordatorioCard(
    row: Recordatorio,
    editar: (() -> Unit)?,
    eliminar: () -> Unit,
) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors =
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Icon(painterResource(R.drawable.adulto_agenda), null, Modifier.size(40.dp))
                Column(Modifier.weight(1f)) {
                    Text(row.titulo, style = MaterialTheme.typography.titleMedium)
                    Text(row.fechaLegible(), style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (editar == null) {
                Text(
                    if (row.avisado) "Fecha cumplida" else "Fecha pasada",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Button(
                    onClick = eliminar,
                    colors = coloresCancelar(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Text("Eliminar")
                }
            } else if (LocalDensity.current.fontScale > 1.3f) {
                OutlinedButton(
                    onClick = editar,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Text("Editar")
                }
                Button(
                    onClick = eliminar,
                    colors = coloresCancelar(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Text("Eliminar")
                }
            } else
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = editar,
                        modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                    ) {
                        Text("Editar")
                    }
                    Button(
                        onClick = eliminar,
                        colors = coloresCancelar(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                    ) {
                        Text("Eliminar")
                    }
                }
        }
    }
}

@Composable
internal fun PermisosAgenda(restaurar: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val programador = remember(context) { ProgramadorRecordatorios(context) }
    var exactas by remember { mutableStateOf(programador.exactasPermitidas()) }
    var avisos by remember { mutableStateOf(programador.avisosPermitidos()) }
    val notificaciones =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            avisos = programador.avisosPermitidos()
            restaurar()
        }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_RESUME) {
                exactas = programador.exactasPermitidas()
                avisos = programador.avisosPermitidos()
                restaurar()
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    if (!avisos || !exactas)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!avisos) {
                Text(
                    "Activa las notificaciones para recibir tus recordatorios.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedButton(
                    onClick = {
                        if (
                            Build.VERSION.SDK_INT >= 33 &&
                                androidx.core.content.ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS,
                                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                        )
                            notificaciones.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else abrirAjustesAvisos(context)
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Text("Activar notificaciones")
                }
                TextButton(
                    onClick = { abrirAjustesAvisos(context) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Text("Abrir ajustes de notificaciones")
                }
            }
            if (!exactas) {
                Text(
                    "Sin alarmas exactas, el aviso puede retrasarse. La lectura se inicia al pulsar «Escuchar recordatorio» en el aviso.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedButton(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= 31)
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                    Uri.parse("package:${context.packageName}"),
                                ),
                            )
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Text("Permitir alarmas puntuales")
                }
            }
        }
}

@Composable
internal fun RecordatorioEditorScreen(
    row: Recordatorio?,
    editando: Boolean,
    ui: EstadoUi,
    guardar: (String, LocalDateTime) -> Unit,
    volver: () -> Unit,
) {
    val context = LocalContext.current
    val inicial =
        remember(row?.id) {
            row?.fechaLocal?.let(LocalDateTime::parse)
                ?: LocalDateTime.now().plusHours(1).withSecond(0).withNano(0)
        }
    var titulo by rememberSaveable(row?.id) { mutableStateOf(row?.titulo ?: "") }
    var fechaTexto by rememberSaveable(row?.id) { mutableStateOf(inicial.toLocalDate().toString()) }
    var horaTexto by rememberSaveable(row?.id) { mutableStateOf(inicial.toLocalTime().toString()) }
    var fechaElegida by rememberSaveable(row?.id) { mutableStateOf(editando) }
    var horaElegida by rememberSaveable(row?.id) { mutableStateOf(editando) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val fecha = LocalDate.parse(fechaTexto)
    val hora = LocalTime.parse(horaTexto)
    LazyColumn(
        Modifier.widthIn(max = 600.dp).fillMaxSize().imePadding(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Text(
                if (editando) "Editar recordatorio" else "Nuevo recordatorio",
                style = MaterialTheme.typography.titleLarge,
            )
        }
        if (editando && row == null) item { Text("El recordatorio ya no está disponible.") }
        item {
            OutlinedTextField(
                value = titulo,
                onValueChange = {
                    titulo = it.take(101)
                    error = null
                },
                label = { Text("¿Qué quieres recordar?") },
                placeholder = { Text("Cita con el médico") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                enabled = !ui.recordatorioGuardando,
                supportingText = { Text("${titulo.length}/100") },
            )
        }
        item {
            OutlinedButton(
                onClick = {
                    DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                fechaTexto = LocalDate.of(y, m + 1, d).toString()
                                fechaElegida = true
                                error = null
                            },
                            fecha.year,
                            fecha.monthValue - 1,
                            fecha.dayOfMonth,
                        )
                        .colorearAcciones()
                        .show()
                },
                enabled = !ui.recordatorioGuardando,
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Fecha (obligatoria)")
                    Text(
                        if (fechaElegida)
                            fecha.format(
                                DateTimeFormatter.ofPattern(
                                    "d MMMM yyyy",
                                    Locale.forLanguageTag("es-PE"),
                                ),
                            )
                        else "Selecciona una fecha",
                    )
                }
            }
        }
        item {
            OutlinedButton(
                onClick = {
                    TimePickerDialog(
                            context,
                            { _, h, m ->
                                horaTexto = LocalTime.of(h, m).toString()
                                horaElegida = true
                                error = null
                            },
                            hora.hour,
                            hora.minute,
                            android.text.format.DateFormat.is24HourFormat(context),
                        )
                        .colorearAcciones()
                        .show()
                },
                enabled = !ui.recordatorioGuardando,
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Hora (obligatoria)")
                    Text(
                        if (horaElegida)
                            hora.format(
                                DateTimeFormatter.ofPattern(
                                    "h:mm a",
                                    Locale.forLanguageTag("es-PE"),
                                ),
                            )
                        else "Selecciona una hora",
                    )
                }
            }
        }
        item {
            Text(
                "La alarma anunciará el título, la fecha y la hora. Revisa el volumen de alarmas del teléfono.",
                style = MaterialTheme.typography.bodyMedium,
            )
            PermisosAgenda({})
        }
        (error ?: ui.errorRecordatorio)?.let { mensaje ->
            item {
                Text(
                    mensaje,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        item {
            Button(
                onClick = {
                    val fechaHora = LocalDateTime.of(fecha, hora)
                    error = RecordatorioValidator.validar(titulo, fechaHora)
                    if (error == null) guardar(titulo, fechaHora)
                },
                enabled =
                    !ui.recordatorioGuardando &&
                        fechaElegida &&
                        horaElegida &&
                        titulo.isNotBlank() &&
                        (!editando || row != null),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = AccionPrincipal,
                        contentColor = Color.White,
                    ),
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
            ) {
                Text(if (ui.recordatorioGuardando) "Guardando…" else "Guardar recordatorio")
            }
            TextButton(
                onClick = volver,
                enabled = !ui.recordatorioGuardando,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) {
                Text("Volver")
            }
        }
    }
}

@Composable
internal fun SolicitudGuardadaScreen(
    row: com.example.nonnoapp.features.elder.domain.Solicitud?,
    inicio: () -> Unit,
    detalle: () -> Unit,
) {
    val estado = row?.sincronizacion
    val confirmada = estado == EstadoSincronizacion.CONFIRMADA
    val titulo =
        when (estado) {
            EstadoSincronizacion.CONFIRMADA -> "Tu solicitud fue enviada correctamente"
            EstadoSincronizacion.ERROR_VALIDACION -> "No se pudo enviar la solicitud"
            else -> "Solicitud guardada"
        }
    val estadoTexto =
        when (estado) {
            null, EstadoSincronizacion.PENDIENTE_LOCAL ->
                "Estamos comprobando el envío. Si falta conexión, se enviará automáticamente al restablecerse."
            EstadoSincronizacion.EN_PROCESO -> "Estamos enviando la solicitud al servidor."
            EstadoSincronizacion.ERROR_REINTENTABLE ->
                "No se pudo enviar todavía. Sigue guardada y se reintentará automáticamente."
            EstadoSincronizacion.REQUIERE_SESION ->
                "La solicitud sigue guardada. Inicia sesión nuevamente para completar el envío."
            EstadoSincronizacion.ERROR_VALIDACION ->
                "La solicitud sigue guardada en este teléfono, pero el servidor no pudo aceptarla."
            EstadoSincronizacion.SIMULADA -> "Esta solicitud se guardó en modo de demostración."
            EstadoSincronizacion.CONFIRMADA -> null
        }
    Column(
        Modifier.widthIn(max = 600.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(3.dp),
        ) {
            Column(
                Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color =
                        if (confirmada) ApoyoColors.FondoExito
                        else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(104.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            if (confirmada) "✓" else "…",
                            style = MaterialTheme.typography.headlineLarge,
                            color = ApoyoColors.Confirmar,
                        )
                    }
                }
                Text(titulo, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                estadoTexto?.let {
                    Text(
                        it,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                Button(
                    onClick = inicio,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Text("Volver al inicio")
                }
                TextButton(
                    onClick = detalle,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Text("Ver solicitud")
                }
            }
        }
    }
}

private fun abrirAjustesAvisos(context: android.content.Context) {
    val intent =
        if (Build.VERSION.SDK_INT >= 26)
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        else
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}"),
            )
    context.startActivity(intent)
}

private fun android.app.AlertDialog.colorearAcciones(): android.app.AlertDialog {
    setOnShowListener {
        getButton(android.content.DialogInterface.BUTTON_POSITIVE)
            ?.setTextColor(ApoyoColors.Confirmar.toArgb())
        getButton(android.content.DialogInterface.BUTTON_NEGATIVE)
            ?.apply {
                val fondo = GradientDrawable().apply {
                    setColor(ApoyoColors.Destructivo.toArgb())
                    cornerRadius = 20 * resources.displayMetrics.density
                }
                background = RippleDrawable(
                    ColorStateList.valueOf(Color.White.copy(alpha = 0.24f).toArgb()),
                    fondo,
                    null,
                )
                setTextColor(Color.White.toArgb())
            }
    }
    return this
}
