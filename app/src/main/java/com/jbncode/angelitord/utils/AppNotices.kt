package com.jbncode.angelitord.utils

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.firebase.remoteconfig.ConfigUpdate
import com.google.firebase.remoteconfig.ConfigUpdateListener
import com.google.firebase.remoteconfig.ConfigUpdateListenerRegistration
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private val Context.noticesDataStore: DataStore<Preferences> by preferencesDataStore(name = "notices")

/**
 * Avisos de mantenimiento y novedades [R-43]: lee Remote Config (nunca Firestore), calcula qué
 * mostrar ([state]) y lo vuelve a calcular solo cuando llega la hora de un cambio (showFrom,
 * start o end), cuando Remote Config trae valores nuevos o cuando se cierra la tarjeta.
 *
 * Sin conexión usa los últimos valores activados en el teléfono: si nunca hubo aviso, nunca
 * bloquea.
 */
object AppNotices {
    private const val TAG = "AppNotices"
    const val KEY_NOTICE = "app_notice"
    const val KEY_MAINTENANCE_NOW = "maintenance_now"

    /** Al volver a la app con un aviso activo, se pide Remote Config si pasó esto desde la última vez. */
    private const val ACTIVE_REFETCH_SECONDS = 30 * 60L
    /** Avisos cerrados que se recuerdan (los más viejos se olvidan). */
    private const val MAX_DISMISSED = 20

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var store: DataStore<Preferences>? = null
    private val DISMISSED = stringSetPreferencesKey("dismissed_ids")

    private data class Source(val notice: AppNotice?, val maintenanceNow: Boolean)

    private var remote = Source(null, false)
    /** Solo en debug: aviso simulado desde Configuración. */
    private var simulated: Source? = null
    private var dismissed: Set<String> = emptySet()
    private var dismissedLoaded = false
    private var tick: Job? = null
    private var lastFetchAt = 0L

    private val _state = MutableStateFlow(NoticeState())
    val state: StateFlow<NoticeState> = _state.asStateFlow()

    /** `MainActivity.onCreate`, antes de setContent: así la pantalla de mantenimiento sale desde el primer cuadro. */
    @Synchronized
    fun init(context: Context) {
        if (store == null) {
            val dataStore = context.applicationContext.noticesDataStore
            store = dataStore
            scope.launch {
                dataStore.data.collect { prefs ->
                    synchronized(this@AppNotices) {
                        dismissed = prefs[DISMISSED].orEmpty()
                        dismissedLoaded = true
                    }
                    recompute()
                }
            }
            // Los valores activados se cargan del disco en segundo plano la primera vez
            FirebaseRemoteConfig.getInstance().ensureInitialized()
                .addOnSuccessListener { refreshFromActivated() }
        }
        refreshFromActivated()
    }

    /** Volver a leer los valores ya activados (después de fetch/activate o de una actualización en vivo). */
    fun refreshFromActivated() {
        val rc = FirebaseRemoteConfig.getInstance()
        synchronized(this) {
            remote = Source(
                notice = AppNoticeRules.parse(rc.getString(KEY_NOTICE)),
                maintenanceNow = rc.getBoolean(KEY_MAINTENANCE_NOW)
            )
        }
        recompute()
    }

    /** MainActivity ya pidió Remote Config (fetchAndActivate al abrir). */
    fun markFetched() {
        lastFetchAt = SystemClock.elapsedRealtime()
    }

    @Synchronized
    private fun recompute() {
        val source = simulated ?: remote
        val now = System.currentTimeMillis()
        val computed = AppNoticeRules.state(source.notice, source.maintenanceNow, now, dismissed)
        // Hasta leer los cerrados, la tarjeta no se muestra (no aparece y desaparece)
        _state.value = if (dismissedLoaded) computed else computed.copy(card = null)
        tick?.cancel()
        tick = AppNoticeRules.nextChange(source.notice, now)?.let { next ->
            scope.launch {
                delay(next - now + 500)
                recompute()
            }
        }
    }

    /** Cerrar la tarjeta: se recuerda por id en DataStore. */
    fun dismiss(id: String) {
        val dataStore = store ?: return
        scope.launch {
            dataStore.edit { prefs ->
                prefs[DISMISSED] = (prefs[DISMISSED].orEmpty() + id).toList().takeLast(MAX_DISMISSED).toSet()
            }
        }
    }

    // ───────────── Remote Config ─────────────

    /**
     * "Reintentar" en la pantalla de mantenimiento: pide valores nuevos sin esperar el intervalo
     * mínimo. Si Remote Config limita las consultas o no hay internet, se quedan los guardados.
     * @return true si sigue en mantenimiento.
     */
    suspend fun retry(): Boolean {
        // En debug, "Reintentar" también termina la simulación (si no, no habría forma de salir)
        synchronized(this) { simulated = null }
        val rc = FirebaseRemoteConfig.getInstance()
        try {
            rc.fetch(0).await()
            rc.activate().await()
            markFetched()
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo pedir Remote Config", e)
        }
        refreshFromActivated()
        return _state.value.block != null
    }

    /**
     * `MainActivity.onStart`: si hay un aviso activo y pasaron más de 30 min desde la última
     * consulta, se pide otra (fetch(1800)). Sin aviso activo, solo cuenta el intervalo normal
     * (fetchAndActivate al abrir, 6 h en release) [R-34].
     */
    fun onForeground() {
        val source = synchronized(this) { remote }
        if (!AppNoticeRules.isActive(source.notice, source.maintenanceNow, System.currentTimeMillis())) return
        if (lastFetchAt != 0L && SystemClock.elapsedRealtime() - lastFetchAt < ACTIVE_REFETCH_SECONDS * 1000) return
        val rc = FirebaseRemoteConfig.getInstance()
        rc.fetch(ACTIVE_REFETCH_SECONDS)
            .onSuccessTask { rc.activate() }
            .addOnCompleteListener {
                markFetched()
                refreshFromActivated()
            }
    }

    /**
     * Actualización en vivo mientras la app está abierta: el aviso y el bloqueo llegan sin
     * reiniciar. Registrar en onStart y quitar en onStop.
     * @param onActivated además, por ejemplo, revisar la versión mínima.
     */
    fun listenForUpdates(onActivated: () -> Unit): ConfigUpdateListenerRegistration {
        val rc = FirebaseRemoteConfig.getInstance()
        return rc.addOnConfigUpdateListener(object : ConfigUpdateListener {
            override fun onUpdate(configUpdate: ConfigUpdate) {
                rc.activate().addOnCompleteListener {
                    markFetched()
                    refreshFromActivated()
                    onActivated()
                }
            }

            override fun onError(error: FirebaseRemoteConfigException) {
                Log.w(TAG, "Actualización en vivo de Remote Config", error)
            }
        })
    }

    /**
     * Para los Workers (proceso sin pantallas): ¿hay pantalla de mantenimiento ahora? Usa los
     * valores activados guardados en el teléfono; no pide nada a la red. [R-43]
     */
    suspend fun isBlockedNow(): Boolean = try {
        val rc = FirebaseRemoteConfig.getInstance()
        rc.ensureInitialized().await()
        AppNoticeRules.block(
            AppNoticeRules.parse(rc.getString(KEY_NOTICE)),
            rc.getBoolean(KEY_MAINTENANCE_NOW),
            System.currentTimeMillis()
        ) != null
    } catch (_: Exception) {
        false // ante la duda, no se bloquea
    }

    // ───────────── Solo debug: simular desde Configuración ─────────────

    enum class Simulation { MAINTENANCE_SOON, INFO, BLOCK_TWO_MINUTES, MAINTENANCE_NOW, NONE }

    fun simulate(simulation: Simulation) {
        val now = System.currentTimeMillis()
        val minute = 60_000L
        synchronized(this) {
            simulated = when (simulation) {
                Simulation.MAINTENANCE_SOON -> Source(
                    AppNotice("debug-$now", NoticeType.MAINTENANCE, start = now + 60 * minute,
                        end = now + 120 * minute, block = true),
                    false
                )
                Simulation.INFO -> Source(
                    AppNotice("debug-$now", NoticeType.INFO,
                        messages = mapOf("es" to "Aviso de prueba: así se ve una novedad.")),
                    false
                )
                Simulation.BLOCK_TWO_MINUTES -> Source(
                    AppNotice("debug-$now", NoticeType.MAINTENANCE, start = now, end = now + 2 * minute, block = true),
                    false
                )
                Simulation.MAINTENANCE_NOW -> Source(null, true)
                Simulation.NONE -> null
            }
        }
        recompute()
    }
}
