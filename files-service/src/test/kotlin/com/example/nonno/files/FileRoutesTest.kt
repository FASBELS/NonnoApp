package com.example.nonno.files

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.gson.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.routing.*
import io.ktor.server.testing.*
import io.ktor.server.application.install
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import com.google.gson.JsonParser

class FileRoutesTest {
    @get:Rule val temp = TemporaryFolder()
    private val algorithm = Algorithm.HMAC256("test-only-not-a-production-key")
    private fun token(owner: String) = JWT.create().withSubject(owner).sign(algorithm)
    @Test fun routesExigenJWT() = testApplication {
        application {
            install(ContentNegotiation) { gson() }
            install(Authentication) { jwt("auth-jwt") { verifier(JWT.require(algorithm).build()); validate { JWTPrincipal(it.payload) } } }
            routing { privateFileRoutes(PrivateFileService(MemoryFiles(), PrivateFileStorage(temp.root.toPath()))) }
        }
        assertEquals(HttpStatusCode.Unauthorized, client.get("/v1/files/unknown").status)
    }
    @Test fun cargaYDescargaAutorizadasYDenegacionAjena() = testApplication {
        application {
            install(ContentNegotiation) { gson() }
            install(Authentication) { jwt("auth-jwt") { verifier(JWT.require(algorithm).build()); validate { JWTPrincipal(it.payload) } } }
            routing { privateFileRoutes(PrivateFileService(MemoryFiles(), PrivateFileStorage(temp.root.toPath()))) }
        }
        val response = client.post("/v1/files/PHOTO") {
            bearerAuth(token("owner")); header("Idempotency-Key", "op1")
            setBody(MultiPartFormDataContent(formData {
                append("file", PrivateFileServiceTest.png(), Headers.build {
                    append(HttpHeaders.ContentDisposition, "filename=\"foto.png\"")
                    append(HttpHeaders.ContentType, "image/png")
                })
            }))
        }
        assertEquals(HttpStatusCode.Created, response.status)
        val id = JsonParser.parseString(response.bodyAsText()).asJsonObject["id"].asString
        assertEquals(HttpStatusCode.OK, client.get("/v1/files/$id") { bearerAuth(token("owner")) }.status)
        assertEquals(HttpStatusCode.NotFound, client.get("/v1/files/$id") { bearerAuth(token("otro")) }.status)
    }
}
