package com.findmycar.ui.auth

import android.app.Activity
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.findmycar.data.model.UserProfile
import com.findmycar.data.repository.AuthRepository
import com.findmycar.utils.AuthValidator
import com.findmycar.utils.LoginIdentifierType
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AuthViewModel(
    private val repository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AuthUiState(isFirebaseConfigured = repository.isFirebaseConfigured())
    )
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        checkInitialSession()
    }

    private fun checkInitialSession() {
        viewModelScope.launch {
            val firebaseConfigured = repository.isFirebaseConfigured()
            if (!firebaseConfigured) {
                _uiState.update {
                    it.copy(
                        authStatus = AuthStatus.Unauthenticated,
                        isFirebaseConfigured = false
                    )
                }
                return@launch
            }

            val currentUser = repository.getCurrentUser()
            if (currentUser == null) {
                _uiState.update { it.copy(authStatus = AuthStatus.Unauthenticated) }
                return@launch
            }

            try {
                val (verified, profile) = repository.reloadAndCheckEmailVerified()
                resolveAuthenticatedUser(currentUser, profile, verified)
            } catch (_: Exception) {
                _uiState.update { it.copy(authStatus = AuthStatus.Unauthenticated) }
            }
        }
    }

    private fun resolveAuthenticatedUser(
        user: FirebaseUser,
        profile: UserProfile?,
        isEmailVerified: Boolean
    ) {
        if (!isEmailVerified) {
            _uiState.update {
                it.copy(
                    authStatus = AuthStatus.NeedsEmailVerification(user.email.orEmpty()),
                    isLoading = false,
                    errorMessage = null
                )
            }
            return
        }

        if (profile == null) {
            _uiState.update {
                it.copy(
                    authStatus = AuthStatus.NeedsProfileCompletion(
                        email = user.email,
                        suggestedName = user.displayName.orEmpty()
                    ),
                    name = user.displayName.orEmpty(),
                    password = "",
                    confirmPassword = "",
                    passwordRequirements = AuthValidator.evaluatePassword(""),
                    username = "",
                    nameError = null,
                    usernameError = null,
                    passwordError = null,
                    confirmPasswordError = null,
                    isLoading = false,
                    errorMessage = null
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                authStatus = AuthStatus.Authenticated(profile),
                isLoading = false,
                errorMessage = null
            )
        }
    }

    fun switchMode(mode: AuthMode) {
        if (_uiState.value.isLoading) return
        _uiState.update {
            it.copy(
                mode = mode,
                password = "",
                confirmPassword = "",
                passwordRequirements = AuthValidator.evaluatePassword(""),
                nameError = null,
                usernameError = null,
                emailError = null,
                loginIdentifierError = null,
                passwordError = null,
                confirmPasswordError = null,
                errorMessage = null,
                infoMessage = null
            )
        }
    }

    fun updateLoginIdentifier(value: String) {
        val detected = AuthValidator.detectLoginIdentifierType(value)
        _uiState.update {
            it.copy(
                loginIdentifier = value,
                detectedLoginType = detected,
                loginIdentifierError = null,
                errorMessage = null
            )
        }
    }

    fun updateEmail(value: String) {
        _uiState.update {
            it.copy(
                email = value,
                emailError = null,
                errorMessage = null
            )
        }
    }

    fun updatePassword(value: String) {
        val requirements = AuthValidator.evaluatePassword(value)
        _uiState.update { state ->
            val confirmErr = if (state.confirmPassword.isNotEmpty() && state.confirmPassword != value) {
                "Las contraseñas no coinciden"
            } else {
                null
            }
            state.copy(
                password = value,
                passwordRequirements = requirements,
                passwordError = null,
                confirmPasswordError = confirmErr,
                errorMessage = null
            )
        }
    }

    fun updateConfirmPassword(value: String) {
        _uiState.update { state ->
            val confirmErr = if (value.isNotEmpty() && value != state.password) {
                "Las contraseñas no coinciden"
            } else {
                null
            }
            state.copy(
                confirmPassword = value,
                confirmPasswordError = confirmErr,
                errorMessage = null
            )
        }
    }

    fun updateName(value: String) {
        _uiState.update {
            it.copy(
                name = value,
                nameError = null,
                errorMessage = null
            )
        }
    }

    fun updateUsername(value: String) {
        _uiState.update {
            it.copy(
                username = value,
                usernameError = if (value.isBlank()) null else AuthValidator.getUsernameError(value),
                errorMessage = null
            )
        }
    }

    fun clearMessages() = _uiState.update { it.copy(errorMessage = null, infoMessage = null) }

    fun setExternalError(message: String) = _uiState.update {
        it.copy(errorMessage = message, isLoading = false)
    }

    fun submitLogin() {
        val state = _uiState.value
        if (state.isLoading) return

        val identifierErr = AuthValidator.getLoginIdentifierError(state.loginIdentifier)
        val passwordErr = AuthValidator.getLoginPasswordError(state.password)

        if (identifierErr != null || passwordErr != null) {
            _uiState.update {
                it.copy(
                    loginIdentifierError = identifierErr,
                    passwordError = passwordErr
                )
            }
            return
        }

        val detectedType = AuthValidator.detectLoginIdentifierType(state.loginIdentifier)
        _uiState.update {
            it.copy(
                isLoading = true,
                loginIdentifierError = null,
                passwordError = null,
                errorMessage = null,
                infoMessage = null
            )
        }

        viewModelScope.launch {
            try {
                val (user, profile) = when (detectedType) {
                    LoginIdentifierType.EMAIL -> repository.loginWithEmail(state.loginIdentifier, state.password)
                    LoginIdentifierType.USERNAME -> repository.loginWithUsername(state.loginIdentifier, state.password)
                    LoginIdentifierType.EMPTY -> throw IllegalArgumentException(
                        "Introduce tu correo electrónico o nombre de usuario."
                    )
                }
                resolveAuthenticatedUser(user, profile, user.isEmailVerified)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = mapFirebaseError(e))
                }
            }
        }
    }

    fun submitRegistration() {
        val state = _uiState.value
        if (state.isLoading) return

        val nameErr = AuthValidator.getNameError(state.name)
        val usernameErr = AuthValidator.getUsernameError(state.username)
        val emailErr = AuthValidator.getEmailError(state.email)
        val passwordErr = AuthValidator.getStrongPasswordError(state.password)
        val confirmErr = AuthValidator.getConfirmPasswordError(state.password, state.confirmPassword)

        if (nameErr != null || usernameErr != null || emailErr != null ||
            passwordErr != null || confirmErr != null
        ) {
            _uiState.update {
                it.copy(
                    nameError = nameErr,
                    usernameError = usernameErr,
                    emailError = emailErr,
                    passwordError = passwordErr,
                    confirmPasswordError = confirmErr
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                isLoading = true,
                usernameError = null,
                errorMessage = null,
                infoMessage = null
            )
        }

        viewModelScope.launch {
            try {
                val profile = repository.registerWithEmail(
                    email = state.email,
                    password = state.password,
                    name = state.name,
                    username = state.username
                )
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        authStatus = AuthStatus.NeedsEmailVerification(profile.email.orEmpty()),
                        errorMessage = null
                    )
                }
            } catch (e: Exception) {
                val mappedError = mapFirebaseError(e)
                if (isUsernameCollisionError(e)) {
                    _uiState.update {
                        it.copy(isLoading = false, usernameError = mappedError, errorMessage = null)
                    }
                } else {
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = mappedError)
                    }
                }
            }
        }
    }

    fun checkEmailVerificationStatus() {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
        viewModelScope.launch {
            try {
                val (verified, profile) = repository.reloadAndCheckEmailVerified()
                if (verified) {
                    val user = repository.getCurrentUser()
                    if (profile != null) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                authStatus = AuthStatus.Authenticated(profile),
                                infoMessage = "Correo verificado correctamente."
                            )
                        }
                    } else if (user != null) {
                        resolveAuthenticatedUser(user, null, isEmailVerified = true)
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Tu correo todavía no aparece verificado. Abre el enlace que enviamos a tu bandeja de entrada y vuelve a intentarlo."
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = mapFirebaseError(e))
                }
            }
        }
    }

    fun resendVerificationEmail() {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
        viewModelScope.launch {
            try {
                repository.resendEmailVerification()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        infoMessage = "Hemos reenviado el enlace de verificación. Revisa también tu carpeta de spam."
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = mapFirebaseError(e))
                }
            }
        }
    }

    fun handleGoogleIdToken(idToken: String) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
        viewModelScope.launch {
            try {
                val (user, existingProfile) = repository.signInWithGoogleIdToken(idToken)
                resolveAuthenticatedUser(user, existingProfile, isEmailVerified = true)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = mapFirebaseError(e))
                }
            }
        }
    }

    fun handleGoogleWebSignIn(activity: Activity) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
        viewModelScope.launch {
            try {
                val (user, existingProfile) = repository.signInWithGoogleWebFallback(activity)
                resolveAuthenticatedUser(user, existingProfile, isEmailVerified = true)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = mapFirebaseError(e))
                }
            }
        }
    }

    fun completeGoogleProfile() {
        val state = _uiState.value
        if (state.isLoading) return

        val nameErr = AuthValidator.getNameError(state.name)
        val usernameErr = AuthValidator.getUsernameError(state.username)
        val passwordErr = AuthValidator.getStrongPasswordError(state.password)
        val confirmErr = AuthValidator.getConfirmPasswordError(state.password, state.confirmPassword)

        if (nameErr != null || usernameErr != null || passwordErr != null || confirmErr != null) {
            _uiState.update {
                it.copy(
                    nameError = nameErr,
                    usernameError = usernameErr,
                    passwordError = passwordErr,
                    confirmPasswordError = confirmErr
                )
            }
            return
        }

        _uiState.update { it.copy(isLoading = true, usernameError = null, errorMessage = null, infoMessage = null) }
        viewModelScope.launch {
            try {
                val profile = repository.completeGoogleRegistration(
                    name = state.name,
                    username = state.username,
                    password = state.password
                )
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        authStatus = AuthStatus.Authenticated(profile),
                        infoMessage = "Cuenta completada y verificada con Google."
                    )
                }
            } catch (e: Exception) {
                val mappedError = mapFirebaseError(e)
                if (isUsernameCollisionError(e)) {
                    _uiState.update {
                        it.copy(isLoading = false, usernameError = mappedError, errorMessage = null)
                    }
                } else {
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = mappedError)
                    }
                }
            }
        }
    }

    fun sendPasswordReset(emailInput: String) {
        if (_uiState.value.isLoading) return
        val error = AuthValidator.getEmailError(emailInput)
        if (error != null) {
            _uiState.update { it.copy(errorMessage = error) }
            return
        }

        _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
        viewModelScope.launch {
            try {
                repository.sendPasswordResetEmail(emailInput)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        infoMessage = "Te hemos enviado un enlace para restablecer tu contraseña."
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = mapFirebaseError(e))
                }
            }
        }
    }

    fun updateUserName(newName: String) {
        if (_uiState.value.isLoading) return
        val nameError = AuthValidator.getNameError(newName)
        if (nameError != null) {
            _uiState.update { it.copy(errorMessage = nameError) }
            return
        }

        _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
        viewModelScope.launch {
            try {
                val updated = repository.updateCurrentUserProfile(newName)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        authStatus = AuthStatus.Authenticated(updated),
                        infoMessage = "Nombre actualizado correctamente."
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = mapFirebaseError(e))
                }
            }
        }
    }

    fun signOut() {
        repository.signOut()
        _uiState.value = AuthUiState(
            authStatus = AuthStatus.Unauthenticated,
            mode = AuthMode.LOGIN,
            infoMessage = "Has cerrado sesión correctamente.",
            isFirebaseConfigured = repository.isFirebaseConfigured()
        )
    }

    private fun isUsernameCollisionError(e: Throwable): Boolean {
        val root = unwrapBusinessException(e)
        return root is IllegalArgumentException &&
            root.message?.contains("nombre de usuario", ignoreCase = true) == true
    }

    private fun unwrapBusinessException(e: Throwable): Throwable {
        return generateSequence(e) { it.cause }
            .firstOrNull { it is IllegalArgumentException || it is IllegalStateException }
            ?: e
    }

    private fun mapFirebaseError(e: Exception): String {
        val root = unwrapBusinessException(e)
        return when (root) {
            is IllegalArgumentException, is IllegalStateException -> root.message ?: "Error de validación."
            is FirebaseAuthWeakPasswordException -> "La contraseña es demasiado débil. Usa al menos 8 caracteres con letras y números."
            is FirebaseAuthInvalidCredentialsException -> "El correo electrónico o la contraseña no son válidos."
            is FirebaseAuthUserCollisionException -> "Ya existe una cuenta registrada con ese correo electrónico."
            is FirebaseAuthInvalidUserException -> "No existe ninguna cuenta asociada a ese correo electrónico."
            is FirebaseFirestoreException -> when (root.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    "No tienes permisos para completar esta operación en Firestore. Revisa las reglas de seguridad."
                FirebaseFirestoreException.Code.UNAVAILABLE ->
                    "No se pudo conectar con Firestore. Comprueba tu conexión a Internet."
                else -> root.localizedMessage ?: "Error al guardar los datos del perfil."
            }
            is FirebaseNetworkException -> "Error de conexión. Comprueba tu acceso a Internet."
            else -> root.localizedMessage ?: "No se pudo completar la operación. Inténtalo de nuevo."
        }
    }

    companion object {
        fun provideFactory(context: Context): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val repository = AuthRepository(context.applicationContext)
                    return AuthViewModel(repository) as T
                }
            }
    }
}
