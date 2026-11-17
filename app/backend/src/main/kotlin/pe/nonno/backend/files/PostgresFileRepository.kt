package pe.nonno.backend.files

import com.example.nonno.files.FileKind
import com.example.nonno.files.FileRepository
import com.example.nonno.files.PrivateFile
import java.sql.Connection
import java.sql.ResultSet
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pe.nonno.backend.volunteers.VOLUNTEER_PREVIEW_ACCESS

class PostgresFileRepository(private val connect: () -> Connection) : FileRepository {
    private val select =
        """SELECT f.*, n.request_id FROM private_files f
        LEFT JOIN request_voice_notes n ON n.file_id=f.id WHERE f.status='READY' AND """

    private fun ResultSet.file() =
        PrivateFile(
            getObject("id").toString(),
            getObject("owner_id").toString(),
            getString("operation_id").orEmpty(),
            if (getString("kind") == "VOICE_NOTE") FileKind.AUDIO else FileKind.PHOTO,
            getString("media_type"),
            getString("extension")
                ?: when (getString("media_type")) {
                    "audio/mp4" -> "m4a"
                    "audio/mpeg" -> "mp3"
                    "audio/ogg" -> "ogg"
                    "audio/webm" -> "webm"
                    "audio/3gpp" -> "3gp"
                    "image/jpeg" -> "jpg"
                    "image/webp" -> "webp"
                    else -> "png"
                },
            getLong("size_bytes"),
            getString("checksum_sha256"),
            getTimestamp("created_at").time,
            getString("request_id"),
            getString("storage_key"),
        )

    private suspend fun find(where: String, vararg values: Any): PrivateFile? =
        withContext(Dispatchers.IO) {
            connect().use { db ->
                db.prepareStatement(select + where).use { q ->
                    values.forEachIndexed { i, v -> q.setObject(i + 1, v) }
                    q.executeQuery().use { if (it.next()) it.file() else null }
                }
            }
        }

    override suspend fun byId(id: String) = find("f.id=?", UUID.fromString(id))

    override suspend fun byOperation(owner: String, operation: String) =
        find("f.owner_id=? AND f.operation_id=?", UUID.fromString(owner), operation)

    override suspend fun saveIfAbsent(file: PrivateFile): PrivateFile {
        withContext(Dispatchers.IO) {
            connect().use { db ->
                db.prepareStatement(
                        """
            INSERT INTO private_files(id,owner_id,kind,storage_key,media_type,size_bytes,checksum_sha256,created_at,operation_id,extension)
            VALUES (?,?,?,?,?,?,?,?,?,?) ON CONFLICT(owner_id,operation_id) WHERE operation_id IS NOT NULL DO NOTHING
        """,
                    )
                    .use { q ->
                        q.setObject(1, UUID.fromString(file.id))
                        q.setObject(2, UUID.fromString(file.owner))
                        q.setString(
                            3,
                            if (file.kind == FileKind.AUDIO) "VOICE_NOTE" else "PROFILE_PHOTO",
                        )
                        q.setString(4, "${file.id}.${file.extension}")
                        q.setString(5, file.mime)
                        q.setLong(6, file.size)
                        q.setString(7, file.sha256)
                        q.setTimestamp(
                            8,
                            java.sql.Timestamp.from(Instant.ofEpochMilli(file.createdAt)),
                        )
                        q.setString(9, file.operation)
                        q.setString(10, file.extension)
                        q.executeUpdate()
                    }
            }
        }
        return requireNotNull(byOperation(file.owner, file.operation))
    }

    override suspend fun link(id: String, owner: String, requestId: String): Boolean =
        withContext(Dispatchers.IO) {
            connect().use { db ->
                db.prepareStatement(
                        """INSERT INTO request_voice_notes(request_id,owner_id,file_id)
            SELECT r.id,r.owner_id,f.id FROM requests r JOIN private_files f ON f.owner_id=r.owner_id
            WHERE r.id=? AND r.owner_id=? AND f.id=? AND f.kind='VOICE_NOTE' AND f.status='READY'
            ON CONFLICT(request_id) DO NOTHING""",
                    )
                    .use { q ->
                        q.setObject(1, UUID.fromString(requestId))
                        q.setObject(2, UUID.fromString(owner))
                        q.setObject(3, UUID.fromString(id))
                        q.executeUpdate() == 1
                    }
            }
        }

    override suspend fun removeUnlinkedBefore(before: Long): List<PrivateFile> =
        withContext(Dispatchers.IO) {
            connect().use { db ->
                db.autoCommit = false
                try {
                    val rows =
                        db.prepareStatement(
                                select +
                                    "f.created_at < ? AND NOT EXISTS(SELECT 1 FROM request_voice_notes n WHERE n.file_id=f.id) AND NOT EXISTS(SELECT 1 FROM profile_photos p WHERE p.file_id=f.id) FOR UPDATE OF f",
                            )
                            .use {
                                it.setTimestamp(1, java.sql.Timestamp(before))
                                it.executeQuery().use { r ->
                                    buildList { while (r.next()) add(r.file()) }
                                }
                            }
                    rows.forEach { file ->
                        db.prepareStatement("DELETE FROM private_files WHERE id=?").use {
                            it.setObject(1, UUID.fromString(file.id))
                            it.executeUpdate()
                        }
                    }
                    db.commit()
                    rows
                } catch (e: Exception) {
                    db.rollback()
                    throw e
                }
            }
        }

    suspend fun allowedReader(reader: String, file: PrivateFile): Boolean =
        withContext(Dispatchers.IO) {
            connect().use { db ->
                db.prepareStatement(
                        """SELECT 1 FROM request_voice_notes n JOIN requests r ON r.id=n.request_id
            WHERE n.file_id=? AND (r.owner_id=? OR r.volunteer_id=? OR $VOLUNTEER_PREVIEW_ACCESS)""",
                    )
                    .use { q ->
                        q.setObject(1, UUID.fromString(file.id))
                        q.setObject(2, UUID.fromString(reader))
                        q.setObject(3, UUID.fromString(reader))
                        q.setObject(4, UUID.fromString(reader))
                        q.executeQuery().use { it.next() }
                    }
            }
        }
}
