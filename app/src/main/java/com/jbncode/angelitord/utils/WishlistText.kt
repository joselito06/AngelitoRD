package com.jbncode.angelitord.utils

/**
 * Sugerencias de la lista de deseos [R-28]: todo se guarda en el mismo texto libre de
 * wishlists.{uid} (sin campos nuevos en Firestore). Cada sugerencia es una línea "• Perfume" y
 * cada dato útil una línea "Talla de ropa: M".
 */
object WishlistText {
    /** Igual en firestore.rules. */
    const val MAX_LENGTH = 500

    const val BULLET = "• "

    private fun String.normalized() = trim().removePrefix("•").removePrefix("-").trim()

    /** ¿Ya está esta sugerencia en la lista (como línea propia)? */
    fun hasSuggestion(text: String, item: String): Boolean =
        text.lines().any { it.normalized().equals(item, ignoreCase = true) }

    /** Agrega "• item" en una línea nueva, o la quita si ya estaba. */
    fun toggleSuggestion(text: String, item: String): String =
        if (hasSuggestion(text, item)) {
            removeLines(text) { it.normalized().equals(item, ignoreCase = true) }
        } else {
            appendLine(text, BULLET + item)
        }

    /** Valor de un dato útil ("Talla de ropa: M" -> "M"), o null si no está. */
    fun detailValue(text: String, label: String): String? =
        text.lines().firstNotNullOfOrNull { line ->
            val clean = line.normalized()
            if (clean.startsWith("$label:", ignoreCase = true)) {
                clean.substring(label.length + 1).trim().ifEmpty { null }
            } else null
        }

    /** Pone o cambia "label: value"; con value vacío lo quita. */
    fun setDetail(text: String, label: String, value: String): String {
        val isDetail: (String) -> Boolean = { it.normalized().startsWith("$label:", ignoreCase = true) }
        val clean = value.trim()
        if (clean.isEmpty()) return removeLines(text, isDetail)
        val line = "$label: $clean"
        val lines = text.lines()
        val index = lines.indexOfFirst(isDetail)
        return if (index >= 0) {
            lines.toMutableList().also { it[index] = line }.joinToString("\n")
        } else {
            appendLine(text, line)
        }
    }

    private fun appendLine(text: String, line: String): String {
        val base = text.trimEnd()
        return if (base.isEmpty()) line else "$base\n$line"
    }

    private fun removeLines(text: String, predicate: (String) -> Boolean): String =
        text.lines().filterNot(predicate).joinToString("\n").trim()
}
