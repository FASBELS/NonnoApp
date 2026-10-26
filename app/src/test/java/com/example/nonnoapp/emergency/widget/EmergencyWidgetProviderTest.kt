package com.example.nonnoapp.emergency.widget

import android.appwidget.AppWidgetManager
import com.example.nonnoapp.emergency.EmergencyActivity
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EmergencyWidgetProviderTest {
    @Test fun widgetClickLaunchesPrivateEmergencyEntryWithActivationAction() {
        val app = RuntimeEnvironment.getApplication()
        val widgets = shadowOf(AppWidgetManager.getInstance(app))
        val id = widgets.createWidget(EmergencyWidgetProvider::class.java, android.R.layout.simple_list_item_1)
        val view = widgets.getViewFor(id)
        val targetId = app.resources.getIdentifier("emergency_widget_activate", "id", app.packageName)
        val button = (if (targetId != 0) view.findViewById<android.view.View>(targetId) else null)
            ?: view.findViewById<android.view.View>(android.R.id.text1)
        assertTrue(requireNotNull(button).performClick())
        val launch = shadowOf(app).nextStartedActivity
        assertEquals(EmergencyActivity::class.java.name, launch.component!!.className)
        assertEquals(EmergencyActivity.ACTION_ACTIVATE, launch.action)
        @Suppress("DEPRECATION")
        val activity = app.packageManager.getActivityInfo(launch.component!!, 0)
        assertFalse(activity.exported)
    }
}
