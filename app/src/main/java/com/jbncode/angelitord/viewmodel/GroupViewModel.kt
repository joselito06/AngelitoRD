package com.jbncode.angelitord.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.EventLocation
import com.jbncode.angelitord.models.InvitePreview
import com.jbncode.angelitord.models.User
import com.jbncode.angelitord.repository.DissolveDrawResult
import com.jbncode.angelitord.repository.UnitOfWork
import com.jbncode.angelitord.utils.NotificationManagerHelper
import com.jbncode.angelitord.utils.PreferencesManager
import com.jbncode.angelitord.utils.detectDrawChanges
import com.jbncode.angelitord.utils.drawKey
import com.jbncode.angelitord.utils.toDrawState
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class GroupViewModel @Inject constructor(
    private val repository: UnitOfWork,
    private val notificationManager: NotificationManagerHelper,
    private val preferencesManager: PreferencesManager,
    private val firebaseAuth: FirebaseAuth
) : ViewModel() {
    private val _uiState = MutableStateFlow<GroupUiState>(GroupUiState.Initial)
    val uiState: StateFlow<GroupUiState> = _uiState.asStateFlow()

    // ====================================================================
    // Datos en vivo [G-08, G-09, P-02]
    // Las escuchas de Firestore solo existen mientras alguna pantalla visible las
    // recoge (collectAsStateWithLifecycle). WhileSubscribed(5 s) las quita al salir
    // de la pantalla o pasar a segundo plano; los 5 s evitan reiniciarlas al rotar.
    // ====================================================================

    private val groupsUserId = MutableStateFlow<String?>(null)
    private val groupsRefresh = MutableStateFlow(0)
    private var lastGroupsUserId: String? = null
    private var lastGroups: List<AngelitoGroup> = emptyList()

    private val _isRefreshingGroups = MutableStateFlow(false)
    val isRefreshingGroups: StateFlow<Boolean> = _isRefreshingGroups.asStateFlow()

    /** Grupos del usuario en vivo. null = cargando (no mostrar "No tienes grupos aún"). */
    val userGroupsState: StateFlow<List<AngelitoGroup>?> =
        combine(groupsUserId, groupsRefresh) { userId, _ -> userId }
            .flatMapLatest { userId ->
                if (userId == null) return@flatMapLatest flowOf(null)
                repository.angelitoRepository.observeUserGroups(userId)
                    .map<List<AngelitoGroup>, List<AngelitoGroup>?> { it }
                    // Otro usuario: no mostrar los grupos del anterior mientras carga
                    .onStart { if (userId != lastGroupsUserId) emit(null) }
                    .onEach { groups ->
                        if (groups != null) {
                            lastGroupsUserId = userId
                            lastGroups = groups
                            _isRefreshingGroups.value = false
                            rememberGroupsSeen(groups, replaceAll = true)
                        }
                    }
                    .catch { error ->
                        _isRefreshingGroups.value = false
                        _uiState.value = GroupUiState.Error(error.message ?: "Error al cargar grupos")
                        emit(lastGroups)
                    }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val userGroups: StateFlow<List<AngelitoGroup>> = userGroupsState
        .map { it.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val currentGroupId = MutableStateFlow<String?>(null)

    /** Grupo abierto en vivo. null = cargando o el grupo ya no existe. */
    val currentGroup: StateFlow<AngelitoGroup?> = currentGroupId
        .flatMapLatest { groupId ->
            if (groupId == null) return@flatMapLatest flowOf(null)
            repository.angelitoRepository.observeGroup(groupId)
                .onEach { group ->
                    if (group != null) {
                        rememberGroupsSeen(listOf(group), replaceAll = false)
                        completeMemberNames(group)
                        syncInviteCode(group)
                    }
                }
                .catch { error ->
                    // Sin permiso = ya no soy miembro (me sacaron) o el grupo no existe:
                    // null hace que el detalle vuelva a la lista [E-02]
                    if (error is FirebaseFirestoreException &&
                        error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                    ) {
                        emit(null)
                    } else {
                        _uiState.value = GroupUiState.Error(error.message ?: "Error al cargar grupo")
                    }
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Nombres leídos de users/ para grupos viejos sin memberNames (uid -> User). */
    private val fallbackMembers = MutableStateFlow<Map<String, User>>(emptyMap())
    private val namesRequested = mutableSetOf<String>()

    /**
     * Miembros del grupo abierto, en el orden de members, con los nombres de memberNames:
     * 0 lecturas extra. Solo los que faltan en grupos viejos se leen de users/. [P-01]
     */
    val groupMembers: StateFlow<List<User>> = combine(currentGroup, fallbackMembers) { group, fallback ->
        group?.members?.map { id ->
            group.memberNames[id]
                ?.let { name -> User(userId = id, name = name, isAnonymized = name.isEmpty()) }
                ?: fallback[id]
                ?: User(userId = id, name = "…") // mientras se lee su nombre
        }.orEmpty()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * Migración de grupos viejos al abrirlos: lee solo los nombres que faltan y los guarda
     * en memberNames. El admin completa todos; los demás, solo el suyo (reglas). [P-01]
     */
    private fun completeMemberNames(group: AngelitoGroup) {
        val missing = group.members.filter { it !in group.memberNames && it !in namesRequested }
        if (missing.isEmpty()) return
        namesRequested += missing

        viewModelScope.launch {
            repository.angelitoRepository.getGroupMembers(missing).onSuccess { users ->
                fallbackMembers.value = fallbackMembers.value + users.associateBy { it.userId }

                val myId = firebaseAuth.currentUser?.uid ?: return@onSuccess
                val toWrite = users
                    .filter { group.adminId == myId || it.userId == myId }
                    .filter { it.isAnonymized || it.name.isNotBlank() }
                    .associate { it.userId to if (it.isAnonymized) "" else it.name }

                repository.angelitoRepository.fillMemberNames(group.groupId, toWrite)
                    .onFailure { Log.w("GroupViewModel", "No se pudo completar memberNames", it) }
            }
        }
    }

    // ====================================================================
    // Códigos de invitación [E-02, E-06, E-14]
    // ====================================================================

    private val inviteCodeRequested = mutableSetOf<String>()

    /**
     * Solo en la app del admin, cada vez que llega el grupo:
     * - Grupo viejo sin código: lo crea (una vez por sesión). [E-02]
     * - Si cambió algo de la vista previa (nombre, fecha, miembros, abierto/cerrado),
     *   la actualiza. Compara con lo último escrito en el teléfono: 0 lecturas. [E-06]
     */
    private fun syncInviteCode(group: AngelitoGroup) {
        val myId = firebaseAuth.currentUser?.uid ?: return
        if (group.adminId != myId) return

        if (group.inviteCode.isBlank()) {
            if (!inviteCodeRequested.add(group.groupId)) return
            viewModelScope.launch {
                repository.angelitoRepository.createOrRotateInviteCode(group.groupId, myId, rotate = false)
                    .onFailure {
                        inviteCodeRequested.remove(group.groupId)
                        Log.w("GroupViewModel", "No se pudo crear el código de invitación", it)
                    }
            }
            return
        }

        val preview = InvitePreview.from(group)
        val hash = preview.hashCode().toString()
        if (preferencesManager.getInvitePreviewHash(group.inviteCode) == hash) return
        viewModelScope.launch {
            repository.angelitoRepository.updateInvitePreview(group.inviteCode, preview)
                .onSuccess { preferencesManager.setInvitePreviewHash(group.inviteCode, hash) }
                .onFailure { Log.w("GroupViewModel", "No se pudo actualizar la vista previa", it) }
        }
    }

    /** Generar un código nuevo: el anterior deja de funcionar. [E-14] */
    fun regenerateInviteCode(groupId: String, adminId: String) {
        viewModelScope.launch {
            _uiState.value = GroupUiState.Loading
            repository.angelitoRepository.createOrRotateInviteCode(groupId, adminId, rotate = true)
                .onSuccess { code -> _uiState.value = GroupUiState.InviteCodeRegenerated(code) }
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: "No se pudo generar el código")
                }
        }
    }

    private val _joinPreview = MutableStateFlow<JoinPreviewState>(JoinPreviewState.Idle)
    val joinPreview: StateFlow<JoinPreviewState> = _joinPreview.asStateFlow()

    /** Vista previa del grupo con el código (1 lectura). [E-06] */
    fun loadJoinPreview(code: String) {
        _joinPreview.value = JoinPreviewState.Loading(code)
        viewModelScope.launch {
            repository.angelitoRepository.getInvitePreview(code)
                .onSuccess { preview ->
                    _joinPreview.value =
                        if (preview == null) JoinPreviewState.NotFound(code)
                        else JoinPreviewState.Found(code, preview)
                }
                .onFailure { error ->
                    _joinPreview.value = JoinPreviewState.Failed(
                        code, error.message ?: "No se pudo buscar el código"
                    )
                }
        }
    }

    fun clearJoinPreview() {
        _joinPreview.value = JoinPreviewState.Idle
    }

    /** Unirse con el código de la vista previa. [E-02] */
    fun joinWithCode(code: String, groupId: String, userId: String) {
        viewModelScope.launch {
            _uiState.value = GroupUiState.Loading
            repository.angelitoRepository.joinWithCode(code, groupId, userId)
                .onSuccess {
                    notificationManager.subscribeToGroup(groupId)
                    _joinPreview.value = JoinPreviewState.Idle
                    _uiState.value = GroupUiState.JoinedGroup(groupId)
                }
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: "No se pudo unir al grupo")
                }
        }
    }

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
        val group = currentGroup.value?.takeIf { it.groupId == groupId } ?: return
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
                    // Código de invitación desde el principio [E-02]; si falla, se crea al abrir el grupo
                    repository.angelitoRepository.createOrRotateInviteCode(groupId, adminId, rotate = false)
                    _uiState.value = GroupUiState.GroupCreated(groupId)
                    loadUserGroups(adminId)
                }
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: "Error desconocido")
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

            repository.angelitoRepository.getMyAssignment(groupId, userId, currentGroup.value)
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
     * Escuchar los grupos del usuario. Llamarla de nuevo con el mismo usuario no hace nada:
     * la lista ya se actualiza sola. [G-09]
     */
    fun loadUserGroups(userId: String) {
        groupsUserId.value = userId
    }

    /** Deslizar para refrescar: reinicia la escucha (1 lectura por grupo). [G-09] */
    fun refreshGroups() {
        if (groupsUserId.value == null) return
        _isRefreshingGroups.value = true
        groupsRefresh.value++
    }

    /**
     * Escuchar un grupo. Llamarla de nuevo con el mismo grupo no hace nada:
     * el detalle ya se actualiza solo. [G-09]
     */
    fun loadGroupDetails(groupId: String) {
        currentGroupId.value = groupId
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
            val anonymizedIds = groupMembers.value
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

/** Pantalla de unirse: estado de la vista previa del código. [E-05, E-06] */
sealed class JoinPreviewState {
    object Idle : JoinPreviewState()
    data class Loading(val code: String) : JoinPreviewState()
    data class Found(val code: String, val preview: InvitePreview) : JoinPreviewState()
    data class NotFound(val code: String) : JoinPreviewState()
    data class Failed(val code: String, val message: String) : JoinPreviewState()
}

sealed class GroupUiState {
    object Initial : GroupUiState()
    object Loading : GroupUiState()
    data class GroupCreated(val groupId: String) : GroupUiState()
    object MemberRemoved : GroupUiState()
    data class GroupLockToggled(val isLocked: Boolean) : GroupUiState()
    // Sin las asignaciones: el admin no debe verlas [S-03]
    object DrawCompleted : GroupUiState()
    data class DrawDissolved(val result: DissolveDrawResult) : GroupUiState()
    data class InviteCodeRegenerated(val code: String) : GroupUiState()
    data class JoinedGroup(val groupId: String) : GroupUiState()
    object GroupUpdated : GroupUiState()
    data class AssignmentRetrieved(val receiver: User?) : GroupUiState()
    object GroupDeleted : GroupUiState()
    data class Error(val message: String) : GroupUiState()
}