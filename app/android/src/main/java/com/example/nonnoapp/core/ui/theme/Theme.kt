package com.example.nonnoapp.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val NonnoColors =
    lightColorScheme(
        primary = NonnoBlue,
        onPrimary = Color.White,
        secondary = NonnoNavy,
        tertiary = NonnoGold,
        background = Color.White,
        surface = Color.White,
        onSurface = NonnoNavy,
        onBackground = NonnoNavy,
        onSurfaceVariant = Color(0xFF5C6B80),
        outline = Color(0xFFD0DAE6),
    )

@Composable
fun NonnoAppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = NonnoColors, typography = Typography, content = content)
}
