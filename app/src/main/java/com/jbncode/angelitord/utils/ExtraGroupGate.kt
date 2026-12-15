package com.jbncode.angelitord.utils

import com.google.firebase.remoteconfig.FirebaseRemoteConfig

/**
 * Un video por cada grupo extra [R-47]: se pueden organizar [DEFAULT_FREE_ACTIVE_GROUPS] grupos
 * ACTIVOS a la vez gratis (Remote Config `free_active_groups`); para crear otro, un video corto.
 * 1 video = 1 grupo. Es un límite de uso, no un anuncio normal: se pide aunque tenga tiempo sin
 * anuncios. Solo al tocar "Crear grupo": unirse a grupos de otros y "Repetir el próximo año" no
 * lo piden, y los archivados no cuentan.
 *
 * Reglas puras (sin Android) para probarlas: ExtraGroupGateTest.
 */
object ExtraGroupGate {
    const val KEY_FREE_ACTIVE_GROUPS = "free_active_groups"
    const val DEFAULT_FREE_ACTIVE_GROUPS = 3

    /** Tipo para gate_shown y gate_unlocked en Analytics. */
    const val ANALYTICS_TYPE = "grupo_extra"

    /** El valor de Remote Config; negativo o demasiado grande = el de por defecto. */
    fun parseFree(value: Long): Int =
        if (value in 0..1000) value.toInt() else DEFAULT_FREE_ACTIVE_GROUPS

    fun freeActiveGroups(): Int = runCatching {
        parseFree(FirebaseRemoteConfig.getInstance().getLong(KEY_FREE_ACTIVE_GROUPS))
    }.getOrDefault(DEFAULT_FREE_ACTIVE_GROUPS)

    /**
     * Qué pasa al tocar "Crear grupo".
     * @param activeOrganized grupos activos donde soy admin (de la lista en vivo: 0 lecturas).
     * @param credits videos ganados que todavía no se usaron (DataStore).
     */
    fun decide(activeOrganized: Int, free: Int, credits: Int): Decision = when {
        activeOrganized < free -> Decision.FREE
        credits > 0 -> Decision.USE_CREDIT
        else -> Decision.ASK_VIDEO
    }

    enum class Decision {
        /** Todavía le quedan grupos gratis: abre el formulario. */
        FREE,

        /** Ya vio un video y no creó el grupo: abre el formulario sin otro video. */
        USE_CREDIT,

        /** Hoja "Mira un video corto para crear uno más". */
        ASK_VIDEO
    }
}
