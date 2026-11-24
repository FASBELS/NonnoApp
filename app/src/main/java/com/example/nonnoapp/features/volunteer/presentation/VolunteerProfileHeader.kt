package com.example.nonnoapp.features.volunteer.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun VolunteerProfileHeader(displayName: String, onProfile: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val name = displayName.trim().ifEmpty { "Voluntario" }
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
        }
        Row(
            modifier = Modifier.align(Alignment.CenterStart)
                .fillMaxWidth().padding(horizontal = 24.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable(role = Role.Button, onClickLabel = "Abrir mi perfil", onClick = onProfile)
                .heightIn(min = 56.dp).padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(shape = CircleShape, color = colors.primaryContainer, modifier = Modifier.size(44.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        name.take(1).uppercase(), color = colors.primary,
                        fontSize = 22.sp, fontWeight = FontWeight.Medium,
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    name, color = colors.onSurface, fontSize = 20.sp,
                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text("Mi perfil", color = colors.primary, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
