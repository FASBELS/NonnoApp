package com.example.nonnoapp.core.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.nonnoapp.R

@Composable
fun BackButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, label: String? = null) {
    val colors = MaterialTheme.colorScheme
    if (label == null) {
        IconButton(onClick, modifier.size(48.dp), enabled = enabled,
            colors = IconButtonDefaults.iconButtonColors(contentColor = colors.primary)) {
            Icon(painterResource(R.drawable.volunteer_back), "Volver")
        }
    } else {
        TextButton(onClick, modifier.heightIn(min = 48.dp), enabled = enabled,
            colors = ButtonDefaults.textButtonColors(contentColor = colors.primary)) {
            Icon(painterResource(R.drawable.volunteer_back), null, Modifier.size(24.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}
