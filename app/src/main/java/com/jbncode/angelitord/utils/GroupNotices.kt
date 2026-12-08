package com.jbncode.angelitord.utils

import androidx.annotation.StringRes
import com.jbncode.angelitord.R
import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.GroupStatus
import com.jbncode.angelitord.repository.AngelitoRepository
import javax.inject.Inject

private val OPEN = setOf(GroupStatus.PENDING, GroupStatus.READY)

/** Avisos por mostrar en la app, hasta que el usuario toca "Entendido". */
data class GroupNotices(
    /** Grupos que otra persona me pasó para administrar. [N-07] */
    val newAdmin: Set<String> = emptySet(),
    /** groupId -> qué cambió después del sorteo. [G-05] */
    val changed: Map<String, Set<GroupDetail>> = emptyMap(),
    /** groupId -> nombre de los grupos que el admin eliminó. [G-07] */
    val deleted: Map<String, String> = emptyMap(),
    /** Grupos del admin que ya no alcanzan para sortear: alguien salió o eliminó su cuenta. [R-23] */
    val shortHanded: Set<String> = emptySet()
)

enum class GroupDetail(@StringRes val label: Int) {
    DATE(R.string.detail_date),
    PLACE(R.string.detail_place),
    BUDGET(R.string.detail_budget)
}

/** Lo que el usuario ya vio de un grupo, guardado en el teléfono para comparar. */
data class SeenGroup(val name: String, val date: String, val place: String, val budget: String) {

    fun encode(): String = listOf(name, date, place, budget).joinToString(SEPARATOR)

    fun changesTo(now: SeenGroup): Set<GroupDetail> = buildSet {
        if (date != now.date) add(GroupDetail.DATE)
        if (place != now.place) add(GroupDetail.PLACE)
        if (budget != now.budget) add(GroupDetail.BUDGET)
    }

    companion object {
        private const val SEPARATOR = "\u001F"

        fun decode(text: String): SeenGroup? =
            text.split(SEPARATOR).takeIf { it.size == 4 }?.let { SeenGroup(it[0], it[1], it[2], it[3]) }

        fun from(group: AngelitoGroup) = SeenGroup(
            name = group.groupName,
            date = group.eventDate?.toString().orEmpty(),
            place = listOf(
                group.locationName, group.locationLatitude, group.locationLongitude,
                group.locationAddress, group.locationPlaceName
            ).joinToString("|"),
            budget = group.budget?.toString().orEmpty()
        )
    }
}

/**
 * Detecta cambios después del sorteo [G-05] y grupos eliminados [G-07] comparando con lo que
 * el usuario ya vio. La usan la app (al llegar los grupos) y la revisión periódica.
 * Sin lecturas extra, salvo 1 cuando un grupo desaparece de la lista.
 */
class GroupNoticeTracker @Inject constructor(
    private val preferences: PreferencesManager,
    private val repository: AngelitoRepository
) {
    /**
     * @param isFullList true si groups son todos los grupos del usuario.
     * @param leaving grupos que el usuario está dejando o eliminando él mismo: no avisar.
     * @return solo los avisos nuevos. También quedan guardados para mostrarlos en la app.
     */
    suspend fun update(
        userId: String,
        groups: List<AngelitoGroup>,
        isFullList: Boolean,
        leaving: Set<String> = emptySet()
    ): GroupNotices {
        val seen = preferences.getSeenGroups(userId)
        val current = groups.associate { it.groupId to SeenGroup.from(it) }

        val changed = groups
            .filter { it.adminId != userId && (it.status == GroupStatus.ASSIGNED || it.status == GroupStatus.REVEALED) }
            .associate { it.groupId to seen[it.groupId]?.changesTo(current.getValue(it.groupId)).orEmpty() }
            .filterValues { it.isNotEmpty() }

        val missing = if (isFullList) seen - current.keys - leaving else emptyMap()
        preferences.saveSeenGroups(userId, if (isFullList) current + missing else seen + current)

        val deleted = mutableMapOf<String, String>()
        missing.forEach { (groupId, group) ->
            // Sin conexión no se sabe: se deja guardado y se revisa la próxima vez
            val isDeleted = repository.isGroupDeleted(groupId).getOrNull() ?: return@forEach
            if (isDeleted) deleted[groupId] = group.name
            preferences.saveSeenGroups(userId, preferences.getSeenGroups(userId) - groupId)
        }

        preferences.addGroupNotices(userId, changed, deleted)
        val shortHanded = updateShortHanded(userId, groups, isFullList)
        return GroupNotices(changed = changed, deleted = deleted, shortHanded = shortHanded)
    }

    /**
     * R-23: antes del sorteo, un grupo del admin bajó de 3 participantes porque alguien salió
     * o eliminó su cuenta (no porque el admin expulsó a alguien: eso suma un bloqueado).
     * Sin lecturas: compara con lo que el admin vio la vez anterior.
     *
     * @return los grupos nuevos con este aviso.
     */
    private fun updateShortHanded(userId: String, groups: List<AngelitoGroup>, isFullList: Boolean): Set<String> {
        val before = preferences.getAdminCounts(userId)
        val mine = groups.filter { it.adminId == userId }
        val now = mine.associate { it.groupId to (it.participants().size to it.blocked.size) }
        val newlyShort = mine.filter { group ->
            val (participants, blocked) = before[group.groupId] ?: return@filter false
            blocked == group.blocked.size && group.becameShortHanded(participants)
        }.map { it.groupId }.toSet()
        // Ya alcanzan otra vez (o se sorteó): el aviso sobra
        val recovered = mine.filter { it.participants().size >= MIN_GROUP_MEMBERS || it.status !in OPEN }
            .map { it.groupId }.toSet()
        preferences.setShortHanded(userId, preferences.getShortHanded(userId) - recovered + newlyShort)
        preferences.saveAdminCounts(userId, if (isFullList) now else before + now)
        return newlyShort
    }
}
