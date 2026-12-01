package com.findmycar.data.model

enum class AuthMethod(val label: String) {
    EMAIL("Correo electrónico"),
    GOOGLE("Google")
}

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
