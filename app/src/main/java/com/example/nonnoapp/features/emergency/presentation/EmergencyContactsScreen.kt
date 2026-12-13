package com.example.nonnoapp.features.emergency.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nonnoapp.features.emergency.domain.ContactoEmergencia
import com.example.nonnoapp.features.emergency.domain.draftBody
import com.example.nonnoapp.features.emergency.domain.GrupoContacto
import com.example.nonnoapp.features.emergency.domain.selectedEmergencyRecipients

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EmergencyContactsScreen(
    configuration: com.example.nonnoapp.features.emergency.domain.ConfiguracionAlerta?,
    contacts: List<ContactoEmergencia>,
    groups: List<GrupoContacto>,
    primaryContact: ContactoEmergencia?,
    onSaveContact:
        (nombre: String, telefono: String, seleccionado: Boolean, existingId: String?) -> Unit,
    onDeleteContact: (String) -> Unit,
    onSetPrimaryContact: (String?) -> Unit,
    onSaveGroup:
        (
            nombre: String,
            contactIds: Set<String>,
            seleccionado: Boolean,
            existingId: String?,
        ) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    guided: Boolean = false,
    contactSaveState: EmergencyEditState = EmergencyEditState.Idle,
    groupSaveState: EmergencyEditState = EmergencyEditState.Idle,
    onResetContactSave: () -> Unit = {},
    onResetGroupSave: () -> Unit = {},
    initialTab: Int = 0,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    var selectedTab by rememberSaveable { mutableStateOf(initialTab) }
    var showAddContactDialog by rememberSaveable { mutableStateOf(false) }
    var editingContactId by rememberSaveable { mutableStateOf<String?>(null) }
    val editingContact = contacts.find { it.id == editingContactId }
    var showAddGroupDialog by rememberSaveable { mutableStateOf(false) }
    var editingGroupId by rememberSaveable { mutableStateOf<String?>(null) }
    val editingGroup = groups.find { it.id == editingGroupId }
    var pendingPersonId by rememberSaveable { mutableStateOf<String?>(null) }
    var suggestedMemberId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(contactSaveState, contacts) {
        if (
            contactSaveState == EmergencyEditState.Saved &&
                (showAddContactDialog || editingContactId != null)
        ) {
            val pending = pendingPersonId
            if (pending != null && contacts.none { it.id == pending }) return@LaunchedEffect
            keyboard?.hide()
            focus.clearFocus()
            showAddContactDialog = false
            editingContactId = null
            onResetContactSave()
            if (guided && pending != null) {
                editingGroupId = groups.firstOrNull { it.seleccionado }?.id
                suggestedMemberId = pending
                selectedTab = 1
                onResetGroupSave()
                showAddGroupDialog = true
            }
            pendingPersonId = null
        }
    }
    LaunchedEffect(groupSaveState) {
        if (
            groupSaveState == EmergencyEditState.Saved &&
                (showAddGroupDialog || editingGroupId != null)
        ) {
            keyboard?.hide()
            focus.clearFocus()
            showAddGroupDialog = false
            editingGroupId = null
            suggestedMemberId = null
            onResetGroupSave()
        }
    }

    val smsContext = androidx.compose.ui.platform.LocalContext.current
    var smsError by remember { mutableStateOf<String?>(null) }
    val totalUniqueRecipients =
        remember(contacts, groups) {
            selectedEmergencyRecipients(contacts, groups).size
        }

    Column(modifier = modifier.fillMaxSize().background(EmergencyBackground)) {
        EmergencyTopBar(if (selectedTab == 0) "Personas de confianza" else "Grupos de aviso", onBack)

        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 20.dp)) {
            Button(
                enabled = totalUniqueRecipients > 0,
                onClick = {
                    val recipients = selectedEmergencyRecipients(contacts,groups)
                    try {
                        val intent = android.content.Intent(android.content.Intent.ACTION_SENDTO,
                            android.net.Uri.parse("smsto:" + recipients.joinToString(";") { it.telefono }))
                        intent.putExtra("sms_body", configuration.draftBody())
                        smsContext.startActivity(intent)
                        smsError=null
                    } catch (_: android.content.ActivityNotFoundException) {
                        smsError="Este teléfono no tiene una app para enviar SMS."
                    }
                },
                modifier=Modifier.fillMaxWidth().heightIn(min=56.dp),
            ) { Text("Preparar SMS para mi grupo") }
            Text("Revisa el mensaje y pulsa Enviar en tu app de mensajes. Tu operador puede cobrar por cada destinatario.",style=MaterialTheme.typography.bodyMedium)
            smsError?.let { com.example.nonnoapp.core.ui.components.SystemNotice(it) }

            Text(
                if (totalUniqueRecipients > 0)
                    "${if (totalUniqueRecipients == 1) "Recibirá" else "Recibirán"} tu mensaje: ${selectedEmergencyRecipients(contacts, groups).joinToString { it.nombre }}"
                else "Primero añade a una persona de confianza.",
                style = MaterialTheme.typography.bodyLarge,
            )
            if (contacts.isNotEmpty() && totalUniqueRecipients == 0 && selectedTab == 0) {
                OutlinedButton(
                    onClick = {
                        selectedTab = 1
                        suggestedMemberId = contacts.firstOrNull { it.seleccionado }?.id
                        onResetGroupSave()
                        showAddGroupDialog = true
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Text("Elegir quién recibirá el aviso")
                }
            }
            if (!guided)
                Text(
                    "Marca los grupos que recibirán tu mensaje. El contacto principal es la persona a quien puedes llamar.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EmergencyTextSecondary,
                )
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = Color.White,
            contentColor = EmergencyBlue,
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                icon = { EmergencyIcon(EmergencySymbol.CONTACT, tint = EmergencyBlue) },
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
                icon = { EmergencyIcon(EmergencySymbol.GROUP, tint = EmergencyBlue) },
                text = {
                    Text(
                        text = "Grupos (${groups.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                    )
                },
            )
        }

        if (selectedTab == 0) {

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
                        onEdit = {
                            onResetContactSave()
                            editingContactId = contact.id
                        },
                        onDelete = { onDeleteContact(contact.id) },
                        onToggleSelect = {
                            onSaveContact(
                                contact.nombre,
                                contact.telefono,
                                !contact.seleccionado,
                                contact.id,
                            )
                        },
                        onSetPrimary = {
                            onSetPrimaryContact(
                                if (primaryContact?.id == contact.id) null else contact.id,
                            )
                        },
                    )
                }
            }

            Button(
                onClick = {
                    pendingPersonId = null
                    onResetContactSave()
                    showAddContactDialog = true
                },
                modifier =
                    Modifier.fillMaxWidth().padding(16.dp).semantics {
                        contentDescription = "Agregar nuevo contacto de emergencia"
                    },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmergencyBlue),
            ) {
                EmergencyIcon(EmergencySymbol.ADD_PERSON, tint = Color.White)
                Spacer(Modifier.width(10.dp))
                Text(
                    "Añadir persona",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            }
        } else {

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
                            onSaveGroup(
                                group.nombre,
                                group.contactoIds,
                                !group.seleccionado,
                                group.id,
                            )
                        },
                        onEdit = {
                            suggestedMemberId = null
                            onResetGroupSave()
                            editingGroupId = group.id
                        },
                        onDelete = { onDeleteGroup(group.id) },
                    )
                }
            }

            Button(
                onClick = {
                    suggestedMemberId = null
                    onResetGroupSave()
                    showAddGroupDialog = true
                },
                modifier =
                    Modifier.fillMaxWidth().padding(16.dp).semantics {
                        contentDescription = "Crear nuevo grupo de emergencia"
                    },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmergencyBlue),
            ) {
                EmergencyIcon(EmergencySymbol.GROUP, tint = Color.White)
                Spacer(Modifier.width(10.dp))
                Text(
                    "Crear grupo",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            }
        }
    }

    if (showAddContactDialog || editingContact != null) {
        ContactFormDialog(
            existing = editingContact,
            onDismiss = {
                showAddContactDialog = false
                editingContactId = null
                onResetContactSave()
            },
            saveState = contactSaveState,
            onSave = { nombre, telefono, seleccionado, id ->
                val contactId = id ?: java.util.UUID.randomUUID().toString()
                if (id == null && seleccionado) pendingPersonId = contactId
                onSaveContact(nombre, telefono, seleccionado, contactId)
            },
        )
    }

    if (showAddGroupDialog || editingGroup != null) {
        GroupFormDialog(
            existing = editingGroup,
            contacts = contacts,
            suggestedMemberId = suggestedMemberId,
            onDismiss = {
                showAddGroupDialog = false
                editingGroupId = null
                suggestedMemberId = null
                onResetGroupSave()
            },
            saveState = groupSaveState,
            onSave = { nombre, memberIds, seleccionado, id ->
                onSaveGroup(nombre, memberIds, seleccionado, id)
            },
        )
    }
}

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
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(14.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = EmergencyWhite,
            ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, EmergencyOutline),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier =
                        Modifier.size(48.dp).clip(CircleShape).background(EmergencyBackground),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = contact.nombre.firstOrNull()?.uppercase() ?: "?",
                        color = EmergencyTextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = contact.nombre,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (isPrimary) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Para llamadas",
                                fontSize = 13.sp,
                                color = EmergencyGreen,
                                fontWeight = FontWeight.Bold,
                            )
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
                    colors =
                        ButtonDefaults.outlinedButtonColors(
                            contentColor =
                                if (contact.seleccionado) EmergencyGreen
                                else EmergencyTextSecondary,
                        ),
                ) {
                    Text(
                        text = if (contact.seleccionado) "SMS activo" else "Activar SMS",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                OutlinedButton(
                    onClick = onSetPrimary,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors =
                        ButtonDefaults.outlinedButtonColors(
                            contentColor =
                                if (isPrimary) EmergencyGreen else EmergencyTextSecondary,
                        ),
                ) {
                    Text(
                        text = if (isPrimary) "Elegido para llamadas" else "Elegir para llamadas",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(onClick = onEdit, modifier = Modifier.weight(1f)) {
                    Text("Editar", fontSize = 16.sp, color = EmergencyTextSecondary)
                }
                TextButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.weight(1f), colors = com.example.nonnoapp.core.ui.components.nonnoDestructiveTextButtonColors()) {
                    Text("Eliminar", fontSize = 16.sp)
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Eliminar contacto", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "¿Eliminar a ${contact.nombre}? Se retirará de todos los grupos.",
                    fontSize = 16.sp,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDelete()
                        showDeleteConfirm = false
                    },
                    colors = com.example.nonnoapp.core.ui.components.nonnoDestructiveButtonColors(),
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }, colors = com.example.nonnoapp.core.ui.components.nonnoDestructiveTextButtonColors()) { Text("Cancelar") }
            },
        )
    }
}

@Composable
private fun GroupCard(
    group: GrupoContacto,
    contacts: List<ContactoEmergencia>,
    onToggleSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val memberNames =
        remember(group.contactoIds, contacts) {
            contacts.filter { it.id in group.contactoIds }.map { it.nombre }
        }

    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(14.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = EmergencyWhite,
            ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, EmergencyOutline),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier =
                        Modifier.size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (group.seleccionado) EmergencyGreen else EmergencyTextSecondary,
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    EmergencyIcon(EmergencySymbol.GROUP, tint = Color.White)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.nombre,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text =
                            if (memberNames.isEmpty()) "Sin contactos asignados"
                            else "${memberNames.size} personas: ${memberNames.joinToString(", ")}",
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
                colors =
                    ButtonDefaults.outlinedButtonColors(
                        contentColor =
                            if (group.seleccionado) EmergencyGreen else EmergencyTextSecondary,
                    ),
            ) {
                Text(
                    text = if (group.seleccionado) "Grupo seleccionado" else "Seleccionar grupo",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(onClick = onEdit, modifier = Modifier.weight(1f)) {
                    Text("Editar grupo", fontSize = 16.sp, color = EmergencyTextSecondary)
                }
                TextButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.weight(1f), colors = com.example.nonnoapp.core.ui.components.nonnoDestructiveTextButtonColors()) {
                    Text("Eliminar grupo", fontSize = 16.sp)
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Eliminar grupo", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "¿Eliminar el grupo \"${group.nombre}\"? Los contactos no se borrarán.",
                    fontSize = 16.sp,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDelete()
                        showDeleteConfirm = false
                    },
                    colors = com.example.nonnoapp.core.ui.components.nonnoDestructiveButtonColors(),
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }, colors = com.example.nonnoapp.core.ui.components.nonnoDestructiveTextButtonColors()) { Text("Cancelar") }
            },
        )
    }
}

@Composable
private fun ContactFormDialog(
    existing: ContactoEmergencia?,
    onDismiss: () -> Unit,
    onSave: (String, String, Boolean, String?) -> Unit,
    saveState: EmergencyEditState,
) {
    val originalName = rememberSaveable(existing?.id) { existing?.nombre ?: "" }
    val originalPhone = rememberSaveable(existing?.id) { existing?.telefono ?: "" }
    val originalSelected = rememberSaveable(existing?.id) { existing?.seleccionado ?: true }
    var nombre by rememberSaveable(existing?.id) { mutableStateOf(originalName) }
    var telefono by rememberSaveable(existing?.id) { mutableStateOf(originalPhone) }
    var seleccionado by rememberSaveable(existing?.id) { mutableStateOf(originalSelected) }
    var attempted by rememberSaveable { mutableStateOf(false) }
    val saving = saveState == EmergencyEditState.Saving
    val dirty =
        nombre != originalName || telefono != originalPhone || seleccionado != originalSelected
    val phoneError = contactPhoneError(telefono)
    val save: () -> Unit = {
        attempted = true
        if (!saving && nombre.isNotBlank() && phoneError == null)
            onSave(nombre, telefono, seleccionado, existing?.id)
    }
    val exit = rememberEmergencyExit(dirty, saving, onDismiss, save)
    AlertDialog(
        onDismissRequest = exit,
        title = { Text(if (existing == null) "Nuevo contacto" else "Editar contacto") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it },
                    enabled = !saving,
                    label = { Text("Nombre completo") },
                    leadingIcon = { EmergencyIcon(EmergencySymbol.CONTACT, tint = EmergencyBlue) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = attempted && nombre.isBlank(),
                    supportingText = {
                        if (attempted && nombre.isBlank()) Text("Escribe el nombre del contacto.")
                    },
                    textStyle = MaterialTheme.typography.bodyLarge,
                )
                OutlinedTextField(
                    value = telefono,
                    onValueChange = { telefono = it },
                    enabled = !saving,
                    label = { Text("Teléfono") },
                    leadingIcon = { EmergencyIcon(EmergencySymbol.PHONE, tint = EmergencyBlue) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    isError = attempted && phoneError != null,
                    supportingText = {
                        Text(
                            if (attempted && phoneError != null) phoneError
                            else "Ejemplo: 987654321 o +51987654321",
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyLarge,
                )
                if (existing != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = seleccionado,
                            onCheckedChange = { seleccionado = it },
                            enabled = !saving,
                        )
                        Text(
                            "Puede recibir mis mensajes",
                            modifier =
                                Modifier.weight(1f).clickable(enabled = !saving) {
                                    seleccionado = !seleccionado
                                },
                        )
                    }
                }
                Text(
                    "Al guardar, elige quién recibirá tu aviso.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EmergencyTextSecondary,
                )
                if (saveState is EmergencyEditState.Error) EmergencyFormError(saveState.message)
            }
        },
        confirmButton = {
            Button(onClick = save, enabled = !saving) {
                Text(
                    if (saving) "Guardando…"
                    else if (saveState is EmergencyEditState.Error) "Reintentar guardado"
                    else "Guardar",
                )
            }
        },
        dismissButton = { TextButton(onClick = exit, enabled = !saving, colors = com.example.nonnoapp.core.ui.components.nonnoDestructiveTextButtonColors()) { Text("Cancelar") } },
    )
}

@Composable
private fun GroupFormDialog(
    existing: GrupoContacto?,
    contacts: List<ContactoEmergencia>,
    onDismiss: () -> Unit,
    onSave: (String, Set<String>, Boolean, String?) -> Unit,
    saveState: EmergencyEditState,
    suggestedMemberId: String? = null,
) {
    val originalName =
        rememberSaveable(existing?.id) {
            existing?.nombre ?: if (suggestedMemberId != null) "Personas de confianza" else ""
        }
    val originalSelected = rememberSaveable(existing?.id) { existing?.seleccionado ?: true }
    val originalIds =
        rememberSaveable(existing?.id) {
            (existing?.contactoIds.orEmpty() + listOfNotNull(suggestedMemberId)).toList()
        }
    var nombre by rememberSaveable(existing?.id) { mutableStateOf(originalName) }
    var seleccionado by rememberSaveable(existing?.id) { mutableStateOf(originalSelected) }
    var selectedIds by rememberSaveable(existing?.id) { mutableStateOf(originalIds) }
    var attempted by rememberSaveable { mutableStateOf(false) }
    val saving = saveState == EmergencyEditState.Saving
    val eligible = contacts.any { it.id in selectedIds && it.seleccionado }
    val dirty =
        nombre != originalName ||
            seleccionado != originalSelected ||
            selectedIds.toSet() != originalIds.toSet()
    val save: () -> Unit = {
        attempted = true
        if (!saving && nombre.isNotBlank() && (!seleccionado || eligible))
            onSave(nombre, selectedIds.toSet(), seleccionado, existing?.id)
    }
    val exit = rememberEmergencyExit(dirty, saving, onDismiss, save)
    AlertDialog(
        onDismissRequest = exit,
        title = {
            Text(
                if (suggestedMemberId != null) "Confirma quién recibirá tu aviso"
                else if (existing == null) "Nuevo grupo" else "Editar grupo",
            )
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (suggestedMemberId == null) {
                    OutlinedTextField(
                        value = nombre,
                        onValueChange = { nombre = it },
                        enabled = !saving,
                        label = { Text("Nombre del grupo") },
                        leadingIcon = { EmergencyIcon(EmergencySymbol.GROUP, tint = EmergencyBlue) },
                        supportingText = {
                            Text(
                                if (attempted && nombre.isBlank()) "Escribe el nombre del grupo."
                                else "Por ejemplo: Familia o Vecinos",
                            )
                        },
                        isError = attempted && nombre.isBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                }
                Text(
                    if (suggestedMemberId != null)
                        "Confirma las personas marcadas para recibir tu mensaje de ayuda."
                    else "Seleccionar contactos",
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (contacts.isEmpty())
                    Text("Primero añade un contacto desde la pestaña Contactos.")
                else
                    LazyColumn(Modifier.heightIn(max = 220.dp)) {
                        items(contacts, key = { it.id }) { c ->
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(
                                    value = c.id in selectedIds,
                                    enabled = !saving,
                                    role = Role.Checkbox,
                                    onValueChange = { checked ->
                                        selectedIds = if (checked) (selectedIds + c.id).distinct()
                                            else selectedIds - c.id
                                    },
                                ).semantics { contentDescription = "Incluir a ${c.nombre} en el grupo" },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = c.id in selectedIds,
                                    enabled = !saving,
                                    onCheckedChange = null,
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(c.nombre)
                                    Text(
                                        if (c.seleccionado) c.telefono
                                        else "SMS deshabilitado para este contacto",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = EmergencyTextSecondary,
                                    )
                                }
                            }
                        }
                    }
                if (suggestedMemberId == null) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(
                            value = seleccionado, enabled = !saving, role = Role.Checkbox,
                            onValueChange = { seleccionado = it },
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = seleccionado,
                            onCheckedChange = null,
                            enabled = !saving,
                        )
                        Text("Enviar mi aviso a estas personas", modifier = Modifier.weight(1f))
                    }
                }
                if (attempted && seleccionado && !eligible) {
                    EmergencyFormError(
                        "Selecciona al menos un contacto con SMS habilitado, o guarda el grupo sin seleccionarlo para SMS.",
                    )
                }
                if (saveState is EmergencyEditState.Error) EmergencyFormError(saveState.message)
            }
        },
        confirmButton = {
            Button(onClick = save, enabled = !saving) {
                Text(
                    if (saving) "Guardando…"
                    else if (saveState is EmergencyEditState.Error) "Reintentar guardado"
                    else if (suggestedMemberId != null) "Confirmar personas" else "Guardar",
                )
            }
        },
        dismissButton = { TextButton(onClick = exit, enabled = !saving, colors = com.example.nonnoapp.core.ui.components.nonnoDestructiveTextButtonColors()) { Text("Cancelar") } },
    )
}

@Composable
private fun EmptyContactsMessage() {
    EmergencyEmptyState(
        EmergencySymbol.CONTACT,
        "Sin contactos de emergencia",
        "Añade a alguien de confianza. Después podrás incluirlo en un grupo para enviarle tu aviso.",
    )
}

@Composable
private fun EmptyGroupsMessage() {
    EmergencyEmptyState(
        EmergencySymbol.GROUP,
        "Sin grupos creados",
        "Reúne a tus contactos en grupos como Familia o Vecinos y elige a quiénes avisar.",
    )
}
