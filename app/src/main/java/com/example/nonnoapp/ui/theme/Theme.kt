package com.example.nonnoapp.ui.theme

import androidx.compose.runtime.Composable
import com.example.nonnoapp.feature.adultomayor.presentation.AdultoMayorTheme

/** NONNO uses a fixed, accessible light palette on every device. */
@Suppress("UNUSED_PARAMETER")
@Composable
fun NonnoAppTheme(
    darkTheme: Boolean = false,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    AdultoMayorTheme(content)
}
