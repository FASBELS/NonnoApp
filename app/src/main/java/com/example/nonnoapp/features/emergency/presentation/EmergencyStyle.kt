package com.example.nonnoapp.features.emergency.presentation

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val EmergencyRed = Color(0xFFA92D2B)

internal val EmergencyRedDark = Color(0xFF80221F)

internal val EmergencyRedSurface = Color(0xFFF9EFEB)

internal val EmergencyAmber = Color(0xFF805B26)

internal val EmergencyAmberLight = Color(0xFFF4EDE0)

internal val EmergencyGreen = Color(0xFF355F4C)

internal val EmergencyGreenLight = Color(0xFFEDF2EC)

internal val EmergencyBlue = Color(0xFF196FC8)

internal val EmergencyBlueLight = Color(0xFFE3EEFE)

internal val EmergencyTextPrimary = Color(0xFF09265E)

internal val EmergencyTextSecondary = Color(0xFF53617E)

internal val EmergencyWhite = Color(0xFFFFFFFF)

internal val EmergencyBackground = Color(0xFFF0F7FD)

internal val EmergencyOutline = Color(0xFFB9CDE5)

@Composable
internal fun EmergencyAppearance(content: @Composable () -> Unit) {
    val view = LocalView.current
    DisposableEffect(view) {
        val previous = if (Build.VERSION.SDK_INT >= 29) view.isForceDarkAllowed else false
        if (Build.VERSION.SDK_INT >= 29) view.isForceDarkAllowed = false
        onDispose { if (Build.VERSION.SDK_INT >= 29) view.isForceDarkAllowed = previous }
    }
    val colors =
        lightColorScheme(
            primary = EmergencyBlue,
            onPrimary = Color.White,
            primaryContainer = EmergencyBlueLight,
            onPrimaryContainer = Color(0xFF0A2C68),
            secondary = EmergencyAmber,
            secondaryContainer = EmergencyAmberLight,
            onSecondaryContainer = Color(0xFF5D3700),
            tertiary = EmergencyGreen,
            tertiaryContainer = EmergencyGreenLight,
            onTertiaryContainer = Color(0xFF1B5E20),
            surface = EmergencyWhite,
            onSurface = EmergencyTextPrimary,
            onSurfaceVariant = EmergencyTextSecondary,
            surfaceVariant = EmergencyBackground,
            background = EmergencyBackground,
            onBackground = EmergencyTextPrimary,
            outline = EmergencyOutline,
            outlineVariant = Color(0xFFE0E0E0),
            surfaceContainer = EmergencyWhite,
            surfaceContainerHigh = EmergencyWhite,
            surfaceContainerHighest = EmergencyBackground,
            error = Color(0xFFB71C1C),
            onError = Color.White,
        )
    val base = MaterialTheme.typography
    MaterialTheme(
        colorScheme = colors,
        shapes =
            Shapes(
                extraSmall = RoundedCornerShape(6.dp),
                small = RoundedCornerShape(8.dp),
                medium = RoundedCornerShape(12.dp),
                large = RoundedCornerShape(16.dp),
                extraLarge = RoundedCornerShape(20.dp),
            ),
        typography =
            base.copy(
                headlineLarge =
                    base.headlineLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 30.sp,
                        lineHeight = 36.sp,
                    ),
                titleLarge =
                    base.titleLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 23.sp,
                        lineHeight = 29.sp,
                    ),
                titleMedium =
                    base.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 20.sp,
                        lineHeight = 26.sp,
                    ),
                bodyLarge = base.bodyLarge.copy(fontSize = 18.sp, lineHeight = 26.sp),
                bodyMedium = base.bodyMedium.copy(fontSize = 16.sp, lineHeight = 23.sp),
                labelLarge =
                    base.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 17.sp,
                        lineHeight = 24.sp,
                    ),
            ),
        content = {
            CompositionLocalProvider(
                LocalContentColor provides EmergencyTextPrimary,
                content = content,
            )
        },
    )
}
