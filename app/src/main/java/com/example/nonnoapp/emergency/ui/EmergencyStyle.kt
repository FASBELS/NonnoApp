package com.example.nonnoapp.emergency.ui

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp

// ── Emergency palette ──────────────────────────────────────────────────────────
// High-contrast colours for elderly users. Text is always dark-on-light or
// white-on-dark with WCAG AA contrast ratios.

/** Deep red used for the main panic button and critical headers. */
internal val EmergencyRed = Color(0xFFA92D2B)
/** Darker red for pressed state. */
internal val EmergencyRedDark = Color(0xFF80221F)
/** Very light tint behind cards and surfaces. */
internal val EmergencyRedSurface = Color(0xFFF9EFEB)
/** Amber for warnings and non-critical alerts. */
internal val EmergencyAmber = Color(0xFF805B26)
/** Light amber tint for warning containers. */
internal val EmergencyAmberLight = Color(0xFFF4EDE0)
/** Green confirmation colour. */
internal val EmergencyGreen = Color(0xFF355F4C)
/** Light green tint for success containers. */
internal val EmergencyGreenLight = Color(0xFFEDF2EC)
/** Dark navy for body text – same family as volunteer. */
internal val EmergencyTextPrimary = Color(0xFF292D2A)
/** Secondary text for labels and hints. */
internal val EmergencyTextSecondary = Color(0xFF62675F)
/** Card / surface white. */
internal val EmergencyWhite = Color(0xFFFFFFFF)
/** Background off-white for contrast. */
internal val EmergencyBackground = Color(0xFFF7F5F0)
/** Border / outline for cards and inputs. */
internal val EmergencyOutline = Color(0xFFDADDD4)
/** Demonstration banner background. */
internal val DemoBannerBackground = Color(0xFFFFF8E1)
/** Demonstration banner text. */
internal val DemoBannerText = Color(0xFF6D4C00)

/**
 * Wraps content in the emergency-specific light theme. Forces light mode on
 * API 29+ to ensure consistent contrast for elderly users, same pattern as
 * [com.example.nonnoapp.volunteer.VolunteerAppearance].
 */
@Composable
internal fun EmergencyAppearance(content: @Composable () -> Unit) {
    val view = LocalView.current
    DisposableEffect(view) {
        val previous = if (Build.VERSION.SDK_INT >= 29) view.isForceDarkAllowed else false
        if (Build.VERSION.SDK_INT >= 29) view.isForceDarkAllowed = false
        onDispose { if (Build.VERSION.SDK_INT >= 29) view.isForceDarkAllowed = previous }
    }
    val colors = lightColorScheme(
        primary = EmergencyGreen,
        onPrimary = Color.White,
        primaryContainer = EmergencyGreenLight,
        onPrimaryContainer = Color(0xFF203F30),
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
        shapes = Shapes(
            extraSmall = RoundedCornerShape(6.dp), small = RoundedCornerShape(8.dp),
            medium = RoundedCornerShape(12.dp), large = RoundedCornerShape(16.dp),
            extraLarge = RoundedCornerShape(20.dp),
        ),
        typography = base.copy(
            // Larger sizes for elderly readability.
            headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 36.sp),
            titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 23.sp, lineHeight = 29.sp),
            titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
            bodyLarge = base.bodyLarge.copy(fontSize = 18.sp, lineHeight = 26.sp),
            bodyMedium = base.bodyMedium.copy(fontSize = 16.sp, lineHeight = 23.sp),
            labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 24.sp),
        ),
        content = { CompositionLocalProvider(LocalContentColor provides EmergencyTextPrimary, content = content) },
    )
}
