package com.example.nonnoapp.core.network

import com.example.nonnoapp.core.session.AccountSession
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.isActive
import okhttp3.*
import org.json.JSONObject

fun CommunityApi.requestEvents(session: AccountSession) = channelFlow {
    var cursor = 0L
    while (isActive && sessions.current()?.user?.id == session.user.id) {
        send("*")
        val closed = CompletableDeferred<Unit>()
        val request =
            Request.Builder()
                .url(ApiEnvironment.baseUrl.trimEnd('/') + "/v1/requests/events?after=$cursor")
                .header("Authorization", "Bearer ${session.token}")
                .build()
        val socket =
            client.newWebSocket(
                request,
                object : WebSocketListener() {
                    override fun onMessage(webSocket: WebSocket, text: String) {
                        runCatching {
                            val event = JSONObject(text)
                            val sequence = event.getLong("sequence")
                            if (
                                sequence > cursor && trySend(event.getString("requestId")).isSuccess
                            )
                                cursor = sequence
                        }
                    }

                    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                        closed.complete(Unit)
                    }

                    override fun onFailure(
                        webSocket: WebSocket,
                        t: Throwable,
                        response: Response?,
                    ) {
                        response?.close()
                        closed.complete(Unit)
                    }
                },
            )
        try {
            closed.await()
        } finally {
            socket.cancel()
        }
        delay(3_000)
    }
}
