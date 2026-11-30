package com.findmycar.receiver

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.findmycar.MainActivity
import com.findmycar.R

/**
 * BroadcastReceiver encargado de recibir las alarmas emitidas por AlarmManager
 * y emitir una notificación local con sonido y vibración cuando el ticket
 * de parquímetro esté a punto de expirar.
 */
class ParkingAlarmReceiver : BroadcastReceiver() {

    companion object {
        const val CHANNEL_ID = "parking_ticket_alerts"
        const val CHANNEL_NAME = "Avisos de Parquímetro (Zona Azul)"
        const val CHANNEL_DESCRIPTION = "Notificaciones de aviso previo a la expiración del ticket"

        const val EXTRA_CAR_ID = "extra_car_id"
        const val EXTRA_CAR_NAME = "extra_car_name"
        const val EXTRA_EXPIRY_TIMESTAMP = "extra_expiry_timestamp"
        const val EXTRA_ADVANCE_MINUTES = "extra_advance_minutes"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val carId = intent.getIntExtra(EXTRA_CAR_ID, 0)
        val carName = intent.getStringExtra(EXTRA_CAR_NAME) ?: "Vehículo"
        val advanceMinutes = intent.getIntExtra(EXTRA_ADVANCE_MINUTES, 15)

        // Verificación de permiso en Android 13+ (API 33+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasPermission) return
        }

        createNotificationChannel(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            carId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val vibrationPattern = longArrayOf(0, 500, 250, 500)

        val notificationTitle = "¡Ticket de parquímetro por expirar!"
        val notificationText = "El ticket para el vehículo $carName expirará en $advanceMinutes minutos."
        val bigText = "Tu vehículo con matrícula $carName tiene un ticket de zona azul que expirará en aproximadamente $advanceMinutes minutos. Vuelve al vehículo o renueva el ticket para evitar multas."

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(notificationTitle)
            .setContentText(notificationText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)
            .setSound(soundUri)
            .setVibrate(vibrationPattern)
            .setDefaults(NotificationCompat.DEFAULT_LIGHTS)
            .build()

        NotificationManagerCompat.from(context).notify(carId, notification)
    }

    private fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val audioAttributes = AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                .build()

            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = CHANNEL_DESCRIPTION
                enableLights(true)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 250, 500)
                setSound(soundUri, audioAttributes)
            }

            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }
}
