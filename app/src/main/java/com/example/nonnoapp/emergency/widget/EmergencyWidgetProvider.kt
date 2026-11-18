package com.example.nonnoapp.emergency.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.nonnoapp.R
import com.example.nonnoapp.emergency.EmergencyActivity

class EmergencyWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            val activate =
                PendingIntent.getActivity(
                    context,
                    id,
                    Intent(context, EmergencyActivity::class.java)
                        .setAction(EmergencyActivity.ACTION_ACTIVATE)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            val views = RemoteViews(context.packageName, R.layout.emergency_widget)
            views.setTextViewText(
                R.id.emergency_widget_activate,
                context.getString(R.string.emergency_core_widget_activate),
            )
            views.setContentDescription(
                R.id.emergency_widget_root,
                context.getString(R.string.emergency_widget_content_description),
            )
            views.setOnClickPendingIntent(R.id.emergency_widget_root, activate)
            views.setOnClickPendingIntent(R.id.emergency_widget_activate, activate)
            manager.updateAppWidget(id, views)
        }
    }
}
