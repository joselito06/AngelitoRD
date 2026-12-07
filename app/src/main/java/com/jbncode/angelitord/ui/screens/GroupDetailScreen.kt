package com.jbncode.angelitord.ui.screens

import android.app.Activity
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.EventLocation
import com.jbncode.angelitord.models.GroupStatus
import com.jbncode.angelitord.models.User
import com.jbncode.angelitord.ui.components.GroupNoticeBanners
import com.jbncode.angelitord.ui.components.AdminTransferDialog
import com.jbncode.angelitord.ui.components.AppTopBar
import com.jbncode.angelitord.ui.components.BlockedUsersCard
import com.jbncode.angelitord.ui.components.JoinRequestsCard
import com.jbncode.angelitord.ui.components.DrawNoticeBanner
import com.jbncode.angelitord.utils.hasUnseenDraw
import com.jbncode.angelitord.utils.toDrawState
import com.jbncode.angelitord.ui.components.OSMEventLocationCard
import com.jbncode.angelitord.ui.components.MyWishlistCard
import com.jbncode.angelitord.ui.components.QrCode
import com.jbncode.angelitord.ui.components.ReceiverWishlist
import com.jbncode.angelitord.ui.components.UserAvatar
import com.jbncode.angelitord.ui.components.GroupProgressCard
import com.jbncode.angelitord.ui.components.ViewedByCard
import com.jbncode.angelitord.ui.components.AdminRevealCard
import com.jbncode.angelitord.ui.components.RevealedListCard
import com.jbncode.angelitord.ui.components.GiftReveal
import com.jbncode.angelitord.ui.components.DrawSettingsCard
import com.jbncode.angelitord.ui.components.CoachMark
import com.jbncode.angelitord.utils.isParticipant
import com.jbncode.angelitord.utils.participants
import com.jbncode.angelitord.utils.formatBudget
import com.jbncode.angelitord.utils.placeText
import androidx.activity.compose.BackHandler
import com.jbncode.angelitord.ui.components.eventCountdownText
import com.jbncode.angelitord.utils.daysUntilEvent
import com.jbncode.angelitord.utils.AdManager
import com.jbncode.angelitord.utils.adminCandidates
import com.jbncode.angelitord.utils.displayStatus
import com.jbncode.angelitord.utils.formatEventDate
import com.jbncode.angelitord.utils.hasEventPassed
import com.jbncode.angelitord.utils.isBeforeEvent
import com.jbncode.angelitord.utils.isCompleted
import com.jbncode.angelitord.utils.InviteCodes
import com.jbncode.angelitord.utils.ShareHelper
import com.jbncode.angelitord.viewmodel.GroupUiState
import com.jbncode.angelitord.viewmodel.GroupViewModel
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.first
import com.jbncode.angelitord.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupDetailScreen(
    groupId: String,
    viewModel: GroupViewModel,
    isHidden: Boolean,
    onHiddenChange: (Boolean) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val currentUserId = FirebaseAuth.getInstance().currentUser?.uid

    // En vivo y solo mientras la pantalla está visible [G-09, P-02]
    val liveGroup by viewModel.currentGroup.collectAsStateWithLifecycle()
    // El ViewModel puede tener todavía el grupo abierto antes: solo usar este
    val group = liveGroup?.takeIf { it.groupId == groupId }
    val members by viewModel.groupMembers.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val seenDraws by viewModel.seenDraws.collectAsStateWithLifecycle()
    val joinRequests by viewModel.joinRequests.collectAsStateWithLifecycle()
    val notices by viewModel.groupNotices.collectAsStateWithLifecycle()

    // Salir una sola vez aunque lleguen dos motivos a la vez (por ejemplo, salir del
    // grupo y la escucha que ve que ya no soy miembro)
    var hasNavigatedBack by remember { mutableStateOf(false) }
    val navigateBackOnce = {
        if (!hasNavigatedBack) {
            hasNavigatedBack = true
            onNavigateBack()
        }
    }

    // Si el grupo se elimina o me sacan mientras lo veo, volver a la lista [G-09]
    var groupWasLoaded by remember { mutableStateOf(false) }
    LaunchedEffect(group, liveGroup) {
        if (group != null) groupWasLoaded = true
        val stillMember = group?.members?.contains(currentUserId) == true
        if (groupWasLoaded && (liveGroup == null || (group != null && !stillMember))) {
            navigateBackOnce()
        }
    }

    var showShareDialog by remember { mutableStateOf(false) }
    var showRegenerateCodeDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showLeaveDialog by remember { mutableStateOf(false) }
    var showTransferDialog by remember { mutableStateOf(false) }
    var showClaimDialog by remember { mutableStateOf(false) }
    var showAdminLeaveDialog by remember { mutableStateOf(false) }
    var showRemoveMemberDialog by remember { mutableStateOf<String?>(null) }
    var showAssignmentDialog by remember { mutableStateOf(false) }
    var assignedUser by remember { mutableStateOf<User?>(null) }
    // Primera vez que abre su angelito en este sorteo: con animación [A-04]
    var isFirstView by remember { mutableStateOf(false) }
    var showRevealDialog by remember { mutableStateOf(false) }
    val revealedList by viewModel.revealedList.collectAsStateWithLifecycle()
    val isLoadingRevealed by viewModel.isLoadingRevealed.collectAsStateWithLifecycle()
    var showDissolveDrawDialog by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Salir con la flecha o el gesto de volver: aquí (y solo aquí) puede salir el anuncio
    // de pantalla completa, una vez por sesión [AD-02]. Al salir porque el grupo se
    // eliminó o me sacaron (navigateBackOnce) no se muestra.
    val exitWithAd: () -> Unit = {
        if (activity != null) AdManager.showOnceOnExit(activity) { onNavigateBack() }
        else onNavigateBack()
    }
    BackHandler(onBack = exitWithAd)

    // Cargar detalles del grupo y precargar el anuncio de la salida [AD-02]
    LaunchedEffect(groupId) {
        viewModel.loadGroupDetails(groupId)
        AdManager.loadInterstitial(context)
        // No existe o ya no soy miembro (por ejemplo, una notificación vieja) [N-09]
        viewModel.unavailableGroupId.first { it == groupId }
        navigateBackOnce()
    }

    // Observar el estado
    LaunchedEffect(uiState) {
        when (uiState) {
            is GroupUiState.GroupDeleted -> {
                snackbarHostState.showSnackbar(context.getString(R.string.detail_deleted_ok))
                viewModel.resetState()
                navigateBackOnce()
            }
            is GroupUiState.MemberRemoved -> {
                snackbarHostState.showSnackbar(context.getString(R.string.detail_member_removed_ok))
                viewModel.resetState()
                if (showLeaveDialog) {
                    navigateBackOnce()
                }
            }
            is GroupUiState.AdminTransferred -> {
                snackbarHostState.showSnackbar(context.getString(R.string.admin_transfer_done))
                viewModel.resetState()
            }
            is GroupUiState.LeftGroup -> {
                viewModel.resetState()
                navigateBackOnce()
            }
            is GroupUiState.GroupLockToggled -> {
                val isLocked = (uiState as GroupUiState.GroupLockToggled).isLocked
                snackbarHostState.showSnackbar(
                    context.getString(if (isLocked) R.string.detail_locked_ok else R.string.detail_unlocked_ok)
                )
                viewModel.resetState()
            }
            is GroupUiState.DrawCompleted -> {
                snackbarHostState.showSnackbar(context.getString(R.string.detail_draw_ok))
                viewModel.resetState()
            }
            is GroupUiState.DrawDissolved -> {
                val result = (uiState as GroupUiState.DrawDissolved).result
                // S-13: el grupo sigue bloqueado al disolver; se le avisa al admin
                val message = buildString {
                    append(
                        context.getString(
                            if (result.stillLocked) R.string.dissolve_still_locked
                            else R.string.dissolve_done
                        )
                    )
                    // S-12: se quitaron los "Usuario eliminado"
                    if (result.removedAnonymized > 0) {
                        append(" ")
                        append(
                            context.resources.getQuantityString(
                                R.plurals.dissolve_removed_anonymized,
                                result.removedAnonymized,
                                result.removedAnonymized
                            )
                        )
                    }
                }
                snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Long)
                viewModel.resetState()
            }
            is GroupUiState.InviteCodeRegenerated -> {
                val code = (uiState as GroupUiState.InviteCodeRegenerated).code
                snackbarHostState.showSnackbar(
                    context.getString(R.string.invite_code_regenerated, InviteCodes.format(code)),
                    duration = SnackbarDuration.Long
                )
                viewModel.resetState()
            }
            is GroupUiState.GroupUpdated -> {
                snackbarHostState.showSnackbar(context.getString(R.string.detail_updated_ok))
                viewModel.resetState()
            }
            is GroupUiState.AssignmentRetrieved -> {
                val retrieved = uiState as GroupUiState.AssignmentRetrieved
                assignedUser = retrieved.receiver
                isFirstView = retrieved.isFirstView
                showAssignmentDialog = true
                viewModel.resetState()
            }
            is GroupUiState.GroupRevealed -> {
                snackbarHostState.showSnackbar(context.getString(R.string.reveal_done))
                viewModel.resetState()
            }
            is GroupUiState.Error -> {
                snackbarHostState.showSnackbar(
                    (uiState as GroupUiState.Error).message,
                    duration = SnackbarDuration.Long
                )
                viewModel.resetState()
            }
            else -> {}
        }
    }

    val currentGroup = group
    // displayStatus: con "solo organizo" y menos de 3 participantes todavía no se sortea [S-10]
    val showDrawButton = currentGroup?.adminId == currentUserId && currentGroup?.displayStatus() == GroupStatus.READY
    val isParticipant = currentGroup?.isParticipant(currentUserId) == true

    // Consejos de la primera vez para el admin, uno después del otro y una sola vez [T-02]
    var showInviteTip by remember { mutableStateOf(!viewModel.tipInviteSeen) }
    var showDrawTip by remember { mutableStateOf(false) }
    LaunchedEffect(showDrawButton, showInviteTip) {
        // "Sortear" solo cuando ya se puede y después de "Invitar"
        showDrawTip = showDrawButton && !showInviteTip && !viewModel.tipDrawSeen
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = currentGroup?.groupName ?: stringResource(R.string.detail_loading),
                onNavigationClick = exitWithAd,
                actions = {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.detail_menu))
                    }

                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        // Solo cambia mi lista [M-13]
                        if (currentGroup?.isCompleted() == true) {
                            DropdownMenuItem(
                                text = {
                                    Text(stringResource(if (isHidden) R.string.group_unhide else R.string.group_hide))
                                },
                                onClick = {
                                    onHiddenChange(!isHidden)
                                    showMenu = false
                                },
                                leadingIcon = {
                                    Icon(
                                        if (isHidden) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = null
                                    )
                                }
                            )
                        }
                        if (currentGroup?.adminId == currentUserId) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.detail_edit)) },
                                onClick = {
                                    onNavigateToEdit()
                                    showMenu = false
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Edit, contentDescription = null)
                                }
                            )

                            HorizontalDivider()

                            // No se disuelve después de la fecha del evento [S-08] ni después
                            // de revelar [V-02]
                            if (currentGroup?.status == GroupStatus.ASSIGNED &&
                                !hasEventPassed(currentGroup.eventDate)
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.detail_dissolve)) },
                                    onClick = {
                                        showDissolveDrawDialog = true
                                        showMenu = false
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Refresh,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        stringResource(
                                            if (currentGroup?.isLocked == true) R.string.detail_unlock
                                            else R.string.detail_lock
                                        )
                                    )
                                },
                                onClick = {
                                    currentUserId?.let { viewModel.toggleGroupLock(groupId, it) }
                                    showMenu = false
                                },
                                leadingIcon = {
                                    Icon(
                                        if (currentGroup?.isLocked == true) Icons.Default.LockOpen else Icons.Default.Lock,
                                        contentDescription = null
                                    )
                                }
                            )
                            // Pasar la administración [M-06] o salir dejando a otra persona [M-07]
                            if (currentGroup?.adminCandidates()?.isNotEmpty() == true) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.admin_transfer)) },
                                    onClick = {
                                        showTransferDialog = true
                                        showMenu = false
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.ManageAccounts, contentDescription = null)
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.admin_leave)) },
                                onClick = {
                                    showAdminLeaveDialog = true
                                    showMenu = false
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.ExitToApp, contentDescription = null)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.detail_delete)) },
                                onClick = {
                                    showDeleteDialog = true
                                    showMenu = false
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                colors = MenuDefaults.itemColors(
                                    textColor = MaterialTheme.colorScheme.error
                                )
                            )
                        } else {
                            // El admin desapareció antes del evento [M-10]
                            if (currentGroup?.isBeforeEvent() == true) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.claim_admin)) },
                                    onClick = {
                                        showClaimDialog = true
                                        showMenu = false
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.ManageAccounts, contentDescription = null)
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.detail_leave)) },
                                onClick = {
                                    showLeaveDialog = true
                                    showMenu = false
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.ExitToApp,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                colors = MenuDefaults.itemColors(
                                    textColor = MaterialTheme.colorScheme.error
                                )
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (showDrawButton) {
                // La primera vez que aparece, después del consejo de Invitar [T-02]
                CoachMark(
                    show = showDrawTip,
                    title = stringResource(R.string.tip_draw_title),
                    text = stringResource(R.string.tip_draw_body),
                    onDismiss = {
                        viewModel.markTipDrawSeen()
                        showDrawTip = false
                    }
                ) {
                    // Con texto: solo el ícono no decía qué hacía [S-11]
                    ExtendedFloatingActionButton(
                        text = { Text(stringResource(R.string.detail_draw)) },
                        icon = { Icon(Icons.Default.Shuffle, contentDescription = null) },
                        // Sin anuncio antes del sorteo: sale al salir del detalle [AD-02]
                        onClick = { viewModel.performDraw(groupId) }
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->

        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                currentGroup?.let { groupData  ->
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        // Espacio al final para que el botón "Realizar sorteo" no tape nada
                        contentPadding = PaddingValues(bottom = if (showDrawButton) 80.dp else 0.dp)
                    ) {
                        if (groupId in notices.newAdmin || groupId in notices.changed) {
                            item {
                                GroupNoticeBanners(groupId, notices, onDismiss = { viewModel.dismissNotices(groupId) })
                                Spacer(modifier = Modifier.height(16.dp))
                            }
                        }

                        item {
                            GroupInfoCard(groupData)
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        // Pasos y qué toca ahora [UI-03, T-03]
                        item {
                            GroupProgressCard(
                                group = groupData,
                                status = groupData.displayStatus(),
                                currentUserId = currentUserId
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        // Solicitudes por responder [E-09]
                        if (groupData.adminId == currentUserId && joinRequests.isNotEmpty()) {
                            item {
                                JoinRequestsCard(
                                    requests = joinRequests,
                                    enabled = uiState !is GroupUiState.Loading,
                                    onAccept = { viewModel.acceptRequests(groupId, it) },
                                    onReject = { request, block ->
                                        viewModel.rejectRequest(groupId, request, block)
                                    }
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                            }
                        }

                        if (currentGroup.adminId == currentUserId) {
                            item {
                                AdminActionsCard(
                                    inviteCode = groupData.inviteCode,
                                    onInviteClick = { showShareDialog = true },
                                    onCopyCode = {
                                        ShareHelper.copyToClipboard(context, groupData.inviteCode)
                                    },
                                    onRegenerateCode = { showRegenerateCodeDialog = true },
                                    canDraw = groupData.status == GroupStatus.READY,
                                    isLocked = groupData.isLocked,
                                    // Primera vez del admin en un grupo abierto [T-02]
                                    showInviteTip = showInviteTip &&
                                        (groupData.status == GroupStatus.PENDING || groupData.status == GroupStatus.READY),
                                    onInviteTipDismissed = {
                                        viewModel.markTipInviteSeen()
                                        showInviteTip = false
                                    }
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                            }
                            // Solo organizo y exclusiones, antes del sorteo [S-09, S-10]
                            if (groupData.status == GroupStatus.PENDING || groupData.status == GroupStatus.READY) {
                                item {
                                    DrawSettingsCard(
                                        group = groupData,
                                        currentUserId = currentUserId,
                                        onOrganizerOnlyChange = { viewModel.setOrganizerOnly(groupId, currentUserId, it) },
                                        onExclusionChange = { a, b, excluded ->
                                            viewModel.setExclusion(groupId, currentUserId, a, b, excluded)
                                        }
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                }
                            }
                        }

                        // A-01: ver a quién le regalo con el sorteo hecho y también después de revelarlo
                        if ((groupData.status == GroupStatus.ASSIGNED ||
                                    groupData.status == GroupStatus.REVEALED) &&
                            currentUserId != null
                        ) {
                            // N-06: aviso hasta que el usuario vea su angelito de este sorteo.
                            // Quien solo organiza no tiene angelito [S-10]
                            if (isParticipant && groupData.toDrawState().hasUnseenDraw(seenDraws)) {
                                item {
                                    DrawNoticeBanner(
                                        onClick = { viewModel.getMyAssignment(groupId, currentUserId) }
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                            }
                            if (isParticipant) {
                                item {
                                    MyAssignmentCard(
                                        onClick = { viewModel.getMyAssignment(groupId, currentUserId) }
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                }
                            }
                            // Quiénes ya abrieron su angelito, sin ver a quién le tocó [M-14]
                            if (groupData.adminId == currentUserId) {
                                item {
                                    ViewedByCard(group = groupData, members = members)
                                    Spacer(modifier = Modifier.height(16.dp))
                                }
                            }
                            // Revelar desde el día del evento (o cuándo se podrá) [V-02]
                            if (groupData.adminId == currentUserId && groupData.status == GroupStatus.ASSIGNED) {
                                item {
                                    AdminRevealCard(group = groupData, onReveal = { showRevealDialog = true })
                                    Spacer(modifier = Modifier.height(16.dp))
                                }
                            }
                            // Ya revelado: la lista completa para todos [V-02]
                            if (groupData.status == GroupStatus.REVEALED) {
                                item {
                                    RevealedListCard(
                                        group = groupData,
                                        pairs = revealedList?.takeIf { it.groupId == groupId }?.pairs,
                                        isLoading = isLoadingRevealed,
                                        currentUserId = currentUserId,
                                        onLoad = { viewModel.loadRevealedList(groupId) }
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                }
                            }
                        }

                        // Mi lista de deseos [A-02]. A quien solo organiza nadie le regala [S-10]
                        if (currentUserId != null && isParticipant) {
                            item {
                                MyWishlistCard(
                                    wishlist = groupData.wishlists[currentUserId].orEmpty(),
                                    onSave = { viewModel.saveWishlist(groupId, it) }
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                            }
                        }

                        // Una sola tarjeta de ubicación [U-03]: el mapa si hay coordenadas; si no
                        // (grupos viejos con el lugar escrito a mano), solo el texto.
                        if (groupData.locationLatitude != null && groupData.locationLongitude != null) {
                            val location = EventLocation(
                                latitude = groupData.locationLatitude,
                                longitude = groupData.locationLongitude,
                                address = groupData.locationAddress,
                                placeName = groupData.locationPlaceName
                            )
                            item {
                                OSMEventLocationCard(location = location)
                                Spacer(modifier = Modifier.height(16.dp))
                            }
                        } else {
                            val placeText = groupData.placeText()
                            if (placeText != null) {
                                item {
                                    LocationCard(locationName = placeText)
                                    Spacer(modifier = Modifier.height(16.dp))
                                }
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.detail_members_title, members.size),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .semantics { heading() }
                                )
                                if (groupData.isLocked) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = MaterialTheme.shapes.small
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Default.Lock,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = stringResource(R.string.detail_locked_badge),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        items(members) { member ->
                            MemberCard(
                                member = member,
                                isAdmin = member.userId == groupData.adminId,
                                currentUserIsAdmin = groupData.adminId == currentUserId,
                                canRemove = groupData.status == GroupStatus.PENDING || groupData.status == GroupStatus.READY,
                                onRemove = { showRemoveMemberDialog = member.userId }
                            )
                        }

                        // Bloqueados y expulsados [E-10]
                        if (groupData.adminId == currentUserId && groupData.blocked.isNotEmpty()) {
                            item {
                                Spacer(modifier = Modifier.height(16.dp))
                                BlockedUsersCard(
                                    blocked = groupData.blocked,
                                    onUnblock = { viewModel.unblockUser(groupId, it) }
                                )
                            }
                        }
                    }
                } ?: Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            AdBannerDetail(modifier = Modifier.padding(vertical = 1.dp))
        }
    }

    // Compartir el código corto (nunca el ID del grupo) [E-02, E-16]
    if (showShareDialog && currentGroup != null && currentGroup.inviteCode.isNotBlank()) {
        val code = currentGroup.inviteCode
        ShareInvitationDialog(
            group = currentGroup,
            onDismiss = { showShareDialog = false },
            onShareOption = { option ->
                val adminName = members.find { it.userId == currentGroup.adminId }?.name
                    ?: context.getString(R.string.detail_admin_fallback)
                when (option) {
                    ShareOption.WHATSAPP -> ShareHelper.shareViaWhatsApp(
                        context, null, currentGroup.groupName, adminName, code
                    )
                    ShareOption.EMAIL -> ShareHelper.shareViaEmail(
                        context, null, currentGroup.groupName, adminName, code
                    )
                    ShareOption.SMS -> ShareHelper.shareViaSMS(
                        context, null, currentGroup.groupName, adminName, code
                    )
                    ShareOption.TELEGRAM -> ShareHelper.shareViaTelegram(
                        context, currentGroup.groupName, adminName, code
                    )
                    ShareOption.OTHER -> ShareHelper.shareInvitation(
                        context, currentGroup.groupName, adminName, code
                    )
                    ShareOption.COPY -> ShareHelper.copyToClipboard(context, code)
                }
                showShareDialog = false
            }
        )
    }

    // Generar código nuevo [E-14]
    if (showRegenerateCodeDialog && currentGroup != null && currentUserId != null) {
        AlertDialog(
            onDismissRequest = { showRegenerateCodeDialog = false },
            title = { Text(stringResource(R.string.invite_code_regenerate_title)) },
            text = { Text(stringResource(R.string.invite_code_regenerate_body)) },
            confirmButton = {
                Button(onClick = {
                    showRegenerateCodeDialog = false
                    viewModel.regenerateInviteCode(groupId, currentUserId)
                }) {
                    Text(stringResource(R.string.invite_code_regenerate_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRegenerateCodeDialog = false }) {
                    Text(stringResource(R.string.delete_account_cancel))
                }
            }
        )
    }

    if (showDeleteDialog) {
        DeleteGroupDialog(
            onDismiss = { showDeleteDialog = false },
            onConfirm = {
                currentUserId?.let { userId ->
                    viewModel.deleteGroup(groupId, userId)
                }
                showDeleteDialog = false
            }
        )
    }

    if (currentGroup != null && (showTransferDialog || showAdminLeaveDialog)) {
        val isLeaving = showAdminLeaveDialog
        val close = {
            showTransferDialog = false
            showAdminLeaveDialog = false
        }
        AdminTransferDialog(
            candidates = currentGroup.adminCandidates()
                .mapNotNull { id -> members.find { it.userId == id } },
            isLeaving = isLeaving,
            // Completado: puede salir del todo, como sin sorteo [M-11]
            isDrawn = currentGroup.status != GroupStatus.PENDING &&
                    currentGroup.status != GroupStatus.READY && !currentGroup.isCompleted(),
            onDismiss = close,
            onConfirm = { newAdminId ->
                close()
                if (isLeaving) viewModel.leaveAsAdmin(groupId, newAdminId)
                else newAdminId?.let { viewModel.transferAdmin(groupId, it) }
            }
        )
    }

    if (showClaimDialog && currentGroup != null) {
        AlertDialog(
            onDismissRequest = { showClaimDialog = false },
            title = { Text(stringResource(R.string.claim_admin)) },
            text = { Text(stringResource(R.string.claim_admin_body)) },
            confirmButton = {
                Button(onClick = {
                    showClaimDialog = false
                    viewModel.claimAdmin(currentGroup)
                }) {
                    Text(stringResource(R.string.claim_admin_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClaimDialog = false }) {
                    Text(stringResource(R.string.delete_account_cancel))
                }
            }
        )
    }

    if (showLeaveDialog && currentUserId != null) {
        LeaveGroupDialog(
            onDismiss = { showLeaveDialog = false },
            onConfirm = {
                viewModel.removeMember(groupId, currentUserId, currentUserId)
                showLeaveDialog = false
            }
        )
    }

    showRemoveMemberDialog?.let { memberId ->
        val member = members.find { it.userId == memberId }
        if (member != null && currentUserId != null) {
            RemoveMemberDialog(
                memberName = member.name,
                onDismiss = { showRemoveMemberDialog = null },
                onConfirm = {
                    viewModel.removeMember(groupId, memberId, currentUserId)
                    showRemoveMemberDialog = null
                }
            )
        }
    }

    // Confirmar antes de revelar: no se puede deshacer [V-02]
    if (showRevealDialog && currentUserId != null) {
        AlertDialog(
            onDismissRequest = { showRevealDialog = false },
            icon = { Icon(Icons.Default.Celebration, contentDescription = null) },
            title = { Text(stringResource(R.string.reveal_confirm_title)) },
            text = { Text(stringResource(R.string.reveal_confirm_body)) },
            confirmButton = {
                Button(onClick = {
                    showRevealDialog = false
                    viewModel.revealGroup(groupId, currentUserId)
                }) {
                    Text(stringResource(R.string.reveal_button))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRevealDialog = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    if (showAssignmentDialog && assignedUser != null && currentGroup != null) {
        AssignmentDialog(
            assignedUser = assignedUser!!,
            group = currentGroup,
            animate = isFirstView,
            wishlist = currentGroup.wishlists[assignedUser!!.userId].orEmpty(),
            onDismiss = {
                showAssignmentDialog = false
                assignedUser = null
            }
        )
    }

    if (showDissolveDrawDialog && currentUserId != null && currentGroup != null) {
        DissolveDrawDialog(
            viewedCount = currentGroup.participants().count { it in currentGroup.viewedBy },
            memberCount = currentGroup.participants().size,
            onDismiss = { showDissolveDrawDialog = false },
            onConfirm = {
                viewModel.dissolveDraw(groupId, currentUserId)
                showDissolveDrawDialog = false
            }
        )
    }

}

@Composable
fun AdBannerDetail(modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { context ->
            AdView(context).apply {
                setAdSize(AdSize.BANNER)
                adUnitId = context.getString(R.string.ad_banner_id)
                loadAd(AdRequest.Builder().build())
            }
        }
    )
}

@Composable
fun GroupInfoCard(group: AngelitoGroup) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = group.groupName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )

            if (group.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = group.description,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            group.budget?.let { budget ->
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.AttachMoney,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.detail_budget_value, budget.toInt()),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            group.eventDate?.let { date ->
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.DateRange,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    // Fecha y cuenta regresiva [V-05]
                    Text(
                        text = if (daysUntilEvent(date) < 0) eventCountdownText(date)
                        else stringResource(R.string.card_date_countdown, formatEventDate(date), eventCountdownText(date)),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

// GroupStatusCard se reemplazó por GroupProgressCard (pasos y qué toca ahora) [UI-03, T-03]

@Composable
fun AdminActionsCard(
    inviteCode: String,
    onInviteClick: () -> Unit,
    onCopyCode: () -> Unit,
    onRegenerateCode: () -> Unit,
    canDraw: Boolean,
    isLocked: Boolean,
    showInviteTip: Boolean = false,
    onInviteTipDismissed: () -> Unit = {}
) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = stringResource(R.string.detail_admin_actions),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .padding(bottom = 12.dp)
                    .semantics { heading() }
            )

            // Código corto para unirse [E-02]
            Text(
                text = stringResource(R.string.invite_code_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (inviteCode.isBlank()) {
                    Text(
                        text = stringResource(R.string.invite_code_generating),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Text(
                        text = InviteCodes.format(inviteCode),
                        style = MaterialTheme.typography.headlineMedium,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onCopyCode) {
                        Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.detail_copy_code))
                    }
                }
            }
            // QR del enlace; con el grupo bloqueado nadie puede entrar [E-04]
            if (inviteCode.isNotBlank() && !isLocked) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    QrCode(
                        text = ShareHelper.inviteLink(inviteCode),
                        contentDescription = stringResource(R.string.invite_qr_description),
                        modifier = Modifier.size(180.dp)
                    )
                    Text(
                        text = stringResource(R.string.invite_qr_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (inviteCode.isNotBlank()) {
                TextButton(onClick = onRegenerateCode) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.invite_code_regenerate))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Espera a que haya código: el consejo señala un botón que ya funciona [T-02]
            CoachMark(
                show = showInviteTip && inviteCode.isNotBlank(),
                title = stringResource(R.string.tip_invite_title),
                text = stringResource(R.string.tip_invite_body),
                onDismiss = onInviteTipDismissed
            ) {
                Button(
                    onClick = onInviteClick,
                    enabled = inviteCode.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.detail_invite))
                }
            }

            if (isLocked) {
                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.detail_locked_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MyAssignmentCard(onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.detail_my_angelito),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = onClick) {
                Icon(Icons.Default.Visibility, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.detail_see_angelito))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberCard(
    member: User,
    isAdmin: Boolean,
    currentUserIsAdmin: Boolean,
    canRemove: Boolean,
    onRemove: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Iniciales y color fijo por usuario [UI-04, C-13]; "" = usuario eliminado
            UserAvatar(
                name = if (member.isAnonymized) "" else member.name,
                uid = member.userId
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    // "" en memberNames = cuenta eliminada [C-07, P-01]
                    text = if (member.isAnonymized) stringResource(R.string.member_deleted) else member.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
                if (isAdmin) {
                    Text(
                        text = stringResource(R.string.detail_member_admin),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            if (currentUserIsAdmin && !isAdmin && canRemove) {
                IconButton(onClick = onRemove) {
                    // Con el nombre: TalkBack no dice solo "Expulsar" en cada fila [UI-08]
                    Icon(
                        Icons.Default.RemoveCircle,
                        contentDescription = stringResource(
                            R.string.detail_remove_member,
                            if (member.isAnonymized) stringResource(R.string.member_deleted) else member.name
                        ),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

enum class ShareOption {
    WHATSAPP, EMAIL, SMS, TELEGRAM, OTHER, COPY
}

@Composable
fun ShareInvitationDialog(
    group: AngelitoGroup,
    onDismiss: () -> Unit,
    onShareOption: (ShareOption) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.detail_share_title)) },
        text = {
            Column {
                ShareOptionButton(
                    icon = Icons.Default.Chat,
                    text = stringResource(R.string.detail_share_whatsapp),
                    onClick = { onShareOption(ShareOption.WHATSAPP) }
                )
                ShareOptionButton(
                    icon = Icons.Default.Email,
                    text = stringResource(R.string.detail_share_email),
                    onClick = { onShareOption(ShareOption.EMAIL) }
                )
                ShareOptionButton(
                    icon = Icons.AutoMirrored.Filled.Message,
                    text = stringResource(R.string.detail_share_sms),
                    onClick = { onShareOption(ShareOption.SMS) }
                )
                ShareOptionButton(
                    icon = Icons.Default.Send,
                    text = stringResource(R.string.detail_share_telegram),
                    onClick = { onShareOption(ShareOption.TELEGRAM) }
                )
                ShareOptionButton(
                    icon = Icons.Default.ContentCopy,
                    text = stringResource(R.string.detail_share_copy),
                    onClick = { onShareOption(ShareOption.COPY) }
                )
                ShareOptionButton(
                    icon = Icons.Default.Share,
                    text = stringResource(R.string.detail_share_other),
                    onClick = { onShareOption(ShareOption.OTHER) }
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}

@Composable
fun ShareOptionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    onClick: () -> Unit
) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(icon, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(text, modifier = Modifier.weight(1f))
    }
}

@Composable
fun DeleteGroupDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.detail_delete)) },
        text = {
            Column {
                Text(stringResource(R.string.detail_delete_body))
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.detail_delete_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text(stringResource(R.string.common_delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}

@Composable
fun LeaveGroupDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.detail_leave)) },
        text = {
            Column {
                Text(stringResource(R.string.detail_leave_body))
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.detail_leave_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text(stringResource(R.string.detail_leave_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}

@Composable
fun RemoveMemberDialog(
    memberName: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.detail_remove_title)) },
        text = {
            Text(stringResource(R.string.remove_member_body, memberName))
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text(stringResource(R.string.detail_remove_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}

@Composable
fun AssignmentDialog(
    assignedUser: User,
    group: AngelitoGroup,
    animate: Boolean,
    wishlist: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Default.CardGiftcard,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                stringResource(R.string.detail_assignment_title),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // La primera vez, la caja de regalo se abre y aparece el nombre [A-04]
                GiftReveal(animate = animate, modifier = Modifier.fillMaxWidth()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            UserAvatar(
                                name = if (assignedUser.isAnonymized) "" else assignedUser.name,
                                uid = assignedUser.userId,
                                size = 64.dp
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = if (assignedUser.isAnonymized) stringResource(R.string.member_deleted) else assignedUser.name,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Presupuesto, fecha y lugar del grupo que ya está en pantalla: 0 lecturas [A-03]
                EventFacts(group)

                // Sale del grupo que ya está en pantalla: 0 lecturas [A-02]
                ReceiverWishlist(wishlist)

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = stringResource(R.string.detail_assignment_prepare),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.detail_assignment_secret),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.common_understood))
            }
        }
    )
}

/** Presupuesto, fecha (con cuenta regresiva) y lugar, junto a mi angelito. [A-03] */
@Composable
private fun EventFacts(group: AngelitoGroup) {
    val facts = buildList {
        group.budget?.let {
            add(Triple(Icons.Default.Payments, R.string.assignment_budget, stringResource(R.string.card_budget, formatBudget(it))))
        }
        group.eventDate?.let {
            val text = if (daysUntilEvent(it) < 0) eventCountdownText(it)
            else stringResource(R.string.card_date_countdown, formatEventDate(it), eventCountdownText(it))
            add(Triple(Icons.Default.Event, R.string.assignment_date, text))
        }
        group.placeText()?.let { add(Triple(Icons.Default.Place, R.string.assignment_place, it)) }
    }
    if (facts.isEmpty()) return

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        facts.forEach { (icon, label, value) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = stringResource(label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(text = value, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(16.dp))
}

@Composable
fun DissolveDrawDialog(
    viewedCount: Int,
    memberCount: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Default.Refresh,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.tertiary
            )
        },
        title = { Text(stringResource(R.string.detail_dissolve)) },
        text = {
            Column {
                Text(stringResource(R.string.detail_dissolve_body))
                Spacer(modifier = Modifier.height(8.dp))
                // Cuántos ya vieron su angelito [S-07]
                Text(
                    text = if (viewedCount == 0) stringResource(R.string.dissolve_viewed_none)
                    else pluralStringResource(R.plurals.dissolve_viewed, viewedCount, viewedCount, memberCount),
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.detail_dissolve_effects),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.detail_dissolve_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.tertiary
                )
            ) {
                Text(stringResource(R.string.detail_dissolve))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}

/** Lugar escrito a mano, sin coordenadas (grupos viejos). Con coordenadas se usa el mapa. [U-03] */
@Composable
fun LocationCard(locationName: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.Place,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.detail_place_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Text(
                        text = locationName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }
    }
}
