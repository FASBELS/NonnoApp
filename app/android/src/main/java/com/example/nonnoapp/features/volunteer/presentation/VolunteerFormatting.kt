package com.example.nonnoapp.features.volunteer.presentation

import java.util.Locale

internal fun Double.display() = String.format(Locale.getDefault(), "%.2f", this)
