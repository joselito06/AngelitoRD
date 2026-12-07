package com.jbncode.angelitord.viewmodel

import android.content.Context
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jbncode.angelitord.R
import com.jbncode.angelitord.models.AppSettings
import com.jbncode.angelitord.repository.AngelitoRepository
import com.jbncode.angelitord.repository.UnitOfWork
import com.jbncode.angelitord.notifications.EventReminderScheduler
import com.jbncode.angelitord.utils.NotificationManagerHelper
import com.jbncode.angelitord.utils.PreferencesManager
import com.jbncode.angelitord.utils.VersionUtils
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.remoteconfig.BuildConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.io.File
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val unitOfWork: UnitOfWork,
    private val preferencesManager: PreferencesManager,
    private val notificationManager: NotificationManagerHelper,
    @param:ApplicationContext private val appContext: Context,
    private val reminders: EventReminderScheduler,
) : ViewModel() {
    /** Textos en strings.xml [UI-07] */
    private fun str(@StringRes id: Int, vararg args: Any): String = appContext.getString(id, *args)


    private val _showForceUpdate = MutableStateFlow(false)
    val showForceUpdate: StateFlow<Boolean> = _showForceUpdate

    private val _uiState = MutableStateFlow<SettingsUiState>(SettingsUiState.Initial)
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    init {
        loadSettings()
        //checkVersion()
    }

    fun checkVersion(currentVersion: String) {
        val remoteConfig = FirebaseRemoteConfig.getInstance()

        // Obtenemos los valores (fetchAndActivate ya se hizo en JetPackApp)
        val minRequiredVersion = remoteConfig.getString("min_version_required")
        //val currentVersion = BuildConfig.VERSION_NAME


        // Usamos la utilidad que creamos antes
        if (VersionUtils.isUpdateRequired(currentVersion, minRequiredVersion)) {
            _showForceUpdate.value = true
        }
    }

    /**
     * Cargar configuraciones desde SharedPreferences Y Firestore
     */
    private fun loadSettings() {
        viewModelScope.launch {
            try {
                // 1. Primero cargar desde SharedPreferences (inmediato)
                _settings.value = AppSettings(
                    notificationsEnabled = preferencesManager.notificationsEnabled,
                    vibrationEnabled = preferencesManager.vibrationEnabled,
                    soundEnabled = preferencesManager.soundEnabled,
                    darkThemeEnabled = preferencesManager.darkThemeEnabled,
                    analyticsEnabled = preferencesManager.analyticsEnabled,
                    debugModeEnabled = false
                )

                // 2. Sincronizar con Firestore (background)
                val userId = firebaseAuth.currentUser?.uid ?: return@launch

                val doc = firestore.collection("user_settings")
                    .document(userId)
                    .get()
                    .await()

                if (doc.exists()) {
                    // Si hay configuraciones en Firestore, actualizarlas localmente
                    val firestoreSettings = AppSettings(
                        notificationsEnabled = doc.getBoolean("notificationsEnabled")
                            ?: preferencesManager.notificationsEnabled,
                        vibrationEnabled = doc.getBoolean("vibrationEnabled")
                            ?: preferencesManager.vibrationEnabled,
                        soundEnabled = doc.getBoolean("soundEnabled")
                            ?: preferencesManager.soundEnabled,
                        darkThemeEnabled = doc.getBoolean("darkThemeEnabled")
                            ?: preferencesManager.darkThemeEnabled,
                        analyticsEnabled = doc.getBoolean("analyticsEnabled")
                            ?: preferencesManager.analyticsEnabled,
                        debugModeEnabled = false
                    )

                    // Actualizar SharedPreferences con los datos de Firestore
                    preferencesManager.notificationsEnabled = firestoreSettings.notificationsEnabled
                    preferencesManager.vibrationEnabled = firestoreSettings.vibrationEnabled
                    preferencesManager.soundEnabled = firestoreSettings.soundEnabled
                    preferencesManager.darkThemeEnabled = firestoreSettings.darkThemeEnabled
                    preferencesManager.analyticsEnabled = firestoreSettings.analyticsEnabled

                    _settings.value = firestoreSettings
                } else {
                    // Si no hay configuraciones en Firestore, guardar las locales
                    saveSettingsToFirestore()
                }
            } catch (e: Exception) {
                // En caso de error, usar las configuraciones locales
                android.util.Log.e("SettingsViewModel", "Error loading settings: ${e.message}")
            }
        }
    }

    /**
     * Guardar configuraciones en Firestore
     */
    private fun saveSettingsToFirestore() {
        viewModelScope.launch {
            try {
                val userId = firebaseAuth.currentUser?.uid ?: return@launch

                val settingsMap = mapOf(
                    "notificationsEnabled" to _settings.value.notificationsEnabled,
                    "vibrationEnabled" to _settings.value.vibrationEnabled,
                    "soundEnabled" to _settings.value.soundEnabled,
                    "darkThemeEnabled" to _settings.value.darkThemeEnabled,
                    "analyticsEnabled" to _settings.value.analyticsEnabled,
                    "lastUpdated" to System.currentTimeMillis()
                )

                firestore.collection("user_settings")
                    .document(userId)
                    .set(settingsMap)
                    .await()

                android.util.Log.d("SettingsViewModel", "Settings saved to Firestore successfully")
            } catch (e: Exception) {
                android.util.Log.e("SettingsViewModel", "Error saving to Firestore: ${e.message}")
            }
        }
    }

    /**
     * Mostrar la explicación del permiso de notificaciones solo una vez,
     * y solo si el usuario no apagó las notificaciones en la app. [N-03]
     */
    fun shouldAskNotificationPermission(): Boolean =
        !preferencesManager.notificationPermissionAsked && preferencesManager.notificationsEnabled

    fun markNotificationPermissionAsked() {
        preferencesManager.notificationPermissionAsked = true
    }

    /** Introducción de la primera vez [T-01] */
    val onboardingSeen: Boolean get() = preferencesManager.onboardingSeen

    fun markOnboardingSeen() {
        preferencesManager.onboardingSeen = true
    }

    /**
     * Actualizar configuración de notificaciones
     */
    fun updateNotificationsSetting(enabled: Boolean) {
        viewModelScope.launch {
            try {
                // 1. Actualizar SharedPreferences PRIMERO
                preferencesManager.notificationsEnabled = enabled

                // 2. Configurar Firebase Messaging
                notificationManager.setNotificationsEnabled(enabled)

                // 3. Si se desactivan las notificaciones, desactivar también vibración y sonido
                if (!enabled) {
                    preferencesManager.vibrationEnabled = false
                    preferencesManager.soundEnabled = false
                }

                // 4. Actualizar estado local
                _settings.value = _settings.value.copy(
                    notificationsEnabled = enabled,
                    vibrationEnabled = if (enabled) _settings.value.vibrationEnabled else false,
                    soundEnabled = if (enabled) _settings.value.soundEnabled else false
                )

                // 5. Guardar en Firestore (background)
                saveSettingsToFirestore()

                // 6. Verificar permisos del sistema
                if (enabled && !notificationManager.areNotificationsEnabled()) {
                    _uiState.value = SettingsUiState.Error(str(R.string.settings_notifications_blocked))
                } else {
                    _uiState.value = SettingsUiState.Success(
                        str(if (enabled) R.string.settings_notifications_on else R.string.settings_notifications_off)
                    )
                }
            } catch (e: Exception) {
                _uiState.value = SettingsUiState.Error(
                    str(R.string.settings_notifications_error, e.message.orEmpty())
                )
            }
        }
    }

    /**
     * Actualizar configuración de vibración
     */
    fun updateVibrationSetting(enabled: Boolean) {
        viewModelScope.launch {
            // 1. Actualizar SharedPreferences
            preferencesManager.vibrationEnabled = enabled
            notificationManager.setVibrationEnabled(enabled)

            // 2. Actualizar estado local
            _settings.value = _settings.value.copy(vibrationEnabled = enabled)

            // 3. Guardar en Firestore
            saveSettingsToFirestore()

            _uiState.value = SettingsUiState.Success(
                str(if (enabled) R.string.settings_vibration_on else R.string.settings_vibration_off)
            )
        }
    }

    /**
     * Actualizar configuración de sonido
     */
    fun updateSoundSetting(enabled: Boolean) {
        viewModelScope.launch {
            // 1. Actualizar SharedPreferences
            preferencesManager.soundEnabled = enabled
            notificationManager.setSoundEnabled(enabled)

            // 2. Actualizar estado local
            _settings.value = _settings.value.copy(soundEnabled = enabled)

            // 3. Guardar en Firestore
            saveSettingsToFirestore()

            _uiState.value = SettingsUiState.Success(
                str(if (enabled) R.string.settings_sound_on else R.string.settings_sound_off)
            )
        }
    }

    /**
     * Actualizar tema oscuro
     */
    fun updateDarkThemeSetting(enabled: Boolean) {
        Log.d("SettingsViewModel", "updateDarkThemeSetting called with: $enabled")

        // 1. Actualizar SharedPreferences
        preferencesManager.darkThemeEnabled = enabled

        // 2. Actualizar estado local
        _settings.value = _settings.value.copy(darkThemeEnabled = enabled)

        // 3. Guardar en Firestore
        //saveSettingsToFirestore()

        _uiState.value = SettingsUiState.Success(
            str(if (enabled) R.string.settings_dark_on else R.string.settings_dark_off)
        )

        /*viewModelScope.launch {

            // 1. Actualizar SharedPreferences
            preferencesManager.darkThemeEnabled = enabled

            // 2. Actualizar estado local
            _settings.value = _settings.value.copy(darkThemeEnabled = enabled)

            // 3. Guardar en Firestore
            saveSettingsToFirestore()

            _uiState.value = SettingsUiState.Success(
                if (enabled) "Tema oscuro activado ✓"
                else "Tema claro activado ✓"
            )
        }*/
    }

    /**
     * Actualizar análisis
     */
    fun updateAnalyticsSetting(enabled: Boolean) {
        viewModelScope.launch {
            // 1. Actualizar SharedPreferences
            preferencesManager.analyticsEnabled = enabled

            // TODO: Configurar Firebase Analytics
            // FirebaseAnalytics.getInstance(context).setAnalyticsCollectionEnabled(enabled)

            // 2. Actualizar estado local
            _settings.value = _settings.value.copy(analyticsEnabled = enabled)

            // 3. Guardar en Firestore
            saveSettingsToFirestore()

            _uiState.value = SettingsUiState.Success(
                str(if (enabled) R.string.settings_analytics_on else R.string.settings_analytics_off)
            )
        }
    }

    /**
     * Probar notificaciones
     */
    fun testNotification() {
        if (!preferencesManager.notificationsEnabled) {
            _uiState.value = SettingsUiState.Error(str(R.string.settings_test_disabled))
            return
        }

        try {
            notificationManager.showTestNotification()
            _uiState.value = SettingsUiState.Success(str(R.string.settings_test_sent))
        } catch (e: Exception) {
            _uiState.value = SettingsUiState.Error(
                str(R.string.settings_test_error, e.message.orEmpty())
            )
        }
    }

    /**
     * Limpiar caché de la aplicación
     */
    fun clearCache(context: Context) {
        viewModelScope.launch {
            try {
                val cacheDir = context.cacheDir
                val cacheSize = calculateDirectorySize(cacheDir)

                cacheDir.deleteRecursively()

                val sizeInMB = cacheSize / (1024.0 * 1024.0)
                _uiState.value = SettingsUiState.Success(str(R.string.settings_cache_cleared, sizeInMB))
            } catch (e: Exception) {
                _uiState.value = SettingsUiState.Error(str(R.string.settings_cache_error, e.message.orEmpty()))
            }
        }
    }

    /**
     * Calcular tamaño de un directorio
     */
    private fun calculateDirectorySize(directory: File): Long {
        var size: Long = 0
        if (directory.isDirectory) {
            directory.listFiles()?.forEach { file ->
                size += if (file.isDirectory) {
                    calculateDirectorySize(file)
                } else {
                    file.length()
                }
            }
        } else {
            size = directory.length()
        }
        return size
    }

    /**
     * Eliminar cuenta del usuario. [C-06, C-07, C-08]
     *
     * Orden:
     * 1. Volver a iniciar sesión, con la contraseña o con Google (Firebase exige una sesión
     *    reciente para borrar el usuario). Si falla, no se toca ningún dato.
     * 2. Borrar/anonimizar los datos en Firestore (con la sesión activa, por las reglas).
     * 3. Borrar el usuario de Firebase Auth (cierra la sesión y la app vuelve al login).
     * 4. Limpiar las preferencias locales.
     *
     * Si algo falla, la cuenta sigue existiendo y el usuario puede reintentar.
     */
    private fun deleteAccount(credential: AuthCredential) {
        viewModelScope.launch {
            val user = firebaseAuth.currentUser
            if (user == null) {
                _uiState.value = SettingsUiState.Error(str(R.string.common_not_signed_in))
                return@launch
            }

            _uiState.value = SettingsUiState.Loading

            try {
                // 1. Sesión reciente
                user.reauthenticate(credential).await()

                // 2. Datos en Firestore
                unitOfWork.angelitoRepository.deleteAccountData(user.uid).getOrThrow()

                // 3. Usuario de Firebase Auth (siempre al final)
                user.delete().await()

                // 4. Recordatorios del evento [N-08] y preferencias locales
                reminders.cancelAll()
                preferencesManager.clearAll()

                _uiState.value = SettingsUiState.AccountDeleted
            } catch (e: Exception) {
                Log.w("SettingsViewModel", "Error al eliminar la cuenta", e)
                _uiState.value = SettingsUiState.Error(deleteAccountErrorMessage(e))
            }
        }
    }

    fun deleteAccountWithPassword(password: String) {
        val email = firebaseAuth.currentUser?.email
        if (email == null || password.isBlank()) {
            _uiState.value = SettingsUiState.Error(str(R.string.delete_account_enter_password))
            return
        }
        deleteAccount(EmailAuthProvider.getCredential(email, password))
    }

    /** Para quien entró con Google y no tiene contraseña. [C-11] */
    fun deleteAccountWithGoogle(idToken: String) =
        deleteAccount(GoogleAuthProvider.getCredential(idToken, null))

    private fun deleteAccountErrorMessage(e: Exception): String = when (e) {
        is FirebaseAuthInvalidCredentialsException ->
            str(if (e.errorCode == "ERROR_USER_MISMATCH") R.string.delete_account_wrong_google else R.string.auth_wrong_password)
        is FirebaseTooManyRequestsException -> str(R.string.delete_account_too_many)
        is FirebaseNetworkException -> str(R.string.delete_account_network)
        is FirebaseFirestoreException ->
            str(
                if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE) R.string.delete_account_network
                else R.string.delete_account_data_error
            )
        is FirebaseAuthRecentLoginRequiredException -> str(R.string.delete_account_relogin)
        else -> str(R.string.delete_account_error)
    }

    fun resetState() {
        _uiState.value = SettingsUiState.Initial
    }
}

/**
 * Estados de la UI de configuración
 */
sealed class SettingsUiState {
    object Initial : SettingsUiState()
    object Loading : SettingsUiState()
    data class Success(val message: String) : SettingsUiState()
    data class Error(val message: String) : SettingsUiState()
    object AccountDeleted : SettingsUiState()
}