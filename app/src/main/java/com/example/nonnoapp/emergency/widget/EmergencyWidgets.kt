package com.example.nonnoapp.emergency.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.Toast
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.nonnoapp.NonnoApplication
import com.example.nonnoapp.features.emergency.EmergencyContainer
import com.example.nonnoapp.features.emergency.domain.OrigenAlerta
import com.example.nonnoapp.features.emergency.sendAlert
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.nonnoapp.R
import com.example.nonnoapp.emergency.EmergencyActivity
import com.example.nonnoapp.features.emergency.presentation.EmergencyEntry

class EmergencyAlertWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != SEND_ALERT) {
            super.onReceive(context, intent)
            return
        }
        val app = context.applicationContext as NonnoApplication
        val owner = app.elderId()
        if (owner == null) {
            Toast.makeText(app, "Inicia sesión como adulto mayor en NONNO.", Toast.LENGTH_LONG).show()
            return
        }
        val work = OneTimeWorkRequestBuilder<WidgetAlertWorker>()
            .setInputData(workDataOf("owner" to owner, "tap" to System.currentTimeMillis()))
            .apply {
                if (Build.VERSION.SDK_INT >= 31)
                    setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            }.build()
        // Sin requisito de red: el SMS también debe funcionar sin datos.
        WorkManager.getInstance(app).enqueueUniqueWork("widget-alert-$owner", ExistingWorkPolicy.KEEP, work)
        Toast.makeText(app, "Procesando aviso…", Toast.LENGTH_SHORT).show()
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = RemoteViews(context.packageName, R.layout.emergency_alert_widget)
        val send = PendingIntent.getBroadcast(
            context, 0, Intent(context, EmergencyAlertWidget::class.java).setAction(SEND_ALERT),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_send_alert, send)
        manager.updateAppWidget(ids, views)
    }
}

private const val SEND_ALERT = "com.example.nonnoapp.widget.SEND_ALERT"
private fun NonnoApplication.elderId() = sessions.remembered()?.user?.takeIf { it.role == "ELDER" }?.id

class WidgetAlertWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as NonnoApplication
        val owner = inputData.getString("owner") ?: return Result.failure()
        if (owner != app.elderId()) return Result.failure()
        // No repetir una alerta interrumpida ni enviar un toque antiguo al reiniciar.
        val age = System.currentTimeMillis() - inputData.getLong("tap", 0L)
        val message = try {
            if (runAttemptCount > 0 || age !in 0L until 60_000L) {
                "Aviso sin confirmar. Revisa Emergencia en NONNO."
            } else {
                EmergencyContainer.from(app, owner).sendAlert(OrigenAlerta.WIDGET).message
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            "No se pudo confirmar el aviso. Revisa Emergencia en NONNO."
        }
        withContext(Dispatchers.Main) { Toast.makeText(app, message, Toast.LENGTH_LONG).show() }
        return Result.success()
    }
}

class EmergencyCallsWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = RemoteViews(context.packageName, R.layout.emergency_calls_widget)
        views.setOnClickPendingIntent(R.id.widget_call_primary, entry(context, EmergencyEntry.CALL))
        views.setOnClickPendingIntent(R.id.widget_open_services, entry(context, EmergencyEntry.SERVICES))
        manager.updateAppWidget(ids, views)
    }
}

private fun entry(context: Context, entry: EmergencyEntry): PendingIntent =
    PendingIntent.getActivity(
        context, entry.ordinal,
        Intent(context, EmergencyActivity::class.java)
            .setAction(EmergencyActivity.actionFor(entry))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
