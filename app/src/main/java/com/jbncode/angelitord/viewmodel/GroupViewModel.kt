package com.jbncode.angelitord.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.EventLocation
import com.jbncode.angelitord.models.User
import com.jbncode.angelitord.repository.DissolveDrawResult
import com.jbncode.angelitord.repository.UnitOfWork
import com.jbncode.angelitord.utils.NotificationManagerHelper
import com.jbncode.angelitord.utils.PreferencesManager
import com.jbncode.angelitord.utils.detectDrawChanges
import com.jbncode.angelitord.utils.drawKey
import com.jbncode.angelitord.utils.toDrawState
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class GroupViewModel @Inject constructor(
    private val repository: UnitOfWork,
    private val notificationManager: NotificationManagerHelper,
    private val preferencesManager: PreferencesManager,
    private val firebaseAuth: FirebaseAuth
) : ViewModel() {
    private val _uiState = MutableStateFlow<GroupUiState>(GroupUiState.Initial)
    val uiState: StateFlow<GroupUiState> = _uiState.asStateFlow()

    private val _userGroups = MutableStateFlow<List<AngelitoGroup>>(emptyList())
    val userGroups: StateFlow<List<AngelitoGroup>> = _userGroups.asStateFlow()

    private val _currentGroup = MutableStateFlow<AngelitoGroup?>(null)
    val currentGroup: StateFlow<AngelitoGroup?> = _currentGroup.asStateFlow()

    private val _groupMembers = MutableStateFlow<List<User>>(emptyList())
    val groupMembers: StateFlow<List<User>> = _groupMembers.asStateFlow()

    private val _locationModel = MutableStateFlow<EventLocation?>(null)
    val locationModel: StateFlow<EventLocation?> = _locationModel.asStateFlow()

    /**
     * Sorteos cuyo angelito ya vio el usuario (guardado en el teléfono). Sirve para mostrar
     * "¡Ya se hizo el sorteo! Mira tu angelito" en la tarjeta y el detalle. [N-06]
     */
    private val _seenDraws = MutableStateFlow(preferencesManager.seenDraws)
    val seenDraws: StateFlow<Set<String>> = _seenDraws.asStateFlow()

    /**
     * Lo que el usuario ya vio en la app no se vuelve a avisar con la revisión periódica.
     * Sin lecturas extra: usa los grupos que la pantalla ya cargó.
     *
     * @param replaceAll true con la lista completa de grupos (se olvidan los que ya no están);
     *   false con un solo grupo (detalle).
     */
    private fun rememberGroupsSeen(groups: List<AngelitoGroup>, replaceAll: Boolean) {
        val userId = firebaseAuth.currentUser?.uid ?: return
        val previous = preferencesManager.getGroupSnapshot(userId)
        val (_, seen) = detectDrawChanges(previous, groups.map { it.toDrawState() })
        preferencesManager.saveGroupSnapshot(userId, if (replaceAll) seen else previous + seen)
    }

    private fun markDrawSeen(groupId: String) {
        val group = _currentGroup.value?.takeIf { it.groupId == groupId } ?: return
        val key = group.toDrawState().drawKey() ?: return
        preferencesManager.markDrawSeen(key)
        _seenDraws.value = preferencesManager.seenDraws
    }

    /**
     * Crear un nuevo grupo
     */
    fun createGroup(
        groupName: String,
        adminId: String,
        budget: Double? = null,
        eventDate: Long? = null,
        description: String = "",
        locationName: String = "", // Nombre del lugar (ej: "Casa de Juan")
        locationLatitude: Double? = null, // Latitud para el mapa
        locationLongitude: Double? = null, // Longitud para el mapa
        locationAddress: String = "", // Dirección exacta del lugar
        locationPlaceName: String = "", // URL de la imagen del lugar
    ) {
        viewModelScope.launch {
            _uiState.value = GroupUiState.Loading

            repository.angelitoRepository.createGroup(groupName, adminId, budget, eventDate, description, locationName, locationLatitude, locationLongitude, locationAddress, locationPlaceName)
                .onSuccess { groupId ->
                    notificationManager.subscribeToGroup(groupId)
                    _uiState.value = GroupUiState.GroupCreated(groupId)
                    loadUserGroups(adminId)
                }
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: "Error desconocido")
                }
        }
    }

    /**
     * Agregar miembro al grupo
     */
    fun addMember(groupId: String, userId: String) {
        viewModelScope.launch {
            _uiState.value = GroupUiState.Loading

            repository.angelitoRepository.addMemberToGroup(groupId, userId)
                .onSuccess {
                    notificationManager.subscribeToGroup(groupId)
                    _uiState.value = GroupUiState.MemberAdded
                    loadGroupDetails(groupId)
                }
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: "Error al agregar miembro")
                }
        }
    }

    fun addEventLocation(eventLocation: EventLocation) {
        _locationModel.value = eventLocation
    }


    /**
     * Remover miembro del grupo
     */
    fun removeMember(groupId: String, userId: String, requesterId: String) {
        viewModelScope.launch {
            _uiState.value = GroupUiState.Loading

            repository.angelitoRepository.removeMemberFromGroup(groupId, userId, requesterId)
                .onSuccess {
                    notificationManager.unsubscribeFromGroup(groupId)
                    _uiState.value = GroupUiState.MemberRemoved
                    loadGroupDetails(groupId)
                }
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: "Error al remover miembro")
                }
        }
    }

    /**
     * Bloquear/Desbloquear grupo
     */
    fun toggleGroupLock(groupId: String, adminId: String) {
        viewModelScope.launch {
            _uiState.value = GroupUiState.Loading

            repository.angelitoRepository.toggleGroupLock(groupId, adminId)
                .onSuccess { isLocked ->
                    _uiState.value = GroupUiState.GroupLockToggled(isLocked)
                    loadGroupDetails(groupId)
                }
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: "Error al cambiar estado del grupo")
                }
        }
    }

    /**
     * Realizar el sorteo de angelitos
     */
    fun performDraw(groupId: String) {
        viewModelScope.launch {
            _uiState.value = GroupUiState.Loading

            repository.angelitoRepository.performDraw(groupId)
                .onSuccess {
                    // Los miembros se enteran con el aviso en la app y la revisión periódica [N-06]
                    _uiState.value = GroupUiState.DrawCompleted
                    loadGroupDetails(groupId)
                }
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: "Error al realizar sorteo")
                }
        }
    }

    /**
     * Obtener mi asignación
     */
    fun getMyAssignment(groupId: String, userId: String) {
        viewModelScope.launch {
            _uiState.value = GroupUiState.Loading

            repository.angelitoRepository.getMyAssignment(groupId, userId)
                .onSuccess { receiver ->
                    markDrawSeen(groupId)
                    _uiState.value = GroupUiState.AssignmentRetrieved(receiver)
                }
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: "Error al obtener asignación")
                }
        }
    }

    /**
     * Cargar grupos del usuario
     */
    fun loadUserGroups(userId: String) {
        viewModelScope.launch {
            repository.angelitoRepository.getUserGroups(userId)
                .onSuccess { groups ->
                    _userGroups.value = groups
                    rememberGroupsSeen(groups, replaceAll = true)
                }
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: "Error al cargar grupos")
                }
        }
    }

    /**
     * Cargar detalles de un grupo
     */
    fun loadGroupDetails(groupId: String) {
        viewModelScope.launch {
            repository.angelitoRepository.getGroupDetails(groupId)
                .onSuccess { group ->
                    _currentGroup.value = group
                    rememberGroupsSeen(listOf(group), replaceAll = false)
                    loadGroupMembers(group.members)
                }
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: "Error al cargar grupo")
                }
        }
    }

    /**
     * Cargar miembros del grupo
     */
    private fun loadGroupMembers(memberIds: List<String>) {
        viewModelScope.launch {
            repository.angelitoRepository.getGroupMembers(memberIds)
                .onSuccess { members ->
                    _groupMembers.value = members
                }
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: "Error al cargar miembros")
                }
        }
    }

    /**
     * Eliminar grupo (solo admin)
     */
    fun deleteGroup(groupId: String, userId: String) {
        viewModelScope.launch {
            _uiState.value = GroupUiState.Loading

            repository.angelitoRepository.deleteGroup(groupId, userId)
                .onSuccess {
                    _uiState.value = GroupUiState.GroupDeleted
                    loadUserGroups(userId) // Recargar lista de grupos
                }
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: "Error al eliminar grupo")
                }
        }
    }

    /**
     * Disolver sorteo (solo admin)
     */
    fun dissolveDraw(groupId: String, adminId: String) {
        viewModelScope.launch {
            _uiState.value = GroupUiState.Loading

            // S-12: los "Usuario eliminado" que ya se cargaron en la lista de miembros
            val anonymizedIds = _groupMembers.value
                .filter { it.isAnonymized }
                .map { it.userId }
                .toSet()

            repository.angelitoRepository.dissolveDraw(groupId, adminId, anonymizedIds)
                .onSuccess { result ->
                    _uiState.value = GroupUiState.DrawDissolved(result)
                    loadGroupDetails(groupId)
                }
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: "Error al disolver sorteo")
                }
        }
    }

    /**
     * Editar grupo (solo admin)
     */
    fun updateGroup(
        groupId: String,
        adminId: String,
        groupName: String,
        budget: Double?,
        eventDate: Long?,
        description: String,
        locationName: String,
        locationLatitude: Double?,
        locationLongitude: Double?,
        locationAddress: String = "", // Dirección exacta del lugar
        locationPlaceName: String = "", // URL de la imagen del lugar
    ) {
        viewModelScope.launch {
            _uiState.value = GroupUiState.Loading

            repository.angelitoRepository.updateGroup(
                groupId, adminId, groupName, budget, eventDate,
                description, locationName, locationLatitude, locationLongitude, locationAddress, locationPlaceName
            )
                .onSuccess {
                    _uiState.value = GroupUiState.GroupUpdated
                    loadGroupDetails(groupId)
                }
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: "Error al actualizar grupo")
                }
        }
    }

    fun resetState() {
        _uiState.value = GroupUiState.Initial
    }
}

sealed class GroupUiState {
    object Initial : GroupUiState()
    object Loading : GroupUiState()
    data class GroupCreated(val groupId: String) : GroupUiState()
    object MemberAdded : GroupUiState()
    object MemberRemoved : GroupUiState()
    data class GroupLockToggled(val isLocked: Boolean) : GroupUiState()
    // Sin las asignaciones: el admin no debe verlas [S-03]
    object DrawCompleted : GroupUiState()
    data class DrawDissolved(val result: DissolveDrawResult) : GroupUiState()
    object GroupUpdated : GroupUiState()
    data class AssignmentRetrieved(val receiver: User?) : GroupUiState()
    object GroupDeleted : GroupUiState()
    data class Error(val message: String) : GroupUiState()
}