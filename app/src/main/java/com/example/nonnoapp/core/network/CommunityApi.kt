package com.example.nonnoapp.core.network

import com.example.nonnoapp.core.session.*
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

class CommunityApiException(val status: Int): IOException(when(status) {
    401 -> "Tu sesión venció o tus credenciales no son válidas."
    403 -> "No tienes permiso para esta operación."
    409 -> "La cuenta o la operación ya existe."
    400 -> "Revisa los datos ingresados. Contraseña: 8 a 128 caracteres; teléfono: +51 o nueve dígitos."
    else -> "No se pudo conectar con el servidor. Inténtalo nuevamente."
})
class CommunityApi(val client: OkHttpClient,val sessions: SessionStore) {
    private val gson=Gson()
    suspend fun request(method: String,path: String,body: Any?=null,authenticated: Boolean=true): String = withContext(Dispatchers.IO) {
        ApiEnvironment.validate(ApiEnvironment.baseUrl)
        val token=if(authenticated) sessions.current()?.token ?: throw CommunityApiException(401) else null
        val data=body?.let {gson.toJson(it).toRequestBody("application/json; charset=utf-8".toMediaType())}
            ?: if(method in setOf("POST","PUT","PATCH")) "".toRequestBody(null) else null
        val builder=Request.Builder().url(ApiEnvironment.baseUrl.trimEnd('/')+path).method(method,data)
        token?.let {builder.header("Authorization","Bearer $it")}
        client.newCall(builder.build()).execute().use { response ->
            if(!response.isSuccessful) throw CommunityApiException(response.code)
            response.body?.string().orEmpty()
        }
    }
    suspend fun login(email: String,password: String): AccountSession = gson.fromJson(
        request("POST","/v1/auth/login",mapOf("email" to email,"password" to password),false),AccountSession::class.java)
    suspend fun register(body: Any): AccountSession = gson.fromJson(request("POST","/v1/auth/register",body,false),AccountSession::class.java)
    suspend fun me() = gson.fromJson(request("GET","/v1/me"),Account::class.java)
}
