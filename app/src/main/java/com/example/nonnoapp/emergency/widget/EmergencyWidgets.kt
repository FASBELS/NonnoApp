package com.example.nonnoapp.emergency.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.nonnoapp.R
import com.example.nonnoapp.emergency.EmergencyActivity
import com.example.nonnoapp.features.emergency.presentation.EmergencyEntry

class EmergencyAlertWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = RemoteViews(context.packageName, R.layout.emergency_alert_widget)
        views.setOnClickPendingIntent(R.id.widget_send_alert, entry(context, EmergencyEntry.ALERT))
        manager.updateAppWidget(ids, views)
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
