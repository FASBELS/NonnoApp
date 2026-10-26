package com.example.nonnoapp.emergency.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nonnoapp.emergency.domain.ContactoEmergencia
import com.example.nonnoapp.emergency.domain.GrupoContacto

/**
 * Contacts and groups management screen (Tasks U-10 and U-11).
 * Allows managing individual contacts, creating/editing groups, selecting
 * alert recipients, and showing the total unique recipients count.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EmergencyContactsScreen(
    contacts: List<ContactoEmergencia>,
    groups: List<GrupoContacto>,
    primaryContact: ContactoEmergencia?,
    onSaveContact: (nombre: String, telefono: String, seleccionado: Boolean, existingId: String?) -> Unit,
    onDeleteContact: (String) -> Unit,
    onSetPrimaryContact: (String?) -> Unit,
    onSaveGroup: (nombre: String, contactIds: Set<String>, seleccionado: Boolean, existingId: String?) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by rememberSaveable { mutableStateOf(0) } // 0 = Contactos, 1 = Grupos
    var showAddContactDialog by rememberSaveable { mutableStateOf(false) }
    var editingContact by remember { mutableStateOf<ContactoEmergencia?>(null) }
    var showAddGroupDialog by rememberSaveable { mutableStateOf(false) }
    var editingGroup by remember { mutableStateOf<GrupoContacto?>(null) }

    // Calculate unique recipients union (direct selected + group selected)
    val directSelectedIds = remember(contacts) {
        contacts.filter { it.seleccionado }.map { it.id }.toSet()
    }
    val groupSelectedIds = remember(groups) {
        groups.filter { it.seleccionado }.flatMap { it.contactoIds }.toSet()
    }
    val totalUniqueRecipients = remember(directSelectedIds, groupSelectedIds, contacts) {
        val allSelected = directSelectedIds + groupSelectedIds
        contacts.count { it.id in allSelected }
    }

    Column(modifier = modifier.fillMaxSize().background(EmergencyBackground)) {
        // ── Top bar ─────────────────────────────────────────────────────────
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = EmergencyRed,
            contentColor = Color.White,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onBack, colors = ButtonDefaults.textButtonColors(contentColor = Color.White)) {
                    Text("← Volver", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.weight(1f))
                Text(
                    "Destinatarios",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.width(72.dp))
            }
        }

        // ── Summary banner: unique recipients ───────────────────────────────
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            shape = RoundedCornerShape(14.dp),
            color = if (totalUniqueRecipients > 0) Color(0xFFE8F5E9) else Color(0xFFFFEBEE),
            border = BorderStroke(1.dp, if (totalUniqueRecipients > 0) EmergencyGreen else EmergencyRed),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(if (totalUniqueRecipients > 0) "📨" else "⚠️", fontSize = 28.sp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (totalUniqueRecipients > 0)
                            "Destinatarios únicos: $totalUniqueRecipients ${if (totalUniqueRecipients == 1) "persona" else "personas"}"
                        else
                            "Sin destinatarios seleccionados",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = if (totalUniqueRecipients > 0) EmergencyGreen else EmergencyRed,
                    )
                    Text(
                        text = if (totalUniqueRecipients > 0)
                            "Recibirán el mensaje SMS de auxilio al activar la alerta"
                        else
                            "Activa al menos un contacto o grupo para poder enviar alertas",
                        fontSize = 14.sp,
                        color = EmergencyTextSecondary,
                    )
                }
            }
        }

        // ── Tabs: Contactos vs Grupos ───────────────────────────────────────
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = Color.White,
            contentColor = EmergencyRed,
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = {
                    Text(
                        text = "Contactos (${contacts.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                    )
                },
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = {
                    Text(
                        text = "Grupos (${groups.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                    )
                },
            )
        }

        // ── Content ─────────────────────────────────────────────────────────
        if (selectedTab == 0) {
            // Tab 0: Individual Contacts
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 12.dp),
            ) {
                if (contacts.isEmpty()) {
                    item(key = "empty-contacts") {
                        EmptyContactsMessage()
                    }
                }

                items(contacts, key = { it.id }) { contact ->
                    ContactCard(
                        contact = contact,
                        isPrimary = primaryContact?.id == contact.id,
                        onEdit = { editingContact = contact },
                        onDelete = { onDeleteContact(contact.id) },
                        onToggleSelect = {
                            onSaveContact(contact.nombre, contact.telefono, !contact.seleccionado, contact.id)
                        },
                        onSetPrimary = {
                            onSetPrimaryContact(if (primaryContact?.id == contact.id) null else contact.id)
                        },
                    )
                }
            }

            Button(
                onClick = { showAddContactDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .semantics { contentDescription = "Agregar nuevo contacto de emergencia" },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmergencyRed),
            ) {
                Text(
                    "＋ Agregar contacto",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            }
        } else {
            // Tab 1: Groups (Task U-11)
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 12.dp),
            ) {
                if (groups.isEmpty()) {
                    item(key = "empty-groups") {
                        EmptyGroupsMessage()
                    }
                }

                items(groups, key = { it.id }) { group ->
                    GroupCard(
                        group = group,
                        contacts = contacts,
                        onToggleSelect = {
                            onSaveGroup(group.nombre, group.contactoIds, !group.seleccionado, group.id)
                        },
                        onEdit = { editingGroup = group },
                        onDelete = { onDeleteGroup(group.id) },
                    )
                }
            }

            Button(
                onClick = { showAddGroupDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .semantics { contentDescription = "Crear nuevo grupo de emergencia" },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmergencyRed),
            ) {
                Text(
                    "＋ Crear grupo",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            }
        }
    }

    // ── Dialogs ─────────────────────────────────────────────────────────────
    if (showAddContactDialog || editingContact != null) {
        ContactFormDialog(
            existing = editingContact,
            onDismiss = { showAddContactDialog = false; editingContact = null },
            onSave = { nombre, telefono, seleccionado, id ->
                onSaveContact(nombre, telefono, seleccionado, id)
                showAddContactDialog = false
                editingContact = null
            },
        )
    }

    if (showAddGroupDialog || editingGroup != null) {
        GroupFormDialog(
            existing = editingGroup,
            contacts = contacts,
            onDismiss = { showAddGroupDialog = false; editingGroup = null },
            onSave = { nombre, memberIds, seleccionado, id ->
                onSaveGroup(nombre, memberIds, seleccionado, id)
                showAddGroupDialog = false
                editingGroup = null
            },
        )
    }
}

// ── Contact Card ────────────────────────────────────────────────────────────

@Composable
private fun ContactCard(
    contact: ContactoEmergencia,
    isPrimary: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleSelect: () -> Unit,
    onSetPrimary: () -> Unit,
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isPrimary) Color(0xFFE3F2FD)
            else if (contact.seleccionado) EmergencyGreenLight
            else EmergencyWhite,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (isPrimary) Color(0xFF1565C0) else if (contact.seleccionado) EmergencyGreen else EmergencyOutline),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = contact.nombre.firstOrNull()?.uppercase() ?: "?",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = contact.nombre,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (isPrimary) {
                            Spacer(Modifier.width(8.dp))
                            Text("⭐ Principal", fontSize = 13.sp, color = Color(0xFF1565C0), fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(
                        text = contact.telefono,
                        style = MaterialTheme.typography.bodyMedium,
                        color = EmergencyTextSecondary,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onToggleSelect,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (contact.seleccionado) EmergencyGreen else EmergencyTextSecondary,
                    ),
                ) {
                    Text(
                        text = if (contact.seleccionado) "✓ SMS activo" else "Activar SMS",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                OutlinedButton(
                    onClick = onSetPrimary,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (isPrimary) Color(0xFF1565C0) else EmergencyTextSecondary,
                    ),
                ) {
                    Text(
                        text = if (isPrimary) "⭐ Principal" else "☆ Hacer principal",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(onClick = onEdit, modifier = Modifier.weight(1f)) {
                    Text("✏ Editar", fontSize = 14.sp, color = EmergencyTextSecondary)
                }
                TextButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.weight(1f)) {
                    Text("🗑 Eliminar", fontSize = 14.sp, color = EmergencyRed)
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Eliminar contacto", fontWeight = FontWeight.Bold) },
            text = { Text("¿Eliminar a ${contact.nombre}? Se retirará de todos los grupos.", fontSize = 16.sp) },
            confirmButton = {
                Button(
                    onClick = { onDelete(); showDeleteConfirm = false },
                    colors = ButtonDefaults.buttonColors(containerColor = EmergencyRed),
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancelar") }
            },
        )
    }
}

// ── Group Card (Task U-11) ──────────────────────────────────────────────────

@Composable
private fun GroupCard(
    group: GrupoContacto,
    contacts: List<ContactoEmergencia>,
    onToggleSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val memberNames = remember(group.contactoIds, contacts) {
        contacts.filter { it.id in group.contactoIds }.map { it.nombre }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (group.seleccionado) EmergencyGreenLight else EmergencyWhite,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (group.seleccionado) EmergencyGreen else Color(0xFF6A1B9A)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("👥", fontSize = 22.sp)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.nombre,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (memberNames.isEmpty())
                            "Sin contactos asignados"
                        else
                            "${memberNames.size} personas: ${memberNames.joinToString(", ")}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = EmergencyTextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            OutlinedButton(
                onClick = onToggleSelect,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = if (group.seleccionado) EmergencyGreen else EmergencyTextSecondary,
                ),
            ) {
                Text(
                    text = if (group.seleccionado) "✓ Alerta activa para este grupo" else "Activar alerta para este grupo",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(onClick = onEdit, modifier = Modifier.weight(1f)) {
                    Text("✏ Editar grupo", fontSize = 14.sp, color = EmergencyTextSecondary)
                }
                TextButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.weight(1f)) {
                    Text("🗑 Eliminar grupo", fontSize = 14.sp, color = EmergencyRed)
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Eliminar grupo", fontWeight = FontWeight.Bold) },
            text = { Text("¿Eliminar el grupo \"${group.nombre}\"? Los contactos no se borrarán.", fontSize = 16.sp) },
            confirmButton = {
                Button(
                    onClick = { onDelete(); showDeleteConfirm = false },
                    colors = ButtonDefaults.buttonColors(containerColor = EmergencyRed),
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancelar") }
            },
        )
    }
}

// ── Contact Form Dialog ─────────────────────────────────────────────────────

@Composable
private fun ContactFormDialog(
    existing: ContactoEmergencia?,
    onDismiss: () -> Unit,
    onSave: (nombre: String, telefono: String, seleccionado: Boolean, existingId: String?) -> Unit,
) {
    var nombre by rememberSaveable { mutableStateOf(existing?.nombre ?: "") }
    var telefono by rememberSaveable { mutableStateOf(existing?.telefono ?: "") }
    var seleccionado by rememberSaveable { mutableStateOf(existing?.seleccionado ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existing != null) "Editar contacto" else "Nuevo contacto",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it },
                    label = { Text("Nombre completo") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge,
                )
                OutlinedTextField(
                    value = telefono,
                    onValueChange = { telefono = it },
                    label = { Text("Teléfono") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    textStyle = MaterialTheme.typography.bodyLarge,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = seleccionado,
                        onCheckedChange = { seleccionado = it },
                        colors = CheckboxDefaults.colors(checkedColor = EmergencyGreen),
                    )
                    Text(
                        text = "Incluir en alertas SMS",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.clickable { seleccionado = !seleccionado },
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(nombre, telefono, seleccionado, existing?.id) },
                enabled = nombre.isNotBlank() && telefono.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = EmergencyRed),
            ) { Text("Guardar", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

// ── Group Form Dialog (Task U-11) ───────────────────────────────────────────

@Composable
private fun GroupFormDialog(
    existing: GrupoContacto?,
    contacts: List<ContactoEmergencia>,
    onDismiss: () -> Unit,
    onSave: (nombre: String, contactIds: Set<String>, seleccionado: Boolean, existingId: String?) -> Unit,
) {
    var nombre by rememberSaveable { mutableStateOf(existing?.nombre ?: "") }
    var seleccionado by rememberSaveable { mutableStateOf(existing?.seleccionado ?: true) }
    var selectedContactIds by remember { mutableStateOf(existing?.contactoIds ?: emptySet()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existing != null) "Editar grupo" else "Nuevo grupo",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it },
                    label = { Text("Nombre del grupo (ej. Familia, Vecinos)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge,
                )

                Text(
                    text = "Seleccionar miembros:",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium,
                )

                if (contacts.isEmpty()) {
                    Text(
                        text = "No tienes contactos registrados para agregar al grupo.",
                        color = EmergencyTextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 200.dp)) {
                        items(contacts, key = { it.id }) { c ->
                            val isChecked = c.id in selectedContactIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedContactIds = if (isChecked) {
                                            selectedContactIds - c.id
                                        } else {
                                            selectedContactIds + c.id
                                        }
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        selectedContactIds = if (checked) {
                                            selectedContactIds + c.id
                                        } else {
                                            selectedContactIds - c.id
                                        }
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = EmergencyGreen),
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(c.nombre, fontWeight = FontWeight.SemiBold)
                                    Text(c.telefono, fontSize = 12.sp, color = EmergencyTextSecondary)
                                }
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = seleccionado,
                        onCheckedChange = { seleccionado = it },
                        colors = CheckboxDefaults.colors(checkedColor = EmergencyGreen),
                    )
                    Text(
                        text = "Incluir grupo en alertas SMS",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.clickable { seleccionado = !seleccionado },
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(nombre, selectedContactIds, seleccionado, existing?.id) },
                enabled = nombre.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = EmergencyRed),
            ) { Text("Guardar", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

// ── Empty States ────────────────────────────────────────────────────────────

@Composable
private fun EmptyContactsMessage() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("👥", fontSize = 56.sp)
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Sin contactos de emergencia",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = EmergencyTextPrimary,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Agrega familiares o amigos que recibirán tu alerta SMS",
            style = MaterialTheme.typography.bodyLarge,
            color = EmergencyTextSecondary,
        )
    }
}

@Composable
private fun EmptyGroupsMessage() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("🏷️", fontSize = 56.sp)
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Sin grupos creados",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = EmergencyTextPrimary,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Crea grupos como 'Hijos' o 'Vecinos' para organizar a tus contactos y alertarlos juntos.",
            style = MaterialTheme.typography.bodyLarge,
            color = EmergencyTextSecondary,
        )
    }
}
