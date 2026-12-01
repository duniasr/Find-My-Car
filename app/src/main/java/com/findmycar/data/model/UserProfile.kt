package com.findmycar.data.model

/**
 * Método de autenticación con el que se registró o verificó el usuario.
 */
enum class AuthMethod(val label: String) {
    EMAIL("Correo electrónico"),
    GOOGLE("Google")
}

/**
 * Modelo de perfil de usuario almacenado en Cloud Firestore (colección "users").
 * Incluye un constructor sin argumentos (mediante valores por defecto) requerido por Firestore.
 */
data class UserProfile(
    val uid: String = "",
    val name: String = "",
    val username: String = "",
    val email: String? = null,
    val authMethod: String = AuthMethod.EMAIL.name,
    val isVerified: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun resolvedAuthMethod(): AuthMethod =
        AuthMethod.entries.firstOrNull { it.name == authMethod } ?: AuthMethod.EMAIL
}
