package com.findmycar.utils

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import com.findmycar.receiver.ParkingAlarmReceiver

/**
 * Gestor de programación y cancelación de alarmas del parquímetro mediante AlarmManager nativo.
 * Garantiza la ejecución de avisos puntuales incluso si la app entra en modo Doze o en segundo plano.
 */
object ParkingAlarmScheduler {

    /**
     * Programa una alarma para notificar con [advanceMinutes] de antelación
     * antes de que el ticket fijado en [expiryTimestamp] expire.
     */
    fun scheduleParkingAlarm(
        context: Context,
        carId: Int,
        carName: String,
        expiryTimestamp: Long,
        advanceMinutes: Int = 15
    ) {
        val triggerAtMillis = expiryTimestamp - (advanceMinutes * 60 * 1000L)
        val finalTriggerAtMillis = if (triggerAtMillis <= System.currentTimeMillis()) {
            System.currentTimeMillis() + 5_000L // Disparo inmediato si el tiempo ya venció
        } else {
            triggerAtMillis
        }

        val intent = Intent(context, ParkingAlarmReceiver::class.java).apply {
            putExtra(ParkingAlarmReceiver.EXTRA_CAR_ID, carId)
            putExtra(ParkingAlarmReceiver.EXTRA_CAR_NAME, carName)
            putExtra(ParkingAlarmReceiver.EXTRA_EXPIRY_TIMESTAMP, expiryTimestamp)
            putExtra(ParkingAlarmReceiver.EXTRA_ADVANCE_MINUTES, advanceMinutes)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            carId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        finalTriggerAtMillis,
                        pendingIntent
                    )
                } else {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        finalTriggerAtMillis,
                        pendingIntent
                    )
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    finalTriggerAtMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setExact(
                    AlarmManager.RTC_WAKEUP,
                    finalTriggerAtMillis,
                    pendingIntent
                )
            }
        } catch (e: SecurityException) {
            // Si el sistema deniega la alarma exacta, usamos la variante estándar permitida
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                finalTriggerAtMillis,
                pendingIntent
            )
        }
    }

    /**
     * Cancela la alarma programada para un vehículo y retira cualquier notificación activa.
     */
    fun cancelParkingAlarm(context: Context, carId: Int) {
        val intent = Intent(context, ParkingAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            carId,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )

        if (pendingIntent != null) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            alarmManager?.cancel(pendingIntent)
            pendingIntent.cancel()
        }

        NotificationManagerCompat.from(context).cancel(carId)
    }
}
