package com.example.nonnoapp.emergency.ui

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// ── Emergency palette ──────────────────────────────────────────────────────────
// High-contrast colours for elderly users. Text is always dark-on-light or
// white-on-dark with WCAG AA contrast ratios.

/** Deep red used for the main panic button and critical headers. */
internal val EmergencyRed = Color(0xFFC62828)
/** Darker red for pressed state. */
internal val EmergencyRedDark = Color(0xFF8E0000)
/** Very light tint behind cards and surfaces. */
internal val EmergencyRedSurface = Color(0xFFFFF0F0)
/** Amber for warnings and non-critical alerts. */
internal val EmergencyAmber = Color(0xFFFF8F00)
/** Light amber tint for warning containers. */
internal val EmergencyAmberLight = Color(0xFFFFF3E0)
/** Green confirmation colour. */
internal val EmergencyGreen = Color(0xFF2E7D32)
/** Light green tint for success containers. */
internal val EmergencyGreenLight = Color(0xFFE8F5E9)
/** Dark navy for body text – same family as volunteer. */
internal val EmergencyTextPrimary = Color(0xFF1A1A2E)
/** Secondary text for labels and hints. */
internal val EmergencyTextSecondary = Color(0xFF5A6178)
/** Card / surface white. */
internal val EmergencyWhite = Color(0xFFFFFFFF)
/** Background off-white for contrast. */
internal val EmergencyBackground = Color(0xFFFAFAFA)
/** Border / outline for cards and inputs. */
internal val EmergencyOutline = Color(0xFFD0D0D0)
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
        primary = EmergencyRed,
        onPrimary = Color.White,
        primaryContainer = EmergencyRedSurface,
        onPrimaryContainer = EmergencyRedDark,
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
        error = Color(0xFFB71C1C),
        onError = Color.White,
    )
    val base = MaterialTheme.typography
    MaterialTheme(
        colorScheme = colors,
        typography = base.copy(
            // Larger sizes for elderly readability.
            headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.ExtraBold, fontSize = 30.sp),
            titleLarge = base.titleLarge.copy(fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, letterSpacing = (-0.5).sp),
            titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
            bodyLarge = base.bodyLarge.copy(fontSize = 18.sp),
            bodyMedium = base.bodyMedium.copy(fontSize = 16.sp),
            labelLarge = base.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 18.sp),
        ),
        content = content,
    )
}
