package com.jbncode.angelitord.utils

import com.jbncode.angelitord.models.AngelitoGroup

/*
 * Opciones del sorteo: exclusiones [S-09] y admin que "solo organiza" [S-10].
 * Iguales en firestore.rules (pairKey, participantCount).
 */

/** Máximo de exclusiones por grupo. Igual en firestore.rules. [S-09] */
const val MAX_EXCLUSIONS = 100

/** Clave de una exclusión: los dos uid ordenados, "a|b". Así "a|b" y "b|a" son la misma. */
fun exclusionKey(a: String, b: String): String = if (a < b) "$a|$b" else "$b|$a"

/** Las dos personas de una clave "a|b", o null si no tiene esa forma. */
fun parseExclusion(key: String): Pair<String, String>? =
    key.split('|').takeIf { it.size == 2 && it[0].isNotEmpty() && it[1].isNotEmpty() }
        ?.let { it[0] to it[1] }

/** Quienes entran al sorteo: todos los miembros menos quien solo organiza. [S-10] */
fun AngelitoGroup.participants(): List<String> = members.filter { it != organizerOnlyUid }

/** Esta persona da y recibe regalo en este grupo. [S-10] */
fun AngelitoGroup.isParticipant(userId: String?): Boolean =
    userId != null && userId in members && userId != organizerOnlyUid

/**
 * Exclusiones vigentes: solo las de dos personas que siguen participando. Las de quien
 * salió o de quien ahora solo organiza se ignoran (no se borran, no estorban). [S-09]
 */
fun AngelitoGroup.activeExclusions(): Set<Pair<String, String>> {
    val people = participants().toSet()
    return exclusions.mapNotNull(::parseExclusion)
        .filter { (a, b) -> a in people && b in people && a != b }
        .toSet()
}
