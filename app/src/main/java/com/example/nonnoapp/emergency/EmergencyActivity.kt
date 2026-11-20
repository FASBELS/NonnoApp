package com.example.nonnoapp.emergency

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.nonnoapp.core.ui.theme.NonnoAppTheme
import com.example.nonnoapp.features.emergency.EmergencyContainer
import com.example.nonnoapp.features.emergency.presentation.EmergencyScreen
import java.util.UUID

class EmergencyActivity : ComponentActivity() {
    private var activationRequest by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        activationRequest =
            savedInstanceState?.getString(REQUEST_STATE)
                ?: if (savedInstanceState == null && intent.action == ACTION_ACTIVATE)
                    UUID.randomUUID().toString()
                else null
        val container = EmergencyContainer.from(this)
        setContent {
            NonnoAppTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
                ) { padding ->
                    EmergencyScreen(
                        container,
                        Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding),
                        activationRequest,
                        onExit = { finish() },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == ACTION_ACTIVATE) activationRequest = UUID.randomUUID().toString()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(REQUEST_STATE, activationRequest)
        super.onSaveInstanceState(outState)
    }

    companion object {
        const val ACTION_ACTIVATE = "com.example.nonnoapp.emergency.ACTIVATE"
        private const val REQUEST_STATE = "emergency.widgetRequest"
    }
}
