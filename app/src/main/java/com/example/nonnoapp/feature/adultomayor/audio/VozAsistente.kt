package com.example.nonnoapp.feature.adultomayor.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class VozAsistente(context: Context) {
    private var engine: TextToSpeech? = null
    private var disponible = false
    private val mutable = MutableStateFlow(false)
    val leyendo = mutable.asStateFlow()
    init {
        engine = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val tts = engine
                val language = tts?.setLanguage(Locale.forLanguageTag("es-PE")) ?: TextToSpeech.LANG_NOT_SUPPORTED
                disponible = language >= TextToSpeech.LANG_AVAILABLE
                tts?.setSpeechRate(0.85f)
            }
        }
        engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) { mutable.value = true }
            override fun onDone(id: String?) { mutable.value = false }
            @Deprecated("Platform callback") override fun onError(id: String?) { mutable.value = false }
        })
    }
    fun leer(texto: String): Boolean {
        if (!disponible || texto.isBlank()) return false
        return engine?.speak(texto.take(TextToSpeech.getMaxSpeechInputLength()), TextToSpeech.QUEUE_FLUSH, null, "nonno-pantalla") == TextToSpeech.SUCCESS
    }
    fun detener() { engine?.stop(); mutable.value = false }
    fun cerrar() { detener(); engine?.shutdown(); engine = null; disponible = false }
}
