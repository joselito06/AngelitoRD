package com.jbncode.angelitord.notifications

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.jbncode.angelitord.R
import com.jbncode.angelitord.repository.AngelitoRepository
import com.jbncode.angelitord.utils.NotificationManagerHelper
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class AngelitoFirebaseMessagingService : FirebaseMessagingService() {

    @Inject lateinit var notificationHelper: NotificationManagerHelper
    @Inject lateinit var repository: AngelitoRepository
    @Inject lateinit var firebaseAuth: FirebaseAuth

    // No se cancela en onDestroy: el servicio puede destruirse justo después de
    // onNewToken y el guardado del token debe terminar igual.
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Con la app abierta, Android no muestra la notificación solo: hay que mostrarla aquí. [N-02]
     * Con la app en segundo plano, los mensajes con "notification" los muestra el sistema
     * (canal e ícono por defecto en el AndroidManifest) y los de solo datos llegan aquí.
     */
    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)

        val title = message.notification?.title
            ?: message.data["title"]
            ?: getString(R.string.app_name)
        val body = message.notification?.body
            ?: message.data["body"]
            ?: return

        notificationHelper.showPushNotification(
            title = title,
            body = body,
            data = message.data
        )
    }

    /**
     * El token cambió: guardarlo en users/{uid} si hay sesión. [C-09]
     * Si no hay sesión, se guarda la próxima vez que el usuario inicie sesión.
     */
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val userId = firebaseAuth.currentUser?.uid ?: return

        serviceScope.launch {
            repository.saveFcmToken(userId, token)
                .onFailure { Log.w(TAG, "No se pudo guardar el token FCM", it) }
        }
    }

    private companion object {
        const val TAG = "AngelitoFCM"
    }
}
