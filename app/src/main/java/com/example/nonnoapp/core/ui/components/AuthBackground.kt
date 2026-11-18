package com.example.nonnoapp.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AuthBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxSize().background(Color.White)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val header =
                Path().apply {
                    moveTo(0f, 0f)
                    lineTo(w, 0f)
                    lineTo(w, h * .13f)
                    cubicTo(w * .65f, h * .07f, w * .3f, h * .23f, 0f, h * .14f)
                    close()
                }
            drawPath(header, Color(0xFFEDF7FF))
            val footer =
                Path().apply {
                    moveTo(0f, h)
                    lineTo(0f, h * .94f)
                    cubicTo(w * .35f, h * .86f, w * .7f, h, w, h * .92f)
                    lineTo(w, h)
                    close()
                }
            drawPath(footer, Color(0xFFE5F3FC))
            val sun = Offset(w * .9f, h * .065f)
            val radius = w * .035f
            drawCircle(Color(0xFFFFD47C), radius, sun)
            repeat(8) { i ->
                val a = i * Math.PI / 4
                drawLine(
                    Color(0xFFFFD47C),
                    sun + Offset(cos(a).toFloat(), sin(a).toFloat()) * (radius * 1.4f),
                    sun + Offset(cos(a).toFloat(), sin(a).toFloat()) * (radius * 1.8f),
                    strokeWidth = w * .005f,
                )
            }

            for (i in 0..2) {
                drawOval(
                    Color(0xFFBCD7CA),
                    Offset(w * (.94f + i * .013f), h * (.12f - i * .015f)),
                    Size(w * .045f, h * .055f),
                )
                drawOval(
                    Color(0xFFBDD9E5),
                    Offset(w * (.01f + i * .035f), h * (.96f - i * .008f)),
                    Size(w * .065f, h * .035f),
                )
            }
        }
        content()
    }
}
