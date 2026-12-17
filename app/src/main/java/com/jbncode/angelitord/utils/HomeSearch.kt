package com.jbncode.angelitord.utils

import com.jbncode.angelitord.models.AngelitoGroup
import java.text.Normalizer
import java.time.Instant
import java.util.Locale

/** Filtros del buscador de Mis grupos, de una sola selección [R-50]. */
enum class HomeSearchFilter { ALL, ORGANIZER, UNDRAWN, THIS_WEEK }

/** "Esta semana": el evento es de hoy a 7 días más, en la zona del grupo [R-50]. */
const val THIS_WEEK_DAYS = 7L

/**
 * El grupo pasa el filtro [filter] [R-50]. Todo con lo que ya está en memoria: 0 lecturas.
 * - ORGANIZER: soy el admin;
 * - UNDRAWN: todavía no se sorteó;
 * - THIS_WEEK: el evento es hoy o en los próximos 7 días, contando en la zona del grupo.
 */
fun AngelitoGroup.matchesHomeFilter(
    filter: HomeSearchFilter,
    userId: String?,
    now: Long = System.currentTimeMillis()
): Boolean = when (filter) {
    HomeSearchFilter.ALL -> true
    HomeSearchFilter.ORGANIZER -> userId != null && adminId == userId
    HomeSearchFilter.UNDRAWN -> !isDrawn()
    HomeSearchFilter.THIS_WEEK -> {
        val today = Instant.ofEpochMilli(now).atZone(zone()).toLocalDate()
        val days = daysUntilEvent(today)
        days != null && days in 0..THIS_WEEK_DAYS
    }
}

/** Resultado del buscador: el grupo, si ya está en Archivados, y el miembro que coincide (si el nombre del grupo no). */
data class HomeSearchResult(
    val group: AngelitoGroup,
    val archived: Boolean,
    val matchedMember: String? = null
)

/**
 * Grupos que coinciden con [query] y [filter] [R-50]: primero los activos y luego los
 * archivados, sin repetir. Sin texto y con ALL, todos.
 */
fun homeSearch(
    active: List<AngelitoGroup>,
    archived: List<AngelitoGroup>,
    query: String,
    filter: HomeSearchFilter,
    userId: String?,
    now: Long = System.currentTimeMillis()
): List<HomeSearchResult> {
    val seen = HashSet<String>()
    return (active.map { it to false } + archived.map { it to true })
        .filter { (group, _) -> seen.add(group.groupId) }
        .filter { (group, _) -> group.matchesHomeFilter(filter, userId, now) && group.matchesSearch(query) }
        .map { (group, isArchived) ->
            val member = if (normalizeForSearch(query).isNotEmpty() && searchMatchRanges(group.groupName, query).isEmpty()) {
                group.memberNames.values.firstOrNull { searchMatchRanges(it, query).isNotEmpty() }
            } else null
            HomeSearchResult(group, isArchived, member)
        }
}

/**
 * Partes de [text] que coinciden con [query], sin importar mayúsculas ni tildes (igual que
 * [matchesSearch]), como posiciones del texto original para resaltarlas [R-50].
 */
fun searchMatchRanges(text: String, query: String): List<IntRange> {
    val q = normalizeForSearch(query)
    if (q.isEmpty()) return emptyList()
    // Texto normalizado letra por letra y, para cada letra, su posición en el original
    val normalized = StringBuilder()
    val origin = ArrayList<Int>(text.length)
    text.forEachIndexed { index, c ->
        val n = Normalizer.normalize(c.toString().lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(MARKS, "")
        n.forEach {
            normalized.append(it)
            origin.add(index)
        }
    }
    val ranges = mutableListOf<IntRange>()
    var from = 0
    while (true) {
        val found = normalized.indexOf(q, from)
        if (found < 0) break
        ranges += origin[found]..origin[found + q.length - 1]
        from = found + q.length
    }
    return ranges
}

private val MARKS = Regex("\\p{Mn}+")
