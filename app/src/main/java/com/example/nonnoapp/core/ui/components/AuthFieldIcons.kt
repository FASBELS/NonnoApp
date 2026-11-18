package com.example.nonnoapp.core.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.example.nonnoapp.R

@Composable
fun AuthFieldIcon(@DrawableRes resource: Int) {
    Icon(painterResource(resource), contentDescription = null)
}

@Composable
fun PasswordVisibilityButton(visible: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            painterResource(
                if (visible) R.drawable.ic_visibility_off else R.drawable.ic_visibility,
            ),
            contentDescription =
                stringResource(if (visible) R.string.hide_password else R.string.show_password),
        )
    }
}
