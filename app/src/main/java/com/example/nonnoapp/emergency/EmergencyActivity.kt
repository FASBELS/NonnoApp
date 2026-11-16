package com.example.nonnoapp.emergency

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.nonnoapp.emergency.ui.EmergencyScreen
import com.example.nonnoapp.core.ui.theme.NonnoAppTheme
import java.util.UUID

/** Private, session-independent widget entry into the same Compose UI used by the app menu. */
class EmergencyActivity : ComponentActivity() {
    private var activationRequest by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        activationRequest = savedInstanceState?.getString(REQUEST_STATE)
            ?: if (savedInstanceState == null && intent.action == ACTION_ACTIVATE) UUID.randomUUID().toString() else null
        val container = EmergencyContainer.from(this)
        setContent {
            NonnoAppTheme {
                Scaffold(Modifier.fillMaxSize()) { padding ->
                    EmergencyScreen(container, Modifier.padding(padding), activationRequest, onExit = { finish() })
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
