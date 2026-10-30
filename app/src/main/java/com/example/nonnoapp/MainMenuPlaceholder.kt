package com.example.nonnoapp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Temporary entry point, to be replaced by the teammate responsible for app navigation. */
@Composable
internal fun MainMenuPlaceholder(
    onOpenVolunteerTest: () -> Unit,
    onOpenEmergencyTest: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenAdultDemo: (() -> Unit)? = null,
) {
    Surface(modifier.fillMaxSize(), color = Color.White, contentColor = Color(0xFF09265E)) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp, androidx.compose.ui.Alignment.CenterVertically)) {
            Text("NONNO", style = MaterialTheme.typography.headlineLarge)
            Text("Menú principal provisional", style = MaterialTheme.typography.titleMedium)
            Text("Selecciona una opción para continuar.", color = Color(0xFF53617E))
            if (onOpenAdultDemo != null) {
                Button(onClick = onOpenAdultDemo, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32), contentColor = Color.White)) {
                    Text("Probar módulo del adulto mayor")
                }
                Text("La prueba del adulto mayor guarda las solicitudes en este dispositivo.", color = Color(0xFF53617E))
            }
            Button(onClick = onOpenVolunteerTest, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B73D1), contentColor = Color.White)) {
                Text("Probar módulo del voluntario")
            }
            Button(onClick = onOpenEmergencyTest, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828), contentColor = Color.White)) {
                Text("🚨 Emergencia")
            }
        }
    }
}
