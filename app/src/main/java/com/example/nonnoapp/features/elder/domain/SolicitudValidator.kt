package com.example.nonnoapp.features.elder.domain

enum class ErrorCampo {
    CATEGORIA_REQUERIDA,
    DESCRIPCION_REQUERIDA,
    DESCRIPCION_CORTA,
    DESCRIPCION_LARGA,
    REFERENCIA_REQUERIDA,
    REFERENCIA_CORTA,
    REFERENCIA_LARGA,
    CONSENTIMIENTO_REQUERIDO,
    TEXTO_INVALIDO,
    AUDIO_INVALIDO,
    UBICACION_REQUERIDA,
}

data class ErroresFormulario(
    val categoria: ErrorCampo? = null,
    val descripcion: ErrorCampo? = null,
    val referencia: ErrorCampo? = null,
    val consentimiento: ErrorCampo? = null,
) {
    val esValido: Boolean
        get() = listOf(categoria, descripcion, referencia, consentimiento).all { it == null }
}

object SolicitudValidator {
    const val MAX_DESCRIPCION = 1000
    const val MAX_REFERENCIA = 200
    const val MAX_AUDIO_MS = 60_000L

    fun validar(input: NuevaSolicitud): ErroresFormulario {
        val texto = input.descripcion.trim()
        val referencia = input.referencia.trim()
        val audio = input.notaVoz
        val errorDescripcion =
            when {
                audio != null &&
                    (audio.duracionMs !in 1000L..MAX_AUDIO_MS ||
                        !audio.archivo.matches(Regex("[A-Za-z0-9_-]+\\.m4a"))) ->
                    ErrorCampo.AUDIO_INVALIDO
                texto.isEmpty() && audio == null -> ErrorCampo.DESCRIPCION_REQUERIDA
                texto.isNotEmpty() && texto.length < 10 -> ErrorCampo.DESCRIPCION_CORTA
                texto.length > MAX_DESCRIPCION -> ErrorCampo.DESCRIPCION_LARGA
                tieneControles(texto) -> ErrorCampo.TEXTO_INVALIDO
                else -> null
            }
        return ErroresFormulario(
            categoria = if (input.categoria == null) ErrorCampo.CATEGORIA_REQUERIDA else null,
            descripcion = errorDescripcion,
            referencia =
                when {
                    (input.latitud == null) != (input.longitud == null) -> ErrorCampo.TEXTO_INVALIDO
                    input.latitud?.let { !it.isFinite() || it !in -90.0..90.0 } == true ->
                        ErrorCampo.TEXTO_INVALIDO
                    input.longitud?.let { !it.isFinite() || it !in -180.0..180.0 } == true ->
                        ErrorCampo.TEXTO_INVALIDO
                    referencia.isEmpty() && input.latitud == null -> ErrorCampo.REFERENCIA_REQUERIDA
                    else -> validarReferenciaOpcional(referencia)
                },
            consentimiento =
                if (!input.consentimiento) ErrorCampo.CONSENTIMIENTO_REQUERIDO else null,
        )
    }

    fun validarReferenciaOpcional(valor: String): ErrorCampo? {
        val referencia = valor.trim()
        return when {
            referencia.isEmpty() -> null
            referencia.length < 5 -> ErrorCampo.REFERENCIA_CORTA
            referencia.length > MAX_REFERENCIA -> ErrorCampo.REFERENCIA_LARGA
            tieneControles(referencia) -> ErrorCampo.TEXTO_INVALIDO
            else -> null
        }
    }

    private fun tieneControles(text: String) = text.any {
        it.isISOControl() && it != '\n' && it != '\t'
    }
}
