package com.example.nonno.files

import java.io.InputStream
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class FileKind(val mime: String, val extension: String) {
    AUDIO("audio/mp4", "m4a"),
    PHOTO("image/png", "png"),
}

data class PrivateFile(
    val id: String,
    val owner: String,
    val operation: String,
    val kind: FileKind,
    val mime: String,
    val extension: String,
    val size: Long,
    val sha256: String,
    val createdAt: Long,
    val requestId: String? = null,
    val storageKey: String? = null,
)

data class FileResponse(val id: String, val mime: String, val size: Long)

class FileProblem(val status: Int, val code: String) : RuntimeException(code)

interface FileRepository {
    suspend fun byOperation(owner: String, operation: String): PrivateFile?

    suspend fun byId(id: String): PrivateFile?

    suspend fun saveIfAbsent(file: PrivateFile): PrivateFile

    suspend fun link(id: String, owner: String, requestId: String): Boolean

    suspend fun removeUnlinkedBefore(before: Long): List<PrivateFile>
}

class PrivateFileStorage(root: Path) {
    val root: Path = root.toAbsolutePath().normalize().also { Files.createDirectories(it) }

    fun path(file: PrivateFile): Path {
        UUID.fromString(file.id)
        require(
            file.extension in
                setOf(
                    "m4a",
                    "mp4",
                    "png",
                    "jpg",
                    "jpeg",
                    "webp",
                    "mp3",
                    "ogg",
                    "webm",
                    "3gp",
                    "3gpp",
                ),
        )
        return root.resolve(file.storageKey ?: (file.id + "." + file.extension)).normalize().also {
            require(it.startsWith(root) && it != root) { "Invalid private storage key" }
        }
    }

    fun write(file: PrivateFile, content: ByteArray) {
        Files.write(path(file), content, java.nio.file.StandardOpenOption.CREATE_NEW)
    }

    fun delete(file: PrivateFile) {
        Files.deleteIfExists(path(file))
    }
}

class PrivateFileService(
    private val repo: FileRepository,
    private val storage: PrivateFileStorage,
    private val allowedReader: suspend (reader: String, file: PrivateFile) -> Boolean = { _, _ ->
        false
    },
    private val clock: () -> Long = System::currentTimeMillis,
) {
    companion object {
        const val MAX_BYTES = 5 * 1024 * 1024
    }

    private val uploads = Mutex()

    suspend fun upload(
        owner: String,
        operation: String,
        kind: FileKind,
        input: InputStream,
    ): PrivateFile =
        withContext(Dispatchers.IO) {
            if (
                owner.isBlank() ||
                    owner.length > 128 ||
                    !operation.matches(Regex("[A-Za-z0-9_-]{1,128}"))
            )
                throw FileProblem(400, "invalid_operation")
            val bytes = input.readNBytes(MAX_BYTES + 1)
            if (bytes.size > MAX_BYTES) throw FileProblem(413, "file_too_large")
            val format = FileContent.validate(kind, bytes)
            val digest =
                MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {
                    "%02x".format(it)
                }
            uploads.withLock {
                withContext(kotlinx.coroutines.NonCancellable) commit@{
                    val previous = repo.byOperation(owner, operation)
                    if (previous != null) {
                        if (previous.sha256 != digest || previous.kind != kind)
                            throw FileProblem(409, "operation_conflict")
                        if (!Files.isRegularFile(storage.path(previous)))
                            throw FileProblem(503, "storage_unavailable")
                        return@commit previous
                    }
                    val file =
                        PrivateFile(
                            UUID.randomUUID().toString(),
                            owner,
                            operation,
                            kind,
                            format.first,
                            format.second,
                            bytes.size.toLong(),
                            digest,
                            clock(),
                        )
                    storage.write(file, bytes)
                    val saved =
                        try {
                            repo.saveIfAbsent(file)
                        } catch (e: Exception) {
                            storage.delete(file)
                            throw e
                        }
                    if (saved.id != file.id) {
                        storage.delete(file)
                        if (saved.sha256 != digest || saved.kind != kind)
                            throw FileProblem(409, "operation_conflict")
                    }
                    saved
                }
            }
        }

    suspend fun download(reader: String, id: String): Pair<PrivateFile, Path> =
        withContext(Dispatchers.IO) {
            if (runCatching { UUID.fromString(id) }.isFailure)
                throw FileProblem(404, "file_not_found")
            val file = repo.byId(id) ?: throw FileProblem(404, "file_not_found")
            if (file.owner != reader && (file.requestId == null || !allowedReader(reader, file)))
                throw FileProblem(404, "file_not_found")
            val path = storage.path(file)
            if (!Files.isRegularFile(path)) throw FileProblem(404, "file_not_found")
            file to path
        }

    suspend fun link(id: String, owner: String, requestId: String) {
        require(requestId.isNotBlank() && requestId.length <= 128)
        if (!repo.link(id, owner, requestId)) throw FileProblem(404, "file_not_found")
    }

    suspend fun cleanupUnlinked(before: Long): Int =
        withContext(Dispatchers.IO) {
            require(before <= clock() - 24 * 60 * 60 * 1000L)
            val files = repo.removeUnlinkedBefore(before)
            files.forEach(storage::delete)
            files.size
        }
}
