package com.example.nonno.files

import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.transactions.transaction
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class ExposedFileRepositoryTest {
    @Test fun persisteIdempotenciaYVinculoSinSobrescribir() = runBlocking {
        val db = Database.connect("jdbc:h2:mem:${UUID.randomUUID()};DB_CLOSE_DELAY=-1;MODE=MySQL", driver = "org.h2.Driver")
        transaction(db) { SchemaUtils.create(ArchivoTable) }
        val repo = ExposedFileRepository(db)
        val f = PrivateFile(UUID.randomUUID().toString(), "owner", "op1", FileKind.PHOTO, "image/png", "png", 20, "0".repeat(64), 1)
        assertEquals(f.id, repo.saveIfAbsent(f).id)
        assertEquals(f.id, repo.saveIfAbsent(f.copy(id = UUID.randomUUID().toString())).id)
        assertFalse(repo.link(f.id, "otro", "request1"))
        assertTrue(repo.link(f.id, "owner", "request1"))
        assertFalse(repo.link(f.id, "owner", "request2"))
        assertTrue(repo.removeUnlinkedBefore(100).isEmpty())
        assertEquals("request1", repo.byId(f.id)?.requestId)
    }
}
