package com.jbncode.angelitord.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.jbncode.angelitord.repository.MAX_USER_NAME
import com.jbncode.angelitord.repository.UnitOfWork
import com.jbncode.angelitord.utils.PreferencesManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val unitOfWork: UnitOfWork,
    private val preferencesManager: PreferencesManager
) : ViewModel() {
    private val _authState = MutableStateFlow<AuthState>(AuthState.Initial)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val _currentUser = MutableStateFlow<FirebaseUser?>(firebaseAuth.currentUser)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    /**
     * true mientras se crea el perfil de una cuenta nueva. Firebase avisa del usuario antes de
     * que exista su documento, y la pantalla principal lo leería vacío.
     */
    private var isCreatingProfile = false

    init {
        // Observar cambios en el estado de autenticación
        firebaseAuth.addAuthStateListener { auth ->
            if (!isCreatingProfile) _currentUser.value = auth.currentUser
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
                    _authState.value = AuthState.Error("Por favor completa todos los campos")
                    return@launch
                }

                if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    _authState.value = AuthState.Error("Email inválido")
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
                    _authState.value = AuthState.Success("¡Bienvenido!")
                    _currentUser.value = result.user
                } else {
                    _authState.value = AuthState.Error("Error al iniciar sesión")
                }

            } catch (e: Exception) {
                _authState.value = AuthState.Error(
                    when {
                        e.message?.contains("password is invalid") == true ->
                            "Contraseña incorrecta"
                        e.message?.contains("no user record") == true ->
                            "Usuario no encontrado"
                        e.message?.contains("network") == true ->
                            "Error de conexión. Verifica tu internet"
                        else ->
                            "Error: ${e.message}"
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
                _authState.value = AuthState.Success("¡Bienvenido!")
            } catch (e: Exception) {
                Log.w(TAG, "No se pudo iniciar sesión con Google", e)
                // Sin perfil no se queda a medias: se puede volver a intentar
                firebaseAuth.signOut()
                _authState.value = AuthState.Error("No se pudo iniciar sesión con Google. Inténtalo de nuevo")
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
    fun signUp(name: String, email: String, password: String, confirmPassword: String) {
        viewModelScope.launch {
            try {
                _authState.value = AuthState.Loading

                // Validaciones
                if (name.isBlank() || email.isBlank() || password.isBlank()) {
                    _authState.value = AuthState.Error("Por favor completa todos los campos")
                    return@launch
                }

                if (name.length < 3) {
                    _authState.value = AuthState.Error("El nombre debe tener al menos 3 caracteres")
                    return@launch
                }

                if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    _authState.value = AuthState.Error("Email inválido")
                    return@launch
                }

                if (password.length < 6) {
                    _authState.value = AuthState.Error("La contraseña debe tener al menos 6 caracteres")
                    return@launch
                }

                if (password != confirmPassword) {
                    _authState.value = AuthState.Error("Las contraseñas no coinciden")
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

                    _authState.value = AuthState.Success("¡Cuenta creada exitosamente!")
                    _currentUser.value = result.user
                } else {
                    _authState.value = AuthState.Error("Error al crear cuenta")
                }

            } catch (e: Exception) {
                _authState.value = AuthState.Error(
                    when {
                        e.message?.contains("email address is already in use") == true ->
                            "Este email ya está registrado"
                        e.message?.contains("network") == true ->
                            "Error de conexión. Verifica tu internet"
                        else ->
                            "Error: ${e.message}"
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
                    _authState.value = AuthState.Error("Ingresa tu email")
                    return@launch
                }

                if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    _authState.value = AuthState.Error("Email inválido")
                    return@launch
                }

                // Enviar correo de recuperación
                firebaseAuth.sendPasswordResetEmail(email).await()
                _authState.value = AuthState.PasswordResetSent(
                    "Se ha enviado un correo a $email con instrucciones para restablecer tu contraseña. " +
                            "Por favor revisa tu bandeja de entrada y carpeta de spam."
                )
                //_authState.value = AuthState.Success("Email de recuperación enviado. Revisa tu bandeja de entrada")

            } catch (e: Exception) {
                //_authState.value = AuthState.Error("Error al enviar email: ${e.message}")
                _authState.value = when {
                    e.message?.contains("user-not-found") == true -> {
                        AuthState.Error("No existe una cuenta con este correo electrónico")
                    }
                    e.message?.contains("invalid-email") == true -> {
                        AuthState.Error("El correo electrónico no es válido")
                    }
                    e.message?.contains("network") == true -> {
                        AuthState.Error("Error de conexión. Por favor verifica tu internet")
                    }
                    else -> {
                        AuthState.Error("Error al enviar correo: ${e.message}")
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

    private companion object {
        const val TAG = "AuthViewModel"
    }
}

sealed class AuthState {
    object Initial : AuthState()
    object Loading : AuthState()
    data class Success(val message: String) : AuthState()
    data class Error(val message: String) : AuthState()
    data class PasswordResetSent(val message: String) : AuthState()
}