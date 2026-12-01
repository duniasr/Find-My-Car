package com.findmycar.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp

/**
 * Pantalla de completado de perfil cuando el usuario accede por primera vez con Google.
 */
@Composable
internal fun CompleteGoogleProfileScreen(
    email: String?,
    uiState: AuthUiState,
    onNameChange: (String) -> Unit,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onCancelAndSignOut: () -> Unit
) {
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .widthIn(max = 480.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        val verifiedContact = email ?: "Cuenta verificada con Google"
        AuthBrandHeader(
            title = "Completa tu registro",
            subtitle = "Cuenta verificada: $verifiedContact. Elige tu nombre de usuario y contraseña."
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                OutlinedTextField(
                    value = uiState.name,
                    onValueChange = onNameChange,
                    label = { Text("Nombre completo") },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    isError = uiState.nameError != null,
                    supportingText = uiState.nameError?.let { { Text(it) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = uiState.username,
                    onValueChange = onUsernameChange,
                    label = { Text("Nombre de usuario") },
                    prefix = { Text("@") },
                    leadingIcon = { Icon(Icons.Default.AlternateEmail, contentDescription = null) },
                    isError = uiState.usernameError != null,
                    supportingText = {
                        Text(uiState.usernameError ?: "Entre 3 y 20 caracteres (letras, números, punto o guion bajo)")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                PasswordField(
                    value = uiState.password,
                    label = "Contraseña",
                    placeholder = "Crea una contraseña segura",
                    visible = passwordVisible,
                    onToggleVisibility = { passwordVisible = !passwordVisible },
                    onValueChange = onPasswordChange,
                    errorText = uiState.passwordError,
                    imeAction = ImeAction.Next
                )

                PasswordRequirementsChecklist(requirements = uiState.passwordRequirements)

                PasswordField(
                    value = uiState.confirmPassword,
                    label = "Repetir contraseña",
                    placeholder = "Vuelve a escribir tu contraseña",
                    visible = confirmPasswordVisible,
                    onToggleVisibility = { confirmPasswordVisible = !confirmPasswordVisible },
                    onValueChange = onConfirmPasswordChange,
                    errorText = uiState.confirmPasswordError,
                    imeAction = ImeAction.Done,
                    onImeAction = onSubmit
                )

                if (!uiState.errorMessage.isNullOrBlank()) {
                    ErrorBanner(message = uiState.errorMessage)
                }

                Button(
                    onClick = onSubmit,
                    enabled = !uiState.isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (uiState.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text("Finalizar registro", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        TextButton(
            onClick = onCancelAndSignOut,
            enabled = !uiState.isLoading
        ) {
            Text("Cancelar y volver al inicio de sesión")
        }
    }
}
