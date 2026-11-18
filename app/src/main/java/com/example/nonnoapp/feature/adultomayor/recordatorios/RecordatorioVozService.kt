package com.example.nonnoapp.feature.adultomayor.recordatorios

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.*
import android.os.*
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.app.ServiceCompat
import com.example.nonnoapp.features.elder.reminders.AgendaDatabase
import com.example.nonnoapp.features.elder.reminders.Recordatorio
import com.example.nonnoapp.features.elder.reminders.RecordatoriosRepository
import com.example.nonnoapp.features.elder.reminders.fechaLegible
import java.util.Locale
import kotlinx.coroutines.*

class RecordatorioVozService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tts: TextToSpeech? = null
    private var wake: PowerManager.WakeLock? = null
    private var actual: Recordatorio? = null
    private var generation = 0
    private var focus: AudioFocusRequest? = null
    private val audio by lazy { getSystemService(AudioManager::class.java) }
    private val attributes =
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
    private val listener = AudioManager.OnAudioFocusChangeListener { cambio ->
        if (
            cambio == AudioManager.AUDIOFOCUS_LOSS ||
                cambio == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
        )
            Handler(Looper.getMainLooper()).post { stopSelf() }
    }

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "DETENER" || intent == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        val owner = intent.getStringExtra("owner")
        val id = intent.getStringExtra("id")

        val placeholder =
            Recordatorio(
                id ?: "",
                owner ?: "",
                "Recordatorio de tu agenda",
                java.time.LocalDateTime.now().toString(),
                0,
            )
        ServiceCompat.startForeground(
            this,
            AvisosRecordatorio.SERVICE_ID,
            AvisosRecordatorio.crear(this, placeholder, true),
            if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            else 0,
        )
        val token = ++generation
        tts?.stop()
        tts?.shutdown()
        tts = null
        scope.launch {
            val row =
                withContext(Dispatchers.IO) {
                    if (
                        id == null ||
                            owner == null ||
                            RecordatoriosRepository.propietarioActivo(
                                this@RecordatorioVozService,
                            ) != owner
                    )
                        null
                    else
                        AgendaDatabase.obtener(this@RecordatorioVozService)
                            .recordatorios()
                            .buscar(id, owner)
                }
            if (token != generation) return@launch
            if (
                row == null ||
                    row.instante != intent.getLongExtra("instante", -1) ||
                    !row.avisado ||
                    !AvisosRecordatorio.permitidos(this@RecordatorioVozService)
            ) {
                stopSelf()
                return@launch
            }
            actual = row
            ServiceCompat.startForeground(
                this@RecordatorioVozService,
                AvisosRecordatorio.SERVICE_ID,
                AvisosRecordatorio.crear(this@RecordatorioVozService, row, true),
                if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                else 0,
            )
            if (Build.VERSION.SDK_INT >= 26) {
                focus?.let { audio.abandonAudioFocusRequest(it) }
                val request =
                    AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                        .setAudioAttributes(attributes)
                        .setOnAudioFocusChangeListener(listener)
                        .build()
                focus = request
                if (audio.requestAudioFocus(request) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                    stopSelf()
                    return@launch
                }
            } else {
                @Suppress("DEPRECATION")
                if (
                    audio.requestAudioFocus(
                        listener,
                        AudioManager.STREAM_ALARM,
                        AudioManager.AUDIOFOCUS_GAIN_TRANSIENT,
                    ) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED
                ) {
                    stopSelf()
                    return@launch
                }
            }
            if (wake?.isHeld != true)
                wake =
                    getSystemService(PowerManager::class.java)
                        .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "nonno:recordatorio")
                        .apply { acquire(45_000) }
            tts =
                TextToSpeech(applicationContext) { status ->
                    Handler(Looper.getMainLooper()).post {
                        if (token != generation) return@post
                        val engine = tts
                        if (
                            status != TextToSpeech.SUCCESS ||
                                engine == null ||
                                engine.setLanguage(Locale.forLanguageTag("es-PE")) <
                                    TextToSpeech.LANG_AVAILABLE
                        ) {
                            stopSelf()
                            return@post
                        }
                        engine.setAudioAttributes(attributes)
                        engine.setSpeechRate(0.85f)
                        engine.setOnUtteranceProgressListener(
                            object : UtteranceProgressListener() {
                                override fun onStart(id: String?) {}

                                override fun onDone(id: String?) {
                                    Handler(Looper.getMainLooper()).post {
                                        if (token == generation) stopSelf()
                                    }
                                }

                                @Deprecated("Platform callback")
                                override fun onError(id: String?) {
                                    onDone(id)
                                }
                            },
                        )
                        if (
                            engine.speak(
                                "Recordatorio. ${row.titulo}. ${row.fechaLegible()}.",
                                TextToSpeech.QUEUE_FLUSH,
                                null,
                                "recordatorio-${row.id}",
                            ) == TextToSpeech.ERROR
                        )
                            stopSelf()
                    }
                }
            delay(40_000)
            if (token == generation) stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        generation++
        tts?.stop()
        tts?.shutdown()
        scope.cancel()
        focus?.let { if (Build.VERSION.SDK_INT >= 26) audio.abandonAudioFocusRequest(it) }
        if (Build.VERSION.SDK_INT < 26) {
            @Suppress("DEPRECATION") audio.abandonAudioFocus(listener)
        }
        if (wake?.isHeld == true) wake?.release()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        actual?.let { row ->
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                if (
                    RecordatoriosRepository.propietarioActivo(applicationContext) ==
                        row.propietarioId &&
                        AgendaDatabase.obtener(applicationContext)
                            .recordatorios()
                            .buscar(row.id, row.propietarioId) == row
                )
                    AvisosRecordatorio.mostrar(applicationContext, row)
            }
        }
        super.onDestroy()
    }
}
