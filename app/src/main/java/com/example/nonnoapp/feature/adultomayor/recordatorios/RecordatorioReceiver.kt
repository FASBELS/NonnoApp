package com.example.nonnoapp.feature.adultomayor.recordatorios

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.nonnoapp.R
import com.example.nonnoapp.features.elder.reminders.AgendaDatabase
import com.example.nonnoapp.features.elder.reminders.Recordatorio
import com.example.nonnoapp.features.elder.reminders.RecordatoriosRepository
import com.example.nonnoapp.features.elder.reminders.fechaLegible
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.withLock

class RecordatorioReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val owner = RecordatoriosRepository.propietarioActivo(context) ?: return@launch
                if (intent.action == "NONNO_RECORDATORIO") {
                    RecordatoriosRepository.lock.withLock {
                        if (intent.getStringExtra("owner") != owner) return@withLock
                        val id = intent.data?.lastPathSegment ?: return@withLock
                        val row =
                            AgendaDatabase.obtener(context).recordatorios().buscar(id, owner)
                                ?: return@withLock
                        if (row.instante == intent.getLongExtra("instante", -1))
                            entregar(context, row, intent.getBooleanExtra("exacta", false))
                    }
                } else if (
                    intent.action in
                        setOf(
                            Intent.ACTION_BOOT_COMPLETED,
                            Intent.ACTION_TIME_CHANGED,
                            Intent.ACTION_TIMEZONE_CHANGED,
                            Intent.ACTION_MY_PACKAGE_REPLACED,
                            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
                        )
                ) {
                    RecordatoriosRepository(context, owner).restaurar()
                }
            } catch (e: Exception) {
                android.util.Log.e(
                    "NonnoAgenda",
                    "No se pudo procesar la alarma; se recuperará al abrir la agenda",
                    e,
                )
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        internal suspend fun entregar(context: Context, row: Recordatorio, vozAutomatica: Boolean) {
            if (RecordatoriosRepository.propietarioActivo(context) != row.propietarioId) return
            // Keep the reminder pending when Android prevents us from displaying it.
            // Opening the agenda after permissions return can then deliver it once.
            if (!AvisosRecordatorio.permitidos(context)) return
            val dao = AgendaDatabase.obtener(context).recordatorios()
            if (
                dao.reclamar(row.id, row.propietarioId, row.instante, System.currentTimeMillis()) !=
                    1
            )
                return
            AvisosRecordatorio.mostrar(context, row)

            if (vozAutomatica)
                try {
                    ContextCompat.startForegroundService(
                        context,
                        AvisosRecordatorio.vozIntent(context, row),
                    )
                } catch (_: IllegalStateException) {} catch (_: SecurityException) {}
        }
    }
}

internal object AvisosRecordatorio {
    const val CANAL = "nonno_recordatorios_v1"
    const val SERVICE_ID = 4201

    fun permitidos(context: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 26 ||
                context
                    .getSystemService(NotificationManager::class.java)
                    .getNotificationChannel(CANAL)
                    ?.importance != NotificationManager.IMPORTANCE_NONE)

    fun vozIntent(context: Context, row: Recordatorio) =
        Intent(context, RecordatorioVozService::class.java)
            .setData(Uri.parse("nonno://voz/${row.id}"))
            .putExtra("id", row.id)
            .putExtra("owner", row.propietarioId)
            .putExtra("instante", row.instante)

    fun crear(context: Context, row: Recordatorio, hablando: Boolean = false): Notification {
        if (Build.VERSION.SDK_INT >= 26) {
            context
                .getSystemService(NotificationManager::class.java)
                .createNotificationChannel(
                    NotificationChannel(
                            CANAL,
                            "Recordatorios de mi agenda",
                            NotificationManager.IMPORTANCE_HIGH,
                        )
                        .apply {
                            description = "Avisos de fecha y hora de tus recordatorios personales"
                            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
                        },
                )
        }
        val launch =
            context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
                putExtra("abrir_recordatorios", true)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        val builder =
            NotificationCompat.Builder(context, CANAL)
                .setSmallIcon(R.drawable.adulto_agenda)
                .setContentTitle(row.titulo)
                .setContentText(row.fechaLegible())
                .setStyle(NotificationCompat.BigTextStyle().bigText(row.fechaLegible()))
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setOnlyAlertOnce(true)
                .setAutoCancel(!hablando)
        launch?.let {
            builder.setContentIntent(
                PendingIntent.getActivity(
                    context,
                    43,
                    it,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
        }
        val accion =
            if (hablando) Intent(context, RecordatorioVozService::class.java).setAction("DETENER")
            else vozIntent(context, row)
        val pending =
            if (hablando)
                PendingIntent.getService(
                    context,
                    42,
                    accion,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            else if (Build.VERSION.SDK_INT >= 26)
                PendingIntent.getForegroundService(
                    context,
                    0,
                    accion,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            else
                PendingIntent.getService(
                    context,
                    0,
                    accion,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
        builder.addAction(0, if (hablando) "Detener lectura" else "Escuchar recordatorio", pending)
        return builder.build()
    }

    fun mostrar(context: Context, row: Recordatorio) {
        if (!permitidos(context)) return
        try {
            NotificationManagerCompat.from(context).notify(row.id, 1, crear(context, row))
        } catch (_: SecurityException) {}
    }
}
