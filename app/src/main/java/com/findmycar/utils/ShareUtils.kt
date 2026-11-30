package com.findmycar.utils

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast

/**
 * Utilidades para compartir la ubicación de un vehículo aparcado con otras aplicaciones.
 */
object ShareUtils {

    /**
     * Construye un mensaje legible con la ubicación del vehículo y lanza el selector de apps
     * del sistema (Share Sheet) para compartirlo como texto plano.
     *
     * @param context Contexto de Android para iniciar la actividad de compartir.
     * @param carName Nombre identificativo del vehículo.
     * @param latitude Latitud donde se encuentra aparcado.
     * @param longitude Longitud donde se encuentra aparcado.
     * @param notes Notas adicionales opcionales sobre la plaza.
     */
    fun shareParkedCarLocation(
        context: Context,
        carName: String,
        latitude: Double,
        longitude: Double,
        notes: String = ""
    ) {
        val shareText = buildShareMessage(
            carName = carName,
            latitude = latitude,
            longitude = longitude,
            notes = notes
        )

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Ubicación de $carName")
            putExtra(Intent.EXTRA_TEXT, shareText)
        }

        val shareChooser = Intent.createChooser(sendIntent, "Compartir ubicación de $carName").apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }

        try {
            context.startActivity(shareChooser)
        } catch (_: Exception) {
            Toast.makeText(
                context,
                "No se encontró ninguna aplicación para compartir",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    /**
     * Copia el enlace de Google Maps de la plaza al portapapeles del dispositivo.
     *
     * @return `true` si se copió correctamente, `false` si no se pudo acceder al portapapeles.
     */
    fun copyLocationLinkToClipboard(
        context: Context,
        carName: String,
        latitude: Double,
        longitude: Double
    ): Boolean {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return false
        val url = buildMapsUrl(latitude = latitude, longitude = longitude)
        val clip = ClipData.newPlainText("Ubicación de $carName", url)
        clipboard.setPrimaryClip(clip)
        return true
    }

    /**
     * Construye la URL directa a Google Maps para las coordenadas indicadas.
     */
    internal fun buildMapsUrl(latitude: Double, longitude: Double): String =
        "https://maps.google.com/?q=$latitude,$longitude"

    /**
     * Genera el cuerpo del texto que se compartirá, incluyendo un enlace directo a Google Maps.
     */
    internal fun buildShareMessage(
        carName: String,
        latitude: Double,
        longitude: Double,
        notes: String
    ): String = buildString {
        appendLine("He aparcado \"$carName\" aquí:")
        append(buildMapsUrl(latitude = latitude, longitude = longitude))
        if (notes.isNotBlank()) {
            appendLine()
            append("Notas: $notes")
        }
    }
}
