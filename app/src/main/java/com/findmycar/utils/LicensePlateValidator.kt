package com.findmycar.utils

/**
 * Validador de matrículas de vehículos según los dos formatos permitidos en la aplicación:
 * 1. Cuatro números seguidos de tres letras (ej: 1234BCD).
 * 2. Dos letras, cuatro números y dos letras (ej: GC1234BC).
 *
 * En ambos formatos se excluyen todas las vocales (A, E, I, O, U) y la letra Ñ.
 */
object LicensePlateValidator {

    private const val ALLOWED_CONSONANTS = "BCDFGHJKLMNPQRSTVWXYZ"
    private const val FORBIDDEN_LETTERS = "AEIOUÁÉÍÓÚÜÑ"

    private val MODERN_FORMAT_REGEX = Regex("^\\d{4}[$ALLOWED_CONSONANTS]{3}$")
    private val PROVINCIAL_FORMAT_REGEX = Regex("^[$ALLOWED_CONSONANTS]{2}\\d{4}[$ALLOWED_CONSONANTS]{2}$")

    /**
     * Normaliza la entrada eliminando espacios laterales y convirtiendo a mayúsculas.
     */
    fun normalize(input: String): String = input.trim().uppercase()

    /**
     * Comprueba si la matrícula cumple exactamente con alguno de los dos formatos permitidos.
     */
    fun isValid(plate: String): Boolean {
        val normalized = normalize(plate)
        return MODERN_FORMAT_REGEX.matches(normalized) ||
            PROVINCIAL_FORMAT_REGEX.matches(normalized)
    }

    /**
     * Devuelve un mensaje de error descriptivo si la matrícula no es válida, o `null` si es válida.
     */
    fun getValidationError(plate: String): String? {
        val normalized = normalize(plate)
        if (normalized.isEmpty()) {
            return "Introduce la matrícula del coche"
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
