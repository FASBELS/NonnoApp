package com.example.nonnoapp.features.elder.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun AdultoMayorBackdrop(modifier: Modifier = Modifier, showIllustrations: Boolean = true) {
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        val top =
            Path().apply {
                moveTo(0f, 0f)
                lineTo(w, 0f)
                lineTo(w, h * .105f)
                cubicTo(w * .72f, h * .075f, w * .33f, h * .205f, 0f, h * .135f)
                close()
            }
        drawPath(top, Color(0xFFEDF7FF))

        val softLayer =
            Path().apply {
                moveTo(0f, h * .045f)
                cubicTo(w * .16f, h * .075f, w * .12f, h * .19f, w * .38f, h * .155f)
                cubicTo(w * .24f, h * .205f, w * .08f, h * .23f, 0f, h * .19f)
                close()
            }
        drawPath(softLayer, Color(0xFFE3F1FC))

        val bottom =
            Path().apply {
                moveTo(0f, h)
                lineTo(0f, h * .965f)
                cubicTo(w * .33f, h * .915f, w * .68f, h * .995f, w, h * .94f)
                lineTo(w, h)
                close()
            }
        drawPath(bottom, Color(0xFFE8F4FB))

        if (!showIllustrations) return@Canvas

        val sun = Offset(w - 31.dp.toPx(), 30.dp.toPx())
        val radius = 11.dp.toPx()
        drawCircle(Color(0xFFFFD47C), radius, sun)
        repeat(8) { index ->
            val angle = index * Math.PI / 4
            val direction = Offset(cos(angle).toFloat(), sin(angle).toFloat())
            drawLine(
                color = Color(0xFFFFD47C),
                start = sun + direction * (radius * 1.35f),
                end = sun + direction * (radius * 1.75f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        drawLeaves(Offset(w - 3.dp.toPx(), h * .16f), 31.dp.toPx())
        repeat(3) { index ->
            drawOval(
                color = Color(0xFFBDD9E5),
                topLeft = Offset((5 + index * 15).dp.toPx(), h - (18 + index * 5).dp.toPx()),
                size = Size(24.dp.toPx(), 14.dp.toPx()),
            )
        }
    }
}

private fun DrawScope.drawLeaves(base: Offset, length: Float) {
    listOf(-52f, -24f, 8f).forEachIndexed { index, degrees ->
        rotate(degrees, pivot = base) {
            val leaf =
                Path().apply {
                    moveTo(base.x, base.y)
                    cubicTo(
                        base.x - length * .35f,
                        base.y - length * .42f,
                        base.x - length * .23f,
                        base.y - length,
                        base.x,
                        base.y - length,
                    )
                    cubicTo(
                        base.x + length * .30f,
                        base.y - length * .68f,
                        base.x + length * .20f,
                        base.y - length * .18f,
                        base.x,
                        base.y,
                    )
                    close()
                }
            drawPath(leaf, listOf(Color(0xFFCADCBF), Color(0xFFB9D5CE), Color(0xFFA8C9BC))[index])
            drawLine(
                Color.White.copy(alpha = .65f),
                base,
                Offset(base.x, base.y - length * .82f),
                1.dp.toPx(),
            )
        }
    }
}
