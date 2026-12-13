package com.example.nonnoapp.features.emergency.data

import android.util.AtomicFile
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.annotation.Keep
import com.example.nonnoapp.NonnoApplication
import com.example.nonnoapp.core.network.CommunityApiException
import com.example.nonnoapp.features.emergency.domain.ConfiguracionAlerta
import com.example.nonnoapp.features.emergency.domain.ContactoEmergencia
import com.google.gson.Gson
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

@Keep
data class TrustedContact(val id: String, val name: String, val phone: String?) {
    fun local(): ContactoEmergencia? =
        phone?.let { ContactoEmergencia(id, name, it, seleccionado = true) }
}

@Keep
data class TrustedContacts(
    val identityRegistered: Boolean = false,
    val contacts: List<TrustedContact> = emptyList(),
    val primaryId: String? = null,
    val settings: EmergencySettings? = null,
    val pending: List<PendingContact> = emptyList(),
) {
    val primary: ContactoEmergencia? get() = contacts.firstOrNull { it.id == primaryId }?.local()
}

@Keep
data class PendingContact(val id: String, val name: String, val expiresAt: String?)
@Keep
data class RevealedContactCode(val code: String, val expiresAt: String)

@Keep
data class EmergencySettings(val message: String, val address: String) {
    fun local(subscriptionId: Int?) = ConfiguracionAlerta(message, address, subscriptionId)
}

@Keep
private data class RemoteStatus(val recipients: Int, val received: Int, val receivedIds: List<String>?)
@Keep
data class SentAlertContact(val name: String, val received: Boolean, val confirmed: Boolean)
@Keep
data class SentEmergencyAlert(val id: String, val time: Long, val contacts: List<SentAlertContact>)
@Keep
private data class RemoteChallenge(val id: String)

sealed interface OnlineAlertResult {
    data object Received : OnlineAlertResult
    data object AlreadyActive : OnlineAlertResult
    data object SessionInvalid : OnlineAlertResult
    data class UseSms(val receivedIds: Set<String> = emptySet()) : OnlineAlertResult
}

class RemoteEmergency(private val app: NonnoApplication, private val owner: String) {
    private val gson = Gson()
    private val file = AtomicFile(File(app.noBackupFilesDir, "contacts-${UUID.fromString(owner)}.json"))
    private val sync = Mutex()
    private val state = MutableStateFlow(TrustedContacts())
    val contacts = state.asStateFlow()
    private val inboxState = MutableStateFlow<List<ReceivedAlert>>(emptyList())
    val inbox = inboxState.asStateFlow()
    private val sentSync = Mutex()
    private val sentCache = app.getSharedPreferences("last-sent-alert-$owner", android.content.Context.MODE_PRIVATE)
    private val latestSentState = MutableStateFlow(runCatching {
        gson.fromJson(sentCache.getString("alert", null), SentEmergencyAlert::class.java)
    }.getOrNull())
    val latestSent = latestSentState.asStateFlow()

    suspend fun refreshLatestSent() = withContext(Dispatchers.IO) {
        sentSync.withLock {
            val latest = gson.fromJson(request("GET", "/sent-alerts"), Array<SentEmergencyAlert>::class.java)
                .maxByOrNull { it.time }
            checkSession()
            sentCache.edit().putString("alert", gson.toJson(latest)).apply()
            latestSentState.value = latest
        }
    }

    internal fun checkSession() {
        if (app.sessions.remembered()?.user?.id != owner) throw CommunityApiException(401)
    }

    suspend fun loadCache() = withContext(Dispatchers.IO) {
        // No esperar una consulta HTTP en curso para leer los contactos sin conexión.
        synchronized(file) {
            checkSession()
            try {
                state.value = gson.fromJson(file.readFully().decodeToString(), TrustedContacts::class.java)
            } catch (_: FileNotFoundException) {
                // A new account has no offline roster yet.
            } catch (_: com.google.gson.JsonParseException) {
                // A damaged cache can be replaced by the next successful sync.
            }
        }
    }

    suspend fun refresh() = withContext(Dispatchers.IO) {
        sync.withLock {
            val roster = gson.fromJson(request("GET", "/contacts"), TrustedContacts::class.java)
            persist(roster)
        }
    }

    suspend fun saveSettings(settings: EmergencySettings) = withContext(Dispatchers.IO) {
        sync.withLock {
            request("PUT", "/settings", settings)
            persist(state.value.copy(settings = settings))
        }
    }

    private fun persist(roster: TrustedContacts) = synchronized(file) {
        checkSession()
        val output = file.startWrite()
        try {
            output.write(gson.toJson(roster).encodeToByteArray())
            file.finishWrite(output)
        } catch (e: IOException) {
            file.failWrite(output)
            throw e
        }
        if (app.sessions.remembered()?.user?.role == "VOLUNTEER") {
            val prefs = app.getSharedPreferences(
                com.example.nonnoapp.features.emergency.telephony.OFFLINE_SMS_PREFS, android.content.Context.MODE_PRIVATE)
            val linked = roster.contacts.mapTo(mutableSetOf()) { "$owner/${it.id}" }
            val stale = prefs.all.keys.filter { it.startsWith("$owner/") && it !in linked }
            if (stale.isNotEmpty()) prefs.edit().apply { stale.forEach { remove(it) } }.apply()
        }
        state.value = roster
    }

    suspend fun registerIdentity(dni: String, phone: String) {
        request("PUT", "/identity", mapOf("dni" to dni, "phone" to phone))
        refresh()
    }

    suspend fun challenge(elderDni: String, volunteerDni: String, phone: String): String =
        gson.fromJson(
            request("POST", "/contacts/challenge", mapOf("elderDni" to elderDni, "volunteerDni" to volunteerDni, "phone" to phone)),
            RemoteChallenge::class.java,
        ).id

    suspend fun reveal(id: String): RevealedContactCode = gson.fromJson(
        request("POST", "/contacts/requests/${UUID.fromString(id)}/code"), RevealedContactCode::class.java,
    )

    suspend fun reject(id: String) {
        request("DELETE", "/contacts/requests/${UUID.fromString(id)}")
        refresh()
    }

    suspend fun verify(id: String, code: String) {
        request("POST", "/contacts/verify", mapOf("challengeId" to id, "code" to code))
        refresh()
    }

    suspend fun setPrimary(id: String) {
        request("PUT", "/contacts/$id/primary")
        refresh()
    }

    suspend fun unlink(id: String) {
        request("DELETE", "/contacts/$id")
        refresh()
    }

    suspend fun acknowledge(id: String) {
        request("POST", "/alerts/${UUID.fromString(id)}/received")
    }
    suspend fun confirmOnTheWay(id: String) {
        request("POST", "/alerts/${UUID.fromString(id)}/confirm")
    }
    suspend fun refreshInbox(): List<ReceivedAlert> {
        val incoming = gson.fromJson(request("GET", "/inbox"), Array<ReceivedAlert>::class.java).toList()
        val cache = ReceivedAlerts(app, owner)
        cache.merge(incoming)
        inboxState.value = cache.alerts.value
        return inboxState.value
    }

    fun updateInboxCache(rows: List<ReceivedAlert>) { inboxState.value = rows }

    suspend fun receivedAlerts(): List<ReceivedAlert> = refreshInbox()

    suspend fun refreshForFallback() {
        try {
            withTimeoutOrNull(700) { refresh() }
        } catch (e: CommunityApiException) {
            if (e.status in listOf(401, 403)) throw e
        } catch (_: IOException) {
            // Use the last known roster when the backend cannot be reached.
        }
    }

    internal fun scheduleOfflineBackup(alertId: String) {
        com.example.nonnoapp.features.emergency.telephony.enqueueOfflineBackup(app, owner, alertId)
    }

    // El servidor trata el mismo UUID como la misma alerta, incluso si se perdió la respuesta.
    internal suspend fun postOfflineBackup(alertId: String) {
        request("POST", "/alerts", mapOf("id" to UUID.fromString(alertId).toString()))
        sentCache.edit().putLong("backup", System.currentTimeMillis()).apply()
    }

    suspend fun activate(location: Pair<Double, Double>? = null): OnlineAlertResult {
        if (!hasAlertInternet()) return OnlineAlertResult.UseSms()
        val id = UUID.randomUUID().toString()
        var receivedIds = emptySet<String>()
        fun record(status: RemoteStatus): Boolean {
            receivedIds = receivedIds + status.receivedIds.orEmpty()
            return status.recipients > 0 && status.received >= status.recipients
        }
        return try {
            val created = withTimeoutOrNull(2_000) {
                gson.fromJson(
                    request("POST", "/alerts", mapOf(
                        "id" to id,
                        "latitude" to location?.first,
                        "longitude" to location?.second,
                    )),
                    RemoteStatus::class.java,
                )
            } ?: return OnlineAlertResult.UseSms()
            if (created.recipients == 0) return OnlineAlertResult.UseSms()
            // Si en 3 s no llegó a todos por internet, se manda SMS al resto sin esperar más.
            val received = withTimeoutOrNull(3_000) {
                var done = record(created)
                while (!done) {
                    delay(1_000)
                    done = record(gson.fromJson(request("GET", "/alerts/$id"), RemoteStatus::class.java))
                }
                true
            } ?: false
            if (received) OnlineAlertResult.Received else OnlineAlertResult.UseSms(receivedIds)
        } catch (e: CommunityApiException) {
            when (e.status) {
                401, 403 -> OnlineAlertResult.SessionInvalid
                // El respaldo pudo llegar al servidor después del aviso original.
                // Respetar el minuto local sin bloquear el siguiente SMS por ese desfase.
                429 -> if (remainingSeconds() == 0 &&
                    remainingAlertSeconds(sentCache.getLong("backup", 0L), System.currentTimeMillis()) > 0
                ) OnlineAlertResult.UseSms(receivedIds) else OnlineAlertResult.AlreadyActive
                else -> OnlineAlertResult.UseSms(receivedIds)
            }
        } catch (_: IOException) {
            OnlineAlertResult.UseSms(receivedIds)
        }
    }

    internal fun hasInternet(): Boolean {
        val network = app.getSystemService(ConnectivityManager::class.java) ?: return false
        return network.getNetworkCapabilities(network.activeNetwork)
            ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
    }

    internal fun hasAlertInternet(): Boolean {
        val manager = app.getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
        return usePush(
            wifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI),
            cellular = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR),
            validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
        )
    }

    internal fun remainingSeconds(): Int =
        remainingAlertSeconds(sentCache.getLong("activation", 0L), System.currentTimeMillis())

    internal fun recordActivation() {
        sentCache.edit().putLong("activation", System.currentTimeMillis()).apply()
    }

    private suspend fun request(method: String, path: String, body: Any? = null): String {
        checkSession()
        return app.api.request(method, "/v1/emergency$path", body, expectedOwner = owner)
    }
}
