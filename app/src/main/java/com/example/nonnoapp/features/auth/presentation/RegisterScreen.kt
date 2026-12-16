package com.example.nonnoapp.features.auth.presentation

import android.util.Patterns
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nonnoapp.R
import com.example.nonnoapp.core.network.DemoIdentity
import com.example.nonnoapp.core.ui.components.AuthBackground
import com.example.nonnoapp.core.ui.components.AuthFieldIcon
import com.example.nonnoapp.core.ui.components.NonnoLogo
import com.example.nonnoapp.core.ui.components.PasswordVisibilityButton

enum class RegistrationRole {
    ELDER,
    VOLUNTEER,
}

data class RegistrationForm(
    val role: RegistrationRole,
    val fullName: String,
    val email: String,
    val phone: String,
    val password: String,
    val dataConsentAccepted: Boolean,
    val photoBase64: String? = null,
    val verificationCode: String = "",
    val demoDni: String? = null,
)

@Composable
fun RegisterScreen(
    lookupDni: suspend (String) -> DemoIdentity,
    onRegisterClick: (RegistrationForm) -> Unit,
    onLoginClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var roleName by rememberSaveable {
        mutableStateOf(RegistrationRole.ELDER.name)
    }

    var photoBase64 by remember { mutableStateOf<String?>(null) }
    var fullName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }

    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }

    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var consentAccepted by rememberSaveable { mutableStateOf(false) }
    var submitted by rememberSaveable { mutableStateOf(false) }

    val role = RegistrationRole.valueOf(roleName)

    val normalizedPhone = phone.trim().replace(" ", "").replace("-", "")

    val volunteer = role == RegistrationRole.VOLUNTEER
    var verified by remember(role) { mutableStateOf<Pair<String, DemoIdentity>?>(null) }
    var rejectedByBackground by remember(role) { mutableStateOf(false) }
    var preview by remember(role) { mutableStateOf(false) }
    val displayName = if (volunteer) verified?.second?.nombre.orEmpty() else fullName
    val validName = displayName.isNotBlank()

    val validEmail = Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()

    val validPhone = Regex("^\\+?[0-9]{7,15}$").matches(normalizedPhone)

    val validPassword = password.length >= 8 && password.isNotBlank()

    val validConfirmation = confirmation.isNotEmpty() && confirmation == password

    val navy = MaterialTheme.colorScheme.onSurface
    val blue = MaterialTheme.colorScheme.primary
    val fieldModifier = Modifier.fillMaxWidth()
    val fieldShape = RoundedCornerShape(12.dp)
    val fontScale = LocalDensity.current.fontScale

    AuthBackground(modifier = modifier) {
        Column(
            modifier =
                Modifier.fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 400.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                NonnoLogo()

                Spacer(Modifier.height(24.dp))

                Text(
                    text = stringResource(R.string.register_action),
                    color = navy,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = stringResource(R.string.register_description),
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(24.dp))

                Text(
                    text = stringResource(R.string.register_role_label),
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.titleMedium,
                )

                Spacer(Modifier.height(12.dp))

                BoxWithConstraints(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val useVerticalCards = maxWidth < 320.dp || fontScale > 1.3f

                    if (useVerticalCards) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            RegistrationRoleCard(
                                title = stringResource(R.string.role_elder),
                                imageResource = R.drawable.adulto_mayor,
                                isSelected = role == RegistrationRole.ELDER,
                                onClick = {
                                    roleName = RegistrationRole.ELDER.name
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )

                            RegistrationRoleCard(
                                title = stringResource(R.string.role_volunteer),
                                imageResource = R.drawable.voluntario,
                                isSelected = role == RegistrationRole.VOLUNTEER,
                                onClick = {
                                    roleName = RegistrationRole.VOLUNTEER.name
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            RegistrationRoleCard(
                                title = stringResource(R.string.role_elder),
                                imageResource = R.drawable.adulto_mayor,
                                isSelected = role == RegistrationRole.ELDER,
                                onClick = {
                                    roleName = RegistrationRole.ELDER.name
                                },
                                modifier = Modifier.weight(1f),
                            )

                            RegistrationRoleCard(
                                title = stringResource(R.string.role_volunteer),
                                imageResource = R.drawable.voluntario,
                                isSelected = role == RegistrationRole.VOLUNTEER,
                                onClick = {
                                    roleName = RegistrationRole.VOLUNTEER.name
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                if (volunteer) {
                    DemoDniField(lookupDni) { result, local ->
                        if (result != null && !result.second.approved) {
                            // Con antecedentes no se puede continuar: se avisa y se descarta el DNI.
                            verified = null
                            rejectedByBackground = true
                        } else {
                            verified = result
                            preview = local
                        }
                    }
                    if (rejectedByBackground) {
                        com.example.nonnoapp.core.ui.components.NonnoNoticeDialog(
                            title = "Cuenta rechazada",
                            message = "Se rechazó la creación de la cuenta por antecedentes.",
                            onDismiss = { rejectedByBackground = false },
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                OutlinedTextField(
                    value = displayName,
                    readOnly = volunteer,
                    trailingIcon = if (volunteer) ({ AuthFieldIcon(R.drawable.ic_lock) }) else null,
                    leadingIcon = { AuthFieldIcon(R.drawable.ic_person) },
                    onValueChange = { fullName = it },
                    modifier = fieldModifier,
                    label = {
                        Text(stringResource(R.string.full_name_label))
                    },
                    singleLine = true,
                    isError = submitted && !validName,
                    supportingText = {
                        if (submitted && !validName) {
                            Text(stringResource(R.string.full_name_error))
                        }
                    },
                    shape = fieldShape,
                )

                verified?.second?.let { DemoBackground(it, preview) }

                OutlinedTextField(
                    value = email,
                    leadingIcon = { AuthFieldIcon(R.drawable.ic_email) },
                    onValueChange = { email = it },
                    modifier = fieldModifier,
                    label = {
                        Text(if (volunteer) "Correo asociado al DNI" else stringResource(R.string.email_label))
                    },
                    singleLine = true,
                    keyboardOptions =
                        KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                        ),
                    isError = submitted && !validEmail,
                    supportingText = {
                        if (submitted && !validEmail) {
                            Text(stringResource(R.string.email_error))
                        } else if (volunteer) {
                            Text("Usa el correo asociado a tu DNI para recibir el código.")
                        }
                    },
                    shape = fieldShape,
                )

                OutlinedTextField(
                    value = phone,
                    leadingIcon = { AuthFieldIcon(R.drawable.ic_phone) },
                    onValueChange = { phone = it },
                    modifier = fieldModifier,
                    label = {
                        Text(stringResource(R.string.phone_label))
                    },
                    singleLine = true,
                    keyboardOptions =
                        KeyboardOptions(
                            keyboardType = KeyboardType.Phone,
                        ),
                    isError = submitted && !validPhone,
                    supportingText = {
                        if (submitted && !validPhone) {
                            Text(stringResource(R.string.phone_error))
                        }
                    },
                    shape = fieldShape,
                )

                OutlinedTextField(
                    value = password,
                    leadingIcon = { AuthFieldIcon(R.drawable.ic_lock) },
                    onValueChange = { password = it },
                    modifier = fieldModifier,
                    label = {
                        Text(stringResource(R.string.password_label))
                    },
                    singleLine = true,
                    keyboardOptions =
                        KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                        ),
                    visualTransformation =
                        if (passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                    trailingIcon = {
                        PasswordVisibilityButton(passwordVisible) {
                            passwordVisible = !passwordVisible
                        }
                    },
                    isError = submitted && !validPassword,
                    supportingText = {
                        if (submitted && !validPassword) {
                            Text(
                                stringResource(
                                    R.string.register_password_error,
                                ),
                            )
                        }
                    },
                    shape = fieldShape,
                )

                OutlinedTextField(
                    value = confirmation,
                    leadingIcon = { AuthFieldIcon(R.drawable.ic_lock) },
                    onValueChange = { confirmation = it },
                    modifier = fieldModifier,
                    label = {
                        Text(
                            stringResource(
                                R.string.confirm_password_label,
                            ),
                        )
                    },
                    singleLine = true,
                    keyboardOptions =
                        KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                        ),
                    visualTransformation =
                        if (passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                    isError = submitted && !validConfirmation,
                    supportingText = {
                        if (submitted && !validConfirmation) {
                            Text(
                                stringResource(
                                    R.string.confirm_password_error,
                                ),
                            )
                        }
                    },
                    shape = fieldShape,
                )

                com.example.nonnoapp.core.ui.components.ProfilePhotoPicker(photoBase64, { photoBase64 = it }, required = true)
                if (submitted && photoBase64 == null) Text("Selecciona y confirma una foto para crear tu cuenta.", color = MaterialTheme.colorScheme.error)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Start,
                ) {
                    Checkbox(
                        checked = consentAccepted,
                        onCheckedChange = {
                            consentAccepted = it
                        },
                    )

                    Text(
                        text =
                            stringResource(
                                R.string.registration_consent,
                            ),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                if (submitted && !consentAccepted) {
                    Text(
                        text = stringResource(R.string.consent_error),
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                Spacer(Modifier.height(16.dp))

                Button(
                    enabled = !volunteer || (!preview && verified?.second?.approved == true),
                    onClick = {
                        submitted = true

                        if (
                            validName &&
                                validEmail &&
                                validPhone &&
                                validPassword &&
                                validConfirmation &&
                                consentAccepted && photoBase64 != null
                        ) {
                            onRegisterClick(
                                RegistrationForm(
                                    role = role,
                                    fullName = displayName.trim(),
                                    demoDni = verified?.first,
                                    email = email.trim(),
                                    phone = normalizedPhone,
                                    password = password,
                                    dataConsentAccepted = consentAccepted,
                                    photoBase64 = photoBase64,
                                ),
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = blue,
                            contentColor = Color.White,
                        ),
                ) {
                    Text(
                        text = stringResource(R.string.register_action),
                        modifier = Modifier.padding(vertical = 8.dp),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Spacer(Modifier.height(8.dp))

                TextButton(onClick = onLoginClick) {
                    Text(
                        text = stringResource(R.string.go_to_login),
                        textAlign = TextAlign.Center,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                TextButton(onClick = onBackClick) {
                    Text(stringResource(R.string.back_action), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun RegistrationRoleCard(
    title: String,
    imageResource: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val navy = MaterialTheme.colorScheme.onSurface
    val blue = MaterialTheme.colorScheme.primary

    Card(
        onClick = onClick,
        modifier =
            modifier.semantics {
                selected = isSelected
                role = Role.RadioButton
            },
        shape = RoundedCornerShape(16.dp),
        border =
            BorderStroke(
                width = if (isSelected) 2.dp else 1.dp,
                color =
                    if (isSelected) {
                        blue
                    } else {
                        Color(0xFFDCE3EC)
                    },
            ),
        colors =
            CardDefaults.cardColors(
                containerColor =
                    if (isSelected) {
                        Color(0xFFEAF5FF)
                    } else {
                        Color.White
                    },
            ),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Image(
                painter = painterResource(imageResource),
                contentDescription = null,
                modifier = Modifier.size(88.dp),
                contentScale = ContentScale.Fit,
            )

            Text(
                text = title,
                color = navy,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }
    }
}
