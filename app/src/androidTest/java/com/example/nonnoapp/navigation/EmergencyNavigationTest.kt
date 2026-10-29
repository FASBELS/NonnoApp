package com.example.nonnoapp.navigation

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.nonnoapp.MainActivity
import com.example.nonnoapp.R
import com.example.nonnoapp.emergency.EmergencyContainer
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Merge regression: authentication navigation and the session-free emergency entry coexist. */
@RunWith(AndroidJUnit4::class)
class EmergencyNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun welcomeAndDemoMenuOpenRealEmergencyAndReturnWithoutLogin() {
        val activity = compose.activity
        val emergency = activity.getString(R.string.emergency_core_open)
        val login = activity.getString(R.string.login_action)
        val demo = activity.getString(R.string.volunteer_demo_action)

        compose.onNodeWithText(emergency).performScrollTo().performClick()
        awaitEmergency()
        assertFalse(EmergencyContainer.from(activity).demonstration)
        pressBack()
        compose.onNodeWithText(login).assertExists()

        compose.onNodeWithText(demo).performScrollTo().performClick()
        compose.onNodeWithText("🚨 Emergencia").performClick()
        awaitEmergency()
        pressBack()
        compose.onNodeWithText("Probar módulo del voluntario").assertExists()
        pressBack()

        compose.onNodeWithText(login).performScrollTo().performClick()
        compose.onNodeWithText(activity.getString(R.string.login_description)).assertExists()
        pressBack()
        compose.onNodeWithText(activity.getString(R.string.register_action)).performScrollTo().performClick()
        compose.onNodeWithText(activity.getString(R.string.register_description)).assertExists()
    }

    private fun awaitEmergency() {
        compose.waitUntil(15_000) {
            compose.onAllNodesWithContentDescription("Botón de pánico: enviar alerta de emergencia").fetchSemanticsNodes().isNotEmpty()
        }
    }
}
