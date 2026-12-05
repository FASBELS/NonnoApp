package com.example.nonnoapp.core.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.LruCache
import com.example.nonnoapp.NonnoApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.math.max
import java.util.concurrent.ConcurrentHashMap

/** Keeps profile photo network and bitmap work off the UI thread. */
internal object AccountPhotoCache {
    private val encodedPhotos = ConcurrentHashMap<String, String>()
    private val encodedMutex = Mutex()
    private val bitmaps = object : LruCache<String, Bitmap>(8 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = max(1, value.byteCount / 1024)
    }

    suspend fun load(app: NonnoApplication, owner: String, maxDimension: Int): Photo? {
        val encoded = encodedMutex.withLock {
            encodedPhotos[owner] ?: run {
                val value = withContext(Dispatchers.IO) {
                    JSONObject(app.api.request("GET", "/v1/me/photo", expectedOwner = owner))
                        .optString("photoBase64").takeUnless { it.isBlank() || it == "null" }
                }
                if (value != null) encodedPhotos[owner] = value
                value
            }
        } ?: return null
        val bitmap = withContext(Dispatchers.Default) {
            val key = "$owner:${maxDimension.coerceAtLeast(1)}"
            bitmaps.get(key) ?: decodeSync(encoded, maxDimension).also { decoded ->
                if (decoded != null) bitmaps.put(key, decoded)
            }
        }
        return Photo(encoded, bitmap)
    }

    suspend fun decode(encoded: String, maxDimension: Int): Bitmap? = withContext(Dispatchers.Default) {
        decodeSync(encoded, maxDimension)
    }

    private fun decodeSync(encoded: String, maxDimension: Int): Bitmap? = runCatching {
            val bytes = Base64.decode(encoded, Base64.DEFAULT)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            val limit = maxDimension.coerceAtLeast(1)
            while (bounds.outWidth / sample > limit || bounds.outHeight / sample > limit) sample *= 2
            BitmapFactory.decodeByteArray(
                bytes, 0, bytes.size,
                BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.RGB_565 },
            )
        }.getOrNull()

    fun store(owner: String, encoded: String) {
        encodedPhotos[owner] = encoded
        bitmaps.snapshot().keys.filter { it.startsWith("$owner:") }.forEach(bitmaps::remove)
    }

    fun storeBitmap(owner: String, maxDimension: Int, bitmap: Bitmap) {
        bitmaps.put("$owner:${maxDimension.coerceAtLeast(1)}", bitmap)
    }

    data class Photo(val encoded: String, val bitmap: Bitmap?)
}
