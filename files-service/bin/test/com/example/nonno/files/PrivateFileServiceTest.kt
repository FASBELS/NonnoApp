package com.example.nonno.files

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import javax.imageio.ImageIO

class PrivateFileServiceTest {
    @get:Rule val temp = TemporaryFolder()
    private val repo = MemoryFiles()
    private fun service(clock: () -> Long = { 0L }) = PrivateFileService(repo, PrivateFileStorage(temp.root.toPath()), clock = clock)
    @Test fun idempotenciaDevuelveMismoArchivo() = runBlocking {
        val s = service(); val bytes = png()
        val a = s.upload("owner", "op1", FileKind.PHOTO, bytes.inputStream())
        val b = s.upload("owner", "op1", FileKind.PHOTO, bytes.inputStream())
        assertEquals(a.id, b.id); assertEquals(1, repo.files.size)
    }
    @Test fun mismaOperacionConOtrosBytesEsConflicto() = runBlocking {
        val s = service(); s.upload("owner", "op1", FileKind.PHOTO, png().inputStream())
        fails(409) { s.upload("owner", "op1", FileKind.PHOTO, png(0xff0000).inputStream()) }; Unit
    }
    @Test fun otroUsuarioNoPuedeDescargar() = runBlocking {
        val s = service(); val f = s.upload("owner", "op1", FileKind.PHOTO, png().inputStream())
        fails(404) { s.download("otro", f.id) }; Unit
    }
    @Test fun propietarioDescargaSinRevelarRutasEnMetadata() = runBlocking {
        val s = service(); val f = s.upload("owner", "op1", FileKind.PHOTO, png().inputStream())
        assertTrue(s.download("owner", f.id).second.toFile().isFile)
        assertEquals("image/png", f.mime)
    }
    @Test fun limiteSeAplicaAlContenidoReal() = runBlocking {
        fails(413) { service().upload("owner", "op1", FileKind.PHOTO, ByteArray(PrivateFileService.MAX_BYTES + 1).inputStream()) }; Unit
    }
    @Test fun rechazaTextoConExtensionFalsa() = runBlocking {
        fails(415) { service().upload("owner", "op1", FileKind.PHOTO, "no soy una foto".byteInputStream()) }; Unit
    }
    @Test fun audioValidaDuracionYTipoDePista() {
        assertEquals("audio/mp4", FileContent.validate(FileKind.AUDIO, mp4(5000)).first)
        try { FileContent.validate(FileKind.AUDIO, mp4(61000)); fail() } catch (e: FileProblem) { assertEquals(422, e.status) }
        try { FileContent.validate(FileKind.AUDIO, mp4(5000, "vide")); fail() } catch (e: FileProblem) { assertEquals(422, e.status) }
    }
    @Test fun cleanupPreservaArchivosVinculados() = runBlocking {
        val first = service()
        val a = first.upload("owner", "op1", FileKind.PHOTO, png().inputStream())
        val b = first.upload("owner", "op2", FileKind.PHOTO, png().inputStream())
        first.link(a.id, "owner", "request1")
        assertEquals(1, service { 3 * 86400000L }.cleanupUnlinked(86400000L))
        assertNotNull(repo.byId(a.id)); assertNull(repo.byId(b.id))
    }
    @Test fun noPermiteVincularArchivoAjeno() = runBlocking {
        val s = service(); val f = s.upload("owner", "op1", FileKind.PHOTO, png().inputStream())
        fails(404) { s.link(f.id, "otro", "request1") }; Unit
    }
    @Test fun noPermiteRecorrerDirectorios() = runBlocking { fails(404) { service().download("owner", "../../otro") }; Unit }

    private suspend fun fails(status: Int, action: suspend () -> Any?) {
        try { action(); fail("Expected $status") } catch (e: FileProblem) { assertEquals(status, e.status) }
    }
    companion object {
        fun png(color: Int = 0): ByteArray = ByteArrayOutputStream().use { out ->
            val image = BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB); image.setRGB(0, 0, color)
            ImageIO.write(image, "png", out); out.toByteArray()
        }
        fun mp4(duration: Int, handler: String = "soun"): ByteArray {
            fun box(type: String, body: ByteArray) = ByteBuffer.allocate(body.size + 8).putInt(body.size + 8).put(type.toByteArray()).put(body).array()
            val mvhd = ByteBuffer.allocate(20).putInt(0).putInt(0).putInt(0).putInt(1000).putInt(duration).array()
            val hdlr = ByteBuffer.allocate(12).putInt(0).putInt(0).put(handler.toByteArray()).array()
            return box("ftyp", "isom0000".toByteArray()) + box("moov", box("mvhd", mvhd) + box("trak", box("mdia", box("hdlr", hdlr)))) + box("mdat", byteArrayOf(1,2))
        }
    }
}

internal class MemoryFiles : FileRepository {
    val files = linkedMapOf<String, PrivateFile>()
    override suspend fun byOperation(owner: String, operation: String) = files.values.find { it.owner == owner && it.operation == operation }
    override suspend fun byId(id: String) = files[id]
    override suspend fun saveIfAbsent(file: PrivateFile): PrivateFile = byOperation(file.owner, file.operation) ?: file.also { files[it.id] = it }
    override suspend fun link(id: String, owner: String, requestId: String): Boolean {
        val f = files[id]?.takeIf { it.owner == owner && (it.requestId == null || it.requestId == requestId) } ?: return false
        files[id] = f.copy(requestId = requestId); return true
    }
    override suspend fun removeUnlinkedBefore(before: Long): List<PrivateFile> {
        val matches = files.values.filter { it.requestId == null && it.createdAt < before }; matches.forEach { files.remove(it.id) }; return matches
    }
}
