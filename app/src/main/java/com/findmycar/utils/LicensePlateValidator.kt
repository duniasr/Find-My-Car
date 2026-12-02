package com.findmycar.utils

object LicensePlateValidator {

    private const val ALLOWED_CONSONANTS = "BCDFGHJKLMNPQRSTVWXYZ"
    private const val FORBIDDEN_LETTERS = "AEIOUÁÉÍÓÚÜÑ"

    private val MODERN_FORMAT_REGEX = Regex("^\\d{4}[$ALLOWED_CONSONANTS]{3}$")
    private val PROVINCIAL_FORMAT_REGEX = Regex("^[$ALLOWED_CONSONANTS]{2}\\d{4}[$ALLOWED_CONSONANTS]{2}$")

    fun normalize(input: String): String = input.trim().uppercase()

    fun isValid(plate: String): Boolean {
        val normalized = normalize(plate)
        return MODERN_FORMAT_REGEX.matches(normalized) ||
            PROVINCIAL_FORMAT_REGEX.matches(normalized)
    }

    fun getValidationError(plate: String): String? {
        val normalized = normalize(plate)
        if (normalized.isEmpty()) {
            return "Introduce la matrícula del vehículo"
        }
        if (isValid(normalized)) {
            return null
        }
        if (normalized.any { it in FORBIDDEN_LETTERS }) {
            return "No se permiten vocales ni la letra Ñ"
        }
        return "Formato inválido. Usa 1234BCD (4 números + 3 letras) o GC1234BC (2 letras + 4 números + 2 letras)"
    }
}
