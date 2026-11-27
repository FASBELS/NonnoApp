package com.example.nonnoapp.features.volunteer.presentation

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
