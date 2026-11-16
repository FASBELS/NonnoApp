package com.example.nonnoapp.volunteer

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** The team's reference is an explicitly light design, independent of device night mode. */
@Composable
internal fun VolunteerAppearance(content: @Composable () -> Unit) {
    val view = LocalView.current
    DisposableEffect(view) {
        val previous = if (Build.VERSION.SDK_INT >= 29) view.isForceDarkAllowed else false
        if (Build.VERSION.SDK_INT >= 29) view.isForceDarkAllowed = false
        onDispose { if (Build.VERSION.SDK_INT >= 29) view.isForceDarkAllowed = previous }
    }
    val colors = lightColorScheme(
        primary = Color(0xFF1B73D1), onPrimary = Color.White,
        primaryContainer = Color(0xFFE8F4FF), onPrimaryContainer = Color(0xFF0A2C68),
        secondary = Color(0xFF38765D), secondaryContainer = Color(0xFFE3F0E7), onSecondaryContainer = Color(0xFF285740),
        tertiary = Color(0xFF8D631D), tertiaryContainer = Color(0xFFFFEDC8), onTertiaryContainer = Color(0xFF775018),
        surface = Color.White, onSurface = Color(0xFF09265E), onSurfaceVariant = Color(0xFF53617E),
        surfaceVariant = Color(0xFFF0F7FD), onBackground = Color(0xFF09265E),
        background = Color.White, outline = Color(0xFFB9CDE5), outlineVariant = Color(0xFFDCE7F4)
    )
    val base = MaterialTheme.typography
    MaterialTheme(colorScheme = colors, typography = base.copy(
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, letterSpacing = (-0.5).sp),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 30.sp),
        bodyLarge = base.bodyLarge.copy(fontSize = 20.sp, lineHeight = 28.sp),
        bodyMedium = base.bodyMedium.copy(fontSize = 18.sp, lineHeight = 25.sp),
        bodySmall = base.bodySmall.copy(fontSize = 18.sp, lineHeight = 25.sp),
        labelMedium = base.labelMedium.copy(fontSize = 18.sp, lineHeight = 25.sp),
        labelSmall = base.labelSmall.copy(fontSize = 18.sp, lineHeight = 25.sp),
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 18.sp)
    ), content = content)
}
