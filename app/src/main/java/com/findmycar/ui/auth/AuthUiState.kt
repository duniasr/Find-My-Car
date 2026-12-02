package com.findmycar.ui.auth

import com.findmycar.data.model.UserProfile
import com.findmycar.utils.LoginIdentifierType
import com.findmycar.utils.PasswordRequirements

/**
 * Estado global de autenticación de la aplicación.
 */
sealed interface AuthStatus {
    data object Loading : AuthStatus
    data object Unauthenticated : AuthStatus
    data class NeedsEmailVerification(val email: String) : AuthStatus
    data class NeedsProfileCompletion(
        val email: String?,
        val suggestedName: String
    ) : AuthStatus
    data class Authenticated(val userProfile: UserProfile) : AuthStatus
}

enum class AuthMode {
    LOGIN,
    REGISTER
}

data class AuthUiState(
    val authStatus: AuthStatus = AuthStatus.Loading,
    val mode: AuthMode = AuthMode.LOGIN,
    val loginIdentifier: String = "",
    val detectedLoginType: LoginIdentifierType = LoginIdentifierType.EMPTY,
    val loginIdentifierError: String? = null,
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val passwordRequirements: PasswordRequirements = PasswordRequirements(
        hasMinLength = false,
        hasLetter = false,
        hasDigit = false
    ),
    val name: String = "",
    val username: String = "",
    val nameError: String? = null,
    val usernameError: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null,
    val confirmPasswordError: String? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val isFirebaseConfigured: Boolean = true
)
