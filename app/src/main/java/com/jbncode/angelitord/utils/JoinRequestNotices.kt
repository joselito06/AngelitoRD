package com.jbncode.angelitord.utils

/**
 * Solicitudes nuevas por grupo desde la última vez que el admin las vio o se le avisó. [N-04]
 *
 * @param previous groupId -> uid ya conocidos. Si el grupo no está, se toma como ninguno.
 * @param current groupId -> uid pendientes ahora (solo grupos donde el usuario es admin).
 * @return groupId -> cantidad de solicitudes nuevas (solo los grupos que tienen).
 */
fun countNewRequests(
    previous: Map<String, Set<String>>,
    current: Map<String, List<String>>
): Map<String, Int> = current
    .mapValues { (groupId, pending) -> pending.count { it !in previous[groupId].orEmpty() } }
    .filterValues { it > 0 }
