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

    /** El intercambio terminó. */
    FINISHED
}

/**
 * @param status el que ve el usuario (displayStatus).
 * @param userId quien mira; viewedBy dice si ya abrió su angelito [S-07] (nunca a quién le tocó).
 */
fun AngelitoGroup.nextAction(status: GroupStatus, userId: String?): NextAction {
    val isAdmin = userId != null && userId == adminId
    return when (status) {
        GroupStatus.PENDING -> if (isAdmin) NextAction.INVITE_AS_ADMIN else NextAction.WAIT_FOR_MEMBERS
        GroupStatus.READY -> if (isAdmin) NextAction.DRAW_AS_ADMIN else NextAction.WAIT_FOR_DRAW
        GroupStatus.ASSIGNED, GroupStatus.REVEALED ->
            if (userId != null && userId in viewedBy) NextAction.PREPARE_GIFT else NextAction.SEE_ANGELITO
        GroupStatus.COMPLETED -> NextAction.FINISHED
    }
}
