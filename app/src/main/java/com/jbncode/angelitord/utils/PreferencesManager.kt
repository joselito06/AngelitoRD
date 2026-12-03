package com.jbncode.angelitord.utils

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PreferencesManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("angelito_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_NOTIFICATIONS_ENABLED = "notifications_enabled"
        private const val KEY_VIBRATION_ENABLED = "vibration_enabled"
        private const val KEY_SOUND_ENABLED = "sound_enabled"
        private const val KEY_DARK_THEME_ENABLED = "dark_theme_enabled"
        private const val KEY_ANALYTICS_ENABLED = "analytics_enabled"
        private const val KEY_NOTIFICATION_PERMISSION_ASKED = "notification_permission_asked"
        private const val KEY_SEEN_DRAWS = "seen_draws"
        private const val KEY_GROUP_SNAPSHOT_PREFIX = "group_snapshot_"
        private const val KEY_LAST_ACTIVE_DAY_PREFIX = "last_active_day_"
        private const val KEY_INVITE_PREVIEW_PREFIX = "invite_preview_"
    }

    /**
     * Huella de la última vista previa escrita en invite_codes/{código}, para que la app
     * del admin solo escriba cuando algo cambió (0 lecturas). [E-06]
     */
    fun getInvitePreviewHash(code: String): String? =
        prefs.getString(KEY_INVITE_PREVIEW_PREFIX + code, null)

    fun setInvitePreviewHash(code: String, hash: String) {
        prefs.edit().putString(KEY_INVITE_PREVIEW_PREFIX + code, hash).apply()
    }

    /**
     * Día (yyyy-MM-dd, hora del teléfono) en que se guardó lastActiveAt por última vez.
     * Solo sirve para escribir como máximo una vez al día; la fecha real la pone el servidor. [C-10]
     */
    fun getLastActiveDay(userId: String): String? =
        prefs.getString(KEY_LAST_ACTIVE_DAY_PREFIX + userId, null)

    fun setLastActiveDay(userId: String, day: String) {
        prefs.edit().putString(KEY_LAST_ACTIVE_DAY_PREFIX + userId, day).apply()
    }

    // ---- Avisos de sorteo (sin push entre usuarios) [N-01, N-06] ----

    /** Sorteos cuyo angelito ya vio el usuario en este teléfono (claves de drawKey()). */
    val seenDraws: Set<String>
        get() = prefs.getStringSet(KEY_SEEN_DRAWS, emptySet())?.toSet() ?: emptySet()

    fun markDrawSeen(drawKey: String) {
        prefs.edit().putStringSet(KEY_SEEN_DRAWS, seenDraws + drawKey).apply()
    }

    /**
     * Último estado conocido de los sorteos de cada grupo del usuario (groupId -> drawKey).
     * Lo usan la app al cargar grupos y la revisión periódica para saber qué cambió.
     */
    fun getGroupSnapshot(userId: String): Map<String, String> {
        val json = prefs.getString(KEY_GROUP_SNAPSHOT_PREFIX + userId, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(json)
            obj.keys().asSequence().associateWith { obj.getString(it) }
        } catch (e: Exception) {
            emptyMap()
        }
    }

    fun saveGroupSnapshot(userId: String, snapshot: Map<String, String>) {
        prefs.edit()
            .putString(KEY_GROUP_SNAPSHOT_PREFIX + userId, JSONObject(snapshot).toString())
            .apply()
    }

    // Notificaciones
    var notificationsEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOTIFICATIONS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_NOTIFICATIONS_ENABLED, value).apply()

    // Vibración
    var vibrationEnabled: Boolean
        get() = prefs.getBoolean(KEY_VIBRATION_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_VIBRATION_ENABLED, value).apply()

    // Sonido
    var soundEnabled: Boolean
        get() = prefs.getBoolean(KEY_SOUND_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_SOUND_ENABLED, value).apply()

    // Tema oscuro
    var darkThemeEnabled: Boolean
        get() = prefs.getBoolean(KEY_DARK_THEME_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_DARK_THEME_ENABLED, value).apply()

    // Analytics
    var analyticsEnabled: Boolean
        get() = prefs.getBoolean(KEY_ANALYTICS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_ANALYTICS_ENABLED, value).apply()

    // Ya se mostró la explicación para pedir el permiso de notificaciones [N-03]
    var notificationPermissionAsked: Boolean
        get() = prefs.getBoolean(KEY_NOTIFICATION_PERMISSION_ASKED, false)
        set(value) = prefs.edit().putBoolean(KEY_NOTIFICATION_PERMISSION_ASKED, value).apply()

    /**
     * Cargar todas las configuraciones
     */
    fun getAllSettings(): Map<String, Boolean> {
        return mapOf(
            KEY_NOTIFICATIONS_ENABLED to notificationsEnabled,
            KEY_VIBRATION_ENABLED to vibrationEnabled,
            KEY_SOUND_ENABLED to soundEnabled,
            KEY_DARK_THEME_ENABLED to darkThemeEnabled,
            KEY_ANALYTICS_ENABLED to analyticsEnabled
        )
    }

    /**
     * Limpiar todas las preferencias
     */
    fun clearAll() {
        prefs.edit().clear().apply()
    }
}