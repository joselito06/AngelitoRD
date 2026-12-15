package com.jbncode.angelitord

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.GroupStatus
import com.jbncode.angelitord.models.MyJoinRequest
import com.jbncode.angelitord.ui.components.GroupNoticeBanners
import com.jbncode.angelitord.ui.components.NoticeBanner
import com.jbncode.angelitord.utils.GroupNotices
import com.jbncode.angelitord.utils.AppInfo
import com.jbncode.angelitord.utils.InviteCodes
import com.jbncode.angelitord.utils.displayStatus
import com.jbncode.angelitord.utils.hasUnseenDraw
import com.jbncode.angelitord.utils.toDrawState
import com.jbncode.angelitord.ui.components.NotificationPermissionPrompt
import com.jbncode.angelitord.ui.components.needsNotificationPermission
import com.jbncode.angelitord.ui.components.UserProfileMenu
import com.jbncode.angelitord.ui.components.EmailVerificationBanner
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.jbncode.angelitord.ui.components.EmptyGroupsIllustration
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.TextAlign
import com.jbncode.angelitord.utils.isParticipant
import com.jbncode.angelitord.ui.screens.AboutScreen
import com.jbncode.angelitord.ui.screens.CreateGroupScreen
import com.jbncode.angelitord.ui.screens.EditGroupScreen
import com.jbncode.angelitord.ui.screens.GroupDetailScreen
import com.jbncode.angelitord.ui.screens.HelpAndSupportScreen
import com.jbncode.angelitord.ui.screens.JoinGroupScreen
import com.jbncode.angelitord.ui.screens.LoginScreen
import com.jbncode.angelitord.ui.screens.OnboardingScreen
import com.jbncode.angelitord.ui.screens.WelcomeScreen
import com.jbncode.angelitord.utils.RegionManager
import com.jbncode.angelitord.ui.screens.PrivacyPolicyScreen
import com.jbncode.angelitord.ui.screens.ProfileScreen
import com.jbncode.angelitord.ui.screens.SettingsScreen
import com.jbncode.angelitord.ui.screens.AuthTab
import com.jbncode.angelitord.ui.screens.InviteScreen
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
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.AndroidEntryPoint
import androidx.activity.compose.BackHandler
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffold
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import com.jbncode.angelitord.ui.components.AngelitoNavigationSuite
import com.jbncode.angelitord.ui.components.EmptyDetailPane
import com.jbncode.angelitord.ui.components.TopDestinations
import com.jbncode.angelitord.ui.components.navigationTypeFor
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.semantics.contentDescription
import com.jbncode.angelitord.ui.components.HomeGroupCard
import com.jbncode.angelitord.ui.components.HomeSectionHeader
import com.jbncode.angelitord.ui.components.MyRequestTonalCard
import com.jbncode.angelitord.ui.components.ArchivedToggle
import com.jbncode.angelitord.ui.components.AdBannerBar
import com.jbncode.angelitord.ui.components.RewardOfferHost
import com.jbncode.angelitord.utils.AdManager
import com.jbncode.angelitord.utils.AppNotices
import com.jbncode.angelitord.utils.LocalCountry
import androidx.compose.runtime.CompositionLocalProvider
import com.jbncode.angelitord.ui.components.AppNoticeCard
import com.jbncode.angelitord.ui.components.MaintenanceScreen
import com.jbncode.angelitord.ui.components.formWidth
import com.google.firebase.remoteconfig.ConfigUpdateListenerRegistration
import com.jbncode.angelitord.utils.findActivity
import com.jbncode.angelitord.ui.components.NativeAdCard
import com.jbncode.angelitord.utils.PreferencesManager
import javax.inject.Inject
import kotlin.getValue

/** Ruta de Mi perfil (acepta `?password=true`). */
private const val PROFILE_ROUTE = "profile"

@AndroidEntryPoint
// AppCompatActivity (no ComponentActivity): así AppCompatDelegate.setApplicationLocales cambia
// el idioma sin reiniciar, también en Android 12 o menos [R-30]
class MainActivity : AppCompatActivity() {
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

    /**
     * Pide valores a Remote Config solo con la app abierta, nunca desde un Worker. La librería
     * respeta el intervalo mínimo (6 h en release): dentro de ese plazo responde con lo
     * guardado en el teléfono y no gasta consulta. Si llegan valores nuevos, se revisa otra vez
     * la versión mínima y el aviso de mantenimiento. [R-34, R-43]
     * Excepciones (AppNotices): la actualización en vivo, "Reintentar" en mantenimiento y,
     * con un aviso activo, una consulta cada 30 min al volver a la app.
     */
    private fun fetchRemoteConfig() {
        val version = getString(R.string.app_version_name)
        com.google.firebase.remoteconfig.FirebaseRemoteConfig.getInstance()
            .fetchAndActivate()
            .addOnSuccessListener(this) { activated ->
                AppNotices.markFetched()
                if (activated) {
                    settingsViewModel.checkVersion(version)
                    AppNotices.refreshFromActivated()
                }
            }
    }

    /** Remote Config en vivo mientras la app está en primer plano [R-43]. */
    private var configUpdates: ConfigUpdateListenerRegistration? = null

    override fun onStart() {
        super.onStart()
        AdManager.onAppForeground()
        // Aviso o mantenimiento sin reiniciar la app [R-43]
        val version = getString(R.string.app_version_name)
        configUpdates = AppNotices.listenForUpdates { settingsViewModel.checkVersion(version) }
        AppNotices.onForeground()
        // Última actividad, como máximo una vez al día [C-10]
        authViewModel.recordDailyActivity()
    }

    override fun onStop() {
        super.onStop()
        configUpdates?.remove()
        configUpdates = null
        // Cuenta el tiempo fuera de la app para la sesión del intersticial [AD-02]
        AdManager.onAppBackground()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Pantalla de inicio con el logo [UI-09]: antes de super.onCreate.
        // La sesión y la versión mínima se leen al instante (Firebase Auth y los valores de
        // Remote Config ya activados), así que no hace falta retenerla más.
        installSplashScreen()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            handleIntent(intent)
            fetchRemoteConfig()
        }

        // Avisos y mantenimiento con los últimos valores guardados de Remote Config, antes del
        // primer cuadro: sin conexión también bloquea si corresponde [R-43]
        AppNotices.init(this)

        // Borde a borde [UI-02]: barras del sistema transparentes; cada pantalla aplica
        // los insets con el padding de su Scaffold.
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val showUpdate by settingsViewModel.showForceUpdate.collectAsState()
            val notices by AppNotices.state.collectAsStateWithLifecycle()
            // País en vivo: cambiarlo vuelve a dibujar todo con el formato nuevo, sin recrear [R-45]
            val country by RegionManager.countryFlow.collectAsStateWithLifecycle()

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

            CompositionLocalProvider(LocalCountry provides country) {
            AngelitoRDTheme(darkTheme = darkTheme, colorTheme = colorTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val maintenance = notices.block
                    if (maintenance != null) {
                        // Cubre toda la app y no se puede saltar; sin la app debajo no hay
                        // lecturas de Firestore mientras dura [R-43]
                        MaintenanceScreen(block = maintenance, onRetry = { AppNotices.retry() })
                    } else if (showUpdate) {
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

        // Anuncios [R-40, R-45]: el consentimiento (UMP) carga un WebView y cambia recursos;
        // si corre mientras Android arma la ventana, ésta no encuentra android:id/content y la app
        // se cierra ("Window couldn't find content container view", NullPointerException en
        // getChildAt al recrear). Por eso va después de setContent, cuando la ventana ya existe.
        // MobileAds.initialize y la carga de anuncios salen de ahí, así que también quedan después.
        window.decorView.post {
            if (!isFinishing && !isDestroyed) AdManager.gatherConsent(this)
        }
    }
}

/** Velo de la barra de navegación de 3 botones (la de gestos queda transparente). */
private val LightNavigationScrim = Color.argb(0xE6, 0xFF, 0xFF, 0xFF)
private val DarkNavigationScrim = Color.argb(0x80, 0x1B, 0x1B, 0x1B)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3AdaptiveApi::class)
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

    // Bienvenida (idioma y país) e Introducción solo la primera vez que se abre la app y sin
    // sesión. A quien ya la usaba y actualiza no se le muestran: se marcan como vistas. [T-01, R-32]
    val appContext = LocalContext.current.applicationContext
    val startDestination = remember {
        when {
            currentUser != null -> {
                if (!settingsViewModel.onboardingSeen) settingsViewModel.markOnboardingSeen()
                if (!RegionManager.welcomeSeen(appContext)) RegionManager.markWelcomeSeen(appContext)
                "home"
            }
            !settingsViewModel.onboardingSeen ->
                if (RegionManager.welcomeSeen(appContext)) "onboarding" else "welcome"
            else -> "login"
        }
    }

    LaunchedEffect(Unit){
        settingsViewModel.checkVersion(versionApp)
    }

    LaunchedEffect(currentUser) {
        // Sin sesión: al login, salvo si ya está ahí o viendo la introducción [T-01]
        val route = navController.currentBackStackEntry?.destination?.route
        if (currentUser == null && route != null && route !in setOf("login", "signup", "onboarding", "welcome")) {
            navController.navigate("login") {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    // Enlace de invitación: abrir "Unirse" cuando haya sesión y ya se salió del login [E-03]
    val linkCode by groupViewModel.linkInviteCode.collectAsStateWithLifecycle()
    // Sin los argumentos opcionales ("profile?password={password}" → "profile")
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route?.substringBefore('?')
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

    // Barra abajo en teléfono, riel en pantalla ancha, solo en los destinos principales [R-03]
    val adaptiveInfo = currentWindowAdaptiveInfo()
    val showNavigation = currentUser != null && currentRoute in TopDestinations.map { it.route }
    val navigationType = navigationTypeFor(adaptiveInfo, showNavigation)
    val railShown = navigationType != NavigationSuiteType.None &&
        navigationType != NavigationSuiteType.NavigationBar

    AngelitoNavigationSuite(
        layoutType = navigationType,
        currentRoute = currentRoute,
        onNavigate = { route ->
            navController.navigate(route) {
                popUpTo("home") { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        },
        onNewGroup = { navController.navigate("create_group") }
    ) {
    Box(Modifier.fillMaxSize()) {
    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        // Primera vez: idioma y país, y luego la Introducción [R-32]
        composable("welcome") {
            WelcomeScreen(onContinue = {
                navController.navigate("onboarding") {
                    popUpTo("welcome") { inclusive = true }
                }
            })
        }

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

        // Mi perfil (diseño Perfil). ?password=true abre "Cambiar contraseña" (desde Configuración)
        composable(
            "$PROFILE_ROUTE?password={password}",
            arguments = listOf(navArgument("password") { type = NavType.BoolType; defaultValue = false })
        ) { backStackEntry ->
            ProfileScreen(
                viewModel = profileViewModel,
                // Cifras con los grupos que la lista ya tiene en memoria: 0 lecturas [P-03]
                groups = remember { groupViewModel.knownUserGroups },
                openChangePassword = backStackEntry.arguments?.getBoolean("password") == true,
                onNavigateBack = { navController.popBackStack() },
                // Perfil y Configuración se abren uno al otro: sin apilarlos una y otra vez
                onNavigateToSettings = {
                    if (!navController.popBackStack("settings", inclusive = false)) navController.navigate("settings")
                },
                onSignOut = { authViewModel.signOut() }
            )
        }

        // Mis grupos. En pantalla ancha, lista + detalle lado a lado (diseño Tablet) [R-03];
        // en teléfono, el detalle se abre en su propia pantalla (group_detail).
        composable("home") {
            val navigator = rememberListDetailPaneScaffoldNavigator<String>()
            // En adaptive 1.1+ navegar es suspend (anima el cambio de panel)
            val paneScope = rememberCoroutineScope()
            val openDetail: (String) -> Unit = { id ->
                paneScope.launch { navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, id) }
            }
            val closeDetail: () -> Unit = { paneScope.launch { navigator.navigateBack() } }
            val twoPane = navigator.scaffoldDirective.maxHorizontalPartitions > 1
            val selectedId = navigator.currentDestination?.contentKey
            BackHandler(twoPane && navigator.canNavigateBack()) { closeDetail() }
            // Al plegar con un grupo abierto, sigue abierto a pantalla completa
            LaunchedEffect(twoPane) {
                if (!twoPane && selectedId != null) {
                    navigator.navigateBack()
                    navController.navigate("group_detail/$selectedId")
                }
            }

            val list: @Composable () -> Unit = {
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
                        if (twoPane) openDetail(groupId)
                        else navController.navigate("group_detail/$groupId")
                    },
                    onNavigateToProfile = {
                        navController.navigate("profile")
                    },
                    onNavigateToSettings = {
                        navController.navigate("settings")
                    },
                    selectedGroupId = if (twoPane) selectedId else null,
                    showAdBanner = !twoPane || selectedId == null,
                    showFab = !railShown
                )
            }

            if (!twoPane) {
                list()
            } else {
                ListDetailPaneScaffold(
                    directive = navigator.scaffoldDirective,
                    value = navigator.scaffoldValue,
                    listPane = { AnimatedPane { list() } },
                    detailPane = {
                        AnimatedPane {
                            val groupId = selectedId
                            if (groupId == null) {
                                EmptyDetailPane()
                            } else key(groupId) {
                                val userInfo by profileViewModel.userInfo.collectAsStateWithLifecycle()
                                GroupDetailScreen(
                                    groupId = groupId,
                                    viewModel = groupViewModel,
                                    isHidden = userInfo?.hiddenGroups?.contains(groupId) == true,
                                    onHiddenChange = { profileViewModel.setGroupHidden(groupId, it) },
                                    onNavigateBack = closeDetail,
                                    onNavigateToEdit = { navController.navigate("edit_group/$groupId") },
                                    onOpenGroup = openDetail,
                                    onNavigateToInvite = { navController.navigate("invite/$groupId") }
                                )
                            }
                        }
                    }
                )
            }
        }

        composable("create_group") {
            val activity = LocalContext.current.findActivity()
            // Se precarga mientras llena el formulario; nunca sale durante el formulario [R-41]
            LaunchedEffect(Unit) { activity?.let { AdManager.loadInterstitial(it) } }
            CreateGroupScreen(
                viewModel = groupViewModel,
                onGroupCreated = { groupId ->
                    // El formulario ya se cerró con éxito: pausa natural antes de abrir el
                    // grupo nuevo. Con el límite global de AdManager [R-41].
                    val openGroup = {
                        navController.navigate("group_detail/$groupId") {
                            popUpTo("home")
                        }
                    }
                    if (activity != null) AdManager.showInterstitial(activity) { openGroup() }
                    else openGroup()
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
                },
                // Repetir el próximo año: abre el grupo nuevo en lugar del completado
                onOpenGroup = { newGroupId ->
                    navController.navigate("group_detail/$newGroupId") { popUpTo("home") }
                },
                onNavigateToInvite = { navController.navigate("invite/$groupId") }
            )
        }

        // Invitar: QR, código, WhatsApp, enlace y código nuevo (diseño Invitar) [R-10]
        composable("invite/{groupId}") { backStackEntry ->
            val groupId = backStackEntry.arguments?.getString("groupId") ?: return@composable
            InviteScreen(
                groupId = groupId,
                viewModel = groupViewModel,
                onNavigateBack = { navController.popBackStack() }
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
                },
                onNavigateToProfile = {
                    if (!navController.popBackStack("$PROFILE_ROUTE?password={password}", inclusive = false)) {
                        navController.navigate(PROFILE_ROUTE)
                    }
                },
                onNavigateToGuide = { navController.navigate("onboarding_again") },
                onChangePassword = { navController.navigate("$PROFILE_ROUTE?password=true") }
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
    // "¿Quitar anuncios?" al cerrar un intersticial y la hoja del premio [R-46]
    if (currentUser != null) RewardOfferHost(currentRoute)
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
    onNavigateToSettings: () -> Unit,
    // Lista + detalle en pantalla ancha [R-03]: el grupo abierto a la derecha se marca en la lista
    selectedGroupId: String? = null,
    // Con el detalle al lado, el anuncio va solo debajo del detalle
    showAdBanner: Boolean = true,
    // Con el riel, el "+" ya está arriba del riel
    showFab: Boolean = true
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
    val fabDescription = stringResource(R.string.home_fab_description)

    Scaffold(
        topBar = {
            // "Mis grupos" a la izquierda y el avatar con el menú a la derecha (diseño Inicio)
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.home_title),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.semantics { heading() }
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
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
            if (!showEmpty && showFab) {
                // "Nuevo grupo": abre crear o unirse (diseño Inicio)
                ExtendedFloatingActionButton(
                    onClick = { showOptionsDialog = true },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.home_new_group), fontSize = 15.sp, fontWeight = FontWeight.Medium) },
                    modifier = Modifier.semantics { contentDescription = fabDescription }
                )
            }
        },
        // Anuncio en el bottomBar: el botón flotante queda siempre arriba [R-16]
        bottomBar = { if (showAdBanner) AdBannerBar() }
    ) { padding ->
        HomeScreen(
            viewModel = groupViewModel,
            hiddenGroupIds = userInfo?.hiddenGroups.orEmpty(),
            selectedGroupId = selectedGroupId,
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
    selectedGroupId: String? = null,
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

    // Aviso de mantenimiento o novedades (Remote Config), arriba de todo [R-43]
    val appNotice by AppNotices.state.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        topContent()
        appNotice.card?.let { notice ->
            AppNoticeCard(
                notice = notice,
                onDismiss = { AppNotices.dismiss(notice.id) },
                modifier = Modifier
                    .formWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp)
            )
        }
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
                    selectedGroupId = selectedGroupId,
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
    onDeleteGroup: (String) -> Unit,
    selectedGroupId: String? = null
) {
    val currentUserId = FirebaseAuth.getInstance().currentUser?.uid

    // Una sola tarjeta de anuncio nativo: después del tercer grupo o, si hay menos, al final.
    // Sin consentimiento o con "Quitar anuncios" activo no aparece [R-41]
    val adsAllowed by AdManager.adsAllowed.collectAsStateWithLifecycle()
    val nativeAd by AdManager.nativeAd.collectAsStateWithLifecycle()
    val appContext = LocalContext.current.applicationContext
    LaunchedEffect(adsAllowed, groups.isNotEmpty()) {
        if (adsAllowed && groups.isNotEmpty()) AdManager.loadNativeAd(appContext)
    }
    val shownNativeAd = nativeAd.takeIf { adsAllowed && groups.isNotEmpty() }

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
                selected = group.groupId == selectedGroupId,
                onClick = { onGroupClick(group.groupId) },
                onDelete = { onDeleteGroup(group.groupId) }
            )
            GroupNoticeBanners(group.groupId, notices, onDismiss = { onDismissNotices(group.groupId) })
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 88.dp),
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

        // Mis solicitudes: esperando, rechazadas o canceladas (diseño Etapa2) [E-08]
        if (myRequests.isNotEmpty()) {
            item(key = "requests_header") {
                HomeSectionHeader(stringResource(R.string.home_section_requests, myRequests.size))
            }
        }
        items(
            count = myRequests.size,
            key = { index -> "request_${myRequests[index].groupId}" }
        ) { index ->
            val request = myRequests[index]
            MyRequestTonalCard(request = request, onRemove = { onRemoveRequest(request.groupId) })
        }

        if (active.isNotEmpty()) {
            item(key = "active_header") {
                HomeSectionHeader(stringResource(R.string.home_section_active, active.size))
            }
        }
        val adAfterThird = shownNativeAd != null && active.size >= 3
        val firstActive = if (adAfterThird) 3 else active.size
        items(count = firstActive, key = { index -> active[index].groupId }) { index ->
            groupItem(active[index])
        }
        if (adAfterThird) {
            item(key = "native_ad") { NativeAdCard(shownNativeAd) }
            items(count = active.size - 3, key = { index -> active[index + 3].groupId }) { index ->
                groupItem(active[index + 3])
            }
        }

        // Archivados: plegable y cerrado al empezar [V-04]
        if (archived.isNotEmpty()) {
            item(key = "archived_header") {
                ArchivedToggle(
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

        // Con menos de 3 grupos activos, al final de la lista
        if (shownNativeAd != null && !adAfterThird) {
            item(key = "native_ad") { NativeAdCard(shownNativeAd) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeToDeleteGroupCard(
    group: AngelitoGroup,
    isAdmin: Boolean,
    hasUnseenDraw: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    selected: Boolean = false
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
        HomeGroupCard(group = group, isAdmin = isAdmin, hasUnseenDraw = hasUnseenDraw, onClick = onClick, selected = selected)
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
                    // Codificamos el texto para que Gmail lo reconozca correctamente
                    val subject = Uri.encode(context.getString(R.string.update_email_subject))
                    val body = Uri.encode(context.getString(R.string.update_email_body, minVersion, versionIns))

                    // Construimos la URI completa con el esquema mailto
                    val uriString = "mailto:${AppInfo.SUPPORT_EMAIL}?subject=$subject&body=$body"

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
