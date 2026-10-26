package com.example.nonnoapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.example.nonnoapp.ui.theme.NonnoAppTheme
import com.example.nonnoapp.volunteer.VolunteerScreen
import com.example.nonnoapp.maps.LocalMapProvider
import com.example.nonnoapp.maps.maplibre.MapLibreMapProvider
import com.example.nonnoapp.emergency.EmergencyContainer
import com.example.nonnoapp.emergency.ui.EmergencyScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.WHITE, android.graphics.Color.WHITE),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.WHITE, android.graphics.Color.WHITE)
        )
        setContent {
            NonnoAppTheme {
                CompositionLocalProvider(LocalMapProvider provides MapLibreMapProvider) {
                    Scaffold(modifier = Modifier.fillMaxSize(), containerColor = androidx.compose.ui.graphics.Color.White) { innerPadding ->
                        NonnoHome(modifier = Modifier.padding(innerPadding))
                    }
                }
            }
        }
    }
}

@Composable
private fun NonnoHome(modifier: Modifier = Modifier) {
    var showVolunteerTest by rememberSaveable { mutableStateOf(false) }
    var showEmergencyTest by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = showVolunteerTest || showEmergencyTest) {
        showVolunteerTest = false
        showEmergencyTest = false
    }
    if (showVolunteerTest) {
        Column(modifier.fillMaxSize()) {
            TextButton(onClick = { showVolunteerTest = false }, colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF1B73D1))) {
                Text("← Menú principal")
            }
            VolunteerScreen(modifier = Modifier.fillMaxWidth().weight(1f))
        }
    } else if (showEmergencyTest) {
        val context = androidx.compose.ui.platform.LocalContext.current
        val container = remember(context) { EmergencyContainer.from(context.applicationContext) }
        Column(modifier.fillMaxSize()) {
            TextButton(onClick = { showEmergencyTest = false }, colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFC62828))) {
                Text("← Menú principal")
            }
            EmergencyScreen(container = container, modifier = Modifier.fillMaxWidth().weight(1f))
        }
    } else {
        MainMenuPlaceholder(
            onOpenVolunteerTest = { showVolunteerTest = true },
            onOpenEmergencyTest = { showEmergencyTest = true },
            modifier = modifier,
        )
    }
}

@Preview(showBackground = true)
@Composable
fun NonnoHomePreview() {
    NonnoAppTheme {
        NonnoHome()
    }
}
