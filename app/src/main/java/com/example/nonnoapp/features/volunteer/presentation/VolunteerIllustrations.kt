package com.example.nonnoapp.features.volunteer.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun VolunteerCanvaHeader() {
    Box(Modifier.fillMaxWidth().height(96.dp)) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            drawPath(
                Path().apply {
                    moveTo(0f, 0f)
                    lineTo(w, 0f)
                    lineTo(w, h * .65f)
                    cubicTo(w * .70f, h * .34f, w * .29f, h * 1.05f, 0f, h * .78f)
                    close()
                },
                Color(0xFFF0F8FF),
            )
            drawPath(
                Path().apply {
                    moveTo(0f, h * .10f)
                    cubicTo(w * .10f, h * .18f, w * .13f, h * .70f, w * .37f, h * .58f)
                    cubicTo(w * .19f, h * .78f, w * .07f, h * .99f, 0f, h * .89f)
                    close()
                },
                Color(0xFFDFEFFF),
            )
            val sun = Offset(w - 42.dp.toPx(), 38.dp.toPx())
            val r = 12.dp.toPx()
            drawCircle(Color(0xFFFFD184), r, sun)
            repeat(8) { index ->
                val angle = index * Math.PI / 4
                val from = sun + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * (r * 1.4f)
                val to = sun + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * (r * 1.8f)
                drawLine(Color(0xFFFFCE7C), from, to, 2.dp.toPx(), StrokeCap.Round)
            }
            leaves(Offset(w - 20.dp.toPx(), h * .95f), 52.dp.toPx())
        }
        Column(
            Modifier.align(Alignment.TopCenter).padding(top = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TogetherMark(Modifier.size(38.dp))
            Text(
                "NONNO",
                color = Color(0xFF08265F),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 19.sp,
                lineHeight = 20.sp,
            )
            Text("siempre cerca", color = Color(0xFF6A80A6), fontSize = 10.sp, lineHeight = 12.sp)
        }
    }
}

@Composable
internal fun TogetherMark(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawCircle(Color(0xFF2387E8), w * .075f, Offset(w * .35f, h * .16f))
        drawCircle(Color(0xFFFFBF55), w * .075f, Offset(w * .66f, h * .16f))
        drawPath(
            Path().apply {
                moveTo(w * .49f, h * .91f)
                cubicTo(w * .15f, h * .72f, w * .06f, h * .45f, w * .24f, h * .33f)
                cubicTo(w * .34f, h * .26f, w * .45f, h * .34f, w * .50f, h * .44f)
                cubicTo(w * .38f, h * .37f, w * .28f, h * .43f, w * .30f, h * .56f)
                cubicTo(w * .32f, h * .70f, w * .40f, h * .82f, w * .49f, h * .91f)
                close()
            },
            Color(0xFF2387E8),
        )
        drawPath(
            Path().apply {
                moveTo(w * .51f, h * .91f)
                cubicTo(w * .85f, h * .72f, w * .94f, h * .45f, w * .76f, h * .33f)
                cubicTo(w * .66f, h * .26f, w * .55f, h * .34f, w * .50f, h * .44f)
                cubicTo(w * .62f, h * .37f, w * .72f, h * .43f, w * .70f, h * .56f)
                cubicTo(w * .68f, h * .70f, w * .60f, h * .82f, w * .51f, h * .91f)
                close()
            },
            Color(0xFFFFBF55),
        )
    }
}

private fun DrawScope.leaves(base: Offset, length: Float) {
    listOf(-55f, -24f, 13f, 38f).forEachIndexed { index, angle ->
        rotate(angle, base) {
            val leaf =
                Path().apply {
                    moveTo(base.x, base.y)
                    cubicTo(
                        base.x - length * .48f,
                        base.y - length * .48f,
                        base.x - length * .29f,
                        base.y - length * 1.04f,
                        base.x,
                        base.y - length,
                    )
                    cubicTo(
                        base.x + length * .25f,
                        base.y - length * .77f,
                        base.x + length * .19f,
                        base.y - length * .20f,
                        base.x,
                        base.y,
                    )
                    close()
                }
            drawPath(
                leaf,
                listOf(Color(0xFFCADCBF), Color(0xFFA8C9BC), Color(0xFF8AB4AC), Color(0xFFB9D5CE))[
                    index],
            )
            drawLine(
                Color.White.copy(alpha = .55f),
                base,
                Offset(base.x, base.y - length * .85f),
                1.dp.toPx(),
            )
        }
    }
}
