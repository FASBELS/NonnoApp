package com.example.nonnoapp.core.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nonnoapp.R

/** Botón estándar de volver: flecha + "Volver", siempre arriba a la derecha. */
@Composable
fun BackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: String = "Volver",
    alignEnd: Boolean = true,
) {
    if (alignEnd) {
        androidx.compose.foundation.layout.Box(modifier.fillMaxWidth(), contentAlignment = androidx.compose.ui.Alignment.TopEnd) {
            BackButtonContent(onClick, Modifier, enabled, label)
        }
    } else BackButtonContent(onClick, modifier, enabled, label)
}

@Composable
private fun BackButtonContent(onClick: () -> Unit, modifier: Modifier, enabled: Boolean, label: String) {
    TextButton(
        onClick,
        modifier.heightIn(min = 48.dp),
        enabled = enabled,
        contentPadding = PaddingValues(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary),
    ) {
        Icon(painterResource(R.drawable.volunteer_back), null, Modifier.size(28.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 19.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
    }
}
