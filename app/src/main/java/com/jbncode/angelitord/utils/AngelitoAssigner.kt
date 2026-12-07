package com.jbncode.angelitord.utils

import kotlin.random.Random

/** Resultado del sorteo. [S-02, S-09] */
sealed class DrawResult {
    /** giverId -> receiverId */
    data class Success(val assignments: Map<String, String>) : DrawResult()

    /**
     * Con estas exclusiones no hay forma de que todos den y reciban.
     * @param stuck alguien que tiene exclusión con todos los demás (el caso más común), o
     *   null si el problema es la combinación de varias exclusiones.
     */
    data class Impossible(val stuck: String?) : DrawResult()
}

/**
 * Sorteo: cada participante le regala a otro, nadie se toca a sí mismo, todos dan y reciben
 * una vez, y nadie le regala a alguien con quien tiene una exclusión (en los dos sentidos). [S-02, S-09]
 */
object AngelitoAssigner {

    /** Intentos al azar antes de buscar con método; con pocas exclusiones casi siempre basta uno. */
    private const val RANDOM_ATTEMPTS = 200

    /**
     * @param participants mínimo 3 (sin quien solo organiza [S-10]).
     * @param exclusions parejas que no pueden tocarse entre sí.
     */
    fun assign(
        participants: List<String>,
        exclusions: Set<Pair<String, String>> = emptySet(),
        random: Random = Random.Default
    ): DrawResult {
        require(participants.size >= MIN_GROUP_MEMBERS) {
            "Se necesitan al menos $MIN_GROUP_MEMBERS participantes"
        }
        require(participants.toSet().size == participants.size) { "Participantes repetidos" }

        val forbidden = exclusions.flatMap { (a, b) -> listOf(a to b, b to a) }.toSet()
        fun allowed(giver: String, receiver: String) = giver != receiver && (giver to receiver) !in forbidden

        // Alguien que no puede regalarle a nadie: no hay sorteo posible, y se puede decir quién
        participants.firstOrNull { giver -> participants.none { allowed(giver, it) } }
            ?.let { return DrawResult.Impossible(stuck = it) }

        // 1) Al azar (todas las combinaciones válidas son igual de probables)
        repeat(RANDOM_ATTEMPTS) {
            val receivers = participants.shuffled(random)
            if (participants.indices.all { i -> allowed(participants[i], receivers[i]) }) {
                return DrawResult.Success(participants.zip(receivers).toMap())
            }
        }

        // 2) Con muchas exclusiones: buscar con caminos de aumento (Kuhn), en orden al azar.
        //    Encuentra una solución si existe; si no existe, el sorteo es imposible.
        return matching(participants.shuffled(random), ::allowed, random)
            ?.let { DrawResult.Success(it) }
            ?: DrawResult.Impossible(stuck = null)
    }

    /** ¿Se puede sortear con estas exclusiones? Para avisar al admin antes de tocar "Sortear". */
    fun isPossible(participants: List<String>, exclusions: Set<Pair<String, String>>): Boolean =
        participants.size >= MIN_GROUP_MEMBERS &&
            assign(participants, exclusions, Random(0)) is DrawResult.Success

    private fun matching(
        givers: List<String>,
        allowed: (String, String) -> Boolean,
        random: Random
    ): Map<String, String>? {
        val receiverOf = mutableMapOf<String, String>() // receptor -> quien le regala
        val options = givers.associateWith { giver -> givers.filter { allowed(giver, it) }.shuffled(random) }

        fun tryAssign(giver: String, visited: MutableSet<String>): Boolean {
            for (receiver in options.getValue(giver)) {
                if (!visited.add(receiver)) continue
                val current = receiverOf[receiver]
                if (current == null || tryAssign(current, visited)) {
                    receiverOf[receiver] = giver
                    return true
                }
            }
            return false
        }

        for (giver in givers) {
            if (!tryAssign(giver, mutableSetOf())) return null
        }
        return receiverOf.entries.associate { (receiver, giver) -> giver to receiver }
    }

    /**
     * Revisión final antes de guardar: todos dan y reciben una vez, nadie se toca a sí
     * mismo y no se rompe ninguna exclusión.
     */
    fun validateAssignments(
        assignments: Map<String, String>,
        participants: Collection<String> = assignments.keys,
        exclusions: Set<Pair<String, String>> = emptySet()
    ): Boolean {
        if (assignments.keys != participants.toSet()) return false
        if (assignments.values.toSet() != participants.toSet()) return false
        if (assignments.any { (giver, receiver) -> giver == receiver }) return false
        return assignments.none { (giver, receiver) ->
            (giver to receiver) in exclusions || (receiver to giver) in exclusions
        }
    }
}
