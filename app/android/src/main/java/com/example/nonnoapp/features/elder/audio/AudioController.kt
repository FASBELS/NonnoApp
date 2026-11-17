package com.example.nonnoapp.features.elder.audio

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import com.example.nonnoapp.features.elder.domain.NotaVoz
import java.io.File
import java.util.UUID

interface AudioController {
    fun comenzar()

    fun terminar(): NotaVoz

    fun descartarGrabacion()

    fun reproducir(nota: NotaVoz, alTerminar: () -> Unit)

    fun detenerReproduccion()

    fun existe(nota: NotaVoz): Boolean

    fun eliminar(nota: NotaVoz)

    fun liberar()
}

class AndroidAudioController(context: Context, private val directorio: File) : AudioController {
    private val appContext = context.applicationContext
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var archivoActual: File? = null
    private var inicio = 0L

    @Suppress("DEPRECATION")
    override fun comenzar() {
        detenerReproduccion()
        descartarGrabacion()
        check(directorio.exists() || directorio.mkdirs())
        val file = File(directorio, "nota_${UUID.randomUUID()}.m4a")
        archivoActual = file
        val nuevo = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(appContext) else MediaRecorder()
        recorder = nuevo
        try {
            nuevo.setAudioSource(MediaRecorder.AudioSource.MIC)
            nuevo.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            nuevo.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            nuevo.setAudioEncodingBitRate(64_000)
            nuevo.setAudioSamplingRate(44_100)
            nuevo.setOutputFile(file.absolutePath)
            nuevo.prepare()
            nuevo.start()
            inicio = android.os.SystemClock.elapsedRealtime()
        } catch (e: Exception) {
            descartarGrabacion()
            throw e
        }
    }

    override fun terminar(): NotaVoz {
        val actual = checkNotNull(recorder)
        val file = checkNotNull(archivoActual)
        try {
            actual.stop()
            val duracion = android.os.SystemClock.elapsedRealtime() - inicio
            check(duracion >= 1000 && file.length() > 0)
            return NotaVoz(file.name, duracion.coerceAtMost(60_000))
        } catch (e: Exception) {
            file.delete()
            throw e
        } finally {
            actual.release()
            recorder = null
            archivoActual = null
        }
    }

    override fun descartarGrabacion() {
        try {
            recorder?.stop()
        } catch (_: RuntimeException) {}
        recorder?.release()
        recorder = null
        archivoActual?.delete()
        archivoActual = null
    }

    override fun reproducir(nota: NotaVoz, alTerminar: () -> Unit) =
        reproducirArchivo(nota.archivo) { alTerminar() }

    internal fun reproducirArchivo(nombre: String, alTerminar: (Boolean) -> Unit) {
        detenerReproduccion()
        val file = archivoSeguro(nombre)
        check(file.isFile && file.length() > 0)
        val nuevo = MediaPlayer()
        player = nuevo
        try {
            nuevo.setDataSource(file.absolutePath)
            nuevo.setOnCompletionListener {
                detenerReproduccion()
                alTerminar(true)
            }
            nuevo.setOnErrorListener { _, _, _ ->
                detenerReproduccion()
                alTerminar(false)
                true
            }
            nuevo.prepare()
            nuevo.start()
        } catch (e: Exception) {
            detenerReproduccion()
            throw e
        }
    }

    private fun archivoSeguro(nombre: String): File {
        require(nombre.matches(Regex("[A-Za-z0-9_-]+\\.m4a")))
        return File(directorio, nombre)
    }

    override fun existe(nota: NotaVoz) = runCatching {
        archivoSeguro(nota.archivo).let { it.isFile && it.length() > 0 }
    }
        .getOrDefault(false)

    override fun eliminar(nota: NotaVoz) {
        archivoSeguro(nota.archivo).delete()
    }

    override fun detenerReproduccion() {
        player?.release()
        player = null
    }

    override fun liberar() {
        descartarGrabacion()
        detenerReproduccion()
    }
}
