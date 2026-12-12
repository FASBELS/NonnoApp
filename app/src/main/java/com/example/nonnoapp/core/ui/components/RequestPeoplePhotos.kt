package com.example.nonnoapp.core.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.nonnoapp.NonnoApplication
import kotlinx.coroutines.CancellationException
import org.json.JSONArray

private data class RequestPerson(
    val id: String,
    val name: String,
    val role: String,
    val photo: android.graphics.Bitmap?,
    val ratingAverage: Double?,
    val ratingCount: Int,
)

@Composable
fun RequestPeoplePhotos(requestId: String, refreshKey: String? = null, modifier: Modifier = Modifier, loadPeople: (suspend () -> String)? = null) {
    val app = LocalContext.current.applicationContext as NonnoApplication
    val owner = app.sessions.remembered()?.user?.id
    var people by remember(requestId, owner) { mutableStateOf<List<RequestPerson>>(emptyList()) }
    var unavailable by remember(requestId, owner) { mutableStateOf(false) }
    val ratingVersion = RatingRefresh.version.intValue
    LaunchedEffect(requestId, owner, refreshKey, ratingVersion) {
        if (owner == null && loadPeople == null) return@LaunchedEffect
        try {
            val response = loadPeople?.invoke() ?: app.api.request("GET", "/v1/requests/$requestId/people", expectedOwner = owner)
            people = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                val json = JSONArray(response)
                (0 until json.length()).map { index ->
                    val row = json.getJSONObject(index)
                    val bitmap = row.optString("photoBase64").takeIf { it.isNotBlank() && it != "null" }?.let {
                        AccountPhotoCache.decode(it, 192)
                    }
                    RequestPerson(
                        row.optString("id"), row.getString("name"), row.getString("role"), bitmap,
                        if (row.isNull("ratingAverage")) null else row.optDouble("ratingAverage"),
                        row.optInt("ratingCount"),
                    )
                }.filterNot { it.id == owner }
            }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { unavailable = true }
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (unavailable) Text("No pudimos cargar las fotos de esta ayuda. Revisa tu conexión y vuelve a abrir el detalle.", style = MaterialTheme.typography.bodyMedium)
        people.forEach { person ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                person.photo?.let { bitmap ->
                    Image(bitmap.asImageBitmap(), "Foto de ${person.name}", Modifier.size(64.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                }
                Column(Modifier.weight(1f)) {
                    Text(person.name, style = MaterialTheme.typography.titleMedium)
                    Text(if (person.role == "ELDER") "Adulto mayor que solicita ayuda" else "Voluntario que atiende la ayuda", style = MaterialTheme.typography.bodyMedium)
                    if (person.role != "ELDER") RatingStars(person.ratingAverage, person.ratingCount)
                    if (person.photo == null) Text("Foto no disponible", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
