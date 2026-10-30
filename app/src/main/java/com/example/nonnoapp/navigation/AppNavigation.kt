package com.example.nonnoapp.navigation

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.nonnoapp.R
import com.example.nonnoapp.features.auth.presentation.LoginScreen
import com.example.nonnoapp.features.auth.presentation.RegisterScreen
import com.example.nonnoapp.features.auth.presentation.WelcomeScreen
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.example.nonnoapp.MainMenuPlaceholder
import com.example.nonnoapp.volunteer.VolunteerScreen
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import com.example.nonnoapp.emergency.EmergencyContainer
import com.example.nonnoapp.emergency.ui.EmergencyScreen

@Composable
fun AppNavigation(
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val adultDemoIntent = Intent().setClassName(context.packageName, "com.example.nonnoapp.demo.AdultoMayorDemoActivity")
    val adultDemoAvailable = adultDemoIntent.resolveActivity(context.packageManager) != null

    val loginPending = stringResource(
        R.string.login_connection_pending
    )
    val registrationPending = stringResource(
        R.string.registration_connection_pending
    )

    NavHost(
        navController = navController,
        startDestination = AppDestinations.WELCOME,
        modifier = modifier
    ) {
        composable(AppDestinations.WELCOME) {
            WelcomeScreen(
                onEmergencyClick = {
                    navController.navigate(AppDestinations.EMERGENCY) { launchSingleTop = true }
                },
                onVolunteerDemoClick = {
                    navController.navigate(AppDestinations.DEMO_MENU) { launchSingleTop = true }
                },
                onLoginClick = {
                    navController.navigate(AppDestinations.LOGIN) {
                        launchSingleTop = true
                    }
                },
                onRegisterClick = {
                    navController.navigate(AppDestinations.REGISTER) {
                        launchSingleTop = true
                    }
                }
            )
        }

        // The demo remains separate from authentication and does not create a session.
        composable(AppDestinations.DEMO_MENU) {
            Column(Modifier.fillMaxSize()) {
                TextButton(onClick = { navController.popBackStack() }) {
                    Text(stringResource(R.string.back_action))
                }
                MainMenuPlaceholder(
                    onOpenAdultDemo = if (adultDemoAvailable) ({ context.startActivity(adultDemoIntent) }) else null,
                    onOpenVolunteerTest = {
                        navController.navigate(AppDestinations.VOLUNTEER_DEMO) { launchSingleTop = true }
                    },
                    onOpenEmergencyTest = {
                        navController.navigate(AppDestinations.EMERGENCY) { launchSingleTop = true }
                    },
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
            }
        }

        composable(AppDestinations.VOLUNTEER_DEMO) {
            Column(Modifier.fillMaxSize()) {
                TextButton(onClick = { navController.popBackStack() }) {
                    Text(stringResource(R.string.back_to_demo_menu))
                }
                VolunteerScreen(modifier = Modifier.fillMaxWidth().weight(1f))
            }
        }

        // Available without credentials; leaving this route never clears the local emergency data.
        composable(AppDestinations.EMERGENCY) {
            val context = LocalContext.current.applicationContext
            val container = remember(context) { EmergencyContainer.from(context) }
            Column(Modifier.fillMaxSize()) {
                TextButton(onClick = { navController.popBackStack() }) {
                    Text(stringResource(R.string.back_action))
                }
                EmergencyScreen(container = container, modifier = Modifier.fillMaxWidth().weight(1f))
            }
        }

        composable(AppDestinations.LOGIN) {
            LoginScreen(
                onLoginClick = { _, _ ->
                    scope.launch {
                        snackbarHostState.showSnackbar(loginPending)
                    }
                },
                onRegisterClick = {
                    navController.navigate(AppDestinations.REGISTER) {
                        // Conserva bienvenida y evita acumular formularios.
                        popUpTo(AppDestinations.WELCOME)
                        launchSingleTop = true
                    }
                },
                onBackClick = {
                    navController.popBackStack()
                }
            )
        }

        composable(AppDestinations.REGISTER) {
            RegisterScreen(
                onRegisterClick = { _ ->
                    // Solo valida el formulario; todavía no crea cuentas.
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            registrationPending
                        )
                    }
                },
                onLoginClick = {
                    navController.navigate(AppDestinations.LOGIN) {
                        popUpTo(AppDestinations.WELCOME)
                        launchSingleTop = true
                    }
                },
                onBackClick = {
                    navController.popBackStack()
                }
            )
        }
    }
}
