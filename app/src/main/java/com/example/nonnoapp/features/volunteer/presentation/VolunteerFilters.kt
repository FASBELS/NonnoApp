package com.example.nonnoapp.features.volunteer.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.nonnoapp.core.maps.MapContent
import com.example.nonnoapp.core.maps.MapEvents
import com.example.nonnoapp.core.maps.MapSearchRadius
import com.example.nonnoapp.core.maps.MapSurface
import com.example.nonnoapp.features.volunteer.domain.SearchArea

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VolunteerFilters(
    initialRadius: String,
    initialCategory: String,
    initialCenter: SearchArea?,
    myLocation: SearchArea?,
    onLocationRequest: () -> Unit,
    onDismiss: () -> Unit,
    onApply: (String, String, SearchArea?) -> Unit,
) {
    var radius by rememberSaveable { mutableStateOf(initialRadius) }
    var category by rememberSaveable { mutableStateOf(initialCategory) }
    var latitude by rememberSaveable { mutableStateOf(initialCenter?.latitude) }
    var longitude by rememberSaveable { mutableStateOf(initialCenter?.longitude) }
    var expanded by remember { mutableStateOf(false) }
    val center = latitude?.let { lat -> longitude?.let { lon -> SearchArea(lat, lon) } }
    val km = radius.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it in 1.0..100.0 }
    // Invalid or unfinished input leaves the last valid circle visible.
    var previewKm by rememberSaveable { mutableDoubleStateOf(initialRadius.toDoubleOrNull() ?: 5.0) }
    LaunchedEffect(km) { if (km != null) previewKm = km }
    val colors = MaterialTheme.colorScheme
    val categories = listOf(
        "" to "Todas las categorías", "compras" to "Compras", "medicinas" to "Medicinas",
        "servicios" to "Servicios", "compañía" to "Compañía", "otro" to "Otro",
    )
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(
        usePlatformDefaultWidth = false, decorFitsSystemWindows = false,
    )) {
        Surface(Modifier.fillMaxSize(), color = colors.surface) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Tu zona de ayuda", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss, colors = com.example.nonnoapp.core.ui.components.nonnoDestructiveTextButtonColors()) { Text("Cancelar") }
                }
                Text(
                    "El círculo muestra hasta dónde quieres ayudar.",
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                    style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
                )
                Box(Modifier.fillMaxWidth().weight(0.9f)) {
                    val cameraCenter = center ?: SearchArea(-12.0464, -77.0428)
                    MapSurface(
                        content = MapContent(
                            camera = cameraCenter.toMapCamera(),
                            currentLocation = myLocation?.toMapPoint(),
                            searchCenter = center?.toMapPoint()?.takeUnless { it == myLocation?.toMapPoint() },
                            searchRadius = center?.let { MapSearchRadius(it.toMapPoint(), previewKm) },
                        ),
                        events = MapEvents(), modifier = Modifier.fillMaxSize(),
                    )
                    Surface(
                        modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                        shape = VolunteerControlShape, shadowElevation = 2.dp,
                    ) {
                        val fromGps = center != null && center.toMapPoint() == myLocation?.toMapPoint()
                        Text(
                            if (center == null) "Elige el centro con tu ubicación"
                            else "${formatRadius(previewKm)} km desde " + if (fromGps) "tu ubicación" else "la zona elegida",
                            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                Column(
                    Modifier.fillMaxWidth().weight(1.1f).verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Distancia máxima", style = MaterialTheme.typography.titleSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(5, 10, 15)) { distance ->
                            FilterChip(
                                selected = km == distance.toDouble(), onClick = { radius = distance.toString() },
                                label = { Text("$distance km", style = MaterialTheme.typography.bodyMedium) },
                                modifier = Modifier.heightIn(min = 40.dp),
                                shape = VolunteerControlShape,
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true, selected = km == distance.toDouble(),
                                    borderColor = colors.outlineVariant, selectedBorderColor = colors.outline,
                                ),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.primary.copy(alpha = 0.10f),
                                    selectedLabelColor = colors.primary,
                                ),
                            )
                        }
                    }
                    OutlinedTextField(
                        value = radius, onValueChange = { radius = it },
                        label = { Text("Otra distancia (km)") },
                        supportingText = { Text(if (km == null) "Ingresa una distancia entre 1 y 100 km." else "Radio desde el centro del círculo · de 1 a 100 km") },
                        isError = km == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.fillMaxWidth(),
                        shape = VolunteerFieldShape, colors = volunteerFieldColors(),
                        textStyle = MaterialTheme.typography.titleMedium,
                    )
                    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                        OutlinedTextField(
                            value = categories.firstOrNull { it.first == category }?.second ?: categories.first().second,
                            onValueChange = {}, readOnly = true, singleLine = true,
                            label = { Text("Tipo de ayuda") },
                            shape = VolunteerFieldShape, colors = volunteerFieldColors(),
                            textStyle = MaterialTheme.typography.titleMedium,
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                        )
                        ExposedDropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false },
                            shape = RoundedCornerShape(20.dp),
                            containerColor = colors.surface,
                            tonalElevation = 0.dp,
                            shadowElevation = 8.dp,
                            border = BorderStroke(1.dp, colors.outlineVariant),
                        ) {
                            categories.forEach { option ->
                                val selected = category == option.first
                                DropdownMenuItem(
                                    text = {
                                        Text(option.second, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                                    },
                                    leadingIcon = {
                                        RadioButton(
                                            selected = selected, onClick = null,
                                            colors = RadioButtonDefaults.colors(
                                                selectedColor = colors.primary,
                                                unselectedColor = colors.outlineVariant,
                                            ),
                                        )
                                    },
                                    colors = MenuDefaults.itemColors(
                                        textColor = if (selected) colors.primary else colors.onSurface,
                                    ),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) colors.primary.copy(alpha = 0.10f) else colors.surface),
                                    onClick = { category = option.first; expanded = false },
                                )
                            }
                        }
                    }
                    LocationSearchButton(
                        enabled = true,
                        onRequest = onLocationRequest,
                        onLocation = { latitude = it.latitude; longitude = it.longitude },
                    )
                }
                Button(
                    onClick = { km?.let { onApply(formatRadius(it), category, center) } },
                    enabled = km != null && center != null, shape = VolunteerControlShape,
                    colors = volunteerButtonColors(),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)
                        .heightIn(min = 48.dp),
                ) { Text("Ver ayudas a ${km?.let(::formatRadius) ?: "…"} km") }
            }
        }
    }
}

private fun formatRadius(km: Double): String = if (km % 1.0 == 0.0) km.toInt().toString() else km.toString()
