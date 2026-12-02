package com.findmycar.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.net.toUri

object NavigationUtils {

    fun navigateToCoordinates(
        context: Context,
        latitude: Double,
        longitude: Double,
        label: String = "Vehículo aparcado"
    ) {
        val encodedLabel = Uri.encode(label)

        val navigationUri = "google.navigation:q=$latitude,$longitude&mode=w".toUri()
        val navIntent = Intent(Intent.ACTION_VIEW, navigationUri).apply {
            setPackage("com.google.android.apps.maps")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }

        try {
            if (navIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(navIntent)
                return
            }
        } catch (_: Exception) {
        }

        val geoUri = "geo:$latitude,$longitude?q=$latitude,$longitude($encodedLabel)".toUri()
        val geoIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }

        try {
            if (geoIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(geoIntent)
                return
            }
        } catch (_: Exception) {
        }

        val webUri = "https://www.google.com/maps/dir/?api=1&destination=$latitude,$longitude".toUri()
        val webIntent = Intent(Intent.ACTION_VIEW, webUri).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }

        try {
            context.startActivity(webIntent)
        } catch (_: Exception) {
            Toast.makeText(
                context,
                "No se encontró ninguna aplicación para iniciar la navegación",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}
