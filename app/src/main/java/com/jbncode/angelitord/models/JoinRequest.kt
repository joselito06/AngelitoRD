package com.jbncode.angelitord.models

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId

/**
 * Solicitud de entrada: angelito_groups/{id}/join_requests/{uid}. [E-07]
 * Al aceptar, cancelar, bloquear el grupo o sortear, el documento se borra.
 */
@Keep
data class JoinRequest(
    @DocumentId
    val userId: String = "",
    val name: String = "",
    val code: String = "",
    val status: JoinRequestStatus = JoinRequestStatus.PENDING,
    val requestedAt: Timestamp? = null
)

@Keep
enum class JoinRequestStatus { PENDING, REJECTED }

/** Cómo va una solicitud mía, para la pantalla principal. [E-08, N-05] */
enum class MyRequestState {
    WAITING,
    REJECTED,

    /** El grupo se bloqueó, sorteó o eliminó antes de responder. [E-12] */
    CANCELLED
}

data class MyJoinRequest(
    val groupId: String,
    val groupName: String,
    val state: MyRequestState
)
