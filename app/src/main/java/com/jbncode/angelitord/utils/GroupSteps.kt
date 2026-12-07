package com.jbncode.angelitord.utils

import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.GroupStatus

/*
 * Pasos del grupo y "qué toca hacer ahora" [UI-03, T-03]
 * Todo sale del grupo que ya está en pantalla: 0 lecturas.
 */

/** Crear → Invitar → Sortear → Intercambio. */
enum class GroupStep { CREATE, INVITE, DRAW, EXCHANGE }

/**
 * Paso en el que está el grupo. null = terminó (los cuatro pasos hechos).
 * Crear siempre está hecho: el grupo ya existe.
 *
 * @param status el que ve el usuario (displayStatus), para que COMPLETED cuente.
 */
fun currentStep(status: GroupStatus): GroupStep? = when (status) {
    GroupStatus.PENDING -> GroupStep.INVITE
    GroupStatus.READY -> GroupStep.DRAW
    GroupStatus.ASSIGNED, GroupStatus.REVEALED -> GroupStep.EXCHANGE
    GroupStatus.COMPLETED -> null
}

/** Qué le toca hacer a esta persona ahora, según el estado y si es admin. [T-03] */
enum class NextAction {
    /** Admin, faltan personas: compartir el código. */
    INVITE_AS_ADMIN,

    /** Miembro, faltan personas: esperar o avisar a quien falte. */
    WAIT_FOR_MEMBERS,

    /** Admin, ya son 3 o más: hacer el sorteo cuando estén todos. */
    DRAW_AS_ADMIN,

    /** Miembro, ya son 3 o más: esperar el sorteo. */
    WAIT_FOR_DRAW,

    /** Ya se sorteó y todavía no abre su angelito. */
    SEE_ANGELITO,

    /** Ya vio su angelito: preparar el regalo. */
    PREPARE_GIFT,

    /** Admin, desde el día del evento: ya puede revelar. [V-02] */
    REVEAL_AS_ADMIN,

    /** Ya se reveló: ver la lista completa. [V-02] */
    SEE_REVEAL,

    /** Admin que solo organiza, con el sorteo hecho: no tiene angelito. [S-10] */
    ORGANIZER_ONLY,

    /** El intercambio terminó. */
    FINISHED
}

/**
 * @param status el que ve el usuario (displayStatus).
 * @param userId quien mira; viewedBy dice si ya abrió su angelito [S-07] (nunca a quién le tocó).
 */
fun AngelitoGroup.nextAction(
    status: GroupStatus,
    userId: String?,
    now: Long = System.currentTimeMillis()
): NextAction {
    val isAdmin = userId != null && userId == adminId
    val hasViewed = userId != null && userId in viewedBy
    return when (status) {
        GroupStatus.PENDING -> if (isAdmin) NextAction.INVITE_AS_ADMIN else NextAction.WAIT_FOR_MEMBERS
        GroupStatus.READY -> if (isAdmin) NextAction.DRAW_AS_ADMIN else NextAction.WAIT_FOR_DRAW
        GroupStatus.ASSIGNED -> when {
            // Quien solo organiza no tiene angelito [S-10]; el día del evento revela igual
            !isParticipant(userId) -> if (isAdmin && canReveal(eventDate, now)) NextAction.REVEAL_AS_ADMIN
                else NextAction.ORGANIZER_ONLY
            // Primero su propio angelito; después, el día del evento, revelar [V-02]
            !hasViewed -> NextAction.SEE_ANGELITO
            isAdmin && canReveal(eventDate, now) -> NextAction.REVEAL_AS_ADMIN
            else -> NextAction.PREPARE_GIFT
        }
        GroupStatus.REVEALED -> NextAction.SEE_REVEAL
        GroupStatus.COMPLETED -> NextAction.FINISHED
    }
}
