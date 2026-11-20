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
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
                        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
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
