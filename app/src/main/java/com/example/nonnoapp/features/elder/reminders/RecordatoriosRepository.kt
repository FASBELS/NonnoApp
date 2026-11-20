package com.example.nonnoapp.features.elder.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import com.example.nonnoapp.feature.adultomayor.recordatorios.AvisosRecordatorio
import com.example.nonnoapp.feature.adultomayor.recordatorios.RecordatorioReceiver
import com.example.nonnoapp.feature.adultomayor.recordatorios.RecordatorioVozService
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class ProgramacionPendiente(val recordatorio: Recordatorio, cause: Exception) : Exception(cause)

class RecordatoriosRepository(context: Context, val owner: String) {
    init {
        require(owner.isNotBlank())
    }

    private val context = context.applicationContext
    private val dao = AgendaDatabase.obtener(context).recordatorios()
    private val alarmas = ProgramadorRecordatorios(context)
    val recordatorios = dao.observar(owner)

    suspend fun activar() =
        withContext(Dispatchers.IO) {
            lock.withLock {
                val anterior = propietarioActivo(context)
                if (anterior != owner) {
                    anterior?.let { previo ->
                        dao.todos(previo).forEach { alarmas.cancelar(it.id) }
                    }
                    context.stopService(Intent(context, RecordatorioVozService::class.java))
                    preferencias(context).edit().putString("owner", owner).commit()
                }
                restaurarInterno()
            }
        }

    suspend fun guardar(id: String?, titulo: String, fecha: LocalDateTime): Recordatorio =
        withContext(Dispatchers.IO) {
            lock.withLock {
                check(propietarioActivo(context) == owner) {
                    "La sesión cambió. Vuelve a abrir tu agenda."
                }
                RecordatorioValidator.validar(titulo, fecha)?.let {
                    throw IllegalArgumentException(it)
                }
                if (id != null) {
                    val existente = requireNotNull(dao.buscar(id, owner)) { "El recordatorio ya no existe." }
                    require(existente.puedeEditar()) { "El recordatorio ya venció y solo puede eliminarse." }
                }
                val row =
                    Recordatorio(
                        id ?: UUID.randomUUID().toString(),
                        owner,
                        titulo.trim(),
                        fecha.toString(),
                        fecha.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                    )
                dao.guardar(row)
                if (id != null)
                    context.stopService(Intent(context, RecordatorioVozService::class.java))

                try {
                    alarmas.cancelar(row.id)
                    alarmas.programar(row)
                } catch (e: Exception) {
                    throw ProgramacionPendiente(row, e)
                }
                row
            }
        }

    suspend fun eliminar(id: String) =
        withContext(Dispatchers.IO) {
            lock.withLock {
                check(propietarioActivo(context) == owner) { "La sesión cambió." }
                dao.eliminar(id, owner)
                alarmas.cancelar(id)
                context.stopService(Intent(context, RecordatorioVozService::class.java))
            }
        }

    suspend fun restaurar() =
        withContext(Dispatchers.IO) {
            lock.withLock {
                if (propietarioActivo(context) == owner) restaurarInterno()
            }
        }

    private suspend fun restaurarInterno() {
        val ahora = System.currentTimeMillis()
        dao.todos(owner)
            .filter { !it.avisado }
            .forEach { anterior ->
                val instante =
                    LocalDateTime.parse(anterior.fechaLocal)
                        .atZone(ZoneId.systemDefault())
                        .toInstant()
                        .toEpochMilli()
                val row = anterior.copy(instante = instante)
                if (row != anterior) dao.guardar(row)
                alarmas.cancelar(row.id)
                if (instante > ahora) alarmas.programar(row)
                else RecordatorioReceiver.entregar(context, row, false)
            }
    }

    companion object {
        internal val lock = Mutex()

        private fun preferencias(context: Context) =
            context.getSharedPreferences("nonno_agenda_session", Context.MODE_PRIVATE)

        fun propietarioActivo(context: Context): String? =
            preferencias(context).getString("owner", null)

        suspend fun cerrarSesion(context: Context, owner: String) =
            withContext(Dispatchers.IO) {
                lock.withLock {
                    if (propietarioActivo(context) == owner) {
                        preferencias(context).edit().remove("owner").commit()
                        AgendaDatabase.obtener(context).recordatorios().todos(owner).forEach {
                            ProgramadorRecordatorios(context).cancelar(it.id)
                        }
                        context.stopService(Intent(context, RecordatorioVozService::class.java))
                    }
                }
            }
    }
}

class ProgramadorRecordatorios(private val context: Context) {
    private val manager = context.getSystemService(AlarmManager::class.java)

    fun exactasPermitidas() = Build.VERSION.SDK_INT < 31 || manager.canScheduleExactAlarms()

    fun avisosPermitidos() = AvisosRecordatorio.permitidos(context)

    private fun intent(id: String) =
        Intent(context, RecordatorioReceiver::class.java)
            .setAction("NONNO_RECORDATORIO")
            .setData(Uri.parse("nonno://recordatorio/$id"))

    fun programar(row: Recordatorio) {
        var exacta = exactasPermitidas()
        fun pending() =
            PendingIntent.getBroadcast(
                context,
                0,
                intent(row.id)
                    .putExtra("owner", row.propietarioId)
                    .putExtra("instante", row.instante)
                    .putExtra("exacta", exacta),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        if (exacta) {
            try {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, row.instante, pending())
                return
            } catch (_: SecurityException) {
                exacta = false
            }
        }
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, row.instante, pending())
    }

    fun cancelar(id: String) {
        val pending =
            PendingIntent.getBroadcast(
                context,
                0,
                intent(id),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
        pending?.let {
            manager.cancel(it)
            it.cancel()
        }
        NotificationManagerCompat.from(context).cancel(id, 1)
    }
}
