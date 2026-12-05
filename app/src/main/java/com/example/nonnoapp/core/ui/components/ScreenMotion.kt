package com.example.nonnoapp.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer

/** Keeps screen state and in-flight work while animating navigation changes. */
fun Modifier.screenMotion(screen: Any?): Modifier = composed {
    val progress = remember { Animatable(1f) }
    LaunchedEffect(screen) {
        progress.snapTo(.88f)
        progress.animateTo(1f,tween(180))
    }
    this.graphicsLayer {
        alpha=progress.value
        translationY=(1f-progress.value)*24f*density
    }
}
