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
            val activate = PendingIntent.getActivity(context, id,
                Intent(context, EmergencyActivity::class.java).setAction(EmergencyActivity.ACTION_ACTIVATE)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            // Platform fallback: the UI team owns the final RemoteViews design and can supply
            // emergency_widget + emergency_widget_activate without changing activation logic.
            val layout = context.resources.getIdentifier("emergency_widget", "layout", context.packageName)
            val target = context.resources.getIdentifier("emergency_widget_activate", "id", context.packageName)
            val custom = layout != 0 && target != 0
            val views = RemoteViews(context.packageName, if (custom) layout else android.R.layout.simple_list_item_1)
            val button = if (custom) target else android.R.id.text1
            views.setTextViewText(button, context.getString(R.string.emergency_core_widget_activate))
            views.setContentDescription(button, context.getString(R.string.emergency_core_widget_activate))
            views.setOnClickPendingIntent(button, activate)
            manager.updateAppWidget(id, views)
        }
    }
}
