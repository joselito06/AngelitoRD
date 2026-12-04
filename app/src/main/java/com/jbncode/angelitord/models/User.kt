package com.jbncode.angelitord.models

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.PropertyName
@Keep
data class User(
    val userId: String = "",
    val name: String = "",
    val avatarUrl: String = "",
    // El correo y el token de notificaciones están en users/{uid}/private/data [SD-05]
    val createdAt: Long = System.currentTimeMillis(),
    val deletedAt: Timestamp? = null, // Cuenta eliminada (anonimizada) [C-07]
    val lastActiveAt: Timestamp? = null, // Última vez que abrió la app (hora del servidor) [C-10]
    val hiddenGroups: List<String> = emptyList(), // Grupos completados que ocultó de su lista [M-13]
    @get:PropertyName("isAnonymized") @set:PropertyName("isAnonymized")
    var isAnonymized: Boolean = false // [SD-02]
)
