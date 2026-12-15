package com.jbncode.angelitord.utils

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private val Context.homeSectionsDataStore: DataStore<Preferences> by preferencesDataStore(name = "home_sections")

/** Secciones de Mis grupos abiertas o cerradas. Por defecto: Activos abierta, Archivados cerrada. */
data class HomeSections(val activeExpanded: Boolean = true, val archivedExpanded: Boolean = false)

/**
 * Recuerda en el teléfono (DataStore "home_sections") si cada sección de Mis grupos está
 * abierta o cerrada [R-48]. Solo visual: cerrar Activos no quita la escucha de los grupos.
 */
object HomeSectionsStore {
    private val ACTIVE = booleanPreferencesKey("active_expanded")
    private val ARCHIVED = booleanPreferencesKey("archived_expanded")

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var store: DataStore<Preferences>? = null

    private val _state = MutableStateFlow(HomeSections())
    val state: StateFlow<HomeSections> = _state.asStateFlow()

    /** Idempotente: se llama al mostrar Mis grupos. */
    @Synchronized
    fun init(context: Context) {
        if (store != null) return
        val dataStore = context.applicationContext.homeSectionsDataStore
        store = dataStore
        scope.launch {
            dataStore.data.collect { prefs ->
                _state.value = HomeSections(
                    activeExpanded = prefs[ACTIVE] ?: true,
                    archivedExpanded = prefs[ARCHIVED] ?: false
                )
            }
        }
    }

    fun setActiveExpanded(expanded: Boolean) = save { it[ACTIVE] = expanded }

    fun setArchivedExpanded(expanded: Boolean) = save { it[ARCHIVED] = expanded }

    private fun save(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        val dataStore = store ?: return
        scope.launch { dataStore.edit { block(it) } }
    }
}
