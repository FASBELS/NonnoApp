package com.example.nonnoapp.maps

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp

/** Provider-independent UI: fixed selection pin, preview and recoverable error. */
@Composable
fun MapSurface(
    content: MapContent,
    events: MapEvents = MapEvents(),
    modifier: Modifier = Modifier.fillMaxWidth().height(340.dp)
) {
    if (LocalInspectionMode.current) {
        Box(modifier) { Text("El mapa está disponible al ejecutar la app.") }
        return
    }
    val provider = LocalMapProvider.current
    key(provider) {
        var error by remember { mutableStateOf<String?>(null) }
        Box(modifier) {
            provider.Content(content, events.copy(onError = { error = it; events.onError(it) }), Modifier.matchParentSize())
            if (content.mode == MapMode.SELECT_LOCATION) SelectionPin(Modifier.align(Alignment.Center))
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun SelectionPin(modifier: Modifier) {
    // The bottom tip coincides with the center of the native camera viewport.
    Canvas(modifier.offset(y = (-28).dp).size(44.dp, 56.dp)) {
        val w = size.width
        val h = size.height
        val pin = Path().apply {
            moveTo(w / 2, h)
            cubicTo(w * 0.38f, h * 0.76f, 0f, h * 0.50f, 0f, h * 0.36f)
            cubicTo(0f, -h * 0.12f, w, -h * 0.12f, w, h * 0.36f)
            cubicTo(w, h * 0.50f, w * 0.62f, h * 0.76f, w / 2, h)
            close()
        }
        drawPath(pin, Color(0xFFB3261E))
        drawCircle(Color.White, w * 0.16f, Offset(w / 2, h * 0.34f))
    }
}
