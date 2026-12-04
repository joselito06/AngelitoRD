package com.jbncode.angelitord.utils

import com.jbncode.angelitord.models.AngelitoGroup

/**
 * Quiénes pueden recibir la administración, del más antiguo al más nuevo. [M-06, M-07]
 * No cuenta a los "Usuario eliminado" (nombre vacío), que siguen en grupos sorteados. [C-07]
 */
fun AngelitoGroup.adminCandidates(): List<String> =
    members.filter { it != adminId && memberNames[it] != "" }

/**
 * Grupos donde el usuario acaba de recibir la administración. [N-07]
 *
 * @param previousAdmin grupos que ya administraba; null si nunca se ha guardado (no avisar).
 * @param knownGroups grupos en los que ya estaba: uno que acaba de crear no cuenta.
 */
fun findNewAdminGroups(
    previousAdmin: Set<String>?,
    knownGroups: Set<String>,
    currentAdmin: Set<String>
): Set<String> =
    if (previousAdmin == null) emptySet()
    else currentAdmin.filter { it in knownGroups && it !in previousAdmin }.toSet()
