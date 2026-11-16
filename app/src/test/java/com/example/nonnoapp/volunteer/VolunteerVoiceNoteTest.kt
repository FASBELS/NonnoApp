package com.example.nonnoapp.volunteer

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VolunteerVoiceNoteTest {
    @get:Rule val files = TemporaryFolder()

    @Test fun assignedAudioIsReadFromDetailAndDownloadedWithVolunteerSession() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val taskId = "cf36f6a2-d604-4c95-b9ff-a9d7668a684e"
            val audioId = "19e73881-626f-4d64-91ac-6612703e1247"
            val repository = HttpVolunteerRepository("http://127.0.0.1:${server.port}", OkHttpClient()) {
                "test-volunteer-token"
            }
            val detail = """
                {"id":"$taskId","category":"compras","description":"","status":"ACEPTADA",
                 "location":{"latitude":-12.05,"longitude":-77.04},"audioId":"$audioId"}
            """.trimIndent()
            server.enqueue(MockResponse().setBody(detail))
            server.enqueue(MockResponse().setHeader("Content-Type", "audio/mp4").setBody("test audio bytes"))
            server.enqueue(MockResponse().setBody(detail.replace("\"$audioId\"", "null")))

            val voiceNote = repository.detail(taskId)
            assertEquals(audioId, voiceNote.audioId)
            val target = File(files.root, "voice.m4a")
            repository.downloadAudio(requireNotNull(voiceNote.audioId), target)
            assertEquals("test audio bytes", target.readText())
            assertEquals("/v1/requests/$taskId", server.takeRequest().path)
            val download = server.takeRequest()
            assertEquals("/v1/files/$audioId", download.path)
            assertEquals("Bearer test-volunteer-token", download.getHeader("Authorization"))
            assertNull(repository.detail(taskId).audioId)
        }
    }
}
