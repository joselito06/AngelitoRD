package com.jbncode.angelitord.utils

/*
 * Avatares con iniciales [C-13, UI-04]
 *
 * El color sale del uid, así que es el mismo en todos los teléfonos y en todas las
 * pantallas, y no se guarda nada en Firestore. String.hashCode() está definido por
 * Java y no cambia entre ejecuciones.
 */

/** Iniciales para el avatar: "Ana María" -> "AM", "Pedro" -> "PE", "" (usuario eliminado) -> "?". */
fun initialsOf(name: String): String {
    val words = name.trim().split(Regex("\\s+")).filter { word -> word.any { it.isLetterOrDigit() } }
    val letters = when {
        words.isEmpty() -> return "?"
        words.size >= 2 -> listOf(words[0], words[1]).map { word -> word.first { it.isLetterOrDigit() } }
        else -> words[0].filter { it.isLetterOrDigit() }.take(2).toList()
    }
    return letters.joinToString("").uppercase()
}

/** Posición del color del avatar en una paleta de [paletteSize] colores. */
fun avatarColorIndex(uid: String, paletteSize: Int): Int = Math.floorMod(uid.hashCode(), paletteSize)
