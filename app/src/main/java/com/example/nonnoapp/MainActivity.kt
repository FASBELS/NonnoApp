package com.example.nonnoapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.example.nonnoapp.app.navigation.AppNavigation
import com.example.nonnoapp.core.maps.LocalMapProvider
import com.example.nonnoapp.core.maps.google.GoogleMapsProvider
import com.example.nonnoapp.core.maps.maplibre.MapLibreMapProvider
import com.example.nonnoapp.core.ui.theme.NonnoAppTheme

class MainActivity : ComponentActivity() {
    private fun openEmergency(source: android.content.Intent) {
        val app = application as NonnoApplication
        val user = app.sessions.remembered()?.user ?: return
        if (user.role != "VOLUNTEER" || source.getStringExtra("emergency_owner") != user.id) return
        val id = source.getStringExtra("emergency_alert") ?: return
        com.example.nonnoapp.features.emergency.data.ReceivedAlerts(app, user.id).requestOpen(id)
        app.pushChanges.tryEmit("emergency:$id")
    }
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openEmergency(intent)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openEmergency(intent)
        enableEdgeToEdge(
            statusBarStyle =
                SystemBarStyle.light(android.graphics.Color.WHITE, android.graphics.Color.WHITE),
            navigationBarStyle =
                SystemBarStyle.light(android.graphics.Color.WHITE, android.graphics.Color.WHITE),
        )
        val mapProvider =
            if (BuildConfig.GOOGLE_MAPS_CONFIGURED) GoogleMapsProvider else MapLibreMapProvider
        setContent {
            NonnoAppTheme {
                CompositionLocalProvider(LocalMapProvider provides mapProvider) {
                    val snackbarHostState = remember { SnackbarHostState() }
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        snackbarHost = { com.example.nonnoapp.core.ui.components.SystemNoticeHost(hostState = snackbarHostState) },
                        contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
                    ) { innerPadding ->
                        AppNavigation(
                            snackbarHostState = snackbarHostState,
                            modifier =
                                Modifier.fillMaxSize()
                                    .padding(innerPadding)
                                    .consumeWindowInsets(innerPadding),
                        )
                    }
                }
            }
        }
    }
}
