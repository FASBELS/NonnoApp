package com.example.nonnoapp.features.volunteer.presentation

import android.media.MediaPlayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

@Composable
internal fun VolunteerVoiceNote(audioId: String, download: suspend (String, File) -> Unit) {
    val cache = LocalContext.current.cacheDir
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var file by remember { mutableStateOf<File?>(null) }
    var loadAttempt by remember { mutableStateOf<Any?>(null) }
    val loading = loadAttempt != null
    var playing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    var duration by remember { mutableIntStateOf(0) }
    var position by remember { mutableIntStateOf(0) }
    var scrubPosition by remember { mutableStateOf<Float?>(null) }
    var seeking by remember { mutableStateOf(false) }

    fun release() {
        player?.release()
        player = null
        file?.delete()
        file = null
        loadAttempt = null
        playing = false
        duration = 0
        position = 0
        scrubPosition = null
        seeking = false
    }

    fun fail() {
        release()
        error = true
    }

    fun seek(target: Int) {
        val current = player ?: return
        val destination = target.coerceIn(0, duration)
        try {
            current.seekTo(destination)
            seeking = true
            position = destination
        } catch (_: IllegalStateException) {
            fail()
        }
    }

    DisposableEffect(audioId) { onDispose { release() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { release() }

    LaunchedEffect(loadAttempt) {
        val attempt = loadAttempt ?: return@LaunchedEffect
        val target = File(cache, "volunteer_voice_${UUID.randomUUID()}.m4a")
        var keptByPlayer = false
        try {
            download(audioId, target)
            if (loadAttempt !== attempt) return@LaunchedEffect
            val current = MediaPlayer()
            player = current
            file = target
            current.setDataSource(target.absolutePath)
            current.setOnPreparedListener { prepared ->
                if (player === prepared) {
                    runCatching {
                        duration = prepared.duration
                        check(duration > 0)
                        prepared.start()
                        playing = true
                        loadAttempt = null
                    }
                        .onFailure { fail() }
                }
            }
            current.setOnSeekCompleteListener { updated ->
                if (player === updated) seeking = false
            }
            current.setOnCompletionListener { completed ->
                if (player === completed) {
                    position = duration
                    seeking = false
                    playing = false
                }
            }
            current.setOnErrorListener { failed, _, _ ->
                if (player === failed) fail()
                true
            }
            current.prepareAsync()
            keptByPlayer = true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            fail()
        } finally {
            if (!keptByPlayer) target.delete()
        }
    }

    LaunchedEffect(player, playing) {
        while (playing) {
            if (!seeking) {
                val current = player ?: break
                try {
                    position = current.currentPosition.coerceIn(0, duration)
                } catch (_: IllegalStateException) {
                    fail()
                    break
                }
            }
            delay(200)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Nota de voz", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        val shownPosition = scrubPosition?.toInt() ?: position
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = { seek(position - 10_000) },
                enabled = duration > 0,
                contentPadding = PaddingValues(horizontal = 4.dp),
                modifier = Modifier.semantics { contentDescription = "Retroceder 10 segundos" },
            ) {
                Text("−10 s")
            }
            Button(
                onClick = {
                    val current = player
                    when {
                        loading -> release()
                        current == null -> {
                            error = false
                            loadAttempt = Any()
                        }
                        else ->
                            try {
                                if (playing) {
                                    current.pause()
                                    playing = false
                                } else {
                                    if (position >= duration) seek(0)
                                    if (player === current) {
                                        current.start()
                                        playing = true
                                    }
                                }
                            } catch (_: IllegalStateException) {
                                fail()
                            }
                    }
                },
                shape = VolunteerControlShape,
                colors = if (loading) com.example.nonnoapp.core.ui.components.nonnoDestructiveButtonColors()
                    else ButtonDefaults.buttonColors(),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
            ) {
                Text(
                    when {
                        loading -> "Cancelar"
                        playing -> "Pausar"
                        else -> "Reproducir"
                    },
                )
            }
            TextButton(
                onClick = { seek(position + 10_000) },
                enabled = duration > 0,
                contentPadding = PaddingValues(horizontal = 4.dp),
                modifier = Modifier.semantics { contentDescription = "Avanzar 10 segundos" },
            ) {
                Text("+10 s")
            }
        }
        Slider(
            value = shownPosition.toFloat(),
            onValueChange = { scrubPosition = it },
            onValueChangeFinished = {
                scrubPosition?.let { seek(it.toInt()) }
                scrubPosition = null
            },
            enabled = duration > 0,
            valueRange = 0f..duration.coerceAtLeast(1).toFloat(),
            modifier = Modifier.fillMaxWidth().semantics {
                contentDescription = "Posición de la nota de voz"
            },
        )
        val total = if (duration > 0) formatVoiceTime(duration) else "–:––"
        Text(
            "${formatVoiceTime(shownPosition)} / $total",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (loading) Text("Cargando nota de voz…", style = MaterialTheme.typography.bodySmall)
        if (error)
            Text(
                "No se pudo reproducir la nota de voz. Inténtalo de nuevo.",
                color = MaterialTheme.colorScheme.error,
            )
    }
}

private fun formatVoiceTime(milliseconds: Int): String {
    val seconds = milliseconds / 1_000
    return String.format(Locale.getDefault(), "%d:%02d", seconds / 60, seconds % 60)
}
