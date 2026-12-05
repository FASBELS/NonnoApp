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

internal fun categoryStyle(title: String): Pair<Int, Int> = when (title.lowercase(java.util.Locale.ROOT)) {
    "alimentos", "compras" -> com.example.nonnoapp.R.drawable.adulto_alimentos to 0xFFC17600.toInt()
    "medicinas" -> com.example.nonnoapp.R.drawable.adulto_medicinas to 0xFF464D82.toInt()
    "servicios" -> com.example.nonnoapp.R.drawable.adulto_servicios to 0xFF357448.toInt()
    "compañía", "compania" -> com.example.nonnoapp.R.drawable.adulto_compania to 0xFF876A09.toInt()
    else -> com.example.nonnoapp.R.drawable.adulto_otro to 0xFF256C80.toInt()
}

internal fun requestMarkerBadge(context: android.content.Context, title: String, density: Float): Bitmap {
    val (resource, color) = categoryStyle(title)
    val bitmap = Bitmap.createBitmap((48*density).toInt().coerceAtLeast(1), (56*density).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap).apply { scale(density, density) }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    canvas.drawCircle(24f,24f,23f,paint)
    canvas.drawPath(Path().apply { moveTo(16f,42f); lineTo(24f,55f); lineTo(32f,42f); close() },paint)
    androidx.core.content.ContextCompat.getDrawable(context, resource)?.mutate()?.let {
        it.setTint(Color.WHITE)
        it.setBounds(10,10,38,38)
        it.draw(canvas)
    }
    return bitmap
}

internal fun emergencyMarkerBadge(density: Float): Bitmap {
    val bitmap = Bitmap.createBitmap((48 * density).toInt().coerceAtLeast(1), (56 * density).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap).apply { scale(density, density) }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(197, 35, 42) }
    canvas.drawCircle(24f, 24f, 23f, paint)
    canvas.drawPath(Path().apply { moveTo(16f, 42f); lineTo(24f, 55f); lineTo(32f, 42f); close() }, paint)
    paint.color = Color.WHITE
    paint.textAlign = Paint.Align.CENTER
    paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    paint.textSize = 30f
    canvas.drawText("!", 24f, 35f, paint)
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
