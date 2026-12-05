package com.example.nonnoapp.emergency

import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.nonnoapp.MainActivity
import com.example.nonnoapp.features.volunteer.presentation.VolunteerBottomNavigation
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VolunteerNavigationStyleTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test
    fun onlyOneTabIsSelectedWhenMovingBetweenAlertsTasksAndExplore() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    var page by remember { mutableIntStateOf(0) }
                    androidx.compose.material3.MaterialTheme {
                        VolunteerBottomNavigation(
                            assigned = page == 1, busy = false,
                            onExplore = { page = 0 }, onTasks = { page = 1 },
                            onAlerts = { page = 2 }, alertsSelected = page == 2,
                        )
                    }
                }
            }
            compose.onNodeWithText("Explorar").assertIsSelected()
            compose.onNodeWithText("Mis alertas").performClick().assertIsSelected()
            compose.onNodeWithText("Explorar").assertIsNotSelected()
            compose.onNodeWithText("Mis tareas").assertIsNotSelected()
            compose.onNodeWithText("Mis tareas").performClick().assertIsSelected()
            compose.onNodeWithText("Mis alertas").assertIsNotSelected()
            compose.onNodeWithText("Explorar").performClick().assertIsSelected()
        }
    }
}
