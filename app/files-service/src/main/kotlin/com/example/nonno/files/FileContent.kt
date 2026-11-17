package com.example.nonno.files

import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.imageio.ImageIO

object FileContent {
    fun validate(kind: FileKind, bytes: ByteArray): Pair<String, String> {
        if (bytes.isEmpty()) throw FileProblem(422, "empty_file")
        return when (kind) {
            FileKind.PHOTO -> image(bytes)
            FileKind.AUDIO -> {
                audio(bytes)
                "audio/mp4" to "m4a"
            }
        }
    }

    private fun image(bytes: ByteArray): Pair<String, String> {
        val png =
            bytes.take(8).toByteArray().contentEquals(byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10))
        val jpg =
            bytes.size > 3 &&
                bytes[0] == 0xFF.toByte() &&
                bytes[1] == 0xD8.toByte() &&
                bytes[2] == 0xFF.toByte()
        if (!png && !jpg) throw FileProblem(415, "unsupported_image")
        javax.imageio.stream.MemoryCacheImageInputStream(ByteArrayInputStream(bytes)).use { stream
            ->
            val readers = ImageIO.getImageReaders(stream)
            if (!readers.hasNext()) throw FileProblem(422, "invalid_image")
            val reader = readers.next()
            try {
                reader.input = stream
                val width = reader.getWidth(0)
                val height = reader.getHeight(0)
                if (width !in 1..4096 || height !in 1..4096)
                    throw FileProblem(422, "image_dimensions")
                if (reader.read(0) == null) throw FileProblem(422, "invalid_image")
            } catch (e: FileProblem) {
                throw e
            } catch (_: Exception) {
                throw FileProblem(422, "invalid_image")
            } finally {
                reader.dispose()
            }
        }
        return if (png) "image/png" to "png" else "image/jpeg" to "jpg"
    }

    private fun audio(bytes: ByteArray) {
        val b = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        var ftyp = false
        var media = false
        var sound = false
        var video = false
        var duration: Double? = null
        fun text(i: Int) = String(bytes, i, 4, Charsets.US_ASCII)
        fun boxes(from: Int, end: Int, depth: Int) {
            if (depth > 5) throw FileProblem(422, "invalid_audio")
            var p = from
            while (p < end) {
                if (end - p < 8) throw FileProblem(422, "invalid_audio")
                val size32 = b.getInt(p).toLong() and 0xffffffffL
                val header = if (size32 == 1L) 16 else 8
                if (end - p < header) throw FileProblem(422, "invalid_audio")
                val size =
                    when (size32) {
                        0L -> (end - p).toLong()
                        1L -> b.getLong(p + 8)
                        else -> size32
                    }
                if (size < header || size > end - p) throw FileProblem(422, "invalid_audio")
                val body = p + header
                val next = p + size.toInt()
                when (text(p + 4)) {
                    "ftyp" -> {
                        if (next - body < 8) throw FileProblem(422, "invalid_audio")
                        ftyp = true
                    }
                    "mdat" -> media = next > body
                    "moov",
                    "trak",
                    "mdia" -> boxes(body, next, depth + 1)
                    "hdlr" ->
                        if (next - body >= 12) {
                            sound = sound || text(body + 8) == "soun"
                            video = video || text(body + 8) == "vide"
                        }
                    "mvhd" -> {
                        val version = bytes[body].toInt()
                        val scaleOffset =
                            if (version == 0) 12
                            else if (version == 1) 20 else throw FileProblem(422, "invalid_audio")
                        if (next - body < scaleOffset + 4 + if (version == 0) 4 else 8)
                            throw FileProblem(422, "invalid_audio")
                        val scale = b.getInt(body + scaleOffset).toLong() and 0xffffffffL
                        val ticks =
                            if (version == 0)
                                b.getInt(body + scaleOffset + 4).toLong() and 0xffffffffL
                            else b.getLong(body + scaleOffset + 4)
                        if (scale == 0L || ticks <= 0) throw FileProblem(422, "invalid_audio")
                        duration = ticks.toDouble() / scale
                    }
                }
                p = next
            }
        }
        try {
            boxes(0, bytes.size, 0)
        } catch (e: FileProblem) {
            throw e
        } catch (_: Exception) {
            throw FileProblem(422, "invalid_audio")
        }
        if (!ftyp || !media || !sound || video || duration == null || duration!! !in 1.0..60.0)
            throw FileProblem(422, "invalid_audio")
    }
}
