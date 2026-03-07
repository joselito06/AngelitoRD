package com.example.angelitord.models

import com.google.firebase.firestore.DocumentId
import java.security.Timestamp

data class User(
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val avatarUrl: String = "",
    val phoneNumber: String = "",
    val fcmToken: String = "", // Para notificaciones push
    val createdAt: Long = System.currentTimeMillis(),
    val deletedAt: Timestamp? = null,
    val isAnonymized: Boolean = false
)
