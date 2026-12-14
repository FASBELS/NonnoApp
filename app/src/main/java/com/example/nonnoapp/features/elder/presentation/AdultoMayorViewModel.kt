package com.example.nonnoapp.features.elder.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.nonnoapp.R
import com.example.nonnoapp.features.elder.audio.AudioController
import com.example.nonnoapp.features.elder.data.CasaGuardada
import com.example.nonnoapp.features.elder.data.sync.FalloRemoto
import com.example.nonnoapp.features.elder.data.sync.TipoFalloRemoto
import com.example.nonnoapp.features.elder.domain.CategoriaAyuda
import com.example.nonnoapp.features.elder.domain.EstadoSolicitud
import com.example.nonnoapp.features.elder.domain.ErrorCampo
import com.example.nonnoapp.features.elder.domain.ErroresFormulario
import com.example.nonnoapp.features.elder.domain.NotaVoz
import com.example.nonnoapp.features.elder.domain.NuevaSolicitud
import com.example.nonnoapp.features.elder.domain.OrigenSolicitud
import com.example.nonnoapp.features.elder.domain.Solicitud
import com.example.nonnoapp.features.elder.domain.SolicitudValidator
import com.example.nonnoapp.features.elder.domain.SolicitudesRepository
import com.example.nonnoapp.features.elder.reminders.ProgramacionPendiente
import com.example.nonnoapp.features.elder.reminders.RecordatoriosRepository
import java.time.LocalDateTime
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class Pantalla {
    INICIO,
    FORMULARIO,
    REVISION,
    AGENDA,
    SOLICITUDES,
    RECORDATORIOS,
    EDITAR_RECORDATORIO,
    GUARDADA,
    DETALLE,
}

enum class Confirmacion {
    SALIR,
    CANCELAR,
    FINALIZAR,
}

data class Formulario(
    val categoria: CategoriaAyuda? = null,
    val descripcion: String = "",
    val referencia: String = "",
    val consentimiento: Boolean = false,
    val notaVoz: NotaVoz? = null,
    val latitud: Double? = null,
    val longitud: Double? = null,
    val enCasa: Boolean = false,
)

data class EstadoUi(
    val pantalla: Pantalla = Pantalla.INICIO,
    val formulario: Formulario = Formulario(),
    val errores: ErroresFormulario = ErroresFormulario(),
    val validacionActiva: Boolean = false,
    val intentosValidacion: Int = 0,
    val guardando: Boolean = false,
    val grabando: Boolean = false,
    val segundos: Int = 0,
    val reproduciendo: Boolean = false,
    val seleccionId: String? = null,
    val confirmacion: Confirmacion? = null,
    val mensaje: Int? = null,
    val cargando: Boolean = true,
    val errorLectura: Boolean = false,
    val errorRecordatorio: String? = null,
    val recordatorioGuardando: Boolean = false,
    val recordatorioId: String? = null,
)

class AdultoMayorViewModel(
    private val savedState: SavedStateHandle,
    private val repository: SolicitudesRepository,
    private val audio: AudioController,
    private val propietarioId: String,
    private val agendaRepository: RecordatoriosRepository? = null,
) : ViewModel() {
    val recordatoriosDisponibles
        get() = agendaRepository != null

    val recordatorios =
        (agendaRepository?.recordatorios ?: flowOf(emptyList()))
            .catch { e ->
                if (e is CancellationException) throw e
                mutable.update {
                    it.copy(errorRecordatorio = "No se pudo leer tu agenda. Vuelve a abrirla.")
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private val mutable =
        MutableStateFlow(
            EstadoUi(
                formulario =
                    Formulario(
                        savedState.get<String>("categoria")?.let(CategoriaAyuda::valueOf),
                        savedState["descripcion"] ?: "",
                        savedState["referencia"] ?: "",
                        savedState["consentimiento"] ?: false,
                        savedState.get<String>("audio")?.let {
                            NotaVoz(it, savedState["duracion"] ?: 0L)
                        },
                        savedState["latitud"],
                        savedState["longitud"],
                        savedState["enCasa"] ?: false,
                    ),
                pantalla =
                    savedState.get<String>("pantalla")?.let {
                        if (it == Pantalla.REVISION.name) Pantalla.FORMULARIO
                        else Pantalla.valueOf(it)
                    } ?: Pantalla.INICIO,
                seleccionId = savedState["seleccion"],
                recordatorioId = savedState["recordatorioId"],
            ),
        )
    val ui: StateFlow<EstadoUi> = mutable.asStateFlow()
    private val registros = MutableStateFlow<List<Solicitud>>(emptyList())
    val solicitudes: StateFlow<List<Solicitud>> = registros.asStateFlow()
    private var operationId: String =
        savedState.get<String>("operationId") ?: UUID.randomUUID().toString()
    private var reloj: Job? = null
    private var carga: Job? = null
    private var destinoSalida = Pantalla.INICIO

    init {
        savedState["operationId"] = operationId
        cargar()
        viewModelScope.launch {
            try {
                agendaRepository?.activar()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                mutable.update {
                    it.copy(errorRecordatorio = "No se pudo programar tu agenda. Vuelve a abrirla.")
                }
            }
        }
    }

    fun cargar() {
        carga?.cancel()
        mutable.update { it.copy(cargando = true, errorLectura = false) }
        carga = viewModelScope.launch {
            repository
                .observar(propietarioId)
                .catch { e ->
                    if (e is CancellationException) throw e
                    mutable.update { it.copy(cargando = false, errorLectura = true) }
                }
                .collect { rows ->
                    val previous = registros.value.associateBy { it.id }
                    if (rows.any { row ->
                            row.estadoServidor == EstadoSolicitud.PENDIENTE &&
                                previous[row.id]?.estadoServidor == EstadoSolicitud.ACEPTADA
                        }) mensaje(R.string.adulto_voluntario_cancelo)
                    registros.value = rows
                    mutable.update { it.copy(cargando = false) }
                }
        }
    }

    fun nueva(categoria: CategoriaAyuda) {
        limpiarBorrador()
        cambiarFormulario(Formulario(categoria = categoria))
        navegar(Pantalla.FORMULARIO)
    }

    fun categoria(valor: CategoriaAyuda) =
        cambiarFormulario(ui.value.formulario.copy(categoria = valor))

    fun descripcion(valor: String) =
        cambiarFormulario(
            ui.value.formulario.copy(
                descripcion = valor.take(SolicitudValidator.MAX_DESCRIPCION + 1),
            ),
        )

    fun referencia(valor: String) =
        cambiarFormulario(
            ui.value.formulario.copy(
                referencia = valor.take(SolicitudValidator.MAX_REFERENCIA + 1),
            ),
        )

    fun consentimiento(valor: Boolean) {
        val form = ui.value.formulario
        cambiarFormulario(
            form.copy(
                consentimiento = valor,
                latitud = form.latitud.takeIf { valor || form.enCasa },
                longitud = form.longitud.takeIf { valor || form.enCasa },
            ),
        )
    }

    val borradorId: String
        get() = operationId

    fun usarMiCasa(casa: CasaGuardada) {
        val form = ui.value.formulario
        if (form.enCasa) return
        cambiarFormulario(
            form.copy(
                enCasa = true,
                consentimiento = false,
                latitud = casa.punto.latitude,
                longitud = casa.punto.longitude,
                referencia = casa.referencia,
            ),
        )
    }

    fun usarUbicacionActual() {
        val form = ui.value.formulario
        if (form.enCasa) {
            cambiarFormulario(
                form.copy(
                    enCasa = false,
                    consentimiento = false,
                    latitud = null,
                    longitud = null,
                    referencia = "",
                ),
            )
        }
    }

    fun ubicacion(latitud: Double?, longitud: Double?) {
        val form = ui.value.formulario
        if (!form.enCasa && form.consentimiento) {
            cambiarFormulario(form.copy(latitud = latitud, longitud = longitud))
        }
    }

    fun agregarDictado(texto: String) {
        descripcion((ui.value.formulario.descripcion.trim() + " " + texto.trim()).trim())
    }

    fun refrescar() {
        viewModelScope.launch {
            try {
                repository.refrescar()
            } catch (e: CancellationException) {
                throw e
            } catch (e: FalloRemoto) {
                mensaje(
                    if (e.tipo == TipoFalloRemoto.SESION) R.string.adulto_sesion_requerida
                    else R.string.adulto_error_actualizar,
                )
            } catch (_: Exception) {
                mensaje(R.string.adulto_error_actualizar)
            }
        }
    }

    /** Actualización periódica en segundo plano: no muestra mensajes si falla. */
    suspend fun refrescarSilencioso() {
        try {
            repository.refrescar()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {}
    }

    fun cambioRemoto(id: String) {
        if (id == "*" || solicitudes.value.any { it.id == id || it.serverId == id }) {
            refrescar()
            mensaje(R.string.adulto_agenda_actualizada)
        }
    }

    private fun input(form: Formulario = ui.value.formulario) =
        NuevaSolicitud(
            propietarioId,
            form.categoria,
            form.descripcion,
            if (form.enCasa) form.referencia else "",
            form.consentimiento,
            form.notaVoz,
            OrigenSolicitud.LOCAL,
            form.latitud,
            form.longitud,
        )

    private fun cambiarFormulario(form: Formulario) {
        savedState["categoria"] = form.categoria?.name
        savedState["descripcion"] = form.descripcion
        savedState["referencia"] = form.referencia
        savedState["consentimiento"] = form.consentimiento
        savedState["audio"] = form.notaVoz?.archivo
        savedState["duracion"] = form.notaVoz?.duracionMs
        savedState["latitud"] = form.latitud
        savedState["longitud"] = form.longitud
        savedState["enCasa"] = form.enCasa
        mutable.update {
            it.copy(
                formulario = form,
                errores = if (it.validacionActiva) validarFormulario(input(form)) else it.errores,
            )
        }
    }

    private fun validarFormulario(borrador: NuevaSolicitud): ErroresFormulario {
        val errores = SolicitudValidator.validar(borrador)
        return if (borrador.latitud == null || borrador.longitud == null)
            errores.copy(referencia = ErrorCampo.UBICACION_REQUERIDA)
        else errores
    }

    fun revisar() = guardar()

    fun guardar() {
        if (ui.value.guardando || ui.value.grabando) return
        val borrador = input()
        val errores = validarFormulario(borrador)
        if (!errores.esValido) {
            mutable.update {
                it.copy(
                    errores = errores,
                    validacionActiva = true,
                    intentosValidacion = it.intentosValidacion + 1,
                )
            }
            mensaje(R.string.adulto_revisar_campos)
            return
        }
        if (borrador.notaVoz?.let { !audio.existe(it) } == true) {
            mensaje(R.string.adulto_audio_ausente)
            return
        }
        mutable.update { it.copy(guardando = true) }
        viewModelScope.launch {
            try {
                val guardada = repository.crear(borrador, operationId)

                cambiarFormulario(ui.value.formulario.copy(notaVoz = null))
                limpiarBorrador()
                savedState["seleccion"] = guardada.id
                mutable.update { it.copy(seleccionId = guardada.id) }
                navegar(Pantalla.GUARDADA)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                mensaje(R.string.adulto_error_guardar)
            } finally {
                mutable.update { it.copy(guardando = false) }
            }
        }
    }

    fun agenda() = navegar(Pantalla.AGENDA)

    fun agendaDesdeSolicitud() {
        destinoSalida = Pantalla.AGENDA
        pedirConfirmacion(Confirmacion.SALIR)
    }

    fun solicitudesGuardadas() = navegar(Pantalla.SOLICITUDES)

    fun inicio() = navegar(Pantalla.INICIO)

    fun recordatorios() {
        navegar(Pantalla.RECORDATORIOS)
        viewModelScope.launch {
            try {
                agendaRepository?.restaurar()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                mutable.update {
                    it.copy(
                        errorRecordatorio =
                            "No se pudo programar la alarma. Abre de nuevo tu agenda para reintentar.",
                    )
                }
            }
        }
    }

    fun editarRecordatorio(id: String?) {
        savedState["recordatorioId"] = id
        mutable.update { it.copy(recordatorioId = id, errorRecordatorio = null) }
        navegar(Pantalla.EDITAR_RECORDATORIO)
    }

    fun guardarRecordatorio(titulo: String, fecha: LocalDateTime) {
        if (ui.value.recordatorioGuardando) return
        val repo = agendaRepository ?: return
        mutable.update { it.copy(recordatorioGuardando = true, errorRecordatorio = null) }
        val id = ui.value.recordatorioId
        viewModelScope.launch {
            try {
                repo.guardar(id, titulo, fecha)
                navegar(Pantalla.RECORDATORIOS)
                mensaje(R.string.adulto_recordatorio_guardado)
            } catch (e: CancellationException) {
                throw e
            } catch (e: ProgramacionPendiente) {
                savedState["recordatorioId"] = e.recordatorio.id
                mutable.update {
                    it.copy(
                        recordatorioId = e.recordatorio.id,
                        errorRecordatorio =
                            "El recordatorio se guardó, pero no se pudo programar la alarma. Vuelve a guardar para reintentar.",
                    )
                }
            } catch (e: IllegalArgumentException) {
                mutable.update { it.copy(errorRecordatorio = e.message) }
            } catch (_: Exception) {
                mutable.update {
                    it.copy(
                        errorRecordatorio =
                            "No se pudo guardar o programar la alarma. Abre tu agenda y revisa el recordatorio antes de volver a intentarlo.",
                    )
                }
            } finally {
                mutable.update { it.copy(recordatorioGuardando = false) }
            }
        }
    }

    fun eliminarRecordatorio(id: String) {
        viewModelScope.launch {
            try {
                agendaRepository?.eliminar(id)
                mensaje(R.string.adulto_recordatorio_eliminado)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                mutable.update {
                    it.copy(errorRecordatorio = "No se pudo eliminar el recordatorio.")
                }
            }
        }
    }

    /** Abre el detalle desde "Solicitud enviada": al volver se regresa al menú principal. */
    fun detalleDesdeGuardada(id: String) {
        detalle(id)
        savedState["detalleDesdeInicio"] = true
    }

    fun detalle(id: String) {
        savedState["detalleDesdeInicio"] = false
        savedState["seleccion"] = id
        mutable.update { it.copy(seleccionId = id) }
        navegar(Pantalla.DETALLE)
    }

    fun editar() = navegar(Pantalla.FORMULARIO)

    fun volver() {
        if (ui.value.guardando) return
        when (ui.value.pantalla) {
            Pantalla.FORMULARIO -> {
                destinoSalida = Pantalla.INICIO
                mutable.update { it.copy(confirmacion = Confirmacion.SALIR) }
            }
            Pantalla.REVISION -> navegar(Pantalla.FORMULARIO)
            Pantalla.DETALLE ->
                navegar(if (savedState.get<Boolean>("detalleDesdeInicio") == true) Pantalla.INICIO else Pantalla.SOLICITUDES)
            Pantalla.RECORDATORIOS,
            Pantalla.SOLICITUDES -> navegar(Pantalla.AGENDA)
            Pantalla.EDITAR_RECORDATORIO ->
                if (!ui.value.recordatorioGuardando) navegar(Pantalla.RECORDATORIOS)
            else -> navegar(Pantalla.INICIO)
        }
    }

    fun pedirConfirmacion(valor: Confirmacion) {
        mutable.update { it.copy(confirmacion = valor) }
    }

    fun cerrarConfirmacion() {
        mutable.update { it.copy(confirmacion = null) }
    }

    fun confirmar() {
        val accion = ui.value.confirmacion ?: return
        cerrarConfirmacion()
        if (accion == Confirmacion.SALIR) {
            limpiarBorrador()
            navegar(destinoSalida)
            destinoSalida = Pantalla.INICIO
            return
        }
        val id = ui.value.seleccionId ?: return
        if (ui.value.guardando) return
        mutable.update { it.copy(guardando = true) }
        viewModelScope.launch {
            try {
                if (accion == Confirmacion.CANCELAR) repository.cancelar(id)
                else repository.finalizar(id)
                mensaje(
                    if (accion == Confirmacion.CANCELAR) R.string.adulto_cancelada_exito
                    else R.string.adulto_finalizada_exito,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: FalloRemoto) {
                mensaje(
                    if (e.tipo == TipoFalloRemoto.SESION) R.string.adulto_sesion_requerida
                    else R.string.adulto_error_accion,
                )
            } catch (_: Exception) {
                mensaje(R.string.adulto_error_accion)
            } finally {
                mutable.update { it.copy(guardando = false) }
            }
        }
    }

    fun comenzarGrabacion() {
        if (ui.value.guardando || ui.value.grabando) return
        try {
            audio.detenerReproduccion()
            audio.comenzar()
            mutable.update { it.copy(grabando = true, segundos = 0, reproduciendo = false) }
            reloj = viewModelScope.launch {
                repeat(60) {
                    delay(1000)
                    mutable.update { it.copy(segundos = it.segundos + 1) }
                }
                terminarGrabacion()
            }
        } catch (_: Exception) {
            mensaje(R.string.adulto_error_microfono)
        }
    }

    fun terminarGrabacion() {
        if (!ui.value.grabando) return
        reloj?.cancel()
        try {
            val nuevaNota = audio.terminar()
            ui.value.formulario.notaVoz?.let(audio::eliminar)
            cambiarFormulario(ui.value.formulario.copy(notaVoz = nuevaNota))
        } catch (_: Exception) {
            mensaje(R.string.adulto_audio_corto)
        } finally {
            mutable.update { it.copy(grabando = false, segundos = 0) }
        }
    }

    fun cancelarGrabacion() {
        reloj?.cancel()
        audio.descartarGrabacion()
        mutable.update { it.copy(grabando = false, segundos = 0) }
    }

    fun reproducir(nota: NotaVoz) {
        if (ui.value.grabando) return
        if (!audio.existe(nota)) {
            val seleccion = solicitudes.value.find { it.id == ui.value.seleccionId }
            if (seleccion?.audioRemotoId != null) {
                escucharRemoto(seleccion.id)
                return
            }
        }
        if (ui.value.reproduciendo) {
            audio.detenerReproduccion()
            mutable.update { it.copy(reproduciendo = false) }
            return
        }
        try {
            audio.reproducir(nota) { mutable.update { it.copy(reproduciendo = false) } }
            mutable.update { it.copy(reproduciendo = true) }
        } catch (_: Exception) {
            mensaje(R.string.adulto_audio_ausente)
        }
    }

    fun escucharRemoto(id: String) {
        viewModelScope.launch {
            try {
                repository.recuperarAudio(id)?.let(::reproducir)
                    ?: mensaje(R.string.adulto_audio_ausente)
            } catch (e: CancellationException) {
                throw e
            } catch (e: FalloRemoto) {
                mensaje(
                    if (e.tipo == TipoFalloRemoto.SESION) R.string.adulto_sesion_requerida
                    else R.string.adulto_audio_ausente,
                )
            } catch (_: Exception) {
                mensaje(R.string.adulto_audio_ausente)
            }
        }
    }

    fun quitarAudio() {
        audio.detenerReproduccion()
        ui.value.formulario.notaVoz?.let(audio::eliminar)
        cambiarFormulario(ui.value.formulario.copy(notaVoz = null))
        mutable.update { it.copy(reproduciendo = false) }
    }

    fun alIrAlFondo() {
        audio.detenerReproduccion()
        if (ui.value.grabando) {
            reloj?.cancel()
            audio.descartarGrabacion()
            mensaje(R.string.adulto_grabacion_interrumpida)
        }
        mutable.update { it.copy(grabando = false, reproduciendo = false, segundos = 0) }
    }

    private fun limpiarBorrador() {
        alIrAlFondo()
        quitarAudio()
        cambiarFormulario(Formulario())
        operationId = UUID.randomUUID().toString()
        savedState["operationId"] = operationId
        mutable.update { it.copy(errores = ErroresFormulario(), validacionActiva = false) }
    }

    private fun navegar(pantalla: Pantalla) {
        audio.detenerReproduccion()
        savedState["pantalla"] = pantalla.name
        mutable.update { it.copy(pantalla = pantalla, reproduciendo = false) }
    }

    fun mensaje(id: Int) {
        mutable.update { it.copy(mensaje = id) }
    }

    fun mensajeMostrado() {
        mutable.update { it.copy(mensaje = null) }
    }

    override fun onCleared() {
        audio.liberar()
        super.onCleared()
    }
}
