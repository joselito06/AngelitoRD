package com.jbncode.angelitord

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.foundation.clickable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.DialogProperties
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.GroupStatus
import com.jbncode.angelitord.models.MyJoinRequest
import com.jbncode.angelitord.ui.components.GroupNoticeBanners
import com.jbncode.angelitord.ui.components.NoticeBanner
import com.jbncode.angelitord.utils.GroupNotices
import com.jbncode.angelitord.utils.formatEventDate
import com.jbncode.angelitord.ui.components.AppTopBarWithLogo
import com.jbncode.angelitord.ui.components.DrawNoticeBanner
import com.jbncode.angelitord.ui.components.MyRequestCard
import com.jbncode.angelitord.utils.InviteCodes
import com.jbncode.angelitord.utils.displayStatus
import com.jbncode.angelitord.utils.hasUnseenDraw
import com.jbncode.angelitord.utils.toDrawState
import com.jbncode.angelitord.ui.components.NotificationPermissionPrompt
import com.jbncode.angelitord.ui.components.needsNotificationPermission
import com.jbncode.angelitord.ui.components.UserProfileMenu
import com.jbncode.angelitord.ui.components.MemberAvatarStack
import com.jbncode.angelitord.ui.components.EmailVerificationBanner
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.jbncode.angelitord.ui.components.EmptyGroupsIllustration
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.TextAlign
import com.jbncode.angelitord.ui.components.eventCountdownText
import com.jbncode.angelitord.utils.daysUntilEvent
import com.jbncode.angelitord.utils.missingMembers
import com.jbncode.angelitord.utils.formatBudget
import com.jbncode.angelitord.utils.isParticipant
import com.jbncode.angelitord.ui.screens.AboutScreen
import com.jbncode.angelitord.ui.screens.CreateGroupScreen
import com.jbncode.angelitord.ui.screens.EditGroupScreen
import com.jbncode.angelitord.ui.screens.GroupDetailScreen
import com.jbncode.angelitord.ui.screens.HelpAndSupportScreen
import com.jbncode.angelitord.ui.screens.JoinGroupScreen
import com.jbncode.angelitord.ui.screens.LoginScreen
import com.jbncode.angelitord.ui.screens.OnboardingScreen
import com.jbncode.angelitord.ui.screens.PrivacyPolicyScreen
import com.jbncode.angelitord.ui.screens.ProfileScreen
import com.jbncode.angelitord.ui.screens.SettingsScreen
import com.jbncode.angelitord.ui.screens.AuthTab
import com.jbncode.angelitord.ui.screens.AppearanceScreen
import com.jbncode.angelitord.ui.theme.ThemeMode
import androidx.compose.foundation.isSystemInDarkTheme
import com.jbncode.angelitord.ui.screens.TermsAndConditionsScreen
import com.jbncode.angelitord.ui.theme.AngelitoRDTheme
import com.jbncode.angelitord.viewmodel.AuthViewModel
import com.jbncode.angelitord.viewmodel.GroupUiState
import com.jbncode.angelitord.viewmodel.GroupViewModel
import com.jbncode.angelitord.viewmodel.ProfileViewModel
import com.jbncode.angelitord.viewmodel.SettingsViewModel
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds
import com.google.firebase.BuildConfig
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.AndroidEntryPoint
import org.osmdroid.config.Configuration
import com.jbncode.angelitord.ui.components.AdBannerBar
import com.jbncode.angelitord.utils.PreferencesManager
import javax.inject.Inject
import kotlin.getValue

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    val settingsViewModel: SettingsViewModel by viewModels()
    // El tema escucha directamente las preferencias (única fuente de verdad del modo oscuro) [R-07]
    @Inject lateinit var preferencesManager: PreferencesManager
    // La misma instancia que usa AngelitoApp con hiltViewModel()
    private val authViewModel: AuthViewModel by viewModels()
    private val groupViewModel: GroupViewModel by viewModels()

    /** Enlace de invitación https://…/j/K7PQX4 [E-03] o notificación de un grupo [N-09]. */
    private fun handleIntent(intent: Intent) {
        // Al volver desde "recientes" Android repite el intent viejo: no abrirlo otra vez
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return

        if (intent.action == Intent.ACTION_VIEW) {
            intent.dataString?.let { InviteCodes.fromLink(it) }?.let { groupViewModel.openInviteLink(it) }
            return
        }
        // Cualquier app puede mandar este dato: solo se acepta con forma de ID de Firestore
        intent.getStringExtra("groupId")
            ?.takeIf { it.matches(Regex("[A-Za-z0-9]{1,40}")) }
            ?.let { groupViewModel.openFromNotification(it) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        // Última actividad, como máximo una vez al día [C-10]
        authViewModel.recordDailyActivity()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Pantalla de inicio con el logo [UI-09]: antes de super.onCreate.
        // La sesión y la versión mínima se leen al instante (Firebase Auth y Remote Config
        // ya cargados en JetPackApp), así que no hace falta retenerla más.
        installSplashScreen()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleIntent(intent)

        // Inicializar AdMob
        MobileAds.initialize(this) {}

        // Configurar OpenStreetMap
        Configuration.getInstance().apply {
            userAgentValue = "AngelitoRD/1.0"
            osmdroidBasePath = cacheDir
            osmdroidTileCache = cacheDir.resolve("osm_tiles")
        }
        // Borde a borde [UI-02]: barras del sistema transparentes; cada pantalla aplica
        // los insets con el padding de su Scaffold.
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val showUpdate by settingsViewModel.showForceUpdate.collectAsState()

            // Modo y tema de color: solo en el teléfono, se aplican al instante [R-07, R-08, R-09]
            val themeMode by preferencesManager.themeModeFlow.collectAsStateWithLifecycle()
            val colorTheme by preferencesManager.colorThemeFlow.collectAsStateWithLifecycle()
            val darkTheme = when (themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            // Íconos de las barras claros u oscuros según el tema de la app,
            // que puede ser distinto al del sistema
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        Color.TRANSPARENT,
                        Color.TRANSPARENT
                    ) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(
                        LightNavigationScrim,
                        DarkNavigationScrim
                    ) { darkTheme }
                )
                onDispose {}
            }

            AngelitoRDTheme(darkTheme = darkTheme, colorTheme = colorTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (showUpdate) {
                        // Bloqueamos la app mostrando SOLO el diálogo
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            ForceUpdateDialog(context)
                        }
                    } else {
                        // Si la versión es correcta, cargamos la navegación normal de la App
                        AngelitoApp()
                    }
                }
            }
        }
    }
}

/** Velo de la barra de navegación de 3 botones (la de gestos queda transparente). */
private val LightNavigationScrim = Color.argb(0xE6, 0xFF, 0xFF, 0xFF)
private val DarkNavigationScrim = Color.argb(0x80, 0x1B, 0x1B, 0x1B)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AngelitoApp(
    authViewModel: AuthViewModel = hiltViewModel(),
    groupViewModel: GroupViewModel = hiltViewModel(),
    profileViewModel: ProfileViewModel = hiltViewModel(),
    settingsViewModel: SettingsViewModel = hiltViewModel()
) {
    val navController = rememberNavController()
    val currentUser by authViewModel.currentUser.collectAsState()

    val versionApp = stringResource(id = R.string.app_version_name)

    // Introducción solo la primera vez que se abre la app y sin sesión. A quien ya la usaba
    // y actualiza no se le muestra: se marca como vista. [T-01]
    val startDestination = remember {
        when {
            currentUser != null -> {
                if (!settingsViewModel.onboardingSeen) settingsViewModel.markOnboardingSeen()
                "home"
            }
            !settingsViewModel.onboardingSeen -> "onboarding"
            else -> "login"
        }
    }

    LaunchedEffect(Unit){
        settingsViewModel.checkVersion(versionApp)
    }

    LaunchedEffect(currentUser) {
        // Sin sesión: al login, salvo si ya está ahí o viendo la introducción [T-01]
        val route = navController.currentBackStackEntry?.destination?.route
        if (currentUser == null && route != null && route !in setOf("login", "signup", "onboarding")) {
            navController.navigate("login") {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    // Enlace de invitación: abrir "Unirse" cuando haya sesión y ya se salió del login [E-03]
    val linkCode by groupViewModel.linkInviteCode.collectAsStateWithLifecycle()
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    LaunchedEffect(linkCode, currentRoute, currentUser) {
        if (linkCode != null && currentUser != null &&
            currentRoute !in setOf(null, "login", "signup", "join_group")
        ) {
            navController.navigate("join_group") { launchSingleTop = true }
        }
    }

    // Notificación: abrir su grupo, también si hay otro abierto [N-09]
    val notificationGroupId by groupViewModel.notificationGroupId.collectAsStateWithLifecycle()
    LaunchedEffect(notificationGroupId, currentRoute, currentUser) {
        val groupId = notificationGroupId
        if (groupId != null && currentUser != null && currentRoute !in setOf(null, "login", "signup")) {
            groupViewModel.openFromNotification(null)
            navController.navigate("group_detail/$groupId") { popUpTo("home") }
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        // Primera vez: al terminar o saltar, al login [T-01]
        composable("onboarding") {
            OnboardingScreen(onFinish = {
                settingsViewModel.markOnboardingSeen()
                navController.navigate("login") {
                    popUpTo("onboarding") { inclusive = true }
                }
            })
        }

        // Desde Ayuda: al terminar, vuelve a Ayuda
        composable("onboarding_again") {
            OnboardingScreen(onFinish = { navController.popBackStack() })
        }

        // Entrar y Crear cuenta: una pantalla con pestañas [R-01]
        composable("login") {
            LoginScreen(
                viewModel = authViewModel,
                onLoginSuccess = {
                    navController.navigate("home") {
                        popUpTo("login") { inclusive = true }
                    }
                },
                onNavigateToTerms = { navController.navigate("terms") },
                onNavigateToPrivacy = { navController.navigate("privacy") }
            )
        }

        composable("signup") {
            LoginScreen(
                viewModel = authViewModel,
                initialTab = AuthTab.SignUp,
                onLoginSuccess = {
                    navController.navigate("home") {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onNavigateToTerms = { navController.navigate("terms") },
                onNavigateToPrivacy = { navController.navigate("privacy") }
            )
        }

        composable("profile") {
            ProfileScreen(
                viewModel = profileViewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable("home") {
            HomeScreenWithScaffold(
                groupViewModel = groupViewModel,
                authViewModel = authViewModel,
                profileViewModel = profileViewModel,
                settingsViewModel = settingsViewModel,
                onCreateGroupClick = {
                    navController.navigate("create_group")
                },
                onJoinGroupClick = {
                    navController.navigate("join_group")
                },
                onGroupClick = { groupId ->
                    navController.navigate("group_detail/$groupId")
                },
                onNavigateToProfile = {
                    navController.navigate("profile")
                },
                onNavigateToSettings = {
                    navController.navigate("settings")
                }
            )
        }

        composable("create_group") {
            CreateGroupScreen(
                viewModel = groupViewModel,
                onGroupCreated = { groupId ->
                    navController.navigate("group_detail/$groupId") {
                        popUpTo("home")
                    }
                },
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable("join_group") {
            JoinGroupScreen(
                viewModel = groupViewModel,
                // "Esperando aprobación" aparece en la pantalla principal [E-08]
                onRequestSent = { navController.popBackStack("home", inclusive = false) },
                onAlreadyMember = { groupId ->
                    navController.navigate("group_detail/$groupId") {
                        popUpTo("home")
                    }
                },
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable("group_detail/{groupId}") { backStackEntry ->
            val groupId = backStackEntry.arguments?.getString("groupId") ?: return@composable
            val userInfo by profileViewModel.userInfo.collectAsStateWithLifecycle()
            GroupDetailScreen(
                groupId = groupId,
                viewModel = groupViewModel,
                isHidden = userInfo?.hiddenGroups?.contains(groupId) == true,
                onHiddenChange = { profileViewModel.setGroupHidden(groupId, it) },
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToEdit = {
                    navController.navigate("edit_group/$groupId")
                }
            )
        }

        composable("edit_group/{groupId}") { backStackEntry ->
            val groupId = backStackEntry.arguments?.getString("groupId") ?: return@composable
            val group by groupViewModel.currentGroup.collectAsStateWithLifecycle()

            group?.takeIf { it.groupId == groupId }?.let { currentGroup ->
                EditGroupScreen(
                    group = currentGroup,
                    viewModel = groupViewModel,
                    onNavigateBack = {
                        navController.popBackStack()
                    }
                )
            }
        }

        composable("settings") {
            SettingsScreen(
                viewModel = hiltViewModel(),
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToAbout = {
                    navController.navigate("about")
                },
                onNavigateToTerms = {
                    navController.navigate("terms")
                },
                onNavigateToPrivacy = {
                    navController.navigate("privacy")
                },
                onNavigateToHelp = {
                    navController.navigate("help")
                },
                onNavigateToAppearance = {
                    navController.navigate("appearance")
                }
            )
        }

        // Modo y tema de color [R-08, R-09]
        composable("appearance") {
            AppearanceScreen(
                viewModel = settingsViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable("about") {
            AboutScreen(
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable("terms") {
            TermsAndConditionsScreen(
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable("privacy") {
            PrivacyPolicyScreen(
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable("help") {
            HelpAndSupportScreen(
                onNavigateBack = {
                    navController.popBackStack()
                },
                onShowIntro = { navController.navigate("onboarding_again") }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreenWithScaffold(
    groupViewModel: GroupViewModel,
    authViewModel: AuthViewModel,
    profileViewModel: ProfileViewModel,
    settingsViewModel: SettingsViewModel,
    onCreateGroupClick: () -> Unit,
    onJoinGroupClick: () -> Unit,
    onGroupClick: (String) -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    var showOptionsDialog by remember { mutableStateOf(false) }

    // Pedir el permiso de notificaciones cuando ya tiene sentido: el usuario
    // tiene al menos un grupo (lo creó o se unió). Una sola vez. [N-03]
    val context = LocalContext.current
    val groups by groupViewModel.userGroups.collectAsStateWithLifecycle()
    var showNotificationPrompt by remember { mutableStateOf(false) }
    LaunchedEffect(groups.isNotEmpty()) {
        if (groups.isNotEmpty() &&
            context.needsNotificationPermission() &&
            settingsViewModel.shouldAskNotificationPermission()
        ) {
            showNotificationPrompt = true
        }
    }
    NotificationPermissionPrompt(
        visible = showNotificationPrompt,
        onFinished = {
            showNotificationPrompt = false
            settingsViewModel.markNotificationPermissionAsked()
        }
    )

    val currentUser = FirebaseAuth.getInstance().currentUser
    val userInfo by profileViewModel.userInfo.collectAsState()
    // Cantidad de grupos de la lista en vivo: 0 lecturas extra [P-03]
    val groupCount = groups.size

    LaunchedEffect(currentUser?.uid) {
        currentUser?.uid?.let { profileViewModel.loadUserInfo(it) }
    }

    // Verificación de correo [C-12]. Al volver a la app (por ejemplo, después de abrir el
    // enlace en el correo) se revisa sola. "Ahora no" la oculta hasta la próxima vez.
    val needsVerification by authViewModel.needsEmailVerification.collectAsStateWithLifecycle()
    val verificationNotice by authViewModel.verificationNotice.collectAsStateWithLifecycle()
    var verificationDismissed by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        authViewModel.refreshEmailVerification()
        onPauseOrDispose { }
    }

    // Sin grupos, la pantalla ya trae "Crear grupo" y "Unirme": el botón + sobra [UI-06]
    val groupsState by groupViewModel.userGroupsState.collectAsStateWithLifecycle()
    val myRequests by groupViewModel.myJoinRequests.collectAsStateWithLifecycle()
    val notices by groupViewModel.groupNotices.collectAsStateWithLifecycle()
    val showEmpty = isHomeEmpty(groupsState, myRequests, notices)

    Scaffold(
        topBar = {
            AppTopBarWithLogo(
                actions = {
                    UserProfileMenu(
                        user = userInfo,
                        email = currentUser?.email ?: "",
                        groupCount = groupCount,
                        onProfileClick = onNavigateToProfile,
                        onSettingsClick = onNavigateToSettings,
                        onSignOut = {
                            authViewModel.signOut()
                        }
                    )
                }
            )
        },
        floatingActionButton = {
            if (!showEmpty) {
                FloatingActionButton(
                    onClick = { showOptionsDialog = true }
                ) {
                    Icon(Icons.Default.Add, contentDescription = stringResource(R.string.home_fab_description))
                }
            }
        },
        // Anuncio en el bottomBar: el botón flotante queda siempre arriba [R-16]
        bottomBar = { AdBannerBar() }
    ) { padding ->
        HomeScreen(
            viewModel = groupViewModel,
            hiddenGroupIds = userInfo?.hiddenGroups.orEmpty(),
            onGroupClick = onGroupClick,
            onCreateGroupClick = onCreateGroupClick,
            onJoinGroupClick = onJoinGroupClick,
            modifier = Modifier.padding(padding),
            topContent = {
                // Correo sin verificar: aviso con "Reenviar", sin bloquear nada [C-12]
                if (needsVerification && !verificationDismissed) {
                    EmailVerificationBanner(
                        email = currentUser?.email.orEmpty(),
                        notice = verificationNotice,
                        onResend = { authViewModel.resendVerificationEmail() },
                        onCheckAgain = { authViewModel.refreshEmailVerification(userAsked = true) },
                        onDismiss = { verificationDismissed = true },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        )

        if (showOptionsDialog) {
            AlertDialog(
                onDismissRequest = { showOptionsDialog = false },
                title = { Text(stringResource(R.string.home_options_title)) },
                text = {
                    Column {
                        ElevatedCard(
                            onClick = {
                                showOptionsDialog = false
                                onCreateGroupClick()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Column {
                                    Text(
                                        text = stringResource(R.string.home_create_group),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                                    )
                                    Text(
                                        text = stringResource(R.string.home_create_group_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        ElevatedCard(
                            onClick = {
                                showOptionsDialog = false
                                onJoinGroupClick()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Group,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Column {
                                    Text(
                                        text = stringResource(R.string.home_join_group),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                                    )
                                    Text(
                                        text = stringResource(R.string.home_join_group_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { showOptionsDialog = false }) {
                        Text(stringResource(R.string.common_cancel))
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: GroupViewModel,
    hiddenGroupIds: List<String>,
    onGroupClick: (String) -> Unit,
    onCreateGroupClick: () -> Unit,
    onJoinGroupClick: () -> Unit,
    modifier: Modifier = Modifier,
    topContent: @Composable () -> Unit = {}
) {
    val currentUser = FirebaseAuth.getInstance().currentUser
    // En vivo y solo mientras la pantalla está visible [G-08, G-09, P-02]
    val groupsState by viewModel.userGroupsState.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshingGroups.collectAsStateWithLifecycle()
    val seenDraws by viewModel.seenDraws.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val myRequests by viewModel.myJoinRequests.collectAsStateWithLifecycle()
    var groupToDelete by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(currentUser?.uid) {
        currentUser?.uid?.let { userId ->
            viewModel.loadUserGroups(userId)
        }
    }

    val notices by viewModel.groupNotices.collectAsStateWithLifecycle()

    // Estados que el detalle no alcanzó a consumir (ya se cerró): si quedan guardados,
    // el próximo grupo que se abra se cerraría solo
    LaunchedEffect(uiState) {
        if (uiState is GroupUiState.GroupDeleted || uiState is GroupUiState.LeftGroup ||
            uiState is GroupUiState.MemberRemoved
        ) viewModel.resetState()
    }

    Column(modifier = modifier.fillMaxSize()) {
        topContent()
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.refreshGroups() },
            modifier = Modifier.weight(1f)
        ) {
            val groups = groupsState
            when {
                // Cargando: indicador, nunca "No tienes grupos aún" [G-08]
                groups == null -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }

                // Lista vacía dentro de un LazyColumn para que también se pueda deslizar.
                // Altura mínima (no fija): con letra grande crece y se puede desplazar [UI-08]
                isHomeEmpty(groups, myRequests, notices) -> BoxWithConstraints(Modifier.fillMaxSize()) {
                    val screenHeight = maxHeight
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        item {
                            EmptyGroupsScreen(
                                onCreateGroupClick = onCreateGroupClick,
                                onJoinGroupClick = onJoinGroupClick,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = screenHeight)
                            )
                        }
                    }
                }

                else -> GroupsList(
                    groups = groups,
                    hiddenGroupIds = hiddenGroupIds,
                    myRequests = myRequests,
                    onRemoveRequest = { viewModel.cancelMyRequest(it) },
                    seenDraws = seenDraws,
                    notices = notices,
                    onDismissNotices = { viewModel.dismissNotices(it) },
                    onGroupClick = onGroupClick,
                    onDeleteGroup = { groupId ->
                        groupToDelete = groupId
                    }
                )
            }

            groupToDelete?.let { groupId ->
                AlertDialog(
                    onDismissRequest = { groupToDelete = null },
                    title = { Text(stringResource(R.string.home_delete_title)) },
                    text = {
                        Column {
                            Text(stringResource(R.string.home_delete_body))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.home_delete_warning),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                currentUser?.uid?.let { userId ->
                                    viewModel.deleteGroup(groupId, userId)
                                }
                                groupToDelete = null
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error
                            )
                        ) {
                            Text(stringResource(R.string.common_delete))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { groupToDelete = null }) {
                            Text(stringResource(R.string.common_cancel))
                        }
                    }
                )
            }
        }
    }
}

/** No hay nada que mostrar en la lista (ni grupos, ni solicitudes, ni avisos). [UI-06] */
private fun isHomeEmpty(
    groups: List<AngelitoGroup>?,
    myRequests: List<MyJoinRequest>,
    notices: GroupNotices
): Boolean = groups != null && groups.isEmpty() && myRequests.isEmpty() && notices.deleted.isEmpty()

/** Sin grupos: ilustración y los dos caminos para empezar. [UI-06] */
@Composable
fun EmptyGroupsScreen(
    onCreateGroupClick: () -> Unit,
    onJoinGroupClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        EmptyGroupsIllustration()
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = stringResource(R.string.home_empty_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.home_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(32.dp))
        Button(
            onClick = onCreateGroupClick,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.home_create_group))
        }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
            onClick = onJoinGroupClick,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
        ) {
            Icon(Icons.Default.GroupAdd, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.home_empty_join))
        }
    }
}

@Composable
fun GroupsList(
    groups: List<AngelitoGroup>,
    hiddenGroupIds: List<String>,
    myRequests: List<MyJoinRequest>,
    onRemoveRequest: (String) -> Unit,
    seenDraws: Set<String>,
    notices: GroupNotices,
    onDismissNotices: (String) -> Unit,
    onGroupClick: (String) -> Unit,
    onDeleteGroup: (String) -> Unit
) {
    val currentUserId = FirebaseAuth.getInstance().currentUser?.uid

    // COMPLETED se calcula con la fecha, no se guarda [V-03]. Los completados van a
    // "Archivados" al final [V-04]; los que la persona ocultó [M-13] quedan dentro, detrás
    // de "Ver grupos ocultos". Si el admin cambia la fecha, el grupo vuelve arriba solo.
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var showHidden by rememberSaveable { mutableStateOf(false) }
    val (archived, active) = groups
        .map { it.copy(status = it.displayStatus()) }
        .partition { it.status == GroupStatus.COMPLETED }
    val (hidden, shownArchived) = archived.partition { it.groupId in hiddenGroupIds }

    val groupItem: @Composable (AngelitoGroup) -> Unit = { group ->
        val isAdmin = group.adminId == currentUserId
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SwipeToDeleteGroupCard(
                group = group,
                isAdmin = isAdmin,
                // Quien solo organiza no tiene angelito que ver [S-10]
                hasUnseenDraw = group.isParticipant(currentUserId) &&
                    group.toDrawState().hasUnseenDraw(seenDraws),
                onClick = { onGroupClick(group.groupId) },
                onDelete = { onDeleteGroup(group.groupId) }
            )
            GroupNoticeBanners(group.groupId, notices, onDismiss = { onDismissNotices(group.groupId) })
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Grupos que el organizador eliminó [G-07]
        val deletedGroups = notices.deleted.toList()
        items(
            count = deletedGroups.size,
            key = { index -> "deleted_${deletedGroups[index].first}" }
        ) { index ->
            val (groupId, groupName) = deletedGroups[index]
            NoticeBanner(
                text = stringResource(R.string.group_deleted_notice, groupName),
                onDismiss = { onDismissNotices(groupId) }
            )
        }

        // Mis solicitudes: esperando, rechazadas o canceladas [E-08]
        items(
            count = myRequests.size,
            key = { index -> "request_${myRequests[index].groupId}" }
        ) { index ->
            val request = myRequests[index]
            MyRequestCard(request = request, onRemove = { onRemoveRequest(request.groupId) })
        }

        items(count = active.size, key = { index -> active[index].groupId }) { index ->
            groupItem(active[index])
        }

        // Archivados: plegable y cerrado al empezar [V-04]
        if (archived.isNotEmpty()) {
            item(key = "archived_header") {
                ArchivedHeader(
                    count = archived.size,
                    expanded = showArchived,
                    onToggle = { showArchived = !showArchived }
                )
            }
            if (showArchived) {
                items(count = shownArchived.size, key = { index -> shownArchived[index].groupId }) { index ->
                    groupItem(shownArchived[index])
                }
                if (hidden.isNotEmpty()) {
                    item(key = "hidden_toggle") {
                        TextButton(
                            onClick = { showHidden = !showHidden },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (showHidden) stringResource(R.string.groups_hide_hidden)
                                else stringResource(R.string.groups_show_hidden, hidden.size)
                            )
                        }
                    }
                    if (showHidden) {
                        items(count = hidden.size, key = { index -> hidden[index].groupId }) { index ->
                            groupItem(hidden[index])
                        }
                    }
                }
            }
        }
    }
}

/** Encabezado plegable de "Archivados". TalkBack lo lee como título y dice si está abierto. [V-04, UI-08] */
@Composable
private fun ArchivedHeader(count: Int, expanded: Boolean, onToggle: () -> Unit) {
    val state = stringResource(if (expanded) R.string.groups_archived_expanded else R.string.groups_archived_collapsed)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onToggle)
            .semantics {
                heading()
                stateDescription = state
            }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.Archive,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = stringResource(R.string.groups_archived, count),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        Icon(
            if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeToDeleteGroupCard(
    group: AngelitoGroup,
    isAdmin: Boolean,
    hasUnseenDraw: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { dismissValue ->
            when (dismissValue) {
                SwipeToDismissBoxValue.EndToStart -> {
                    if (isAdmin) {
                        onDelete()
                    }
                    false
                }
                else -> false
            }
        }
    )

    // Deslizar no funciona con TalkBack: la misma acción en el menú de acciones [UI-08]
    val deleteLabel = stringResource(R.string.home_delete_title)
    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = isAdmin,
        modifier = if (isAdmin) Modifier.semantics {
            customActions = listOf(CustomAccessibilityAction(deleteLabel) { onDelete(); true })
        } else Modifier,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = stringResource(R.string.common_delete),
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }
    ) {
        GroupCard(group = group, onClick = onClick, isAdmin = isAdmin, hasUnseenDraw = hasUnseenDraw)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupCard(
    group: AngelitoGroup,
    onClick: () -> Unit,
    isAdmin: Boolean = false,
    hasUnseenDraw: Boolean = false
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = when (group.status) {
                GroupStatus.ASSIGNED -> MaterialTheme.colorScheme.tertiaryContainer
                GroupStatus.READY -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = group.groupName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )

                if (isAdmin) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = stringResource(R.string.group_card_admin),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Avatares de los primeros miembros y cuántos son [UI-04, UI-05]
            Row(verticalAlignment = Alignment.CenterVertically) {
                MemberAvatarStack(group = group)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = pluralStringResource(
                        R.plurals.join_preview_members,
                        group.members.size,
                        group.members.size
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Estado, cuenta regresiva, presupuesto y miembros que faltan [UI-05, V-05].
            // Todo sale del grupo que ya se escucha: 0 lecturas. FlowRow: con letra grande
            // las pastillas bajan de línea en vez de cortarse [UI-08].
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InfoPill(
                    text = stringResource(
                        when (group.status) {
                            GroupStatus.PENDING -> R.string.group_status_pending
                            GroupStatus.READY -> R.string.group_status_ready
                            GroupStatus.ASSIGNED -> R.string.group_status_assigned
                            GroupStatus.REVEALED -> R.string.group_status_revealed
                            GroupStatus.COMPLETED -> R.string.group_status_completed
                        }
                    )
                )
                group.eventDate?.let { date ->
                    InfoPill(
                        text = if (daysUntilEvent(date) < 0) eventCountdownText(date)
                        else stringResource(R.string.card_date_countdown, formatEventDate(date), eventCountdownText(date)),
                        icon = Icons.Default.Event
                    )
                }
                group.budget?.let { budget ->
                    InfoPill(
                        text = stringResource(R.string.card_budget, formatBudget(budget)),
                        icon = Icons.Default.Payments
                    )
                }
                if (group.status == GroupStatus.PENDING && group.missingMembers() > 0) {
                    InfoPill(
                        text = pluralStringResource(
                            R.plurals.card_missing_members,
                            group.missingMembers(),
                            group.missingMembers()
                        ),
                        icon = Icons.Default.PersonAdd,
                        highlighted = true
                    )
                }
            }

            // Contador de solicitudes para el admin, sin lecturas extra [E-09, N-04]
            if (isAdmin && group.pendingRequests.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.error,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = pluralStringResource(
                            R.plurals.requests_pending,
                            group.pendingRequests.size,
                            group.pendingRequests.size
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onError,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // N-06: "¡Ya se hizo el sorteo! Mira tu angelito" (tocar la tarjeta abre el grupo)
            if (hasUnseenDraw) {
                Spacer(modifier = Modifier.height(8.dp))
                DrawNoticeBanner()
            }
        }
    }
}

/** Dato corto de la tarjeta del grupo. El ícono es decorativo: el texto ya lo dice. [UI-05] */
@Composable
private fun InfoPill(
    text: String,
    icon: ImageVector? = null,
    highlighted: Boolean = false
) {
    Surface(
        color = if (highlighted) MaterialTheme.colorScheme.secondaryContainer
        else MaterialTheme.colorScheme.surface,
        contentColor = if (highlighted) MaterialTheme.colorScheme.onSecondaryContainer
        else MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.small
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(text = text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun ForceUpdateDialog(context: Context) {
    val remoteConfig = com.google.firebase.remoteconfig.FirebaseRemoteConfig.getInstance()
    // Obtenemos la versión requerida desde Firebase Remote Config
    val minVersion = remoteConfig.getString("min_version_required")
    val versionIns = stringResource(id = R.string.app_version_name)
    val packageName = context.packageName

    AlertDialog(
        onDismissRequest = { /* No permitir cerrar */ },
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        ),
        icon = {
            Icon(
                Icons.Default.Group,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
        },
        title = {
            Text(
                text = stringResource(R.string.update_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.update_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))

                // Badge de versión requerida
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text(
                        text = stringResource(R.string.update_required_version, minVersion),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.update_help),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        },
        confirmButton = {
            Button(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val playStoreUri = Uri.parse("market://details?id=$packageName")
                    val browserUri = Uri.parse("https://play.google.com/store/apps/details?id=$packageName")

                    val intent = Intent(Intent.ACTION_VIEW, playStoreUri)
                    try {
                        // Intenta abrir la App de Play Store
                        context.startActivity(intent)
                    } catch (e: Exception) {
                        // Si no tiene Play Store instalado, abre el navegador
                        context.startActivity(Intent(Intent.ACTION_VIEW, browserUri))
                    }
                }
            ) {
                Text(stringResource(R.string.update_button))
            }
        },
        dismissButton = {
            TextButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    /*val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                        data = Uri.parse("mailto:soporte.angelito@gmail.com")
                        putExtra(Intent.EXTRA_SUBJECT, "Problema con actualización - Angelito RD")
                        putExtra(Intent.EXTRA_TEXT, "Hola, tengo problemas para actualizar a la versión $minVersion. Mi versión actual es ${R.string.app_version_name}.")
                    }*/
                    // Codificamos el texto para que Gmail lo reconozca correctamente
                    val subject = Uri.encode(context.getString(R.string.update_email_subject))
                    val body = Uri.encode(context.getString(R.string.update_email_body, minVersion, versionIns))

                    // Construimos la URI completa con el esquema mailto
                    val uriString = "mailto:soporte.angelito@gmail.com?subject=$subject&body=$body"

                    val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                        data = Uri.parse(uriString)
                    }
                    try {
                        context.startActivity(emailIntent)
                    } catch (e: Exception) {
                        // En caso de que no haya ninguna app de correo instalada
                        android.widget.Toast.makeText(
                            context,
                            context.getString(R.string.common_no_email_app),
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            ) {
                Text(stringResource(R.string.update_contact))
            }
        }
    )
}
