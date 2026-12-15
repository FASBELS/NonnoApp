package com.example.nonnoapp.app.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.NavBackStackEntry
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.nonnoapp.NonnoApplication
import com.example.nonnoapp.core.network.CommunityApiException
import com.example.nonnoapp.core.session.AccountSession
import com.example.nonnoapp.features.auth.presentation.LoginScreen
import com.example.nonnoapp.features.auth.presentation.RegisterScreen
import com.example.nonnoapp.features.auth.presentation.RegistrationForm
import com.example.nonnoapp.features.auth.presentation.WelcomeScreen
import com.example.nonnoapp.features.emergency.EmergencyContainer
import com.example.nonnoapp.features.emergency.presentation.EmergencyScreen
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun AppNavigation(
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val app = context.applicationContext as NonnoApplication
    var authenticatingEntry by remember { mutableStateOf<NavBackStackEntry?>(null) }
    var authentication by remember { mutableStateOf<Job?>(null) }
    val backStackEntry by navController.currentBackStackEntryAsState()

    fun enterCommunity() {
        navController.navigate("community") {
            popUpTo(AppDestinations.WELCOME)
            launchSingleTop = true
        }
    }
    LaunchedEffect(backStackEntry) {
        if (
            backStackEntry?.destination?.route in
                setOf(AppDestinations.WELCOME, AppDestinations.LOGIN, AppDestinations.REGISTER) &&
                app.sessions.remembered() != null
        ) {
            enterCommunity()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (navController.currentDestination?.route == AppDestinations.LOGIN) {
            authentication?.cancel()
        }
    }
    fun logout() {
        app.closeLocalSession()
        navController.navigate(AppDestinations.WELCOME) {
            popUpTo(navController.graph.id)
            launchSingleTop = true
        }
    }
    fun authenticate(entry: NavBackStackEntry, block: suspend () -> AccountSession) {
        if (authenticatingEntry != null) return
        authenticatingEntry = entry
        snackbarHostState.currentSnackbarData?.dismiss()
        authentication = scope.launch {
            try {
                val session = block()
                if (navController.currentBackStackEntry != entry) return@launch
                app.sessions.save(session)
                enterCommunity()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (navController.currentBackStackEntry == entry) {
                    val message =
                        when (e) {
                            is CommunityApiException -> e.message.orEmpty()
                            is IOException ->
                                "No pudimos conectar con NONNO. Revisa tu conexión y vuelve a intentarlo."
                            else -> "No se pudo completar el acceso. Inténtalo nuevamente."
                        }
                    scope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar(message)
                    }
                }
            } finally {
                authenticatingEntry = null
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = AppDestinations.WELCOME,
        enterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180)) + androidx.compose.animation.slideInHorizontally { it / 12 } },
        exitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(140)) },
        popEnterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180)) },
        popExitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(140)) + androidx.compose.animation.slideOutHorizontally { it / 12 } },
        modifier = modifier,
    ) {
        composable("community") {
            val session by app.sessions.session.collectAsState()
            val active = session?.takeIf { app.sessions.remembered() != null }
            if (active != null)
                ConnectedCommunityScreen(
                    app,
                    active,
                    ::logout,
                    {
                        if (app.sessions.remembered()?.user?.role == "ELDER") {
                            navController.navigate(AppDestinations.EMERGENCY) { launchSingleTop = true }
                        }
                    },
                )
            else LaunchedEffect(Unit) { logout() }
        }
        composable(AppDestinations.WELCOME) {
            WelcomeScreen(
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
            val session by app.sessions.session.collectAsState()
            val account = session?.user
            if (account?.role != "ELDER" || app.sessions.remembered() == null) {
                LaunchedEffect(Unit) { navController.popBackStack() }
                return@composable
            }
            val context = LocalContext.current.applicationContext
            val container = remember(context, account.id) { EmergencyContainer.from(context, account.id) }
            EmergencyScreen(
                container = container,
                owner = account.id,
                modifier = Modifier.fillMaxSize(),
                onExit = { navController.popBackStack() },
            )
        }

        composable(AppDestinations.LOGIN) { entry ->
            DisposableEffect(entry) {
                onDispose {
                    if (authenticatingEntry == entry) authentication?.cancel()
                }
            }
            LoginScreen(
                onLoginClick = { email, password ->
                    authenticate(entry) { app.api.login(email, password) }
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
                authenticating = authenticatingEntry == entry,
            )
        }

        composable(AppDestinations.REGISTER) { entry ->
            var pending by remember { mutableStateOf<RegistrationForm?>(null) }
            pending?.let { form ->
                EmailCodeDialog(form.email, app.api, demoDni = form.demoDni, onDismiss = { pending = null }) { code ->
                    pending = null
                    authenticate(entry) { app.api.register(form.copy(verificationCode = code)) }
                }
            }
            RegisterScreen(
                lookupDni = app.api::demoIdentity,
                onRegisterClick = { form -> if (authenticatingEntry == null) pending = form },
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
