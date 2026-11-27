package com.example.nonnoapp.features.volunteer.presentation

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.nonnoapp.R
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val VolunteerControlShape = RoundedCornerShape(12.dp)
internal val VolunteerFieldShape = RoundedCornerShape(4.dp)
internal val VolunteerCardShape = RoundedCornerShape(18.dp)
internal val VolunteerDisabledFill = Color(0xFFE4E6EB)

@Composable
internal fun volunteerOutline(enabled: Boolean = true) =
    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (enabled) 1f else .65f))

@Composable
internal fun volunteerButtonColors() =
    ButtonDefaults.buttonColors(
        disabledContainerColor = VolunteerDisabledFill,
        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )

@Composable
internal fun volunteerFieldColors() =
    OutlinedTextFieldDefaults.colors(unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant)

@Composable
internal fun VolunteerWaves() {
    Image(
        painterResource(R.drawable.volunteer_waves), null,
        Modifier.fillMaxWidth().height(180.dp), contentScale = ContentScale.FillBounds,
    )
}

@Composable
internal fun VolunteerBack(
    onClick: () -> Unit,
    enabled: Boolean = true,
    label: String? = null,
) {
    val icon = painterResource(R.drawable.volunteer_back)
    val tint = MaterialTheme.colorScheme.primary.copy(alpha = if (enabled) 1f else .38f)
    if (label == null) {
        IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp)) {
            Icon(icon, contentDescription = "Volver", tint = tint)
        }
    } else {
        TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(icon, contentDescription = null, tint = tint)
            Spacer(Modifier.width(16.dp))
            Text(label, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun VolunteerAppearance(content: @Composable () -> Unit) {
    val view = LocalView.current
    DisposableEffect(view) {
        val previous = if (Build.VERSION.SDK_INT >= 29) view.isForceDarkAllowed else false
        if (Build.VERSION.SDK_INT >= 29) view.isForceDarkAllowed = false
        onDispose { if (Build.VERSION.SDK_INT >= 29) view.isForceDarkAllowed = previous }
    }
    val colors =
        lightColorScheme(
            primary = Color(0xFF196FC8),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFE3EEFE),
            onPrimaryContainer = Color(0xFF0A2C68),
            secondary = Color(0xFF38765D),
            secondaryContainer = Color(0xFFE3F0E7),
            onSecondaryContainer = Color(0xFF285740),
            tertiary = Color(0xFF8D631D),
            tertiaryContainer = Color(0xFFFFEDC8),
            onTertiaryContainer = Color(0xFF775018),
            surface = Color.White,
            onSurface = Color(0xFF09265E),
            onSurfaceVariant = Color(0xFF53617E),
            surfaceVariant = Color(0xFFF0F7FD),
            onBackground = Color(0xFF09265E),
            background = Color.White,
            outline = Color(0xFFB9CDE5),
            outlineVariant = Color(0xFFDCE7F4),
        )
    val base = MaterialTheme.typography
    MaterialTheme(
        colorScheme = colors,
        typography =
            base.copy(
                titleLarge =
                    base.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        lineHeight = 32.sp,
                    ),
                titleMedium =
                    base.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        lineHeight = 26.sp,
                    ),
                bodyLarge = base.bodyLarge.copy(fontSize = 20.sp, lineHeight = 28.sp),
                bodyMedium = base.bodyMedium.copy(fontSize = 18.sp, lineHeight = 25.sp),
                bodySmall = base.bodySmall.copy(fontSize = 15.sp, lineHeight = 21.sp),
                labelMedium = base.labelMedium.copy(fontSize = 15.sp, lineHeight = 20.sp),
                labelSmall = base.labelSmall.copy(fontSize = 14.sp, lineHeight = 19.sp),
                headlineSmall =
                    base.headlineSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp,
                    ),
                labelLarge =
                    base.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                    ),
            ),
        content = content,
    )
}
