package com.example.nonnoapp.emergency.domain

/** RF03, REQUISITOS_ENTREGABLE.md. These numbers are dialer shortcuts, never SMS recipients. */
val PERU_EMERGENCY_NUMBERS: List<NumeroOficial> = listOf(
    NumeroOficial("pnp", "PNP — Policía Nacional", "105"),
    NumeroOficial("samu", "SAMU — Atención médica", "106"),
    NumeroOficial("defensa-civil", "Defensa Civil", "115"),
    NumeroOficial("bomberos", "Bomberos", "116"),
)
