package com.example.nonnoapp.features.volunteer.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.nonnoapp.core.ui.components.AccountProfileIdentity

@Composable
internal fun VolunteerProfileHeader(displayName: String, onProfile: () -> Unit) {
    Box(Modifier.fillMaxWidth().heightIn(min = 80.dp).padding(vertical = 4.dp)) {
        Row(
            modifier = Modifier.align(Alignment.CenterStart)
                .fillMaxWidth().padding(horizontal = 24.dp)
                .heightIn(min = 64.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AccountProfileIdentity(
                displayName = displayName,
                modifier = Modifier.weight(1f).padding(vertical = 4.dp),
                onClick = onProfile,
                fallbackName = "Voluntario",
                nameTrailing = {
                    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as com.example.nonnoapp.NonnoApplication
                    com.example.nonnoapp.core.ui.components.UserRatingStars(
                        app.sessions.remembered()?.user?.id, showCount = false,
                    )
                },
            )
        }
    }
}
