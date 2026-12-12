package com.example.nonnoapp.features.emergency.data

import android.content.Context
import com.google.gson.Gson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ReceivedAlert(
    val id: String, val name: String, val time: Long,
    val elderId: String? = null, val phone: String? = null, val message: String? = null, val address: String? = null,
    val latitude: Double? = null, val longitude: Double? = null, val confirmed: Boolean = false,
)

const val EMERGENCY_ALERT_LIFETIME_MILLIS = 60 * 60 * 1000L
private const val EMERGENCY_CLOCK_SKEW_MILLIS = 60_000L

fun ReceivedAlert.isActive(now: Long = System.currentTimeMillis()): Boolean =
    // A small clock difference must not discard a push before the phone can display it.
    time <= now + EMERGENCY_CLOCK_SKEW_MILLIS && now - time < EMERGENCY_ALERT_LIFETIME_MILLIS

class ReceivedAlerts(context: Context, owner: String) {
    private val prefs = context.getSharedPreferences("received-alerts-$owner", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val state = MutableStateFlow(read())
    val alerts = state.asStateFlow()
    private fun read(): List<ReceivedAlert> = runCatching {
        gson.fromJson(prefs.getString("alerts", "[]"), Array<ReceivedAlert>::class.java).toList()
    }.getOrDefault(emptyList())
    @Synchronized fun add(id: String, name: String) {
        val current = read()
        if (current.any { it.id == id }) { state.value = current; return }
        save(listOf(ReceivedAlert(id, name, System.currentTimeMillis())) + current)
    }
    @Synchronized fun requestOpen(id: String) { prefs.edit().putString("requested-alert", id).commit() }
    @Synchronized fun consumeRequestedOpen(): String? = prefs.getString("requested-alert", null).also {
        prefs.edit().remove("requested-alert").commit()
    }
    @Synchronized fun merge(incoming: List<ReceivedAlert>) {
        save(incoming.sortedByDescending { it.time })
    }
    @Synchronized fun wasPresented(id: String): Boolean = id in prefs.getStringSet("presented-alert-ids", emptySet()).orEmpty()
    @Synchronized fun markPresented(id: String) {
        val ids = prefs.getStringSet("presented-alert-ids", emptySet()).orEmpty().toMutableSet()
        if (ids.add(id)) prefs.edit().putStringSet("presented-alert-ids", ids).commit()
    }
    @Synchronized fun markConfirmed(id: String) {
        save(read().map { if (it.id == id) it.copy(confirmed = true) else it })
    }
    fun reload() { state.value = read() }
    private fun save(rows: List<ReceivedAlert>) {
        check(prefs.edit().putString("alerts", gson.toJson(rows)).commit())
        state.value = rows
    }
}
