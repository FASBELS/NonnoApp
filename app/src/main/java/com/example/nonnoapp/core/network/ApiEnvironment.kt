package com.example.nonnoapp.core.network

import com.example.nonnoapp.BuildConfig
import java.net.URI

object ApiEnvironment {
    val baseUrl
        get() = BuildConfig.API_BASE_URL

    fun validate(value: String, allowLocalDevelopment: Boolean = BuildConfig.DEBUG) {
        val uri = URI(value)
        val localDebug = allowLocalDevelopment && uri.scheme == "http" && uri.host == "127.0.0.1"
        require(
            (uri.scheme == "https" || localDebug) &&
                !uri.host.isNullOrBlank() &&
                uri.userInfo == null &&
                uri.query == null &&
                uri.fragment == null,
        ) {
            "Configura una URL HTTPS; debug admite Docker por 127.0.0.1."
        }
    }
}
