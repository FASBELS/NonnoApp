package com.example.nonnoapp.core.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import android.view.WindowManager.LayoutParams
import kotlinx.coroutines.delay

/** Shared transient feedback for both account roles. Field validation stays beside its field. */
@Composable
fun SystemNotice(message: String?, onDismiss: () -> Unit = {}) {
    var visible by remember(message) { mutableStateOf(!message.isNullOrBlank()) }
    LaunchedEffect(message) {
        if (!message.isNullOrBlank()) {
            delay(3500)
            visible = false
            onDismiss()
        }
    }
    if (visible && !message.isNullOrBlank()) {
        Popup(
            alignment = Alignment.BottomCenter,
            properties = PopupProperties(
                flags = LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCHABLE,
                inheritSecurePolicy = true,
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
                excludeFromSystemGesture = false,
                usePlatformDefaultWidth = false,
            ),
        ) {
            Surface(
                modifier = Modifier.navigationBarsPadding().imePadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .widthIn(max = 560.dp).fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite },
                color = Color(0xFF424242), contentColor = Color.White,
                shape = RoundedCornerShape(16.dp), shadowElevation = 4.dp,
            ) {
                Text(message, Modifier.padding(18.dp),
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp, lineHeight = 26.sp))
            }
        }
    }
}

@Composable
fun SystemNoticeHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    val data = hostState.currentSnackbarData
    SystemNotice(data?.visuals?.message) { data?.dismiss() }
}
