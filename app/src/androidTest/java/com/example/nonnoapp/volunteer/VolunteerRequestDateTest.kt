package com.example.nonnoapp.volunteer

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.nonnoapp.features.volunteer.data.HttpVolunteerRepository
import com.example.nonnoapp.features.volunteer.domain.SearchArea
import java.time.Instant
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VolunteerRequestDateTest {
    private val requestId = "2c1df416-29a9-419b-a409-ab2f10b3375d"
    private val timestamp = "2026-11-26T23:30:00.123456Z"
    private val area = SearchArea(-12.04, -77.03)

    @Test
    fun preservesOriginalSubmissionTimeAcrossVolunteerDetails() = runBlocking {
        val repository = repository("\"createdAt\":\"$timestamp\",")
        val expected = Instant.parse(timestamp)
        val nearby = repository.refreshNearby(area).single()

        assertEquals(expected, nearby.createdAt)
        val preview = repository.preview(nearby)
        assertEquals("Solicitud de prueba", preview.description)
        assertEquals(expected, preview.createdAt)
        assertEquals(expected, repository.accept(nearby.id).createdAt)
        assertEquals(expected, repository.assigned().single().createdAt)
        assertEquals(expected, repository.detail(nearby.id).createdAt)
    }

    @Test
    fun keepsDetailsAvailableWhenApiOmitsTheDate() = runBlocking {
        val repository = repository("")
        val nearby = repository.refreshNearby(area).single()

        assertNull(repository.preview(nearby).createdAt)
        assertNull(repository.detail(nearby.id).createdAt)
    }

    private fun repository(timestampField: String): HttpVolunteerRepository {
        val nearby = """
            {"items":[{
                "id":"$requestId","category":"compañía",$timestampField
                "approximateLocation":{"latitude":-12.04,"longitude":-77.03},
                "approximateDistanceKm":1.2
            }]}
        """.trimIndent()
        val detail = """
            {
                "id":"$requestId","category":"compañía",$timestampField
                "location":{"latitude":-12.04,"longitude":-77.03},
                "status":"ACEPTADA","description":"Solicitud de prueba","audioId":null
            }
        """.trimIndent()
        val client =
            OkHttpClient.Builder()
                .addInterceptor { chain ->
                    val request = chain.request()
                    val body =
                        when (request.url.encodedPath) {
                            "/v1/volunteer/nearby" -> nearby
                            "/v1/volunteer/nearby/$requestId" ->
                                """{"description":"Solicitud de prueba","audioId":null}"""
                            "/v1/requests/$requestId", "/v1/requests/$requestId/accept" -> detail
                            "/v1/requests" -> """{"items":[$detail]}"""
                            else -> error("Unexpected endpoint: ${request.url.encodedPath}")
                        }
                    Response.Builder()
                        .request(request)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(body.toResponseBody())
                        .build()
                }.build()
        return HttpVolunteerRepository("https://example.test", client) { "test-session" }
    }
}
