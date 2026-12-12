package com.example.nonnoapp.core.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
fun AccountProfileIdentity(
    displayName: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    fallbackName: String = "Usuario",
    nameTrailing: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val name = displayName.trim().ifEmpty { fallbackName }
    Row(
        modifier = modifier.fillMaxWidth()
            .then(
                if (onClick == null) Modifier
                else Modifier.clip(RoundedCornerShape(16.dp))
                    .clickable(role = Role.Button, onClickLabel = "Abrir mi perfil", onClick = onClick),
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AccountAvatar(name, 40.dp)
        Column(Modifier.weight(1f).widthIn(min = 0.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    name,
                    color = colors.onSurface,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                nameTrailing?.invoke()
            }
            Text(
                "Mi perfil",
                color = colors.primary,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
            )
        }
    }
}
