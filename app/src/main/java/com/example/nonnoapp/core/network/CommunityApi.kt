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

data class DemoIdentity(
    val nombre: String,
    val policiales: Boolean,
    val penales: Boolean,
    val judiciales: Boolean,
) {
    val approved get() = !policiales && !penales && !judiciales
}

class CommunityApiException(val status: Int, path: String = "") :
    IOException(
        when (status) {
            401 -> if (path == "/v1/auth/login") "El correo o la contraseña no coinciden. Revisa ambos e intenta iniciar sesión otra vez." else "Tu sesión terminó. Vuelve a iniciar sesión para continuar."
            403 -> "Tu cuenta no puede realizar esta acción. Vuelve a la pantalla anterior y elige otra opción."
            404 -> "Este elemento ya no está disponible. Actualiza la pantalla para ver la información más reciente."
            409 -> when {
                path == "/v1/auth/register" -> "Ya hay una cuenta con ese correo o teléfono. Inicia sesión con tu cuenta o usa otros datos para registrarte."
                path == "/v1/me" -> "Ese correo ya está registrado en otra cuenta. Escribe un correo diferente."
                path.contains("contact") -> "No se pudo guardar este contacto. Puede que ya esté en tu lista o que su estado haya cambiado. Actualiza la lista antes de intentarlo otra vez."
                else -> "No se pudo completar la acción porque la información cambió o ya fue guardada. Actualiza la pantalla para revisar su estado."
            }
            400 ->
                if (path == "/v1/auth/register") "Revisa los datos del registro: completa tu nombre, un correo válido, un teléfono válido y una contraseña de 8 a 128 caracteres." else "No se pudieron guardar los datos. Revisa los campos indicados y vuelve a intentarlo."
            422 -> "El código no es válido o venció. Revisa el último correo o solicita otro código."
            413 -> "El archivo es demasiado grande. Elige una foto o un archivo más pequeño e inténtalo otra vez."
            429 -> "Has hecho varios intentos seguidos. Espera un momento y vuelve a intentarlo."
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
            throw CommunityApiException(error.status, path)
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

    suspend fun sendEmailCode(email: String, demoDni: String? = null) {
        if (demoDni == null) {
            request("POST", "/v1/auth/email-code", mapOf("email" to email), false)
        } else {
            request("POST", "/v1/auth/demo-email-code", mapOf("email" to email, "dni" to demoDni), false)
        }
    }

    suspend fun demoIdentity(dni: String): DemoIdentity =
        gson.fromJson(
            request("POST", "/v1/auth/demo-dni", mapOf("dni" to dni), false),
            DemoIdentity::class.java,
        )

    suspend fun register(body: Any): AccountSession =
        gson.fromJson(request("POST", "/v1/auth/register", body, false), AccountSession::class.java)

    suspend fun updateProfile(fullName: String, email: String?, owner: String, verificationCode: String = ""): Account =
        gson.fromJson(
            request(
                "PATCH",
                "/v1/me",
                buildMap {
                    put("fullName", fullName)
                    if (email != null) put("email", email)
                    put("verificationCode", verificationCode)
                },
                expectedOwner = owner,
            ),
            Account::class.java,
        )

    suspend fun me() = gson.fromJson(request("GET", "/v1/me"), Account::class.java)
}
