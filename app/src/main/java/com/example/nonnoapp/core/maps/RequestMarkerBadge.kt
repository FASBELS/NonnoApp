package com.example.nonnoapp.core.maps

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import kotlin.math.ceil

internal fun requestMarkerBadge(title: String, density: Float): Bitmap {
    val text =
        TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 13f * density
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
    val label =
        TextUtils.ellipsize(title, text, 100f * density, TextUtils.TruncateAt.END).toString()
    val width = 34f + text.measureText(label) / density
    val bitmap =
        Bitmap.createBitmap(
            ceil(width * density).toInt(),
            ceil(38f * density).toInt(),
            Bitmap.Config.ARGB_8888,
        )
    val canvas = Canvas(bitmap).apply { scale(density, density) }
    val shape =
        Path().apply {
            addRoundRect(1f, 1f, width - 1f, 31f, 12f, 12f, Path.Direction.CW)
            moveTo(width / 2 + 6f, 28f)
            lineTo(width / 2, 38f)
            lineTo(width / 2 - 6f, 28f)
            close()
        }
    val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(18, 91, 169) }
    canvas.drawPath(shape, paint)
    paint.color = Color.WHITE
    canvas.drawCircle(13f, 16f, 3f, paint)
    text.textSize = 13f
    canvas.drawText(label, 23f, 16f - (text.ascent() + text.descent()) / 2f, text)
    return bitmap
}

internal fun currentLocationDot(density: Float): Bitmap {
    val size = ceil(18 * density).toInt().coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val center = size / 2f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    val canvas = Canvas(bitmap)
    canvas.drawCircle(center, center, center - 0.5f, paint)
    paint.color = Color.rgb(36, 128, 225)
    canvas.drawCircle(center, center, center * 0.65f, paint)
    return bitmap
}
