package com.jbncode.angelitord.viewmodel

import android.content.Context
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jbncode.angelitord.R
import com.jbncode.angelitord.models.AcceptProgress
import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.EventLocation
import com.jbncode.angelitord.models.InvitePreview
import com.jbncode.angelitord.models.JoinRequest
import com.jbncode.angelitord.models.JoinRequestStatus
import com.jbncode.angelitord.models.MyJoinRequest
import com.jbncode.angelitord.models.MyRequestState
import com.jbncode.angelitord.models.User
import com.jbncode.angelitord.repository.ACCEPT_BATCH_SIZE
import com.jbncode.angelitord.repository.AdminLeaveResult
import com.jbncode.angelitord.repository.DissolveDrawResult
import com.jbncode.angelitord.repository.UnitOfWork
import com.jbncode.angelitord.notifications.EventReminderScheduler
import com.jbncode.angelitord.utils.GroupNotices
import com.jbncode.angelitord.utils.GroupNoticeTracker
import com.jbncode.angelitord.utils.NotificationManagerHelper
import com.jbncode.angelitord.utils.PreferencesManager
import com.jbncode.angelitord.utils.nextYearCopy
import com.jbncode.angelitord.utils.DEFAULT_CURRENCY
import com.jbncode.angelitord.utils.currencyCode
import com.jbncode.angelitord.utils.zone
import java.time.ZoneId
import com.jbncode.angelitord.utils.RepairResult
import com.jbncode.angelitord.utils.MAX_BLOCKED
import com.jbncode.angelitord.utils.RetryGate
import com.jbncode.angelitord.utils.needsCycleRepair
import com.jbncode.angelitord.utils.detectDrawChanges
import com.jbncode.angelitord.utils.drawKey
import com.jbncode.angelitord.utils.toDrawState
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import com.jbncode.angelitord.utils.AdClock
import com.jbncode.angelitord.utils.isArchived
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class GroupViewModel @Inject constructor(
    private val repository: UnitOfWork,
    private val notificationManager: NotificationManagerHelper,
    private val preferencesManager: PreferencesManager,
    private val noticeTracker: GroupNoticeTracker,
    private val firebaseAuth: FirebaseAuth,
    @param:ApplicationContext private val context: Context,
    private val reminders: EventReminderScheduler
) : ViewModel() {
    /** Textos en strings.xml [UI-07] */
    private fun str(@StringRes id: Int): String = context.getString(id)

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

    /**
     * Los últimos grupos que ya llegó a recibir la lista (en memoria), o null si todavía no hay.
     * Para las cifras del perfil: no abre otra escucha ni hace lecturas. [P-03]
     */
    val knownUserGroups: List<AngelitoGroup>?
        get() = lastGroups.takeIf { lastGroupsUserId != null && lastGroupsUserId == firebaseAuth.currentUser?.uid }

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
                            forgetAcceptedRequests(userId, groups)
                            // Recordatorios del evento con la lista completa: si salí del
                            // grupo, me sacaron o se eliminó, se cancelan; si cambió la
                            // fecha, se reprograman. 0 lecturas [N-08]
                            reminders.sync(userId, groups)
                        }
                    }
                    .catch { error ->
                        _isRefreshingGroups.value = false
                        val sessionEnded = firebaseAuth.currentUser?.uid != userId
                        //_uiState.value = GroupUiState.Error(error.message ?: str(R.string.error_load_groups))
                        //emit(lastGroups)
                        if (sessionEnded) {
                            emit(null)
                        } else {
                            Log.w("GroupViewModel", "No se pudieron cargar los grupos", error)
                            _uiState.value = GroupUiState.Error(str(R.string.error_load_groups))
                            emit(lastGroups)
                        }
                    }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val userGroups: StateFlow<List<AngelitoGroup>> = userGroupsState
        .map { it.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ---- Archivados [R-48] ----
    // Nada se pide hasta que la persona abre la sección. Lectura única de 10 en 10 (caché
    // primero), no en vivo.

    private val _archivedGroups = MutableStateFlow(ArchivedGroupsState())
    val archivedGroups: StateFlow<ArchivedGroupsState> = _archivedGroups.asStateFlow()
    private var archivedUserId: String? = null
    private var archivedLast: DocumentSnapshot? = null
    private var archivedNow = 0L

    /** Primera página (si todavía no se pidió) o, con [more], la siguiente ("Ver más"). */
    fun loadArchived(more: Boolean = false) {
        val userId = groupsUserId.value ?: return
        if (archivedUserId != userId) resetArchived(userId)
        val state = _archivedGroups.value
        if (state.loading) return
        if (more && !state.hasMore) return
        if (!more && (state.loaded || state.error)) return
        if (!more) archivedNow = AdClock.now().wall
        _archivedGroups.value = state.copy(loading = true, error = false)
        viewModelScope.launch {
            repository.angelitoRepository.getArchivedGroups(userId, archivedNow, if (more) archivedLast else null)
                .onSuccess { page ->
                    if (archivedUserId != userId) return@onSuccess
                    if (page.last != null) archivedLast = page.last
                    _archivedGroups.update {
                        it.copy(
                            groups = (it.groups + page.groups).distinctBy { group -> group.groupId },
                            loaded = true,
                            loading = false,
                            hasMore = page.hasMore
                        )
                    }
                }
                .onFailure { error ->
                    Log.w("GroupViewModel", "No se pudieron leer los archivados", error)
                    _archivedGroups.update { it.copy(loading = false, error = true) }
                }
        }
    }

    // ---- Buscador de Mis grupos [R-50] ----
    // Archivados que ya están en la caché del teléfono (0 lecturas), para buscar también entre
    // ellos sin preguntar al servidor por cada letra. Solo del usuario actual.
    private val _cachedArchived = MutableStateFlow<Pair<String, List<AngelitoGroup>>?>(null)
    val cachedArchivedForSearch: StateFlow<List<AngelitoGroup>> =
        combine(_cachedArchived, groupsUserId) { cached, userId ->
            cached?.takeIf { it.first == userId }?.second.orEmpty()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Al abrir el buscador: los archivados de la caché (Source.CACHE, nunca el servidor). */
    fun loadCachedArchivedForSearch() {
        val userId = groupsUserId.value ?: return
        viewModelScope.launch {
            repository.angelitoRepository.getCachedArchivedGroups(userId, AdClock.now().wall)
                .onSuccess { groups -> _cachedArchived.value = userId to groups }
                .onFailure { Log.w("GroupViewModel", "Sin archivados en la caché", it) }
        }
    }

    /** "Reintentar" después de un error al leer los archivados. */
    fun retryArchived() {
        _archivedGroups.update { it.copy(error = false) }
        loadArchived(more = _archivedGroups.value.loaded)
    }

    private fun resetArchived(userId: String?) {
        archivedUserId = userId
        archivedLast = null
        _archivedGroups.value = ArchivedGroupsState()
    }

    /**
     * Pasar a Archivados un grupo completado o vencido sin sortear [R-48]. Cambia para todos
     * los miembros; la lista en vivo trae el cambio sola.
     */
    fun archiveGroup(groupId: String) {
        viewModelScope.launch {
            repository.angelitoRepository.archiveGroup(groupId)
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: str(R.string.error_archive_group))
                }
        }
    }

    /**
     * Grupos ACTIVOS que organizo, con la lista que ya llegó: 0 lecturas [R-47, R-48]. Los
     * archivados, los de otros y los que vencieron mientras la lista estaba abierta no cuentan.
     */
    fun activeOrganizedCount(): Int {
        val userId = firebaseAuth.currentUser?.uid ?: return 0
        val now = System.currentTimeMillis()
        return (knownUserGroups ?: return 0).count { it.adminId == userId && !it.isArchived(now) }
    }

    private val currentGroupId = MutableStateFlow<String?>(null)
    private val groupReload = MutableStateFlow(0)

    /** Grupo que se quiso abrir y no existe o ya no soy miembro: el detalle vuelve a la lista. [N-09] */
    private val _unavailableGroupId = MutableStateFlow<String?>(null)
    val unavailableGroupId: StateFlow<String?> = _unavailableGroupId.asStateFlow()

    /** Grupo de la notificación que tocó el usuario, hasta que se abre. [N-09] */
    private val _notificationGroupId = MutableStateFlow<String?>(null)
    val notificationGroupId: StateFlow<String?> = _notificationGroupId.asStateFlow()

    fun openFromNotification(groupId: String?) {
        _notificationGroupId.value = groupId
    }

    /** Grupo abierto en vivo. null = cargando o el grupo ya no existe. */
    val currentGroup: StateFlow<AngelitoGroup?> = combine(currentGroupId, groupReload) { id, _ -> id }
        .flatMapLatest { groupId ->
            if (groupId == null) return@flatMapLatest flowOf(null)
            repository.angelitoRepository.observeGroup(groupId)
                .onEach { group ->
                    _unavailableGroupId.value = if (group == null) groupId else null
                    if (group != null) {
                        rememberGroupsSeen(listOf(group), replaceAll = false)
                        completeMemberNames(group)
                        syncInviteCode(group)
                        repairCycleIfNeeded(group)
                    }
                }
                .catch { error ->
                    // Sin permiso = ya no soy miembro (me sacaron) o el grupo no existe:
                    // null hace que el detalle vuelva a la lista [E-02]
                    if (error is FirebaseFirestoreException &&
                        error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                    ) {
                        _unavailableGroupId.value = groupId
                        emit(null)
                    } else {
                        _uiState.value = GroupUiState.Error(error.message ?: str(R.string.error_load_group))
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
    private val previewInFlight = mutableSetOf<String>()

    /**
     * Escrituras automáticas que salen con cada cambio del grupo (código, vista previa,
     * reparar el sorteo): si fallan, se reintentan con espera creciente y tope, nunca en
     * cada cambio del grupo. [R-42]
     */
    private val autoWrites = RetryGate()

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
            val key = "code:${group.groupId}"
            if (!autoWrites.canTry(key) || !inviteCodeRequested.add(group.groupId)) return
            viewModelScope.launch {
                repository.angelitoRepository.createOrRotateInviteCode(group.groupId, myId, rotate = false)
                    .onSuccess { autoWrites.succeeded(key) }
                    .onFailure {
                        inviteCodeRequested.remove(group.groupId)
                        autoWrites.failed(key)
                        Log.w("GroupViewModel", "No se pudo crear el código de invitación", it)
                    }
            }
            return
        }

        val preview = InvitePreview.from(group)
        val hash = preview.hashCode().toString()
        if (preferencesManager.getInvitePreviewHash(group.inviteCode) == hash) return
        val key = "preview:${group.inviteCode}"
        if (!autoWrites.canTry(key) || !previewInFlight.add(key)) return
        viewModelScope.launch {
            repository.angelitoRepository.updateInvitePreview(group.inviteCode, preview)
                .onSuccess {
                    preferencesManager.setInvitePreviewHash(group.inviteCode, hash)
                    autoWrites.succeeded(key)
                }
                .onFailure {
                    autoWrites.failed(key)
                    Log.w("GroupViewModel", "No se pudo actualizar la vista previa", it)
                }
            previewInFlight.remove(key)
        }
    }

    /** Generar un código nuevo: el anterior deja de funcionar. [E-14] */
    fun regenerateInviteCode(groupId: String, adminId: String) {
        viewModelScope.launch {
            _uiState.value = GroupUiState.Loading
            repository.angelitoRepository.createOrRotateInviteCode(groupId, adminId, rotate = true)
                .onSuccess { code -> _uiState.value = GroupUiState.InviteCodeRegenerated(code) }
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: str(R.string.error_generate_code))
                }
        }
    }

    /**
     * Código de un enlace de invitación que todavía no se ha abierto. [E-03]
     * Se guarda aquí para que sobreviva si la persona primero tiene que iniciar sesión.
     */
    private val _linkInviteCode = MutableStateFlow<String?>(null)
    val linkInviteCode: StateFlow<String?> = _linkInviteCode.asStateFlow()

    fun openInviteLink(code: String) {
        _linkInviteCode.value = code
    }

    fun consumeInviteLink() {
        _linkInviteCode.value = null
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
                        code, error.message ?: str(R.string.error_find_code)
                    )
                }
        }
    }

    fun clearJoinPreview() {
        _joinPreview.value = JoinPreviewState.Idle
    }

    // ====================================================================
    // Solicitudes de entrada [E-07 a E-12, N-04, N-05]
    // ====================================================================

    /** Solicitar entrar al grupo de la vista previa. El admin decide. [E-07] */
    fun requestToJoin(code: String, preview: InvitePreview, userId: String) {
        if (lastGroups.any { it.groupId == preview.groupId }) {
            _uiState.value = GroupUiState.AlreadyMember(preview.groupId)
            return
        }
        viewModelScope.launch {
            _uiState.value = GroupUiState.Loading
            repository.angelitoRepository.requestToJoin(code, preview.groupId, userId)
                .onSuccess {
                    preferencesManager.addMyJoinRequest(userId, preview.groupId, preview.groupName)
                    myLocalRequests.value = preferencesManager.getMyJoinRequests(userId)
                    _joinPreview.value = JoinPreviewState.Idle
                    _uiState.value = GroupUiState.JoinRequestSent
                }
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: str(R.string.error_send_request))
                }
        }
    }

    /** Solicitudes que mandé desde este teléfono: groupId -> nombre del grupo. */
    private val myLocalRequests = MutableStateFlow<Map<String, String>>(emptyMap())

    /**
     * Mis solicitudes, en vivo, para la pantalla principal. [E-08, N-05]
     * 1 lectura por solicitud; 0 si no hay ninguna.
     */
    val myJoinRequests: StateFlow<List<MyJoinRequest>> =
        combine(groupsUserId, myLocalRequests) { userId, requests -> userId to requests }
            .flatMapLatest { (userId, requests) ->
                if (userId == null || requests.isEmpty()) return@flatMapLatest flowOf(emptyList())
                combine(requests.map { (groupId, name) -> observeMyRequest(userId, groupId, name) }) {
                    it.toList()
                }
            }
            // Aceptada = el grupo ya está en mi lista
            .combine(userGroups) { requests, groups ->
                requests.filter { request -> groups.none { it.groupId == request.groupId } }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun observeMyRequest(userId: String, groupId: String, groupName: String) =
        repository.angelitoRepository.observeMyJoinRequest(groupId, userId)
            .map { request ->
                val state = when (request?.status) {
                    JoinRequestStatus.PENDING -> MyRequestState.WAITING
                    JoinRequestStatus.REJECTED -> MyRequestState.REJECTED
                    null -> MyRequestState.CANCELLED
                }
                // Ya lo vio en la app: la revisión periódica no lo repite
                if (state == MyRequestState.REJECTED) {
                    preferencesManager.markRejectionSeen(userId, groupId)
                }
                MyJoinRequest(groupId, groupName, state)
            }
            .onStart { emit(MyJoinRequest(groupId, groupName, MyRequestState.WAITING)) }
            .catch { Log.w("GroupViewModel", "No se pudo leer la solicitud", it) }

    /** Los grupos que ya aparecen en mi lista dejaron de ser solicitudes. */
    private fun forgetAcceptedRequests(userId: String, groups: List<AngelitoGroup>) {
        val saved = preferencesManager.getMyJoinRequests(userId)
        val accepted = groups.map { it.groupId }.filter { it in saved }.toSet()
        if (accepted.isNotEmpty()) {
            preferencesManager.removeMyJoinRequests(userId, accepted)
            viewModelScope.launch {
                accepted.forEach { runCatching { notificationManager.subscribeToGroup(it) } }
            }
        }
        myLocalRequests.value = saved - accepted
    }

    /** Cancelar mi solicitud o quitar de la lista una rechazada o cancelada. [E-08] */
    fun cancelMyRequest(groupId: String) {
        val userId = firebaseAuth.currentUser?.uid ?: return
        viewModelScope.launch {
            repository.angelitoRepository.cancelJoinRequest(groupId, userId)
                .onSuccess {
                    preferencesManager.removeMyJoinRequests(userId, setOf(groupId))
                    myLocalRequests.value = preferencesManager.getMyJoinRequests(userId)
                }
                .onFailure { Log.w("GroupViewModel", "No se pudo cancelar la solicitud", it) }
        }
    }

    /**
     * Solicitudes pendientes del grupo abierto, solo para su admin. [E-09]
     * Solo escucha si el grupo dice que hay alguna: 0 lecturas si no hay.
     */
    val joinRequests: StateFlow<List<JoinRequest>> = currentGroup
        .map { group ->
            group?.takeIf {
                it.adminId == firebaseAuth.currentUser?.uid && it.pendingRequests.isNotEmpty()
            }?.groupId
        }
        .distinctUntilChanged()
        .flatMapLatest { groupId ->
            if (groupId == null) return@flatMapLatest flowOf(emptyList())
            repository.angelitoRepository.observeJoinRequests(groupId)
                .onStart { emit(emptyList()) }
                .catch { Log.w("GroupViewModel", "No se pudieron leer las solicitudes", it) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * uid de las personas con una operación en curso (aceptar, rechazar, bloquear, expulsar).
     * Su fila muestra un indicador en lugar de los botones, y un segundo toque no hace nada. [R-27]
     */
    private val _processingIds = MutableStateFlow<Set<String>>(emptySet())
    val processingIds: StateFlow<Set<String>> = _processingIds.asStateFlow()

    /** Progreso de "Aceptar todas"; null si no está en curso. [R-27] */
    private val _acceptProgress = MutableStateFlow<AcceptProgress?>(null)
    val acceptProgress: StateFlow<AcceptProgress?> = _acceptProgress.asStateFlow()

    /** Marca los uid como en proceso; devuelve false si alguno ya lo estaba (doble toque). */
    private fun startProcessing(ids: Set<String>): Boolean {
        var started = false
        _processingIds.update { current ->
            started = current.none { it in ids }
            if (started) current + ids else current
        }
        return started
    }

    private fun stopProcessing(ids: Collection<String>) {
        _processingIds.update { it - ids.toSet() }
    }

    /**
     * Aceptar una o varias solicitudes. [E-09, R-27]
     * En transacciones de hasta [ACCEPT_BATCH_SIZE] personas (el grupo se lee una vez por
     * transacción). Si una falla, sigue con las demás y al final dice cuáles no y por qué.
     */
    fun acceptRequests(groupId: String, requests: List<JoinRequest>) {
        val adminId = firebaseAuth.currentUser?.uid ?: return
        if (_acceptProgress.value != null) return
        val toAccept = requests.distinctBy { it.userId }
            .filter { it.userId !in _processingIds.value }
        if (toAccept.isEmpty() || !startProcessing(toAccept.map { it.userId }.toSet())) return

        val isBulk = toAccept.size > 1
        viewModelScope.launch {
            var accepted = 0
            var done = 0
            val failures = mutableListOf<AcceptFailure>()
            try {
                toAccept.chunked(ACCEPT_BATCH_SIZE).forEach { chunk ->
                    if (isBulk) _acceptProgress.value = AcceptProgress(done + chunk.size, toAccept.size)
                    repository.angelitoRepository.acceptJoinRequests(groupId, chunk, adminId)
                        .onSuccess { result ->
                            accepted += result.accepted.size
                            chunk.filter { it.userId in result.skipped }.forEach {
                                failures += AcceptFailure(it.name, result.skipped.getValue(it.userId))
                            }
                        }
                        .onFailure { error ->
                            val reason = error.message ?: str(R.string.error_accept_request)
                            chunk.forEach { failures += AcceptFailure(it.name, reason) }
                        }
                    done += chunk.size
                    stopProcessing(chunk.map { it.userId })
                }
            } finally {
                stopProcessing(toAccept.map { it.userId })
                _acceptProgress.value = null
            }
            _uiState.value = GroupUiState.RequestsAccepted(accepted, failures)
        }
    }

    /** Rechazar una solicitud y, si se pide, bloquear a la persona. [E-09, E-10, R-27] */
    fun rejectRequest(groupId: String, request: JoinRequest, block: Boolean) {
        // Lista de bloqueados llena: igual en firestore.rules (adminListsOk) [R-42]
        val blocked = currentGroup.value?.takeIf { it.groupId == groupId }?.blocked.orEmpty()
        if (block && blocked.size >= MAX_BLOCKED && request.userId !in blocked) {
            _uiState.value = GroupUiState.Error(context.getString(R.string.repo_blocked_full, MAX_BLOCKED))
            return
        }
        if (_acceptProgress.value != null || !startProcessing(setOf(request.userId))) return
        viewModelScope.launch {
            try {
                repository.angelitoRepository.rejectJoinRequest(groupId, request, block)
                    .onFailure { error ->
                        _uiState.value = GroupUiState.Error(error.message ?: str(R.string.error_reject_request))
                    }
            } finally {
                stopProcessing(listOf(request.userId))
            }
        }
    }

    /** Permitir que una persona bloqueada vuelva a solicitar entrada. [E-10] */
    fun unblockUser(groupId: String, userId: String) {
        viewModelScope.launch {
            repository.angelitoRepository.unblockUser(groupId, userId)
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: str(R.string.error_unblock))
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

        // Grupos que acabo de recibir: "Ahora administras este grupo" [N-07]
        preferencesManager.recordAdminGroups(
            userId, previous.keys, groups.associate { it.groupId to (it.adminId == userId) }, replaceAll
        )

        // Cambios después del sorteo [G-05] y grupos eliminados [G-07]
        val leaving = leavingGroups.toSet()
        if (replaceAll) leavingGroups.retainAll(groups.map { it.groupId }.toSet())
        viewModelScope.launch {
            noticeTracker.update(userId, groups, isFullList = replaceAll, leaving = leaving)
            _groupNotices.value = preferencesManager.getGroupNotices(userId)
        }

        // Solicitudes que el admin ya vio en el contador [N-04]
        val requests = groups.filter { it.adminId == userId }
            .associate { it.groupId to it.pendingRequests }
        val known = preferencesManager.getKnownRequests(userId).mapValues { it.value.toList() }
        preferencesManager.saveKnownRequests(userId, if (replaceAll) requests else known + requests)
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
        eventTime: Int? = null,
        description: String = "",
        locationName: String = "", // Nombre del lugar (ej: "Casa de Juan")
        locationLatitude: Double? = null, // Latitud para el mapa
        locationLongitude: Double? = null, // Longitud para el mapa
        locationAddress: String = "", // Dirección exacta del lugar
        locationPlaceName: String = "", // URL de la imagen del lugar
        isRepeat: Boolean = false,
        currency: String = DEFAULT_CURRENCY, // [R-32]
        timeZone: String = ZoneId.systemDefault().id, // zona del evento [R-33]
    ) {
        viewModelScope.launch {
            _uiState.value = GroupUiState.Loading

            repository.angelitoRepository.createGroup(
                groupName, adminId, budget, eventDate, eventTime, description, locationName,
                locationLatitude, locationLongitude, locationAddress, locationPlaceName, currency, timeZone
            )
                .onSuccess { groupId ->
                    notificationManager.subscribeToGroup(groupId)
                    // Código de invitación desde el principio [E-02]; si falla, se crea al abrir el grupo
                    repository.angelitoRepository.createOrRotateInviteCode(groupId, adminId, rotate = false)
                    _uiState.value = if (isRepeat) GroupUiState.GroupRepeated(groupId)
                    else GroupUiState.GroupCreated(groupId)
                    loadUserGroups(adminId)
                }
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: str(R.string.error_unknown))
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
        // Doble toque: la fila ya está en proceso [R-27]
        if (!startProcessing(setOf(userId))) return
        if (userId == requesterId) leavingGroups += groupId
        viewModelScope.launch {
            _uiState.value = GroupUiState.Loading

            try {
                repository.angelitoRepository.removeMemberFromGroup(groupId, userId, requesterId)
                    .onSuccess {
                        notificationManager.unsubscribeFromGroup(groupId)
                        _uiState.value = GroupUiState.MemberRemoved
                        loadGroupDetails(groupId)
                    }
                    .onFailure { error ->
                        leavingGroups -= groupId
                        _uiState.value = GroupUiState.Error(error.message ?: str(R.string.error_remove_member))
                    }
            } finally {
                stopProcessing(listOf(userId))
            }
        }
    }

    /** Grupos que yo mismo estoy dejando o eliminando: no avisar que desaparecieron. [G-07] */
    private val leavingGroups = mutableSetOf<String>()

    /** Avisos por mostrar en la lista y el detalle. [G-05, G-07, N-07] */
    private val _groupNotices = MutableStateFlow(GroupNotices())
    val groupNotices: StateFlow<GroupNotices> = _groupNotices.asStateFlow()

    fun dismissNotices(groupId: String) {
        val userId = firebaseAuth.currentUser?.uid ?: return
        preferencesManager.dismissGroupNotices(userId, groupId)
        _groupNotices.value = preferencesManager.getGroupNotices(userId)
    }

    /** Guardar mi lista de deseos en el grupo. El cambio llega solo, en vivo. [A-02] */
    fun saveWishlist(groupId: String, text: String) {
        val userId = firebaseAuth.currentUser?.uid ?: return
        viewModelScope.launch {
            repository.angelitoRepository.saveWishlist(groupId, userId, text)
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: str(R.string.error_save_wishlist))
                }
        }
    }

    /** Pasar la administración a otro miembro. [M-06] */
    fun transferAdmin(groupId: String, newAdminId: String) {
        val adminId = firebaseAuth.currentUser?.uid ?: return
        viewModelScope.launch {
            _uiState.value = GroupUiState.Loading
            repository.angelitoRepository.transferAdmin(groupId, adminId, newAdminId)
                .onSuccess { _uiState.value = GroupUiState.AdminTransferred }
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: str(R.string.error_transfer_admin))
                }
        }
    }

    /**
     * Reclamar la administración si el admin no abre la app. [M-10]
     * Al lograrlo, el aviso "Ahora administras este grupo" aparece solo.
     */
    fun claimAdmin(group: AngelitoGroup) {
        val userId = firebaseAuth.currentUser?.uid ?: return
        viewModelScope.launch {
            _uiState.value = GroupUiState.Loading
            repository.angelitoRepository.claimAdmin(group, userId)
                .onSuccess { _uiState.value = GroupUiState.Initial }
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: str(R.string.error_claim_admin))
                }
        }
    }

    /** El admin sale; newAdminId null = pasa al miembro más antiguo. [M-07, M-08, M-09] */
    fun leaveAsAdmin(groupId: String, newAdminId: String?) {
        val adminId = firebaseAuth.currentUser?.uid ?: return
        leavingGroups += groupId
        viewModelScope.launch {
            _uiState.value = GroupUiState.Loading
            repository.angelitoRepository.leaveAsAdmin(groupId, adminId, newAdminId)
                .onSuccess { result ->
                    if (result == AdminLeaveResult.STAYED_IN_DRAW) {
                        leavingGroups -= groupId
                    } else {
                        runCatching { notificationManager.unsubscribeFromGroup(groupId) }
                    }
                    _uiState.value = when (result) {
                        AdminLeaveResult.LEFT -> GroupUiState.LeftGroup
                        AdminLeaveResult.STAYED_IN_DRAW -> GroupUiState.AdminTransferred
                        AdminLeaveResult.GROUP_DELETED -> GroupUiState.GroupDeleted
                    }
                }
                .onFailure { error ->
                    leavingGroups -= groupId
                    _uiState.value = GroupUiState.Error(error.message ?: str(R.string.error_leave_group))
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
                    _uiState.value = GroupUiState.Error(error.message ?: str(R.string.error_toggle_lock))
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
                    _uiState.value = GroupUiState.Error(error.message ?: str(R.string.error_draw))
                }
        }
    }

    // ---- Cuenta eliminada después del sorteo [R-21] ----

    /** groupId -> mi angelito cambió (Changed) o no se pudo reparar solo (Stuck). */
    private val _cycleNotices = MutableStateFlow<Map<String, RepairResult>>(emptyMap())
    val cycleNotices: StateFlow<Map<String, RepairResult>> = _cycleNotices.asStateFlow()

    /** Grupos ya revisados en esta sesión: la lectura de mi asignación se hace una sola vez. */
    private val repairChecked = mutableSetOf<String>()

    /**
     * Si a quien le regalo eliminó su cuenta, ahora le regalo a quien le regalaba esa persona.
     * Solo si el grupo tiene "Usuario eliminado" (si no, 0 lecturas).
     */
    private fun repairCycleIfNeeded(group: AngelitoGroup) {
        val userId = firebaseAuth.currentUser?.uid ?: return
        _cycleNotices.value = preferencesManager.getCycleNotices(userId)
        if (!group.needsCycleRepair(userId)) return
        if (!autoWrites.canTry("repair:${group.groupId}") || !repairChecked.add(group.groupId)) return
        viewModelScope.launch { runCycleRepair(group, userId) }
    }

    private suspend fun runCycleRepair(group: AngelitoGroup, userId: String) {
        repository.angelitoRepository.repairMyAssignment(group, userId)
            .onSuccess { result ->
                if (result != RepairResult.Unchanged) {
                    preferencesManager.setCycleNotice(userId, group.groupId, result)
                    _cycleNotices.value = preferencesManager.getCycleNotices(userId)
                }
            }
            // Sin conexión: se intenta otra vez más tarde, con espera creciente [R-42]
            .onFailure {
                repairChecked.remove(group.groupId)
                autoWrites.failed("repair:${group.groupId}")
            }
    }

    fun dismissCycleNotice(groupId: String) {
        val userId = firebaseAuth.currentUser?.uid ?: return
        preferencesManager.setCycleNotice(userId, groupId, null)
        _cycleNotices.value = preferencesManager.getCycleNotices(userId)
    }

    /**
     * Obtener mi asignación. Antes, si hace falta, reparar el ciclo [R-21]: nunca se muestra a
     * un "Usuario eliminado" como angelito.
     */
    fun getMyAssignment(groupId: String, userId: String) {
        viewModelScope.launch {
            _uiState.value = GroupUiState.Loading
            currentGroup.value?.takeIf { it.groupId == groupId && it.needsCycleRepair(userId) }?.let {
                repairChecked.add(groupId)
                runCycleRepair(it, userId)
            }

            repository.angelitoRepository.getMyAssignment(groupId, userId, currentGroup.value)
                .onSuccess { result ->
                    markDrawSeen(groupId)
                    _uiState.value = GroupUiState.AssignmentRetrieved(result.receiver, result.isFirstView)
                }
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: str(R.string.error_get_assignment))
                }
        }
    }

    // Consejos la primera vez que el admin entra a su grupo, una sola vez cada uno [T-02]
    val tipInviteSeen: Boolean get() = preferencesManager.tipInviteSeen
    val tipDrawSeen: Boolean get() = preferencesManager.tipDrawSeen
    fun markTipInviteSeen() { preferencesManager.tipInviteSeen = true }
    fun markTipDrawSeen() { preferencesManager.tipDrawSeen = true }

    /** "Solo organizo": el admin no participa en el sorteo. El grupo en vivo trae el cambio. [S-10] */
    fun setOrganizerOnly(groupId: String, adminId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.angelitoRepository.setOrganizerOnly(groupId, adminId, enabled)
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: str(R.string.error_draw_settings))
                }
        }
    }

    /** Agregar o quitar una pareja que no puede tocarse. [S-09] */
    fun setExclusion(groupId: String, adminId: String, a: String, b: String, excluded: Boolean) {
        viewModelScope.launch {
            repository.angelitoRepository.setExclusion(groupId, adminId, a, b, excluded)
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: str(R.string.error_draw_settings))
                }
        }
    }

    /** Revelar quién le regaló a quién (solo admin, desde el día del evento). [V-02] */
    fun revealGroup(groupId: String, adminId: String) {
        viewModelScope.launch {
            _uiState.value = GroupUiState.Loading
            repository.angelitoRepository.revealGroup(groupId, adminId)
                .onSuccess {
                    // El grupo en vivo trae el nuevo estado solo; la lista se pide al tocarla
                    _uiState.value = GroupUiState.GroupRevealed
                }
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: str(R.string.error_reveal))
                }
        }
    }

    /** Marcar como completado desde el día del evento [R-11]. El grupo en vivo trae el cambio. */
    fun markCompleted(groupId: String, adminId: String) {
        viewModelScope.launch {
            _uiState.value = GroupUiState.Loading
            repository.angelitoRepository.markCompleted(groupId, adminId)
                .onSuccess { _uiState.value = GroupUiState.GroupCompleted }
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: str(R.string.error_complete))
                }
        }
    }

    /**
     * "Repetir el próximo año" (diseño Etapa6): un grupo nuevo con el mismo nombre (con el
     * año siguiente si lo tenía), presupuesto, hora, descripción y lugar, y la fecha un año
     * después. Los miembros vuelven a entrar con el código nuevo: nadie se agrega a un
     * grupo sin pedirlo (E-07).
     */
    fun repeatNextYear(group: AngelitoGroup, adminId: String) {
        val next = nextYearCopy(group)
        createGroup(
            groupName = next.groupName,
            adminId = adminId,
            budget = next.budget,
            eventDate = next.eventDate,
            eventTime = next.eventTime,
            description = next.description,
            locationName = next.locationName,
            locationLatitude = next.locationLatitude,
            locationLongitude = next.locationLongitude,
            locationAddress = next.locationAddress,
            locationPlaceName = next.locationPlaceName,
            isRepeat = true,
            currency = next.currencyCode(), // la misma moneda del año anterior [R-32]
            timeZone = next.zone().id // y la misma zona del evento [R-33]
        )
    }

    private val _revealedList = MutableStateFlow<RevealedList?>(null)

    /** Lista completa de un grupo revelado; null hasta que alguien la pide. [V-02] */
    val revealedList: StateFlow<RevealedList?> = _revealedList.asStateFlow()

    /**
     * Leer la lista completa (1 lectura por miembro), solo cuando la persona la pide.
     * Si ya está cargada para este grupo no se vuelve a leer: el sorteo revelado no cambia.
     */
    fun loadRevealedList(groupId: String) {
        if (_revealedList.value?.groupId == groupId || _isLoadingRevealed.value) return
        _isLoadingRevealed.value = true
        viewModelScope.launch {
            repository.angelitoRepository.getRevealedAssignments(groupId)
                .onSuccess { _revealedList.value = RevealedList(groupId, it) }
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: str(R.string.error_load_reveal))
                }
            _isLoadingRevealed.value = false
        }
    }

    private val _isLoadingRevealed = MutableStateFlow(false)
    val isLoadingRevealed: StateFlow<Boolean> = _isLoadingRevealed.asStateFlow()

    /**
     * Escuchar los grupos del usuario. Llamarla de nuevo con el mismo usuario no hace nada:
     * la lista ya se actualiza sola. [G-09]
     */
    fun loadUserGroups(userId: String) {
        myLocalRequests.value = preferencesManager.getMyJoinRequests(userId)
        if (archivedUserId != userId) resetArchived(userId)
        groupsUserId.value = userId
    }

    /**
     * Deslizar para refrescar: reinicia la escucha (1 lectura por grupo). [G-09]
     * Los archivados ya cargados se vuelven a pedir desde la primera página (caché primero). [R-48]
     */
    fun refreshGroups() {
        if (groupsUserId.value == null) return
        _isRefreshingGroups.value = true
        groupsRefresh.value++
        if (_archivedGroups.value.loaded) {
            resetArchived(groupsUserId.value)
            loadArchived()
        }
    }

    /**
     * Escuchar un grupo. Llamarla de nuevo con el mismo grupo no hace nada:
     * el detalle ya se actualiza solo. [G-09]
     */
    fun loadGroupDetails(groupId: String) {
        // Antes no se pudo abrir: volver a intentar (quizás ya me aceptaron)
        if (_unavailableGroupId.value == groupId) {
            _unavailableGroupId.value = null
            groupReload.value++
        }
        currentGroupId.value = groupId
    }

    /**
     * Eliminar grupo (solo admin)
     */
    fun deleteGroup(groupId: String, userId: String) {
        leavingGroups += groupId
        viewModelScope.launch {
            _uiState.value = GroupUiState.Loading

            repository.angelitoRepository.deleteGroup(groupId, userId)
                .onSuccess {
                    _uiState.value = GroupUiState.GroupDeleted
                    loadUserGroups(userId) // Recargar lista de grupos
                }
                .onFailure { error ->
                    leavingGroups -= groupId
                    _uiState.value = GroupUiState.Error(error.message ?: str(R.string.error_delete_group))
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
                    _uiState.value = GroupUiState.Error(error.message ?: str(R.string.error_dissolve))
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
        eventTime: Int?,
        description: String,
        locationName: String,
        locationLatitude: Double?,
        locationLongitude: Double?,
        locationAddress: String = "", // Dirección exacta del lugar
        locationPlaceName: String = "", // URL de la imagen del lugar
        currency: String? = null, // null = no cambia [R-32]
        timeZone: String? = null, // null = no cambia [R-33]
    ) {
        viewModelScope.launch {
            _uiState.value = GroupUiState.Loading

            repository.angelitoRepository.updateGroup(
                groupId, adminId, groupName, budget, eventDate, eventTime,
                description, locationName, locationLatitude, locationLongitude, locationAddress, locationPlaceName,
                currency, timeZone
            )
                .onSuccess {
                    _uiState.value = GroupUiState.GroupUpdated
                    loadGroupDetails(groupId)
                }
                .onFailure { error ->
                    _uiState.value = GroupUiState.Error(error.message ?: str(R.string.error_update_group))
                }
        }
    }

    fun resetState() {
        _uiState.value = GroupUiState.Initial
    }

    private val authListener = FirebaseAuth.AuthStateListener { auth ->
        if (auth.currentUser == null) {
            groupsUserId.value = null
            resetState()
        }
    }

    init { firebaseAuth.addAuthStateListener(authListener) }

    override fun onCleared() {
        firebaseAuth.removeAuthStateListener(authListener)
        super.onCleared()
    }
}

/**
 * Grupos archivados leídos hasta ahora [R-48].
 * @param loaded ya llegó la primera página; [hasMore] = mostrar "Ver más".
 */
data class ArchivedGroupsState(
    val groups: List<AngelitoGroup> = emptyList(),
    val loaded: Boolean = false,
    val loading: Boolean = false,
    val hasMore: Boolean = false,
    val error: Boolean = false
)

/** Quién le regaló a quién en un grupo revelado: giverId -> receiverId. [V-02] */
data class RevealedList(val groupId: String, val pairs: Map<String, String>)

/** Una solicitud que no se pudo aceptar: nombre de la persona y motivo. [R-27] */
data class AcceptFailure(val name: String, val reason: String)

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
    object AdminTransferred : GroupUiState()
    object LeftGroup : GroupUiState()
    data class GroupLockToggled(val isLocked: Boolean) : GroupUiState()
    // Sin las asignaciones: el admin no debe verlas [S-03]
    object DrawCompleted : GroupUiState()
    data class DrawDissolved(val result: DissolveDrawResult) : GroupUiState()
    data class InviteCodeRegenerated(val code: String) : GroupUiState()
    object JoinRequestSent : GroupUiState()
    /** Terminó de aceptar solicitudes: cuántas entraron y cuáles no (con el motivo). [R-27] */
    data class RequestsAccepted(val accepted: Int, val failures: List<AcceptFailure>) : GroupUiState()
    data class AlreadyMember(val groupId: String) : GroupUiState()
    object GroupUpdated : GroupUiState()
    /** @param isFirstView primera vez que lo abre en este sorteo: con animación [A-04] */
    data class AssignmentRetrieved(val receiver: User?, val isFirstView: Boolean = false) : GroupUiState()
    object GroupRevealed : GroupUiState()
    object GroupCompleted : GroupUiState()
    /** Se creó el grupo del próximo año desde un grupo completado. */
    data class GroupRepeated(val groupId: String) : GroupUiState()
    object GroupDeleted : GroupUiState()
    data class Error(val message: String) : GroupUiState()
}