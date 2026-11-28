package com.example.nonnoapp.emergency

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.example.nonnoapp.MainActivity
import com.example.nonnoapp.NonnoApplication
import com.example.nonnoapp.core.ui.theme.NonnoAppTheme
import com.example.nonnoapp.features.emergency.EmergencyContainer
import com.example.nonnoapp.features.emergency.presentation.EmergencyEntry
import com.example.nonnoapp.features.emergency.presentation.EmergencyEntryRequest
import com.example.nonnoapp.features.emergency.presentation.EmergencyScreen
import java.util.UUID

class EmergencyActivity : ComponentActivity() {
    private var request by mutableStateOf<EmergencyEntryRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val entry = intent.action?.let(::entryFor) ?: run { finish(); return }
        request = EmergencyEntryRequest(savedInstanceState?.getString("entry_id") ?: UUID.randomUUID().toString(), entry, intent.getStringExtra("contact_request"))
        val app = application as NonnoApplication
        val owner = app.sessions.remembered()?.user?.takeIf { it.role == "ELDER" }?.id
        if (owner == null) {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
            finish()
            return
        }
        if (intent.getStringExtra("contact_owner")?.let { it != owner } == true) { finish(); return }
        val container = EmergencyContainer.from(this, owner)
        enableEdgeToEdge()
        setContent {
            val session by app.sessions.session.collectAsState()
            if (session?.user?.id == owner && app.sessions.remembered() != null) {
                NonnoAppTheme {
                    Scaffold(contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)) { padding ->
                        EmergencyScreen(
                            container = container,
                            owner = owner,
                            modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding),
                            onExit = { finish() },
                            entryRequest = request,
                        )
                    }
                }
            } else LaunchedEffect(Unit) { finish() }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val entry = intent.action?.let(::entryFor) ?: return
        val owner = (application as NonnoApplication).sessions.remembered()?.user?.id
        if (intent.getStringExtra("contact_owner")?.let { it != owner } == true) return
        setIntent(intent)
        request = EmergencyEntryRequest(UUID.randomUUID().toString(), entry, intent.getStringExtra("contact_request"))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("entry_id", request?.id)
        super.onSaveInstanceState(outState)
    }

    companion object {
        fun actionFor(entry: EmergencyEntry): String = "com.example.nonnoapp.emergency.${entry.name}"

        private fun entryFor(action: String): EmergencyEntry? =
            EmergencyEntry.entries.firstOrNull { actionFor(it) == action }
    }
}
