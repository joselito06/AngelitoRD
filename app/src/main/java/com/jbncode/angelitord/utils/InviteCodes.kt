package com.jbncode.angelitord.utils

import kotlin.random.Random

/**
 * Códigos de invitación de 6 caracteres. [E-02, E-05]
 *
 * Sin caracteres que se confunden: 0/O, 1/I/L. Se guardan sin guion (K7PQX4)
 * y se muestran como K7P-QX4.
 */
object InviteCodes {
    const val LENGTH = 6
    const val ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"

    fun generate(random: Random = Random.Default): String =
        (1..LENGTH).map { ALPHABET[random.nextInt(ALPHABET.length)] }.joinToString("")

    /**
     * Lo que escribe o pega el usuario: mayúsculas, sin guiones ni espacios ni
     * caracteres que no existen en los códigos; como máximo 6.
     */
    fun normalize(input: String): String =
        input.uppercase().filter { it in ALPHABET }.take(LENGTH)

    fun isValid(code: String): Boolean =
        code.length == LENGTH && code.all { it in ALPHABET }

    /** K7PQX4 -> K7P-QX4 */
    fun format(code: String): String =
        if (code.length == LENGTH) "${code.substring(0, 3)}-${code.substring(3)}" else code

    /** Código de un enlace de invitación (https://…/j/K7PQX4), o null. [E-03] */
    fun fromLink(link: String): String? =
        Regex("/j/([A-Za-z0-9-]+)").find(link)
            ?.groupValues?.get(1)
            ?.replace("-", "")
            ?.uppercase()
            ?.takeIf { isValid(it) }

    /**
     * Busca un código en un texto copiado. Devuelve null si no hay ninguno.
     * - Enlace de invitación, solo o dentro del mensaje.
     * - Mensaje de invitación completo: busca el formato con guion (K7P-QX4), para no
     *   confundir palabras de 6 letras ("CUANDO") con un código.
     * - Texto que es solo el código: acepta con o sin guion o espacios.
     */
    fun findIn(text: String): String? {
        fromLink(text)?.let { return it }

        Regex("(?<![A-Za-z0-9])[A-Za-z0-9]{3}-[A-Za-z0-9]{3}(?![A-Za-z0-9])")
            .findAll(text)
            .map { it.value.uppercase().replace("-", "") }
            .firstOrNull { isValid(it) }
            ?.let { return it }

        val onlyCode = text.trim().uppercase().filter { it != '-' && !it.isWhitespace() }
        return onlyCode.takeIf { isValid(it) }
    }
}
