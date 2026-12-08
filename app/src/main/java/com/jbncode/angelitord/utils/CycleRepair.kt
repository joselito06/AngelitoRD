package com.jbncode.angelitord.utils

import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.GroupStatus

/*
 * Cuenta eliminada después del sorteo [R-21, R-22, R-23]. Sin servidor (plan Spark):
 * - X elimina su cuenta: deja reassign/{X} = { receiverId: R } y borra su asignación.
 * - A (quien le regalaba a X) lo lee la próxima vez que abre el grupo y ahora le regala a R.
 * Nadie ve el sorteo completo: A solo ve a su nuevo angelito.
 */

/** Como mucho, cuántas personas eliminadas seguidas se reparan de una vez (A → X → Y → R). */
const val MAX_REPAIR_STEPS = 5

/** Resultado de intentar reparar mi asignación. */
enum class RepairResult {
    /** Nada que reparar. */
    Unchanged,

    /** Mi angelito cambió: se avisa "Tu angelito cambió". */
    Changed,

    /** No se pudo reparar solo: el admin tiene que rehacer el sorteo. */
    Stuck
}

/** Miembros que eliminaron su cuenta ("" en memberNames). [C-07, P-01] */
fun AngelitoGroup.anonymizedMembers(): Set<String> =
    members.filter { memberNames[it] == "" }.toSet()

/**
 * Hay que intentar reparar: sorteado sin revelar, participo y hay alguien eliminado. Así la
 * lectura de mi asignación solo se gasta cuando puede servir.
 */
fun AngelitoGroup.needsCycleRepair(userId: String?): Boolean =
    status == GroupStatus.ASSIGNED && userId != null && userId in participants() && anonymizedMembers().isNotEmpty()

/**
 * Antes del sorteo, el grupo ya no alcanza para sortear porque alguien se fue o eliminó su
 * cuenta (antes había 3 o más participantes). Para avisarle al admin. [R-23]
 *
 * @param previousParticipants participantes la última vez que el admin vio el grupo; -1 = no se sabe.
 */
fun AngelitoGroup.becameShortHanded(previousParticipants: Int): Boolean =
    (status == GroupStatus.PENDING || status == GroupStatus.READY) &&
        previousParticipants >= MIN_GROUP_MEMBERS &&
        participants().size < MIN_GROUP_MEMBERS
