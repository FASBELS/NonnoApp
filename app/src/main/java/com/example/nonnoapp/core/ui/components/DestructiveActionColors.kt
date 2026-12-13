package com.example.nonnoapp.core.ui.components

import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

@Composable
fun nonnoDestructiveButtonColors() = ButtonDefaults.buttonColors(
    containerColor = NonnoDialogRed,
    contentColor = androidx.compose.ui.graphics.Color.White,
)

@Composable
fun nonnoDestructiveTextButtonColors() = ButtonDefaults.textButtonColors(
    contentColor = MaterialTheme.colorScheme.error,
)
