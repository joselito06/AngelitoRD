package com.jbncode.angelitord.models

import androidx.annotation.Keep
import com.google.firebase.firestore.PropertyName
import java.security.Timestamp
@Keep
data class User(
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val avatarUrl: String = "",
    val phoneNumber: String = "",
    val fcmToken: String = "", // Para notificaciones push
    val createdAt: Long = System.currentTimeMillis(),
    val deletedAt: Timestamp? = null,
    @get:PropertyName("isAnonymized") @set:PropertyName("isAnonymized")
    var isAnonymized: Boolean = false // [SD-02]
)
