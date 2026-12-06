package com.jbncode.angelitord.viewmodel

import android.content.Context
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jbncode.angelitord.R
import com.jbncode.angelitord.models.User
import com.jbncode.angelitord.repository.MAX_USER_NAME
import com.jbncode.angelitord.repository.UnitOfWork
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val repository: UnitOfWork,
    private val firebaseAuth: FirebaseAuth,
    @param:ApplicationContext private val context: Context
) : ViewModel() {
    /** Textos en strings.xml [UI-07] */
    private fun str(@StringRes id: Int, vararg args: Any): String = context.getString(id, *args)


    private val _uiState = MutableStateFlow<ProfileUiState>(ProfileUiState.Initial)
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    private val _userInfo = MutableStateFlow<User?>(null)
    val userInfo: StateFlow<User?> = _userInfo.asStateFlow()

    private val _groupCount = MutableStateFlow(0)
    val groupCount: StateFlow<Int> = _groupCount.asStateFlow()

    private var loadedUserId: String? = null

    /**
     * Cargar información del usuario (1 lectura).
     * Si ya se cargó para este usuario no se vuelve a leer: la pantalla principal la pide
     * cada vez que aparece. [P-03]
     */
    fun loadUserInfo(userId: String, force: Boolean = false) {
        if (!force && loadedUserId == userId && _userInfo.value != null) return
        viewModelScope.launch {
            _uiState.value = ProfileUiState.Loading

            repository.angelitoRepository.getUserInfo(userId)
                .onSuccess { user ->
                    loadedUserId = userId
                    _userInfo.value = user
                    _uiState.value = ProfileUiState.Success
                }
                .onFailure { error ->
                    _uiState.value = ProfileUiState.Error(error.message ?: str(R.string.profile_load_error))
                }
        }
    }

    /**
     * Cargar cantidad de grupos del usuario para la pantalla de Perfil.
     * Consulta de conteo: 1 lectura en vez de 1 por grupo. [P-03]
     */
    fun loadGroupCount(userId: String) {
        viewModelScope.launch {
            repository.angelitoRepository.getUserGroupCount(userId)
                .onSuccess { count ->
                    _groupCount.value = count
                }
        }
    }

    /** Ocultar o volver a mostrar un grupo completado en mi lista. [M-13] */
    fun setGroupHidden(groupId: String, hidden: Boolean) {
        val userId = firebaseAuth.currentUser?.uid ?: return
        viewModelScope.launch {
            repository.angelitoRepository.setGroupHidden(userId, groupId, hidden)
                .onSuccess {
                    _userInfo.value = _userInfo.value?.let { user ->
                        val others = user.hiddenGroups - groupId
                        user.copy(hiddenGroups = if (hidden) others + groupId else others)
                    }
                }
                .onFailure { Log.w("ProfileViewModel", "No se pudo ocultar o mostrar el grupo", it) }
        }
    }

    /**
     * Actualizar nombre del usuario
     */
    fun updateUserName(userId: String, newName: String) {
        viewModelScope.launch {
            if (newName.isBlank() || newName.length !in 3..MAX_USER_NAME) {
                _uiState.value = ProfileUiState.Error(str(R.string.profile_name_length, MAX_USER_NAME))
                return@launch
            }

            _uiState.value = ProfileUiState.Loading

            repository.angelitoRepository.updateUserInfo(userId, newName)
                .onSuccess {
                    _userInfo.value = _userInfo.value?.copy(name = newName)
                    _uiState.value = ProfileUiState.UpdateSuccess(str(R.string.profile_name_updated))
                }
                .onFailure { error ->
                    _uiState.value = ProfileUiState.Error(error.message ?: str(R.string.profile_name_update_error))
                }
        }
    }

    /**
     * Cambiar contraseña
     */
    fun changePassword(currentPassword: String, newPassword: String, confirmPassword: String) {
        viewModelScope.launch {
            try {
                // Validaciones
                if (currentPassword.isBlank() || newPassword.isBlank() || confirmPassword.isBlank()) {
                    _uiState.value = ProfileUiState.Error(str(R.string.common_fill_all_fields))
                    return@launch
                }

                if (newPassword.length < 6) {
                    _uiState.value = ProfileUiState.Error(str(R.string.auth_password_too_short))
                    return@launch
                }

                if (newPassword != confirmPassword) {
                    _uiState.value = ProfileUiState.Error(str(R.string.auth_passwords_mismatch))
                    return@launch
                }

                _uiState.value = ProfileUiState.Loading

                val user = firebaseAuth.currentUser
                if (user == null) {
                    _uiState.value = ProfileUiState.Error(str(R.string.common_not_signed_in))
                    return@launch
                }

                // Reautenticar con la contraseña actual
                val credential = com.google.firebase.auth.EmailAuthProvider.getCredential(
                    user.email ?: "",
                    currentPassword
                )

                user.reauthenticate(credential).await()

                // Cambiar contraseña
                user.updatePassword(newPassword).await()

                _uiState.value = ProfileUiState.UpdateSuccess(str(R.string.profile_password_updated))
            } catch (e: Exception) {
                _uiState.value = ProfileUiState.Error(
                    when {
                        e.message?.contains("password is invalid") == true ->
                            str(R.string.profile_wrong_current_password)
                        e.message?.contains("network") == true ->
                            str(R.string.common_network_error)
                        else ->
                            str(R.string.common_error_detail, e.message.orEmpty())
                    }
                )
            }
        }
    }

    fun resetState() {
        _uiState.value = ProfileUiState.Initial
    }
}

sealed class ProfileUiState {
    object Initial : ProfileUiState()
    object Loading : ProfileUiState()
    object Success : ProfileUiState()
    data class UpdateSuccess(val message: String) : ProfileUiState()
    data class Error(val message: String) : ProfileUiState()
}