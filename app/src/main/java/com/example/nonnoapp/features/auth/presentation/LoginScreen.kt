package com.example.nonnoapp.features.auth.presentation
import com.example.nonnoapp.core.ui.components.AuthBackground
import com.example.nonnoapp.core.ui.components.NonnoLogo
import com.example.nonnoapp.core.ui.components.AuthFieldIcon
import com.example.nonnoapp.core.ui.components.PasswordVisibilityButton


import android.util.Patterns
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.nonnoapp.R
import com.example.nonnoapp.core.ui.theme.NonnoAppTheme
import androidx.compose.runtime.remember

@Composable
fun LoginScreen(
    onLoginClick: (email: String, password: String) -> Unit,
    onRegisterClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var submitted by rememberSaveable { mutableStateOf(false) }

    val emailInvalid = submitted &&
            !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()

    val passwordInvalid = submitted && password.isBlank()

    val navy = MaterialTheme.colorScheme.onSurface
    val blue = MaterialTheme.colorScheme.primary

    AuthBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            NonnoLogo()

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = stringResource(R.string.login_action),
                color = navy,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.login_description),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(32.dp))

            OutlinedTextField(
                value = email,
                    leadingIcon = { AuthFieldIcon(R.drawable.ic_email) },
                onValueChange = { email = it },
                modifier = Modifier
                    .widthIn(max = 400.dp)
                    .fillMaxWidth(),
                label = {
                    Text(stringResource(R.string.email_label))
                },
                singleLine = true,
                isError = emailInvalid,
                supportingText = {
                    if (emailInvalid) {
                        Text(stringResource(R.string.email_error))
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                ),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = password,
                    leadingIcon = { AuthFieldIcon(R.drawable.ic_lock) },
                onValueChange = { password = it },
                modifier = Modifier
                    .widthIn(max = 400.dp)
                    .fillMaxWidth(),
                label = {
                    Text(stringResource(R.string.password_label))
                },
                singleLine = true,
                isError = passwordInvalid,
                supportingText = {
                    if (passwordInvalid) {
                        Text(stringResource(R.string.password_error))
                    }
                },
                visualTransformation = if (passwordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                        PasswordVisibilityButton(passwordVisible) {
                            passwordVisible = !passwordVisible
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    submitted = true

                    val validEmail = Patterns.EMAIL_ADDRESS
                        .matcher(email.trim())
                        .matches()

                    if (validEmail && password.isNotBlank()) {
                        onLoginClick(email.trim(), password)
                    }
                },
                modifier = Modifier
                    .widthIn(max = 400.dp)
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = blue,
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = stringResource(R.string.sign_in_action),
                    modifier = Modifier.padding(vertical = 8.dp),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            TextButton(onClick = onRegisterClick) {
                Text(
                    text = stringResource(R.string.go_to_register),
                    textAlign = TextAlign.Center
                )
            }

            TextButton(onClick = onBackClick) {
                Text(stringResource(R.string.back_action))
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun LoginScreenPreview() {
    NonnoAppTheme {
        LoginScreen(
            onLoginClick = { _, _ -> },
            onRegisterClick = {},
            onBackClick = {}
        )
    }
}