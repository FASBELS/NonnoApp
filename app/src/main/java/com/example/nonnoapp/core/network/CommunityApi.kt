package com.example.nonnoapp.core.network

import com.example.nonnoapp.core.session.Account
import com.example.nonnoapp.core.session.AccountSession
import com.example.nonnoapp.core.session.SessionStore
import com.google.gson.Gson
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient

class CommunityApiException(val status: Int) :
    IOException(
        when (status) {
            401 -> "Tu sesión venció o tus credenciales no son válidas."
            403 -> "No tienes permiso para esta operación."
            409 -> "La cuenta o la operación ya existe."
            400 ->
                "Revisa los datos ingresados. Contraseña: 8 a 128 caracteres; teléfono: +51 o nueve dígitos."
            else -> "No se pudo conectar con el servidor. Inténtalo nuevamente."
        },
    )

class CommunityApi(val client: OkHttpClient, val sessions: SessionStore) {
    private val gson = Gson()
    private val renewal = Mutex()
    private val transport by lazy {
        RestClient(ApiEnvironment.baseUrl, client) { sessions.current()?.token }
    }
    private val authTransport by lazy {
        val authClient =
            client.newBuilder()
                .callTimeout(8, TimeUnit.SECONDS)
                .retryOnConnectionFailure(false)
                .build()
        RestClient(ApiEnvironment.baseUrl, authClient) { null }
    }

    suspend fun renewSession(): AccountSession? = renewal.withLock {
        val saved = sessions.remembered() ?: return@withLock null
        val refreshToken = saved.refreshToken
        if (refreshToken == null || saved.expiresAt - System.currentTimeMillis() > 60_000)
            return@withLock sessions.current()
        val fresh = try {
            gson.fromJson(
                request("POST", "/v1/auth/refresh", mapOf("refreshToken" to refreshToken), false),
                AccountSession::class.java,
            )
        } catch (e: CommunityApiException) {
            if (e.status == 401) sessions.clear(saved)
            if (e.status == 401) return@withLock null
            throw e
        }
        if (fresh.user.id != saved.user.id || !sessions.replace(saved, fresh)) return@withLock null
        fresh
    }

    suspend fun request(
        method: String,
        path: String,
        body: Any? = null,
        authenticated: Boolean = true,
        expectedOwner: String? = null,
    ): String =
        try {
            if (authenticated && sessions.current() == null && renewSession() == null)
                throw HttpStatusException(401)
            val requester = when {
                !authenticated -> authTransport
                expectedOwner == null -> transport
                else -> RestClient(ApiEnvironment.baseUrl, client) {
                    sessions.current()?.takeIf { it.user.id == expectedOwner }?.token
                }
            }
            requester.request(method, path, body?.let(gson::toJson), authenticated)
        } catch (error: HttpStatusException) {
            throw CommunityApiException(error.status)
        }

    suspend fun login(email: String, password: String): AccountSession =
        gson.fromJson(
            request(
                "POST",
                "/v1/auth/login",
                mapOf("email" to email, "password" to password),
                false,
            ),
            AccountSession::class.java,
        )

    suspend fun register(body: Any): AccountSession =
        gson.fromJson(request("POST", "/v1/auth/register", body, false), AccountSession::class.java)

    suspend fun updateProfile(fullName: String, email: String?, owner: String): Account =
        gson.fromJson(
            request(
                "PATCH",
                "/v1/me",
                buildMap {
                    put("fullName", fullName)
                    if (email != null) put("email", email)
                },
                expectedOwner = owner,
            ),
            Account::class.java,
        )

    suspend fun me() = gson.fromJson(request("GET", "/v1/me"), Account::class.java)
}
