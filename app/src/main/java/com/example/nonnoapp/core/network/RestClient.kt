package com.example.nonnoapp.core.network

import java.io.IOException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

class HttpStatusException(val status: Int) : IOException("HTTP $status")

class RestClient(
    baseUrl: String,
    client: OkHttpClient,
    allowLocalDevelopment: Boolean = com.example.nonnoapp.BuildConfig.DEBUG,
    private val token: () -> String?,
) {
    private val base =
        baseUrl.trimEnd('/').also {
            ApiEnvironment.validate(it, allowLocalDevelopment)
        }
    private val client = client.newBuilder().followRedirects(false).build()

    suspend fun request(
        method: String,
        path: String,
        body: String? = null,
        authenticated: Boolean = true,
    ): String =
        suspendCancellableCoroutine { continuation ->
            require(path.startsWith('/') && !path.startsWith("//"))
            val sessionToken =
                if (authenticated) {
                    token()?.takeIf { it.isNotBlank() } ?: throw HttpStatusException(401)
                } else null
            val data =
                body?.toRequestBody("application/json; charset=utf-8".toMediaType())
                    ?: if (method in setOf("POST", "PUT", "PATCH")) "".toRequestBody(null) else null
            val builder =
                Request.Builder()
                    .url(base + path)
                    .header("Accept", "application/json")
                    .method(method, data)
            sessionToken?.let { builder.header("Authorization", "Bearer $it") }
            val call = client.newCall(builder.build())
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(
                object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        continuation.resumeWith(Result.failure(e))
                    }

                    override fun onResponse(call: Call, response: Response) {
                        val result = runCatching {
                            response.use {
                                if (!it.isSuccessful) throw HttpStatusException(it.code)
                                it.body?.string().orEmpty()
                            }
                        }
                        continuation.resumeWith(result)
                    }
                },
            )
        }
}
