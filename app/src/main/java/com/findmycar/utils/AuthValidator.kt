package com.findmycar.utils

/**
 * Tipo de identificador detectado automáticamente en el inicio de sesión.
 */
enum class LoginIdentifierType {
    EMPTY,
    EMAIL,
    USERNAME
}

/**
 * Resultado detallado de los requisitos de seguridad de la contraseña para mostrarlos en la UI.
 */
data class PasswordRequirements(
    val hasMinLength: Boolean,
    val hasLetter: Boolean,
    val hasDigit: Boolean
) {
    val isStrong: Boolean get() = hasMinLength && hasLetter && hasDigit
}

/**
 * Validador puro de campos de autenticación y registro de usuarios con correo electrónico.
 */
object AuthValidator {

    const val MIN_PASSWORD_LENGTH = 8
    const val MIN_LOGIN_PASSWORD_LENGTH = 6

    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val USERNAME_REGEX = Regex("^[a-z0-9._]{3,20}$")

    fun normalizeEmail(input: String): String = input.trim().lowercase()

    fun normalizeUsername(input: String): String =
        input.trim().removePrefix("@").lowercase()

    /**
     * Detecta si el texto introducido en el login es un correo electrónico o un nombre de usuario.
     * Un '@' inicial (ej. "@laura_hn") se trata como nombre de usuario; un '@' interior como correo.
     */
    fun detectLoginIdentifierType(input: String): LoginIdentifierType {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return LoginIdentifierType.EMPTY
        return if (trimmed.removePrefix("@").contains("@")) {
            LoginIdentifierType.EMAIL
        } else {
            LoginIdentifierType.USERNAME
        }
    }

    fun getLoginIdentifierError(input: String): String? {
        return when (detectLoginIdentifierType(input)) {
            LoginIdentifierType.EMPTY -> "Introduce tu correo electrónico o nombre de usuario"
            LoginIdentifierType.EMAIL -> getEmailError(input)
            LoginIdentifierType.USERNAME -> getUsernameError(input)
        }
    }

    fun getNameError(name: String): String? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> "Introduce tu nombre completo"
            trimmed.length < 2 -> "El nombre debe tener al menos 2 caracteres"
            else -> null
        }
    }

    fun getUsernameError(username: String): String? {
        val normalized = normalizeUsername(username)
        return when {
            normalized.isEmpty() -> "Elige un nombre de usuario"
            normalized.length < 3 -> "Debe tener al menos 3 caracteres"
            normalized.length > 20 -> "No puede superar los 20 caracteres"
            !USERNAME_REGEX.matches(normalized) -> "Solo se permiten letras minúsculas, números, punto y guion bajo"
            else -> null
        }
    }

    fun getEmailError(email: String): String? {
        val normalized = normalizeEmail(email)
        return when {
            normalized.isEmpty() -> "Introduce tu correo electrónico"
            !EMAIL_REGEX.matches(normalized) -> "El formato del correo electrónico no es válido"
            else -> null
        }
    }

    fun evaluatePassword(password: String): PasswordRequirements = PasswordRequirements(
        hasMinLength = password.length >= MIN_PASSWORD_LENGTH,
        hasLetter = password.any { it.isLetter() },
        hasDigit = password.any { it.isDigit() }
    )

    /**
     * Validación estricta para nuevas contraseñas (registro y completado de perfil).
     */
    fun getStrongPasswordError(password: String): String? {
        val req = evaluatePassword(password)
        return when {
            password.isEmpty() -> "Introduce una contraseña"
            !req.hasMinLength -> "La contraseña debe tener al menos $MIN_PASSWORD_LENGTH caracteres"
            !req.hasLetter -> "La contraseña debe incluir al menos una letra"
            !req.hasDigit -> "La contraseña debe incluir al menos un número"
            else -> null
        }
    }

    /**
     * Validación para inicio de sesión (compatible con cuentas existentes de 6 o más caracteres).
     */
    fun getLoginPasswordError(password: String): String? {
        return when {
            password.isEmpty() -> "Introduce tu contraseña"
            password.length < MIN_LOGIN_PASSWORD_LENGTH -> "La contraseña debe tener al menos $MIN_LOGIN_PASSWORD_LENGTH caracteres"
            else -> null
        }
    }

    fun getConfirmPasswordError(password: String, confirmPassword: String): String? {
        return when {
            confirmPassword.isEmpty() -> "Vuelve a escribir tu contraseña"
            password != confirmPassword -> "Las contraseñas no coinciden"
            else -> null
        }
    }
}
