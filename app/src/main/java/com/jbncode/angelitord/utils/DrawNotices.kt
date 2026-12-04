package com.jbncode.angelitord.utils

import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.GroupStatus

/**
 * Avisos de sorteo sin push entre usuarios (plan Spark). [N-01, N-06]
 *
 * Funciones puras (sin Android ni Firebase) para poder probarlas con pruebas unitarias.
 */

/** Lo mínimo de un grupo para detectar cambios en el sorteo. */
data class GroupDrawState(
    val groupId: String,
    val groupName: String,
    val status: GroupStatus,
    /** Segundos de drawnAt; null si no hay sorteo o el grupo se sorteó antes de guardar drawnAt. */
    val drawnAtSeconds: Long?
)

fun AngelitoGroup.toDrawState() = GroupDrawState(
    groupId = groupId,
    groupName = groupName,
    status = status,
    drawnAtSeconds = drawnAt?.seconds
)

private fun GroupStatus.hasDraw() = this == GroupStatus.ASSIGNED || this == GroupStatus.REVEALED
private fun GroupStatus.isOpen() = this == GroupStatus.PENDING || this == GroupStatus.READY

/**
 * Marca única de un sorteo: "groupId:segundos". Cambia si el sorteo se disuelve y se rehace.
 * null si el grupo no tiene sorteo activo (o es un sorteo viejo sin drawnAt).
 */
fun GroupDrawState.drawKey(): String? =
    if (status.hasDraw()) drawnAtSeconds?.let { "$groupId:$it" } else null

/**
 * Mostrar "¡Ya se hizo el sorteo! Mira tu angelito" si el grupo está sorteado
 * y el usuario todavía no ha visto su angelito de ESTE sorteo.
 */
fun GroupDrawState.hasUnseenDraw(seenDraws: Set<String>): Boolean =
    status == GroupStatus.ASSIGNED && drawKey()?.let { it !in seenDraws } == true

enum class DrawChangeType { DRAWN, DISSOLVED }

data class DrawChange(val group: GroupDrawState, val type: DrawChangeType)

/**
 * Compara los grupos actuales con lo guardado la vez anterior.
 *
 * @param previous groupId -> drawKey guardado ("" = sin sorteo). Un grupo que no está
 *   aquí es nuevo para este teléfono: se guarda sin avisar (evita avisos en la primera revisión).
 * @return los cambios que hay que avisar y lo que hay que guardar ahora (solo los grupos actuales).
 */
fun detectDrawChanges(
    previous: Map<String, String>,
    current: List<GroupDrawState>
): Pair<List<DrawChange>, Map<String, String>> {
    val changes = mutableListOf<DrawChange>()
    val snapshot = mutableMapOf<String, String>()

    for (group in current) {
        val now = group.drawKey().orEmpty()
        snapshot[group.groupId] = now
        val before = previous[group.groupId] ?: continue

        when {
            // Se hizo el sorteo, o se disolvió y se rehízo entre dos revisiones
            now.isNotEmpty() && now != before ->
                changes += DrawChange(group, DrawChangeType.DRAWN)
            // Había sorteo y el grupo volvió a estar abierto
            before.isNotEmpty() && now.isEmpty() && group.status.isOpen() ->
                changes += DrawChange(group, DrawChangeType.DISSOLVED)
        }
    }
    return changes to snapshot
}
