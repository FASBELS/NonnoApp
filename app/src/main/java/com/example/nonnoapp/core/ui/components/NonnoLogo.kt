package com.example.nonnoapp.core.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.nonnoapp.R

@Composable
fun NonnoLogo(modifier: Modifier = Modifier, size: Dp = 112.dp) {
    Image(
        painterResource(R.drawable.logo_nonno),
        contentDescription = stringResource(R.string.welcome_logo_description),
        modifier = modifier.size(size),
        contentScale = ContentScale.Fit,
    )
}
