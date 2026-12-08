package com.jbncode.angelitord.ui.screens

import android.app.Activity
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import com.jbncode.angelitord.ui.components.SmallChip
import com.jbncode.angelitord.ui.components.GroupStepper
import com.jbncode.angelitord.ui.components.GroupNextStep
import com.jbncode.angelitord.ui.components.CompletedSummaryCard
import com.jbncode.angelitord.ui.components.CompletedActionsCard
import com.jbncode.angelitord.ui.components.EventInfoCard
import com.jbncode.angelitord.ui.components.MemberListCard
import com.jbncode.angelitord.ui.components.JoinRequestsListCard
import com.jbncode.angelitord.ui.components.BlockedListCard
import com.jbncode.angelitord.ui.components.DrawConfirmSheet
import com.jbncode.angelitord.utils.currentStep
import com.jbncode.angelitord.utils.canMarkCompleted
import com.jbncode.angelitord.utils.isRevealed
import com.jbncode.angelitord.utils.nextEditionYear
import com.jbncode.angelitord.ui.components.CompleteRevealedCard
import kotlinx.coroutines.launch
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
import com.jbncode.angelitord.ui.components.AdBannerBar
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
    onOpenGroup: (String) -> Unit,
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
            is GroupUiState.GroupCompleted -> {
                snackbarHostState.showSnackbar(context.getString(R.string.complete_done))
                viewModel.resetState()
            }
            is GroupUiState.GroupRepeated -> {
                val newGroupId = (uiState as GroupUiState.GroupRepeated).groupId
                viewModel.resetState()
                onOpenGroup(newGroupId)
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
    val showDrawButton = currentGroup?.adminId == currentUserId &&
        currentGroup?.displayStatus() == GroupStatus.READY && currentGroup.isLocked != true
    val isParticipant = currentGroup?.isParticipant(currentUserId) == true
    val isCompleted = currentGroup?.isCompleted() == true
    // Hoja de confirmación del sorteo [R-26]
    var showDrawSheet by rememberSaveable { mutableStateOf(false) }
    var showCompleteDialog by rememberSaveable { mutableStateOf(false) }
    var showRepeatDialog by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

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
                navigationIcon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                useStyledTitle = false,
                actions = {
                    // Completado y archivado (Etapa6) [M-11]
                    if (isCompleted) {
                        SmallChip(
                            text = stringResource(R.string.completed_chip),
                            container = MaterialTheme.colorScheme.surfaceContainerHighest,
                            content = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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
                            // Generar código nuevo [E-14] (antes estaba en la tarjeta del admin)
                            if (currentGroup != null && currentGroup.inviteCode.isNotBlank() &&
                                (currentGroup.status == GroupStatus.PENDING || currentGroup.status == GroupStatus.READY)
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.invite_code_regenerate)) },
                                    onClick = {
                                        showRegenerateCodeDialog = true
                                        showMenu = false
                                    },
                                    leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) }
                                )
                            }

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
        // Sin botón flotante: el sorteo está en la tarjeta "Siguiente paso" [R-17]
        snackbarHost = { SnackbarHost(snackbarHostState) },
        // Anuncio en el bottomBar: el botón "Realizar sorteo" queda siempre arriba [R-16]
        bottomBar = { AdBannerBar() }
    ) { padding ->
        val groupData = currentGroup
        if (groupData == null) {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }
        } else {
            val isAdmin = groupData.adminId == currentUserId
            val isOpen = groupData.status == GroupStatus.PENDING || groupData.status == GroupStatus.READY
            val isDrawn = groupData.status == GroupStatus.ASSIGNED || groupData.status == GroupStatus.REVEALED
            val revealedPairs = revealedList?.takeIf { it.groupId == groupId }?.pairs
            // Márgenes de la pantalla: 16 dp a los lados, 12 dp entre tarjetas [R-13]
            val card = Modifier
                .padding(horizontal = 16.dp)
                .widthIn(max = 600.dp)
            val adminName = members.find { it.userId == groupData.adminId }?.name
                ?: stringResource(R.string.detail_admin_fallback)

            LazyColumn(
                state = listState,
                modifier = modifier
                    .fillMaxSize()
                    .padding(padding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                // Crear → Invitar → Sortear → Intercambio [UI-03]
                item(key = "steps") {
                    GroupStepper(current = currentStep(groupData.displayStatus()), modifier = Modifier.widthIn(max = 600.dp))
                }

                if (groupId in notices.newAdmin || groupId in notices.changed) {
                    item(key = "notices") {
                        Box(card) {
                            GroupNoticeBanners(groupId, notices, onDismiss = { viewModel.dismissNotices(groupId) })
                        }
                    }
                }

                // La única tarjeta resaltada: qué toca ahora según estado y rol [R-17, R-18, T-03]
                item(key = "next") {
                    if (isCompleted) {
                        CompletedSummaryCard(groupData, modifier = card)
                    } else {
                        GroupNextStep(
                            group = groupData,
                            currentUserId = currentUserId,
                            hasUnseenDraw = isParticipant && groupData.toDrawState().hasUnseenDraw(seenDraws),
                            revealedLoaded = revealedPairs != null || isLoadingRevealed,
                            // Primera vez del admin en un grupo abierto [T-02]
                            showInviteTip = showInviteTip && isOpen,
                            onInviteTipDismissed = {
                                viewModel.markTipInviteSeen()
                                showInviteTip = false
                            },
                            showDrawTip = showDrawTip,
                            onDrawTipDismissed = {
                                viewModel.markTipDrawSeen()
                                showDrawTip = false
                            },
                            onShareWhatsApp = {
                                ShareHelper.shareViaWhatsApp(
                                    context, null, groupData.groupName, adminName, groupData.inviteCode
                                )
                            },
                            onShowInviteOptions = { showShareDialog = true },
                            onCopyCode = { ShareHelper.copyToClipboard(context, groupData.inviteCode) },
                            onUnlock = { currentUserId?.let { viewModel.toggleGroupLock(groupId, it) } },
                            // Primero la hoja de confirmación [R-26]. Sin anuncio antes del sorteo [AD-02]
                            onDraw = { showDrawSheet = true },
                            onSeeAngelito = { currentUserId?.let { viewModel.getMyAssignment(groupId, it) } },
                            onReveal = { showRevealDialog = true },
                            onLoadRevealed = { viewModel.loadRevealedList(groupId) },
                            onComplete = { showCompleteDialog = true },
                            revealedPairs = revealedPairs,
                            modifier = card
                        )
                    }
                }

                if (isCompleted) {
                    item(key = "completed_actions") {
                        CompletedActionsCard(
                            group = groupData,
                            isHidden = isHidden,
                            isAdmin = isAdmin,
                            onRepeat = { showRepeatDialog = true },
                            onSeePairs = {
                                viewModel.loadRevealedList(groupId)
                                scope.launch { listState.animateScrollToItem(listState.layoutInfo.totalItemsCount - 1) }
                            },
                            onHiddenChange = onHiddenChange,
                            onLeave = { if (isAdmin) showAdminLeaveDialog = true else showLeaveDialog = true },
                            modifier = card
                        )
                    }
                }

                // Fecha, presupuesto y lugar con Google Maps y Waze [R-19]
                item(key = "info") { EventInfoCard(groupData, modifier = card) }

                // Solicitudes por responder [E-09]
                if (isAdmin && joinRequests.isNotEmpty()) {
                    item(key = "requests") {
                        JoinRequestsListCard(
                            requests = joinRequests,
                            enabled = uiState !is GroupUiState.Loading,
                            onAccept = { viewModel.acceptRequests(groupId, it) },
                            onReject = { request, block -> viewModel.rejectRequest(groupId, request, block) },
                            modifier = card
                        )
                    }
                }

                // Solo organizo y exclusiones, antes del sorteo [S-09, S-10]
                if (isAdmin && isOpen && currentUserId != null) {
                    item(key = "draw_settings") {
                        DrawSettingsCard(
                            group = groupData,
                            currentUserId = currentUserId,
                            onOrganizerOnlyChange = { viewModel.setOrganizerOnly(groupId, currentUserId, it) },
                            onExclusionChange = { a, b, excluded ->
                                viewModel.setExclusion(groupId, currentUserId, a, b, excluded)
                            },
                            modifier = card
                        )
                    }
                }

                // Quiénes ya abrieron su angelito, sin ver a quién le tocó [M-14]
                if (isAdmin && isDrawn && !isCompleted) {
                    item(key = "viewed") { ViewedByCard(group = groupData, members = members, modifier = card) }
                }

                // Mi lista de deseos [A-02]. A quien solo organiza nadie le regala [S-10]
                if (currentUserId != null && isParticipant && !isCompleted) {
                    item(key = "wishlist") {
                        Box(card) {
                            MyWishlistCard(
                                wishlist = groupData.wishlists[currentUserId].orEmpty(),
                                onSave = { viewModel.saveWishlist(groupId, it) }
                            )
                        }
                    }
                }

                // Miembros [R-14]: el admin ve cuántas solicitudes hay; antes del sorteo puede expulsar [M-02, M-03]
                item(key = "members") {
                    MemberListCard(
                        members = members,
                        adminId = groupData.adminId,
                        currentUserId = currentUserId,
                        headerCount = if (isAdmin && isOpen) stringResource(R.string.requests_header_count, joinRequests.size) else null,
                        isLocked = groupData.isLocked && isOpen,
                        onRemove = if (isAdmin && isOpen) { member -> showRemoveMemberDialog = member.userId } else null,
                        modifier = card
                    )
                }

                // Bloqueados y expulsados [E-10]
                if (isAdmin && groupData.blocked.isNotEmpty()) {
                    item(key = "blocked") {
                        BlockedListCard(
                            blocked = groupData.blocked,
                            onUnblock = { viewModel.unblockUser(groupId, it) },
                            modifier = card
                        )
                    }
                }

                // Ya revelado: la lista completa para todos [V-02]; sigue al completarlo [R-11]
                if (groupData.isRevealed()) {
                    item(key = "revealed") {
                        RevealedListCard(
                            group = groupData,
                            pairs = revealedPairs,
                            isLoading = isLoadingRevealed,
                            currentUserId = currentUserId,
                            onLoad = { viewModel.loadRevealedList(groupId) },
                            modifier = card
                        )
                    }
                }

                // Revelado: el admin lo completa para archivarlo (Etapa5) [R-11]
                if (isAdmin && groupData.status == GroupStatus.REVEALED && groupData.canMarkCompleted()) {
                    item(key = "complete") {
                        CompleteRevealedCard(onComplete = { showCompleteDialog = true }, modifier = card)
                    }
                }
            }
        }
    }

    // Marcar como completado: no se puede deshacer [R-11]
    if (showCompleteDialog && currentUserId != null) {
        AlertDialog(
            onDismissRequest = { showCompleteDialog = false },
            title = { Text(stringResource(R.string.complete_confirm_title)) },
            text = { Text(stringResource(R.string.complete_confirm_body)) },
            confirmButton = {
                Button(onClick = {
                    showCompleteDialog = false
                    viewModel.markCompleted(groupId, currentUserId)
                }) { Text(stringResource(R.string.complete_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showCompleteDialog = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    // Repetir el próximo año (Etapa6): grupo nuevo sin miembros
    if (showRepeatDialog && currentUserId != null && currentGroup != null) {
        AlertDialog(
            onDismissRequest = { showRepeatDialog = false },
            title = { Text(stringResource(R.string.repeat_confirm_title)) },
            text = { Text(stringResource(R.string.repeat_confirm_body, currentGroup.nextEditionYear())) },
            confirmButton = {
                Button(onClick = {
                    showRepeatDialog = false
                    viewModel.repeatNextYear(currentGroup, currentUserId)
                }) { Text(stringResource(R.string.repeat_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showRepeatDialog = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    // Confirmar el sorteo [R-26]
    if (showDrawSheet && currentGroup != null && currentUserId != null) {
        DrawConfirmSheet(
            group = currentGroup,
            currentUserId = currentUserId,
            onOrganizerOnlyChange = { viewModel.setOrganizerOnly(groupId, currentUserId, it) },
            onEditExclusions = {
                showDrawSheet = false
                // Posición de "draw_settings" en la lista: pasos, avisos, siguiente paso,
                // info y solicitudes van antes (antes del sorteo no hay tarjeta de completado)
                val hasNotices = groupId in notices.newAdmin || groupId in notices.changed
                val index = 3 + (if (hasNotices) 1 else 0) + (if (joinRequests.isNotEmpty()) 1 else 0)
                scope.launch { listState.animateScrollToItem(index) }
            },
            onConfirm = {
                showDrawSheet = false
                viewModel.performDraw(groupId)
            },
            onDismiss = { showDrawSheet = false }
        )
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
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                // QR del enlace; con el grupo bloqueado nadie puede entrar [E-04]
                if (group.inviteCode.isNotBlank() && !group.isLocked) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        QrCode(
                            text = ShareHelper.inviteLink(group.inviteCode),
                            contentDescription = stringResource(R.string.invite_qr_description),
                            modifier = Modifier.size(180.dp)
                        )
                        Text(
                            text = InviteCodes.format(group.inviteCode),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.invite_qr_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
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

