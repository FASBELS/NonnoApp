package com.example.nonno.files

import io.ktor.http.*
import io.ktor.http.content.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.utils.io.jvm.javaio.toInputStream

fun Route.privateFileRoutes(service: PrivateFileService, authProvider: String = "auth-jwt") {
    authenticate(authProvider) {
        route("/v1/files") {
            post("/{kind}") {
                val owner =
                    call.principal<JWTPrincipal>()?.payload?.subject?.takeIf { it.isNotBlank() }
                if (owner == null) {
                    call.respond(HttpStatusCode.Unauthorized)
                    return@post
                }
                try {
                    val kind =
                        runCatching { FileKind.valueOf(call.parameters["kind"].orEmpty()) }
                            .getOrNull() ?: throw FileProblem(400, "invalid_kind")
                    val operation =
                        call.request.header("Idempotency-Key")
                            ?: throw FileProblem(400, "missing_operation")
                    var uploaded: PrivateFile? = null
                    val multipart =
                        call.receiveMultipart(
                            formFieldLimit = PrivateFileService.MAX_BYTES.toLong() + 1024,
                        )
                    multipart.forEachPart { part ->
                        try {
                            if (part is PartData.FileItem) {
                                if (part.name != "file" || uploaded != null)
                                    throw FileProblem(400, "one_file_required")
                                part.provider().toInputStream().use {
                                    uploaded = service.upload(owner, operation, kind, it)
                                }
                            }
                        } finally {
                            part.dispose()
                        }
                    }
                    val file = uploaded ?: throw FileProblem(400, "file_required")
                    call.respond(
                        HttpStatusCode.Created,
                        FileResponse(file.id, file.mime, file.size),
                    )
                } catch (e: FileProblem) {
                    call.respond(HttpStatusCode.fromValue(e.status), mapOf("error" to e.code))
                }
            }
            get("/{id}") {
                val owner =
                    call.principal<JWTPrincipal>()?.payload?.subject?.takeIf { it.isNotBlank() }
                if (owner == null) {
                    call.respond(HttpStatusCode.Unauthorized)
                    return@get
                }
                try {
                    val (file, path) = service.download(owner, call.parameters["id"].orEmpty())
                    call.response.header(HttpHeaders.CacheControl, "private, no-store")
                    call.response.header(HttpHeaders.ContentType, file.mime)
                    call.response.header(
                        HttpHeaders.ContentDisposition,
                        ContentDisposition.Attachment.withParameter(
                                ContentDisposition.Parameters.FileName,
                                file.id + "." + file.extension,
                            )
                            .toString(),
                    )
                    call.respondFile(path.toFile())
                } catch (e: FileProblem) {
                    call.respond(HttpStatusCode.fromValue(e.status), mapOf("error" to e.code))
                }
            }
        }
    }
}
