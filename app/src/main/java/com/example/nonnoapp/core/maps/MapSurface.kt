package com.example.nonnoapp.core.maps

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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp

@Composable
fun MapSurface(
    content: MapContent,
    events: MapEvents = MapEvents(),
    modifier: Modifier = Modifier.fillMaxWidth().height(340.dp),
) {
    if (LocalInspectionMode.current) {
        Box(modifier) { Text("El mapa está disponible al ejecutar la app.") }
        return
    }
    val provider = LocalMapProvider.current
    key(provider) {
        var error by remember { mutableStateOf<String?>(null) }
        Box(modifier) {
            provider.Content(
                content,
                events.copy(
                    onError = {
                        error = it
                        events.onError(it)
                    },
                ),
                Modifier.matchParentSize(),
            )
            if (content.mode == MapMode.SELECT_LOCATION)
                SelectionPin(Modifier.align(Alignment.Center))
        }
        error?.let { com.example.nonnoapp.core.ui.components.SystemNotice(it) }
    }
}

@Composable
private fun SelectionPin(modifier: Modifier) {
    val blue = MaterialTheme.colorScheme.primary

    Canvas(modifier.offset(y = (-20).dp).size(32.dp, 42.dp)) {
        val w = size.width
        val h = size.height
        val pin =
            Path().apply {
                moveTo(w / 2, 41.dp.toPx())
                cubicTo(w * 0.36f, h * 0.74f, w * 0.05f, h * 0.53f, w * 0.05f, h * 0.37f)
                cubicTo(w * 0.05f, -h * 0.09f, w * 0.95f, -h * 0.09f, w * 0.95f, h * 0.37f)
                cubicTo(w * 0.95f, h * 0.53f, w * 0.64f, h * 0.74f, w / 2, 41.dp.toPx())
                close()
            }
        drawPath(pin, blue)
        drawPath(pin, Color.White, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
        drawCircle(Color.White, 4.5.dp.toPx(), Offset(w / 2, h * 0.37f))
    }
}
