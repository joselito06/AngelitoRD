package com.jbncode.angelitord.utils

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.jbncode.angelitord.ui.theme.ColorTheme
import com.jbncode.angelitord.ui.theme.ThemeMode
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
// Recordatorios del evento 7 días y 1 día antes [N-08]
private const val KEY_EVENT_REMINDERS_ENABLED = "event_reminders_enabled"
        private const val KEY_NOTIFICATION_PERMISSION_ASKED = "notification_permission_asked"
        private const val KEY_SEEN_DRAWS = "seen_draws"
        private const val KEY_GROUP_SNAPSHOT_PREFIX = "group_snapshot_"
        private const val KEY_LAST_ACTIVE_DAY_PREFIX = "last_active_day_"
        private const val KEY_INVITE_PREVIEW_PREFIX = "invite_preview_"
        private const val KEY_MY_REQUESTS_PREFIX = "my_join_requests_"
        private const val KEY_SEEN_REJECTIONS_PREFIX = "seen_rejections_"
        private const val KEY_KNOWN_REQUESTS_PREFIX = "known_requests_"
        private const val KEY_ADMIN_GROUPS_PREFIX = "admin_groups_"
        private const val KEY_ADMIN_NOTICES_PREFIX = "admin_notices_"
        private const val KEY_SEEN_GROUPS_PREFIX = "seen_groups_"
        private const val KEY_CHANGED_NOTICES_PREFIX = "changed_notices_"
        private const val KEY_DELETED_NOTICES_PREFIX = "deleted_notices_"
        private const val KEY_PRIVATE_DATA_MOVED_PREFIX = "private_data_moved_"
    private const val KEY_EVENT_REMINDERS = "event_reminders"
    private const val KEY_ONBOARDING_SEEN = "onboarding_seen"
    private const val KEY_TIP_INVITE_SEEN = "tip_invite_seen"
    private const val KEY_TIP_DRAW_SEEN = "tip_draw_seen"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_CYCLE_NOTICES_PREFIX = "cycle_notices_"
    private const val KEY_SHORT_HANDED_PREFIX = "short_handed_"
    private const val KEY_ADMIN_COUNTS_PREFIX = "admin_counts_"
    private const val KEY_COLOR_THEME = "color_theme"
    private const val KEY_SETTINGS_SYNCED_UID = "settings_synced_uid"
    }

    /** Ya se quitaron el correo y el token del perfil público (una sola vez). [SD-05] */
    fun isPrivateDataMoved(userId: String): Boolean =
        prefs.getBoolean(KEY_PRIVATE_DATA_MOVED_PREFIX + userId, false)

    fun setPrivateDataMoved(userId: String) {
        prefs.edit().putBoolean(KEY_PRIVATE_DATA_MOVED_PREFIX + userId, true).apply()
    }

    // ---- Avisos de grupos: cambios, eliminados y administración [G-05, G-07, N-07] ----

    fun getSeenGroups(userId: String): Map<String, SeenGroup> =
        readStringMap(KEY_SEEN_GROUPS_PREFIX + userId)
            .mapNotNull { (id, text) -> SeenGroup.decode(text)?.let { id to it } }
            .toMap()

    fun saveSeenGroups(userId: String, groups: Map<String, SeenGroup>) =
        writeStringMap(KEY_SEEN_GROUPS_PREFIX + userId, groups.mapValues { it.value.encode() })

    fun getGroupNotices(userId: String) = GroupNotices(
        newAdmin = getAdminNotices(userId),
        shortHanded = getShortHanded(userId),
        changed = readStringMap(KEY_CHANGED_NOTICES_PREFIX + userId).mapValues { (_, details) ->
            details.split(",").map { GroupDetail.valueOf(it) }.toSet()
        },
        deleted = readStringMap(KEY_DELETED_NOTICES_PREFIX + userId)
    )

    fun addGroupNotices(
        userId: String,
        changed: Map<String, Set<GroupDetail>>,
        deleted: Map<String, String>
    ) {
        if (changed.isEmpty() && deleted.isEmpty()) return
        val notices = getGroupNotices(userId)
        val allChanged = notices.changed +
                changed.mapValues { (id, details) -> notices.changed[id].orEmpty() + details }
        saveGroupNotices(userId, allChanged - deleted.keys, notices.deleted + deleted)
    }

    /** El usuario tocó "Entendido" en un grupo. */
    fun dismissGroupNotices(userId: String, groupId: String) {
        val notices = getGroupNotices(userId)
        saveGroupNotices(userId, notices.changed - groupId, notices.deleted - groupId)
        prefs.edit()
            .putStringSet(KEY_ADMIN_NOTICES_PREFIX + userId, notices.newAdmin - groupId)
            .putStringSet(KEY_SHORT_HANDED_PREFIX + userId, notices.shortHanded - groupId)
            .apply()
    }

    private fun saveGroupNotices(
        userId: String,
        changed: Map<String, Set<GroupDetail>>,
        deleted: Map<String, String>
    ) {
        writeStringMap(
            KEY_CHANGED_NOTICES_PREFIX + userId,
            changed.mapValues { (_, details) -> details.joinToString(",") { it.name } }
        )
        writeStringMap(KEY_DELETED_NOTICES_PREFIX + userId, deleted)
    }

    // ---- Cuenta eliminada después del sorteo [R-21] ----

    /** groupId -> "Changed" (mi angelito cambió) o "Stuck" (no se pudo reparar solo). */
    fun getCycleNotices(userId: String): Map<String, RepairResult> =
        readStringMap(KEY_CYCLE_NOTICES_PREFIX + userId)
            .mapNotNull { (id, value) -> RepairResult.entries.firstOrNull { it.name == value }?.let { id to it } }
            .toMap()

    fun setCycleNotice(userId: String, groupId: String, result: RepairResult?) {
        val notices = getCycleNotices(userId).mapValues { it.value.name }
        writeStringMap(
            KEY_CYCLE_NOTICES_PREFIX + userId,
            if (result == null || result == RepairResult.Unchanged) notices - groupId else notices + (groupId to result.name)
        )
    }

    // ---- Antes del sorteo ya no alcanzan para sortear [R-23] ----

    /** Grupos donde mostrarle al admin "ya no alcanzan para sortear". */
    fun getShortHanded(userId: String): Set<String> =
        prefs.getStringSet(KEY_SHORT_HANDED_PREFIX + userId, emptySet())?.toSet().orEmpty()

    fun setShortHanded(userId: String, groupIds: Set<String>) {
        prefs.edit().putStringSet(KEY_SHORT_HANDED_PREFIX + userId, groupIds).apply()
    }

    /** groupId -> (participantes, bloqueados) la última vez que el admin vio sus grupos. */
    fun getAdminCounts(userId: String): Map<String, Pair<Int, Int>> =
        readStringMap(KEY_ADMIN_COUNTS_PREFIX + userId).mapNotNull { (id, text) ->
            text.split(",").takeIf { it.size == 2 }
                ?.let { (p, b) -> p.toIntOrNull()?.let { pi -> b.toIntOrNull()?.let { bi -> id to (pi to bi) } } }
        }.toMap()

    fun saveAdminCounts(userId: String, counts: Map<String, Pair<Int, Int>>) =
        writeStringMap(KEY_ADMIN_COUNTS_PREFIX + userId, counts.mapValues { "${it.value.first},${it.value.second}" })

    // ---- Recibir la administración [N-07] ----

    /** Grupos donde hay que mostrar "Ahora administras este grupo". */
    private fun getAdminNotices(userId: String): Set<String> =
        prefs.getStringSet(KEY_ADMIN_NOTICES_PREFIX + userId, emptySet())?.toSet().orEmpty()

    /**
     * Guarda qué grupos administra el usuario y devuelve los que acaba de recibir.
     *
     * @param knownGroups grupos en los que ya estaba la vez anterior.
     * @param current groupId -> si lo administra.
     * @param replaceAll true si current es la lista completa de sus grupos.
     */
    fun recordAdminGroups(
        userId: String,
        knownGroups: Set<String>,
        current: Map<String, Boolean>,
        replaceAll: Boolean
    ): Set<String> {
        val previous = prefs.getStringSet(KEY_ADMIN_GROUPS_PREFIX + userId, null)?.toSet()
        // La primera vez hace falta la lista completa; si no, los demás parecerían nuevos
        if (previous == null && !replaceAll) return emptySet()

        val admin = current.filterValues { it }.keys
        val received = findNewAdminGroups(previous, knownGroups, admin)
        val others = if (replaceAll) emptySet() else previous.orEmpty() - current.keys
        val lost = current.keys - admin
        prefs.edit()
            .putStringSet(KEY_ADMIN_GROUPS_PREFIX + userId, others + admin)
            .putStringSet(KEY_ADMIN_NOTICES_PREFIX + userId, getAdminNotices(userId) - lost + received)
            .apply()
        return received
    }

    // ---- Solicitudes de entrada [E-08, N-04, N-05] ----

    /** Solicitudes que mandé desde este teléfono: groupId -> nombre del grupo. */
    fun getMyJoinRequests(userId: String): Map<String, String> =
        readStringMap(KEY_MY_REQUESTS_PREFIX + userId)

    fun addMyJoinRequest(userId: String, groupId: String, groupName: String) {
        writeStringMap(KEY_MY_REQUESTS_PREFIX + userId, getMyJoinRequests(userId) + (groupId to groupName))
        // Solicitud nueva: si la rechazan otra vez, hay que volver a avisar
        saveSeenRejections(userId, getSeenRejections(userId) - groupId)
    }

    fun removeMyJoinRequests(userId: String, groupIds: Set<String>) {
        writeStringMap(KEY_MY_REQUESTS_PREFIX + userId, getMyJoinRequests(userId) - groupIds)
        saveSeenRejections(userId, getSeenRejections(userId) - groupIds)
    }

    /** Grupos cuyo rechazo ya vio el usuario (en la app o en una notificación). */
    fun getSeenRejections(userId: String): Set<String> =
        prefs.getStringSet(KEY_SEEN_REJECTIONS_PREFIX + userId, emptySet())?.toSet().orEmpty()

    fun markRejectionSeen(userId: String, groupId: String) {
        saveSeenRejections(userId, getSeenRejections(userId) + groupId)
    }

    private fun saveSeenRejections(userId: String, groupIds: Set<String>) {
        prefs.edit().putStringSet(KEY_SEEN_REJECTIONS_PREFIX + userId, groupIds).apply()
    }

    /** Solicitudes que el admin ya vio o de las que ya se le avisó: groupId -> uid. */
    fun getKnownRequests(userId: String): Map<String, Set<String>> =
        readStringMap(KEY_KNOWN_REQUESTS_PREFIX + userId)
            .mapValues { (_, ids) -> ids.split(",").filter { it.isNotEmpty() }.toSet() }

    fun saveKnownRequests(userId: String, requests: Map<String, List<String>>) {
        writeStringMap(
            KEY_KNOWN_REQUESTS_PREFIX + userId,
            requests.mapValues { (_, ids) -> ids.joinToString(",") }
        )
    }

    private fun readStringMap(key: String): Map<String, String> {
        val json = prefs.getString(key, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(json)
            obj.keys().asSequence().associateWith { obj.getString(it) }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun writeStringMap(key: String, map: Map<String, String>) {
        prefs.edit().putString(key, JSONObject(map).toString()).apply()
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
    fun getGroupSnapshot(userId: String): Map<String, String> =
        readStringMap(KEY_GROUP_SNAPSHOT_PREFIX + userId)

    fun saveGroupSnapshot(userId: String, snapshot: Map<String, String>) =
        writeStringMap(KEY_GROUP_SNAPSHOT_PREFIX + userId, snapshot)

    /**
     * Recordatorios del evento programados en este teléfono: clave ("grupo:días") -> firma.
     * Uno solo para el teléfono (no por usuario), igual que WorkManager. [N-08]
     */
    var scheduledReminders: Map<String, String>
        get() = readStringMap(KEY_EVENT_REMINDERS)
        set(value) = writeStringMap(KEY_EVENT_REMINDERS, value)

    // ---- Tutoriales: lo que ya se mostró en este teléfono [T-01, T-02] ----

    /** Ya vio (o saltó) la introducción de la primera vez. */
    var onboardingSeen: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_SEEN, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDING_SEEN, value).apply()

    /** Ya vio el consejo de "Invitar amigos" en su grupo. */
    var tipInviteSeen: Boolean
        get() = prefs.getBoolean(KEY_TIP_INVITE_SEEN, false)
        set(value) = prefs.edit().putBoolean(KEY_TIP_INVITE_SEEN, value).apply()

    /** Ya vio el consejo de "Realizar sorteo". */
    var tipDrawSeen: Boolean
        get() = prefs.getBoolean(KEY_TIP_DRAW_SEEN, false)
        set(value) = prefs.edit().putBoolean(KEY_TIP_DRAW_SEEN, value).apply()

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

    // ---- Apariencia: solo en este teléfono, nunca en Firestore [R-07, R-08, R-09] ----
    // Única fuente de verdad: el tema de la app escucha estos Flow, así el cambio se ve al
    // instante sin importar qué pantalla lo hizo.

    private val _themeMode = MutableStateFlow(readThemeMode())
    val themeModeFlow: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    var themeMode: ThemeMode
        get() = _themeMode.value
        set(value) {
            prefs.edit().putString(KEY_THEME_MODE, value.name).apply()
            _themeMode.value = value
        }

    private val _colorTheme = MutableStateFlow(readColorTheme())
    val colorThemeFlow: StateFlow<ColorTheme> = _colorTheme.asStateFlow()

    var colorTheme: ColorTheme
        get() = _colorTheme.value
        set(value) {
            prefs.edit().putString(KEY_COLOR_THEME, value.name).apply()
            _colorTheme.value = value
        }

    /** Quien usaba el interruptor viejo de modo oscuro conserva su elección; si no, Sistema. */
    private fun readThemeMode(): ThemeMode {
        prefs.getString(KEY_THEME_MODE, null)
            ?.let { saved -> ThemeMode.entries.firstOrNull { it.name == saved } }
            ?.let { return it }
        if (!prefs.contains(KEY_DARK_THEME_ENABLED)) return ThemeMode.SYSTEM
        return if (prefs.getBoolean(KEY_DARK_THEME_ENABLED, false)) ThemeMode.DARK else ThemeMode.LIGHT
    }

    private fun readColorTheme(): ColorTheme {
        val saved = prefs.getString(KEY_COLOR_THEME, null)
        val theme = ColorTheme.entries.firstOrNull { it.name == saved } ?: ColorTheme.CLASSIC
        // Copia de seguridad restaurada en un teléfono sin color dinámico
        return if (theme == ColorTheme.DEVICE && !ColorTheme.deviceColorsAvailable) ColorTheme.CLASSIC else theme
    }

    // Analytics
    var analyticsEnabled: Boolean
        get() = prefs.getBoolean(KEY_ANALYTICS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_ANALYTICS_ENABLED, value).apply()

    // Recordatorios del evento (solo en este teléfono) [N-08]
    var eventRemindersEnabled: Boolean
        get() = prefs.getBoolean(KEY_EVENT_REMINDERS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_EVENT_REMINDERS_ENABLED, value).apply()

    /**
     * Uid cuyo user_settings ya se leyó de Firestore en esta sesión. Configuración solo lo lee
     * la primera vez después de iniciar sesión; después usa lo local. Se borra al cerrar sesión.
     */
    var settingsSyncedUid: String?
        get() = prefs.getString(KEY_SETTINGS_SYNCED_UID, null)
        set(value) = prefs.edit().apply {
            if (value == null) remove(KEY_SETTINGS_SYNCED_UID) else putString(KEY_SETTINGS_SYNCED_UID, value)
        }.apply()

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
            KEY_ANALYTICS_ENABLED to analyticsEnabled
        )
    }

    /**
     * Limpiar todas las preferencias
     */
    fun clearAll() {
        // La apariencia es del teléfono, no de la cuenta: se conserva
        val mode = themeMode
        val theme = colorTheme
        prefs.edit().clear().apply()
        themeMode = mode
        colorTheme = theme
    }
}