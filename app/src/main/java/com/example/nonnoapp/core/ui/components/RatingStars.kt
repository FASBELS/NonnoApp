package com.example.nonnoapp.core.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nonnoapp.NonnoApplication
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.util.Locale

val StarYellow = Color(0xFFFFC107)
private val StarEmpty = Color(0xFFF1F1F1)
private val StarBorder = Color(0xFFB07A00)
private val StarEmptyBorder = Color(0xFF9E9E9E)

/** Estrella con borde para que resalte, llena (amarilla) o vacía. */
@Composable
fun BorderedStar(filled: Boolean, size: Int, modifier: Modifier = Modifier) =
    PartialStar(if (filled) 1f else 0f, size, modifier)

/** Estrella llena en la proporción exacta [fraction] (0 = vacía, 1 = llena), con borde. */
@Composable
fun PartialStar(fraction: Float, size: Int, modifier: Modifier = Modifier) {
    val f = fraction.coerceIn(0f, 1f)
    androidx.compose.foundation.layout.Box(modifier, contentAlignment = Alignment.Center) {
        Text("★", fontSize = size.sp, color = StarEmpty)
        if (f > 0f) Text(
            "★", fontSize = size.sp, color = StarYellow,
            modifier = Modifier.drawWithContent {
                clipRect(right = this.size.width * f) { this@drawWithContent.drawContent() }
            },
        )
        Text(
            "★", fontSize = size.sp, color = if (f >= 0.5f) StarBorder else StarEmptyBorder,
            style = androidx.compose.ui.text.TextStyle(
                drawStyle = androidx.compose.ui.graphics.drawscope.Stroke(width = (size / 10f).coerceAtLeast(2f)),
            ),
        )
    }
}

/**
 * Promedio numérico + estrellas. Si la persona nunca fue calificada (count == 0) no muestra nada,
 * para no dar la impresión de un 0.
 */
@Composable
fun RatingStars(average: Double?, count: Int, modifier: Modifier = Modifier, starSize: Int = 18, showCount: Boolean = true) {
    if (average == null || count <= 0) return
    val text = String.format(Locale("es", "PE"), "%.1f", average)
    Row(
        modifier.semantics(mergeDescendants = true) {
            contentDescription = "Calificación $text de 5, $count ${if (count == 1) "calificación" else "calificaciones"}"
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(end = 4.dp))
        (1..5).forEach { n ->
            // Cada estrella se llena según el promedio real (3.6 = 3 llenas + 60 % de la cuarta).
            PartialStar((average - (n - 1)).coerceIn(0.0, 1.0).toFloat(), starSize)
        }
        if (showCount) Text(
            "($count)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

/** Carga el promedio de un usuario desde /v1/users/{id}/rating y lo muestra (nada si no tiene). */
@Composable
fun UserRatingStars(userId: String?, modifier: Modifier = Modifier, starSize: Int = 18, showCount: Boolean = true) {
    val app = LocalContext.current.applicationContext as NonnoApplication
    val owner = app.sessions.remembered()?.user?.id
    var summary by remember(userId) { mutableStateOf<Pair<Double?, Int>?>(null) }
    val refresh = RatingRefresh.version.intValue
    LaunchedEffect(userId, owner, refresh) {
        if (userId.isNullOrBlank() || owner == null) return@LaunchedEffect
        try {
            val json = JSONObject(app.api.request("GET", "/v1/users/$userId/rating", expectedOwner = owner))
            summary = (if (json.isNull("average")) null else json.getDouble("average")) to json.optInt("count")
        } catch (e: CancellationException) { throw e } catch (_: Exception) {}
    }
    summary?.let { RatingStars(it.first, it.second, modifier, starSize, showCount) }
}

/** Se incrementa al guardar una calificación para que el detalle la vuelva a leer. */
object RatingRefresh { val version = androidx.compose.runtime.mutableIntStateOf(0) }

/**
 * Muestra la calificación que el adulto mayor ya dio a la solicitud (de 0 a 5, no editable).
 * Si todavía no calificó, muestra [rateButton].
 */
@Composable
fun GivenRatingOrButton(requestId: String, rateButton: @Composable () -> Unit) {
    val app = LocalContext.current.applicationContext as NonnoApplication
    val owner = app.sessions.remembered()?.user?.id
    val refresh = RatingRefresh.version.intValue
    // null = cargando, -1 = sin calificar
    var score by remember(requestId) { mutableStateOf<Int?>(null) }
    LaunchedEffect(requestId, owner, refresh) {
        if (owner == null) return@LaunchedEffect
        score = try {
            JSONObject(app.api.request("GET", "/v1/requests/$requestId/rating", expectedOwner = owner)).getInt("score")
        } catch (e: CancellationException) { throw e }
        catch (e: com.example.nonnoapp.core.network.CommunityApiException) { if (e.status == 404) -1 else score }
        catch (_: Exception) { score }
    }
    when (val s = score) {
        null -> {}
        -1 -> rateButton()
        else -> Column(
            Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                contentDescription = "Tu calificación: $s de 5 estrellas"
            },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("Tu calificación", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (1..5).forEach { n -> BorderedStar(n <= s, 32) }
            }
            Text("$s de 5", style = MaterialTheme.typography.bodyMedium)
        }
    }
}
