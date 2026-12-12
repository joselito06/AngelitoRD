package com.jbncode.angelitord.viewmodel

import android.content.Context
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.jbncode.angelitord.R
import com.jbncode.angelitord.repository.MAX_USER_NAME
import com.jbncode.angelitord.repository.UnitOfWork
import com.jbncode.angelitord.notifications.EventReminderScheduler
import com.jbncode.angelitord.utils.PreferencesManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import com.google.firebase.FirebaseTooManyRequestsException
import com.jbncode.angelitord.utils.LanguageManager
import com.jbncode.angelitord.utils.hasPassword
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val unitOfWork: UnitOfWork,
    private val preferencesManager: PreferencesManager,
    @param:ApplicationContext private val context: Context,
    private val reminders: EventReminderScheduler
) : ViewModel() {
    /** Textos en strings.xml [UI-07] */
    private fun str(@StringRes id: Int, vararg args: Any): String = context.getString(id, *args)

    private val _authState = MutableStateFlow<AuthState>(AuthState.Initial)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val _currentUser = MutableStateFlow<FirebaseUser?>(firebaseAuth.currentUser)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    // ---- Verificación de correo [C-12] ----
    // Solo cuentas con contraseña (las de Google ya vienen verificadas). No bloquea nada:
    // la pantalla principal muestra un aviso con "Reenviar" mientras falte.
    private val _needsEmailVerification = MutableStateFlow(firebaseAuth.currentUser.needsVerification())
    val needsEmailVerification: StateFlow<Boolean> = _needsEmailVerification.asStateFlow()

    /** Resultado del último "Reenviar", para mostrarlo en el aviso. null = nada que decir. */
    private val _verificationNotice = MutableStateFlow<String?>(null)
    val verificationNotice: StateFlow<String?> = _verificationNotice.asStateFlow()

    private fun FirebaseUser?.needsVerification(): Boolean =
        this != null && hasPassword() && !isEmailVerified

    /**
     * Antes de CADA correo de Firebase Auth (verificación, restablecer contraseña, cambio de
     * correo): el correo y el enlace (parámetro lang de hosting/auth/action.html) en el idioma
     * que la persona tiene ahora en la app. [R-35]
     */
    private fun useAppLanguageForEmails() {
        firebaseAuth.setLanguageCode(LanguageManager.emailLanguageTag(context))
    }

    /** Volver a mandar el correo de verificación. */
    fun resendVerificationEmail() {
        val user = firebaseAuth.currentUser ?: return
        viewModelScope.launch {
            _verificationNotice.value = try {
                useAppLanguageForEmails()
                user.sendEmailVerification().await()
                str(R.string.verify_sent, user.email.orEmpty())
            } catch (_: FirebaseTooManyRequestsException) {
                str(R.string.verify_too_many)
            } catch (e: Exception) {
                Log.w(TAG, "No se pudo reenviar la verificación", e)
                str(R.string.verify_error)
            }
        }
    }

    /**
     * Pregunta a Firebase Auth si ya verificó (abrió el enlace en el correo). Es Auth, no
     * Firestore: no cuesta lecturas. Se llama al volver a la app y con "Ya lo verifiqué".
     */
    fun refreshEmailVerification(userAsked: Boolean = false) {
        val user = firebaseAuth.currentUser ?: return
        if (!user.needsVerification()) return
        viewModelScope.launch {
            runCatching { user.reload().await() }
                .onFailure { Log.w(TAG, "No se pudo revisar la verificación", it) }
            val pending = firebaseAuth.currentUser.needsVerification()
            _needsEmailVerification.value = pending
            // Si tocó "Ya lo verifiqué" y no aparece, decirle qué falta
            if (pending && userAsked) _verificationNotice.value = str(R.string.verify_still_pending)
        }
    }

    /**
     * true mientras se crea el perfil de una cuenta nueva. Firebase avisa del usuario antes de
     * que exista su documento, y la pantalla principal lo leería vacío.
     */
    private var isCreatingProfile = false

    init {
        // Observar cambios en el estado de autenticación
        firebaseAuth.addAuthStateListener { auth ->
            if (!isCreatingProfile) _currentUser.value = auth.currentUser
            _needsEmailVerification.value = auth.currentUser.needsVerification()
            _verificationNotice.value = null
        }

        // Sesión guardada de una vez anterior: refrescar el token FCM [C-09]
        firebaseAuth.currentUser?.uid?.let { syncFcmToken(it) }
    }

    private var lastActiveInFlight = false

    /**
     * Guardar lastActiveAt como máximo una vez al día (1 escritura al día por usuario). [C-10]
     * Se llama cada vez que la app pasa a primer plano (MainActivity.onStart) y al iniciar
     * sesión; el día ya guardado en el teléfono evita escribir de nuevo.
     */
    fun recordDailyActivity() {
        val userId = firebaseAuth.currentUser?.uid ?: return
        val today = LocalDate.now().toString()
        if (lastActiveInFlight || preferencesManager.getLastActiveDay(userId) == today) return

        lastActiveInFlight = true
        viewModelScope.launch {
            unitOfWork.angelitoRepository.saveLastActive(userId)
                // Solo se marca el día si se guardó; si no, se reintenta la próxima vez
                .onSuccess { preferencesManager.setLastActiveDay(userId, today) }
                .onFailure { Log.w(TAG, "No se pudo guardar lastActiveAt", it) }
            lastActiveInFlight = false
        }
    }

    /**
     * Guardar el correo y el token de notificaciones en users/{uid}/private/data. [C-09, SD-05]
     * Si falla no afecta el inicio de sesión; se reintenta al abrir la app.
     */
    private fun syncFcmToken(userId: String) {
        viewModelScope.launch {
            unitOfWork.angelitoRepository.saveFcmToken(userId)
                .onFailure { Log.w(TAG, "No se pudo guardar el token FCM", it) }
        }
    }

    /**
     * Iniciar sesión con email y contraseña
     */
    fun signIn(email: String, password: String) {
        viewModelScope.launch {
            try {
                _authState.value = AuthState.Loading

                // Validar inputs en blanco
                if (email.isBlank() || password.isBlank()) {
                    _authState.value = AuthState.Error(str(R.string.common_fill_all_fields))
                    return@launch
                }

                if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    _authState.value = AuthState.Error(str(R.string.common_email_invalid))
                    return@launch
                }

                // Validar el estado del usuario--------

                    // si el usuario esta bloqueado no logear
                    // si el usuario esta eliminado no logear

                //--------------------------------------

                // Iniciar sesión con Firebase
                val result = firebaseAuth.signInWithEmailAndPassword(email, password).await()

                if (result.user != null) {
                    syncFcmToken(result.user!!.uid)
                    recordDailyActivity()
                    _authState.value = AuthState.Success(str(R.string.auth_welcome))
                    _currentUser.value = result.user
                } else {
                    _authState.value = AuthState.Error(str(R.string.auth_sign_in_error))
                }

            } catch (e: Exception) {
                _authState.value = AuthState.Error(
                    when {
                        e.message?.contains("password is invalid") == true ->
                            str(R.string.auth_wrong_password)
                        e.message?.contains("no user record") == true ->
                            str(R.string.auth_user_not_found)
                        e.message?.contains("network") == true ->
                            str(R.string.common_network_error)
                        else ->
                            str(R.string.common_error_detail, e.message.orEmpty())
                    }
                )
            }
        }
    }

    /** Iniciar sesión con Google. Si es la primera vez, también crea el perfil. [C-11] */
    fun signInWithGoogle(idToken: String) {
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            isCreatingProfile = true
            try {
                val user = firebaseAuth
                    .signInWithCredential(GoogleAuthProvider.getCredential(idToken, null))
                    .await().user ?: throw Exception("Google no devolvió el usuario")
                unitOfWork.angelitoRepository.ensureUserDocument(user.uid, user.displayName)
                syncFcmToken(user.uid)
                recordDailyActivity()
                _authState.value = AuthState.Success(str(R.string.auth_welcome))
            } catch (e: Exception) {
                Log.w(TAG, "No se pudo iniciar sesión con Google", e)
                // Sin perfil no se queda a medias: se puede volver a intentar
                firebaseAuth.signOut()
                _authState.value = AuthState.Error(str(R.string.auth_google_error))
            } finally {
                isCreatingProfile = false
                _currentUser.value = firebaseAuth.currentUser
            }
        }
    }

    fun showError(message: String) {
        _authState.value = AuthState.Error(message)
    }

    /**
     * Registrar nuevo usuario
     */
    fun signUp(name: String, email: String, password: String) {
        viewModelScope.launch {
            try {
                _authState.value = AuthState.Loading

                // Validaciones
                if (name.isBlank() || email.isBlank() || password.isBlank()) {
                    _authState.value = AuthState.Error(str(R.string.common_fill_all_fields))
                    return@launch
                }

                if (name.length < 3) {
                    _authState.value = AuthState.Error(str(R.string.auth_name_too_short))
                    return@launch
                }

                if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    _authState.value = AuthState.Error(str(R.string.common_email_invalid))
                    return@launch
                }

                // Diseño CrearCuenta: una sola contraseña, mínimo 8 caracteres [R-01]
                if (password.length < MIN_PASSWORD_LENGTH) {
                    _authState.value = AuthState.Error(str(R.string.auth_password_too_short))
                    return@launch
                }

                // Crear usuario en Firebase Auth
                isCreatingProfile = true
                val result = firebaseAuth.createUserWithEmailAndPassword(email, password).await()

                if (result.user != null) {
                    val userId = result.user!!.uid

                    // Crear documento de usuario en Firestore
                    val user = hashMapOf(
                        "userId" to userId,
                        "name" to name.trim().take(MAX_USER_NAME),
                        "createdAt" to System.currentTimeMillis()
                    )

                    firestore.collection("users")
                        .document(userId)
                        .set(user)
                        .await()

                    // Después de crear el documento, para que set() no borre el token
                    syncFcmToken(userId)
                    recordDailyActivity()

                    // Nombre también en Auth: al crear o entrar a un grupo no hay que leer
                    // users/{uid} para llenar memberNames [P-01]
                    unitOfWork.angelitoRepository.setAuthDisplayName(name)

                    // Correo de verificación, en el idioma de la app [R-35]. Si falla no impide
                    // entrar: el aviso de la pantalla principal tiene "Reenviar" [C-12]
                    runCatching {
                        useAppLanguageForEmails()
                        result.user!!.sendEmailVerification().await()
                    }.onFailure { Log.w(TAG, "No se pudo enviar la verificación", it) }
                    _needsEmailVerification.value = true

                    _authState.value = AuthState.Success(str(R.string.auth_account_created))
                    _currentUser.value = result.user
                } else {
                    _authState.value = AuthState.Error(str(R.string.auth_sign_up_error))
                }

            } catch (e: Exception) {
                _authState.value = AuthState.Error(
                    when {
                        e.message?.contains("email address is already in use") == true ->
                            str(R.string.auth_email_in_use)
                        e.message?.contains("network") == true ->
                            str(R.string.common_network_error)
                        else ->
                            str(R.string.common_error_detail, e.message.orEmpty())
                    }
                )
            } finally {
                isCreatingProfile = false
                _currentUser.value = firebaseAuth.currentUser
            }
        }
    }

    /**
     * Cerrar sesión
     */
    fun signOut() {
        val userId = firebaseAuth.currentUser?.uid
        viewModelScope.launch {
            // Quitar el token antes de cerrar sesión (después las reglas ya no lo permiten),
            // para que este teléfono no reciba notificaciones del usuario anterior. [C-09]
            // Sin conexión no se espera más de 3 segundos.
            if (userId != null) {
                withTimeoutOrNull(3_000) {
                    unitOfWork.angelitoRepository.clearFcmToken(userId)
                }
            }
            // Sin recordatorios de los grupos de esta cuenta en este teléfono [N-08]
            reminders.cancelAll()
            // Al volver a entrar, Configuración lee user_settings de nuevo (1 vez)
            preferencesManager.settingsSyncedUid = null
            firebaseAuth.signOut()
            _currentUser.value = null
            _authState.value = AuthState.Initial
        }
    }

    /**
     * Restablecer contraseña
     */
    fun resetPassword(email: String) {
        viewModelScope.launch {
            try {
                _authState.value = AuthState.Loading

                if (email.isBlank()) {
                    _authState.value = AuthState.Error(str(R.string.auth_enter_email))
                    return@launch
                }

                if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    _authState.value = AuthState.Error(str(R.string.common_email_invalid))
                    return@launch
                }

                // Enviar correo de recuperación, en el idioma de la app [R-35]
                useAppLanguageForEmails()
                firebaseAuth.sendPasswordResetEmail(email).await()
                _authState.value = AuthState.PasswordResetSent(str(R.string.auth_reset_sent, email))
                //_authState.value = AuthState.Success("Email de recuperación enviado. Revisa tu bandeja de entrada")

            } catch (e: Exception) {
                //_authState.value = AuthState.Error("Error al enviar email: ${e.message}")
                _authState.value = when {
                    e.message?.contains("user-not-found") == true -> {
                        AuthState.Error(str(R.string.auth_reset_no_account))
                    }
                    e.message?.contains("invalid-email") == true -> {
                        AuthState.Error(str(R.string.auth_reset_invalid_email))
                    }
                    e.message?.contains("network") == true -> {
                        AuthState.Error(str(R.string.common_network_error))
                    }
                    else -> {
                        AuthState.Error(str(R.string.auth_reset_error, e.message.orEmpty()))
                    }
                }
            }
        }
    }

    /**
     * Resetear el estado de autenticación
     */
    fun resetAuthState() {
        _authState.value = AuthState.Initial
    }

    companion object {
        private const val TAG = "AuthViewModel"
        /** Cuentas nuevas con correo (la pantalla dice "Mínimo 8 caracteres") [R-01] */
        const val MIN_PASSWORD_LENGTH = 8
    }
}

sealed class AuthState {
    object Initial : AuthState()
    object Loading : AuthState()
    data class Success(val message: String) : AuthState()
    data class Error(val message: String) : AuthState()
    data class PasswordResetSent(val message: String) : AuthState()
}