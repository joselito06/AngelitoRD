package com.jbncode.angelitord.models

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.PropertyName
@Keep
data class User(
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val avatarUrl: String = "",
    val phoneNumber: String = "",
    val fcmToken: String = "", // Para notificaciones push
    val createdAt: Long = System.currentTimeMillis(),
    val deletedAt: Timestamp? = null, // Cuenta eliminada (anonimizada) [C-07]
    val lastActiveAt: Timestamp? = null, // Última vez que abrió la app (hora del servidor) [C-10]
    val hiddenGroups: List<String> = emptyList(), // Grupos completados que ocultó de su lista [M-13]
    @get:PropertyName("isAnonymized") @set:PropertyName("isAnonymized")
    var isAnonymized: Boolean = false // [SD-02]
)
