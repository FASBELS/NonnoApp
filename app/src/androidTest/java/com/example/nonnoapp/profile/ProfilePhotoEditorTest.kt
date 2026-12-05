package com.example.nonnoapp.profile

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Base64
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.nonnoapp.MainActivity
import com.example.nonnoapp.NonnoApplication
import com.example.nonnoapp.R
import com.example.nonnoapp.core.session.Account
import com.example.nonnoapp.core.session.AccountSession
import com.example.nonnoapp.core.ui.components.AccountPhotoCache
import com.example.nonnoapp.core.ui.theme.NonnoAppTheme
import com.example.nonnoapp.features.elder.presentation.AdultoMayorTheme
import com.example.nonnoapp.features.elder.presentation.AdultoPerfilScreen
import com.example.nonnoapp.features.volunteer.presentation.VolunteerAppearance
import com.example.nonnoapp.features.volunteer.presentation.VolunteerProfileScreen
import java.io.ByteArrayOutputStream
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Exercises the actual profile screens without changing an account or photo on the server. */
@RunWith(AndroidJUnit4::class)
class ProfilePhotoEditorTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val app get() = instrumentation.targetContext.applicationContext as NonnoApplication
    private val photo = hasContentDescription("Tu foto de perfil") or hasContentDescription("Foto de perfil")

    @Test fun elderKeepsOnePhotoWhileEditingAndSelecting() = verifyProfile("ELDER", "adulto")

    @Test fun volunteerKeepsOnePhotoWhileEditingAndSelecting() = verifyProfile("VOLUNTEER", "voluntario")

    private fun verifyProfile(role: String, prefix: String) {
        val originalSession = app.sessions.session.value
        val owner = "profile-layout-${role.lowercase()}"
        val source = BitmapFactory.decodeResource(app.resources, R.drawable.adulto_mayor)
        val output = ByteArrayOutputStream()
        source.compress(Bitmap.CompressFormat.JPEG, 85, output)
        source.recycle()
        AccountPhotoCache.store(owner, Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP))
        val registryOwner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(
                    requestCode: Int, contract: ActivityResultContract<I, O>, input: I,
                    options: ActivityOptionsCompat?,
                ) {
                    // Simulate a gallery result; the real picker still decodes and previews the URI.
                    val selected = Uri.parse("android.resource://${app.packageName}/${R.drawable.voluntario}")
                    Handler(Looper.getMainLooper()).post {
                        dispatchResult(requestCode, Activity.RESULT_OK, Intent().setData(selected))
                    }
                }
            }
        }
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    app.sessions.save(AccountSession(
                        token = "profile-layout-test", expiresAt = System.currentTimeMillis() + 600_000,
                        user = Account(owner, role, "Usuario de prueba", "prueba@example.test", null),
                    ))
                    activity.setContent {
                        NonnoAppTheme {
                            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner) {
                                Scaffold(contentWindowInsets = WindowInsets.systemBars) { insets ->
                                    val screen = Modifier.fillMaxSize().padding(insets)
                                    if (role == "ELDER") AdultoMayorTheme {
                                        AdultoPerfilScreen(
                                            nombre = "Usuario de prueba", correo = "prueba@example.test",
                                            correoRequerido = true, ocupado = false, error = null, casaLista = true,
                                            onNombre = {}, onCorreo = {}, onVolver = {}, onCasa = {},
                                            onGuardar = {}, onCerrarSesion = {}, modifier = screen,
                                        )
                                    } else VolunteerAppearance {
                                        VolunteerProfileScreen(
                                            displayName = "Usuario de prueba", name = "Usuario de prueba",
                                            email = "prueba@example.test", busy = false, error = null,
                                            onTrustedContacts = {}, onNameChange = {}, onBack = {},
                                            onSave = {}, onLogout = {}, modifier = screen,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                compose.waitUntil(10_000) { compose.onAllNodes(photo).fetchSemanticsNodes().size == 1 }
                capture("${prefix}-01-perfil")
                compose.onNodeWithText("✎ Editar foto").performScrollTo().performClick()
                compose.waitUntil(10_000) {
                    compose.onAllNodesWithText("Galería").fetchSemanticsNodes().isNotEmpty() &&
                        compose.onAllNodesWithContentDescription("Foto de perfil").fetchSemanticsNodes().isNotEmpty()
                }
                capture("${prefix}-02-editar")
                compose.onAllNodes(photo).assertCountEquals(1)
                compose.onNodeWithText("Usar esta foto").assertIsNotEnabled()
                compose.onAllNodesWithText("Cancelar").assertCountEquals(1)
                compose.onNodeWithText("Descartar").assertDoesNotExist()
                compose.onNodeWithText("Galería").performScrollTo().performClick()
                compose.waitUntil(10_000) {
                    compose.onAllNodes(hasText("Usar esta foto") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNodeWithText("Usar esta foto").performScrollTo().assertIsEnabled()
                capture("${prefix}-03-foto-seleccionada")
                compose.onAllNodes(photo).assertCountEquals(1)
                compose.onAllNodesWithText("Cancelar").assertCountEquals(1)
                compose.onNodeWithText("Descartar").assertDoesNotExist()
                compose.onNodeWithText("Cancelar").performScrollTo().performClick()
                compose.onNodeWithText("Galería").assertDoesNotExist()
                compose.onAllNodes(photo).assertCountEquals(1)
                compose.onNodeWithText("✎ Editar foto").performScrollTo().performClick()
                compose.onNodeWithText("Usar esta foto").assertIsNotEnabled()
                compose.onNodeWithText("Cancelar").performScrollTo().performClick()
            }
        } finally {
            if (originalSession == null) app.sessions.clear() else app.sessions.save(originalSession)
        }
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        val phase = InstrumentationRegistry.getArguments().getString("profileCapturePhase", "despues")
        val directory = File(app.getExternalFilesDir(null), "profile-review/$phase").apply { mkdirs() }
        requireNotNull(instrumentation.uiAutomation.takeScreenshot()).let { screenshot ->
            File(directory, "$name.png").outputStream().use { screenshot.compress(Bitmap.CompressFormat.PNG, 100, it) }
            screenshot.recycle()
        }
    }
}
