package com.example.nonnoapp.core.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.core.content.FileProvider
import com.example.nonnoapp.NonnoApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File

@Composable
fun ProfilePhotoPicker(
    value: String?,
    onChange: (String) -> Unit,
    required: Boolean = false,
    controlShape: Shape = ButtonDefaults.shape,
    controlMinHeight: Dp = 40.dp,
    onCancel: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<String?>(null) }
    var cameraUri by rememberSaveable { mutableStateOf<String?>(null) }
    fun load(uri: Uri) {
        busy = true
        error = null
        pending = null
        scope.launch {
            try {
                pending = withContext(Dispatchers.IO) {
                    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,options) }
                    require(options.outWidth > 0 && options.outHeight > 0) { "Imagen no válida" }
                    var sample = 1
                    while (options.outWidth/sample > 1024 || options.outHeight/sample > 1024) sample *= 2
                    val bitmap = context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply { inSampleSize = sample })
                    } ?: error("No se pudo abrir la foto")
                    val orientation = runCatching { context.contentResolver.openInputStream(uri)?.use {
                        android.media.ExifInterface(it).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION,1)
                    } ?: 1 }.getOrDefault(1)
                    val matrix = android.graphics.Matrix().apply {
                        when(orientation) {
                            2 -> setScale(-1f,1f)
                            3 -> setRotate(180f)
                            4 -> setScale(1f,-1f)
                            5 -> { setRotate(90f); postScale(-1f,1f) }
                            6 -> setRotate(90f)
                            7 -> { setRotate(270f); postScale(-1f,1f) }
                            8 -> setRotate(270f)
                        }
                    }
                    val rotated = Bitmap.createBitmap(bitmap,0,0,bitmap.width,bitmap.height,matrix,true)
                    val out = ByteArrayOutputStream()
                    rotated.compress(Bitmap.CompressFormat.JPEG,85,out)
                    require(out.size() <= 1_048_576) { "Elige una foto más pequeña" }
                    Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP)
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { error = "No se pudo cargar la foto. Prueba con otra imagen." }
            finally { busy = false }
        }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { it?.let(::load) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) cameraUri?.let { load(Uri.parse(it)) }
    }
    val preview = pending ?: value
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(preview) {
        bitmap = preview?.let { AccountPhotoCache.decode(it, 336) }
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        bitmap?.let { Image(it.asImageBitmap(),"Foto de perfil",Modifier.size(112.dp).clip(CircleShape),contentScale=ContentScale.Crop) }
        Text(if(required) "Foto de perfil obligatoria" else "Foto de perfil", style=MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(shape=controlShape,modifier=Modifier.heightIn(min=controlMinHeight),enabled=!busy,onClick={
                try {
                    val dir = File(context.cacheDir,"profile-camera").apply { mkdirs() }
                    val file = File.createTempFile("photo-", ".jpg",dir)
                    val uri = FileProvider.getUriForFile(context,context.packageName+".files",file)
                    cameraUri=uri.toString()
                    camera.launch(uri)
                } catch (_: Exception) { error="No se pudo abrir la cámara. Puedes elegir una foto de la galería." }
            }) { Text("Tomar foto") }
            OutlinedButton(shape=controlShape,modifier=Modifier.heightIn(min=controlMinHeight),enabled=!busy,onClick={ gallery.launch("image/*") }) { Text("Galería") }
        }
        if(busy) Text("Preparando foto…")
        Button(
            shape = controlShape,
            modifier = Modifier.heightIn(min = controlMinHeight),
            enabled = pending != null && !busy && error == null,
            onClick = { pending?.let(onChange); pending = null },
        ) { Text("Usar esta foto") }
        if (onCancel != null || pending != null) {
            TextButton(
                shape = controlShape,
                modifier = Modifier.heightIn(min = controlMinHeight),
                enabled = !busy,
                onClick = { pending = null; error = null; onCancel?.invoke() },
                colors = nonnoDestructiveTextButtonColors(),
            ) { Text("Cancelar") }
        }
        error?.let { com.example.nonnoapp.core.ui.components.SystemNotice(it) }
    }
}

@Composable
fun AccountPhotoEditor(
    controlShape: Shape = MaterialTheme.shapes.medium,
    controlMinHeight: Dp = 56.dp,
    belowPhoto: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val app = context.applicationContext as NonnoApplication
    val owner = app.sessions.current()?.user?.id ?: return
    val scope = rememberCoroutineScope()
    var value by remember(owner) { mutableStateOf<String?>(null) }
    val maxDimension = with(androidx.compose.ui.platform.LocalDensity.current) { 112.dp.roundToPx() }
    var bitmap by remember(owner) { mutableStateOf<Bitmap?>(null) }
    var edit by remember(owner) { mutableStateOf(false) }
    var status by remember(owner) { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    LaunchedEffect(owner, maxDimension) {
        try {
            AccountPhotoCache.load(app, owner, maxDimension)?.let { photo ->
                value = photo.encoded
                bitmap = photo.bitmap
            }
        } catch(e: CancellationException) { throw e }
        catch (_: Exception) { status="Puedes añadir o cambiar tu foto." }
    }
    Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
        // The picker replaces the current avatar while editing; it owns the single preview.
        if(edit && !saving) {
            ProfilePhotoPicker(
                value,
                controlShape = controlShape,
                controlMinHeight = controlMinHeight,
                onCancel = { edit = false },
                onChange = { photo ->
                    saving = true
                    scope.launch {
                        try {
                            app.api.request("PUT", "/v1/me/photo", mapOf("photoBase64" to photo), expectedOwner = owner)
                            AccountPhotoCache.store(owner, photo)
                            value = photo
                            bitmap = AccountPhotoCache.decode(photo, maxDimension)
                            bitmap?.let { AccountPhotoCache.storeBitmap(owner, maxDimension, it) }
                            edit = false
                            status = "Foto guardada."
                        } catch (e: CancellationException) { throw e }
                        catch (_: Exception) { status = "No se pudo guardar. Conservamos tu foto anterior; vuelve a intentarlo." }
                        finally { saving = false }
                    }
                },
            )
        } else {
            bitmap?.let { Image(it.asImageBitmap(),"Tu foto de perfil",Modifier.size(112.dp).clip(CircleShape),contentScale=ContentScale.Crop) }
            belowPhoto?.invoke()
            OutlinedButton(onClick={edit=true},enabled=!saving,shape=controlShape,modifier=Modifier.heightIn(min=controlMinHeight)) {
                Text("✎ Editar foto")
            }
        }
        if(saving) Text("Guardando foto…")
        status?.let { Text(it) }
    }
}

@Composable
fun AccountAvatar(fallback: String, size: androidx.compose.ui.unit.Dp = 56.dp) {
    val app = LocalContext.current.applicationContext as NonnoApplication
    val owner = app.sessions.current()?.user?.id
    val maxDimension = with(androidx.compose.ui.platform.LocalDensity.current) { size.roundToPx() }
    var bitmap by remember(owner, maxDimension) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(owner, maxDimension) {
        if (owner != null) {
            try { bitmap = AccountPhotoCache.load(app, owner, maxDimension)?.bitmap }
            catch(e: CancellationException) { throw e } catch(_:Exception) {}
        }
    }
    Surface(shape=CircleShape,color=MaterialTheme.colorScheme.primaryContainer,modifier=Modifier.size(size)) {
        Box(contentAlignment=Alignment.Center) {
            val displayedBitmap = bitmap
            if(displayedBitmap!=null) Image(displayedBitmap.asImageBitmap(),"Foto de perfil",Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
            else Text(fallback.take(1).uppercase(),style=MaterialTheme.typography.titleLarge)
        }
    }
}
