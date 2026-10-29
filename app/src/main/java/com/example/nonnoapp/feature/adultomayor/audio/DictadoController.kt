package com.example.nonnoapp.feature.adultomayor.audio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class DictadoController(private val context: Context, private val resultado: (String) -> Unit, private val error: () -> Unit) {
    private var recognizer: SpeechRecognizer? = null
    private val mutable = MutableStateFlow(false)
    val escuchando = mutable.asStateFlow()
    fun iniciar() {
        if (mutable.value) return
        if (!SpeechRecognizer.isRecognitionAvailable(context)) { error(); return }
        try {
            if (recognizer == null) recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {}
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}
                    override fun onError(error: Int) { if (mutable.value) { mutable.value = false; this@DictadoController.error() } }
                    override fun onResults(results: Bundle?) {
                        if (!mutable.value) return
                        mutable.value = false
                        val texto = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                        if (texto.isNullOrBlank()) error() else resultado(texto)
                    }
                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }
            mutable.value = true
            recognizer?.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-PE")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            })
        } catch (_: Exception) { mutable.value = false; error() }
    }
    fun detener() { recognizer?.cancel(); mutable.value = false }
    fun cerrar() { detener(); recognizer?.destroy(); recognizer = null }
}
