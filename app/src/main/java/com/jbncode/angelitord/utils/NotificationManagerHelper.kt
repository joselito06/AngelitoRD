package com.jbncode.angelitord.utils

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.jbncode.angelitord.MainActivity
import com.jbncode.angelitord.R
import com.google.firebase.messaging.FirebaseMessaging
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationManagerHelper @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesManager: PreferencesManager
) {
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    companion object {
        const val CHANNEL_ID = "angelito_channel"
        const val CHANNEL_NAME = "Notificaciones de Angelito"
        const val CHANNEL_DESCRIPTION = "Notificaciones sobre sorteos y actualizaciones de grupos"
    }

    // Uno distinto por aviso: con la hora sola, dos avisos seguidos se pisaban
    private val nextNotificationId = AtomicInteger(System.currentTimeMillis().toInt())

    init {
        createNotificationChannel()
    }

    /**
     * Crear canal de notificaciones (Android 8.0+)
     */
    private fun createNotificationChannel() {
        val importance = NotificationManager.IMPORTANCE_HIGH
        val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, importance).apply {
            description = CHANNEL_DESCRIPTION

            // Aplicar configuraciones según preferencias
            enableVibration(preferencesManager.vibrationEnabled)

            if (!preferencesManager.soundEnabled) {
                setSound(null, null)
            }
        }

        notificationManager.createNotificationChannel(channel)
    }

    /**
     * Activar o desactivar notificaciones
     */
    suspend fun setNotificationsEnabled(enabled: Boolean) {
        preferencesManager.notificationsEnabled = enabled

        if (enabled) {
            // Suscribirse a topic general
            FirebaseMessaging.getInstance().subscribeToTopic("all_users").await()
        } else {
            // Desuscribirse de todos los topics
            FirebaseMessaging.getInstance().unsubscribeFromTopic("all_users").await()
        }

        // Actualizar canal
        createNotificationChannel()
    }

    /**
     * Configurar vibración
     */
    fun setVibrationEnabled(enabled: Boolean) {
        preferencesManager.vibrationEnabled = enabled
        createNotificationChannel()
    }

    /**
     * Configurar sonido
     */
    fun setSoundEnabled(enabled: Boolean) {
        preferencesManager.soundEnabled = enabled
        createNotificationChannel()
    }

    /**
     * Verificar si las notificaciones están habilitadas en el sistema
     */
    fun areNotificationsEnabled(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            notificationManager.areNotificationsEnabled()
        } else {
            true
        }
    }

    /**
     * En Android 13+ hace falta el permiso POST_NOTIFICATIONS. [N-03]
     */
    fun hasPostNotificationsPermission(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ActivityCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Mostrar una notificación push recibida con la app abierta. [N-02]
     * Al tocarla abre MainActivity con los datos del mensaje como extras
     * (por ejemplo "groupId", para abrir el grupo en N-09).
     */
    fun showPushNotification(title: String, body: String, data: Map<String, String>) {
        if (!preferencesManager.notificationsEnabled) return
        if (!hasPostNotificationsPermission()) return

        val notificationId = nextNotificationId.getAndIncrement()

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            data.forEach { (key, value) -> putExtra(key, value) }
        }

        // requestCode distinto por notificación para que cada una lleve sus propios extras
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(context.getColor(R.color.notification_color))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notifySafely(notificationId, notification)
    }

    /**
     * El permiso se revisa antes con hasPostNotificationsPermission(), pero el usuario
     * puede quitarlo en cualquier momento: si pasa, no se muestra y no se cae la app.
     */
    private fun notifySafely(id: Int, notification: android.app.Notification) {
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (e: SecurityException) {
            android.util.Log.w("NotificationHelper", "Sin permiso para mostrar notificaciones", e)
        }
    }

    /**
     * Mostrar notificación local de prueba
     */
    fun showTestNotification() {
        if (!preferencesManager.notificationsEnabled) return

        // Verificar permisos en Android 13+
        if (!hasPostNotificationsPermission()) return

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("🎉 Notificación de Prueba")
            .setContentText("Las notificaciones están funcionando correctamente")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("¡Excelente! Tu configuración de notificaciones está funcionando perfectamente. Recibirás notificaciones sobre sorteos, actualizaciones de grupos y más.")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .apply {
                if (preferencesManager.vibrationEnabled) {
                    setVibrate(longArrayOf(0, 500, 250, 500))
                } else {
                    setVibrate(longArrayOf(0))
                }

                if (!preferencesManager.soundEnabled) {
                    setSound(null)
                }
            }
            .build()

        notifySafely(System.currentTimeMillis().toInt(), notification)
    }

    /**
     * Suscribirse a un grupo específico
     */
    suspend fun subscribeToGroup(groupId: String) {
        if (preferencesManager.notificationsEnabled) {
            FirebaseMessaging.getInstance().subscribeToTopic("group_$groupId").await()
        }
    }

    /**
     * Desuscribirse de un grupo
     */
    suspend fun unsubscribeFromGroup(groupId: String) {
        FirebaseMessaging.getInstance().unsubscribeFromTopic("group_$groupId").await()
    }
}