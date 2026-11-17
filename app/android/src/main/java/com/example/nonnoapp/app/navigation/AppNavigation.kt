package com.example.nonnoapp.app.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.nonnoapp.NonnoApplication
import com.example.nonnoapp.core.session.AccountSession
import com.example.nonnoapp.features.auth.presentation.LoginScreen
import com.example.nonnoapp.features.auth.presentation.RegisterScreen
import com.example.nonnoapp.features.auth.presentation.WelcomeScreen
import com.example.nonnoapp.features.emergency.EmergencyContainer
import com.example.nonnoapp.features.emergency.presentation.EmergencyScreen
import kotlinx.coroutines.launch

@Composable
fun AppNavigation(
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val app = context.applicationContext as com.example.nonnoapp.NonnoApplication
    val session by app.sessions.session.collectAsState()
    var authenticating by remember { mutableStateOf(false) }

    LaunchedEffect(session?.user?.id) {
        if (app.sessions.current() != null)
            navController.navigate("community") {
                popUpTo(AppDestinations.WELCOME)
                launchSingleTop = true
            }
    }
    fun logout() {
        app.closeLocalSession()
        navController.navigate(AppDestinations.WELCOME) {
            popUpTo(navController.graph.id)
            launchSingleTop = true
        }
    }
    fun authenticate(block: suspend () -> com.example.nonnoapp.core.session.AccountSession) {
        if (authenticating) return
        authenticating = true
        scope.launch {
            try {
                app.sessions.save(block())
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                snackbarHostState.showSnackbar(e.message ?: "No se pudo conectar con el servidor")
            } finally {
                authenticating = false
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = AppDestinations.WELCOME,
        modifier = modifier,
    ) {
        composable("community") {
            val active = session?.takeIf { it.expiresAt > System.currentTimeMillis() }
            if (active != null)
                ConnectedCommunityScreen(
                    app,
                    active,
                    ::logout,
                    {
                        navController.navigate(AppDestinations.EMERGENCY) { launchSingleTop = true }
                    },
                )
            else LaunchedEffect(Unit) { logout() }
        }
        composable(AppDestinations.WELCOME) {
            WelcomeScreen(
                onEmergencyClick = {
                    navController.navigate(AppDestinations.EMERGENCY) { launchSingleTop = true }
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
                },
            )
        }

        composable(AppDestinations.EMERGENCY) {
            val context = LocalContext.current.applicationContext
            val container = remember(context) { EmergencyContainer.from(context) }
            EmergencyScreen(
                container = container,
                modifier = Modifier.fillMaxSize(),
                onExit = { navController.popBackStack() },
            )
        }

        composable(AppDestinations.LOGIN) {
            LoginScreen(
                onLoginClick = { email, password ->
                    authenticate { app.api.login(email, password) }
                },
                onRegisterClick = {
                    navController.navigate(AppDestinations.REGISTER) {
                        popUpTo(AppDestinations.WELCOME)
                        launchSingleTop = true
                    }
                },
                onBackClick = {
                    navController.popBackStack()
                },
            )
        }

        composable(AppDestinations.REGISTER) {
            RegisterScreen(
                onRegisterClick = { form -> authenticate { app.api.register(form) } },
                onLoginClick = {
                    navController.navigate(AppDestinations.LOGIN) {
                        popUpTo(AppDestinations.WELCOME)
                        launchSingleTop = true
                    }
                },
                onBackClick = {
                    navController.popBackStack()
                },
            )
        }
    }
}
