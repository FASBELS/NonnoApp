package com.example.nonnoapp.emergency

import android.graphics.Bitmap
import android.util.Base64
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.nonnoapp.core.ui.components.AccountPhotoCache
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProfilePhotoDecodeTest {
    @Test
    fun largePhotoIsSampledToDisplaySize() = runBlocking {
        val source = Bitmap.createBitmap(2048, 1536, Bitmap.Config.ARGB_8888)
        val output = ByteArrayOutputStream()
        source.compress(Bitmap.CompressFormat.JPEG, 85, output)
        source.recycle()
        val decoded = AccountPhotoCache.decode(Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP), 192)
        assertNotNull(decoded)
        assertTrue(requireNotNull(decoded).width <= 192 && decoded.height <= 192)
    }

    @Test
    fun invalidPhotoFallsBackWithoutCrashing() = runBlocking {
        assertNull(AccountPhotoCache.decode("not-an-image", 192))
    }
}
