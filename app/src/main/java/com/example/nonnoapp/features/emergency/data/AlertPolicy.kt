package com.example.nonnoapp.features.emergency.data

internal const val ALERT_INTERVAL_MS = 60_000L

internal fun usePush(wifi: Boolean, cellular: Boolean, validated: Boolean) = validated && (wifi || cellular)

internal fun remainingAlertSeconds(last: Long, now: Long): Int {
    val elapsed = now - last
    if (last <= 0 || elapsed !in 0 until ALERT_INTERVAL_MS) return 0
    return ((ALERT_INTERVAL_MS - elapsed + 999) / 1000).toInt()
}
