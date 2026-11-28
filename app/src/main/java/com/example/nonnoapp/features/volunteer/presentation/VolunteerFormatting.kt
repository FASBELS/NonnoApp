package com.example.nonnoapp.features.volunteer.presentation

import java.util.Locale

internal fun Double.display() = String.format(Locale.getDefault(), "%.2f", this)

internal val requestDateFormat: java.time.format.DateTimeFormatter
    get() = java.time.format.DateTimeFormatter
        .ofPattern("d MMM yyyy 'a las' h:mm a", Locale.forLanguageTag("es-PE"))
        .withZone(java.time.ZoneId.systemDefault())
