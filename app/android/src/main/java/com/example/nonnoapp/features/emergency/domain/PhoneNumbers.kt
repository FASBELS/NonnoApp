package com.example.nonnoapp.features.emergency.domain

fun normalizeEmergencyPhone(input: String): String? {
    val compact = input.trim().replace(Regex("[\\s().-]"), "")
    val international = if (compact.startsWith("00")) "+" + compact.drop(2) else compact
    return when {
        international.matches(Regex("\\+[1-9][0-9]{7,14}")) -> international
        international.matches(Regex("9[0-9]{8}")) -> "+51$international"
        international.matches(Regex("519[0-9]{8}")) -> "+$international"
        else -> null
    }
}
