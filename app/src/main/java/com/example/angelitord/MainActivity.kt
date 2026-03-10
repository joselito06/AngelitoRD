package com.example.angelitord

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.angelitord.models.AngelitoGroup
import com.example.angelitord.models.GroupStatus
import com.example.angelitord.ui.components.AppTopBarWithLogo
import com.example.angelitord.ui.components.UserProfileMenu
import com.example.angelitord.ui.screens.AboutScreen
import com.example.angelitord.ui.screens.CreateGroupScreen
import com.example.angelitord.ui.screens.EditGroupScreen
import com.example.angelitord.ui.screens.GroupDetailScreen
import com.example.angelitord.ui.screens.HelpAndSupportScreen
import com.example.angelitord.ui.screens.JoinGroupScreen
import com.example.angelitord.ui.screens.LoginScreen
import com.example.angelitord.ui.screens.PrivacyPolicyScreen
import com.example.angelitord.ui.screens.ProfileScreen
import com.example.angelitord.ui.screens.SettingsScreen
import com.example.angelitord.ui.screens.SignUpScreen
import com.example.angelitord.ui.screens.TermsAndConditionsScreen
import com.example.angelitord.ui.theme.AngelitoRDTheme
import com.example.angelitord.utils.VersionUtils
import com.example.angelitord.viewmodel.AuthViewModel
import com.example.angelitord.viewmodel.GroupViewModel
import com.example.angelitord.viewmodel.ProfileViewModel
import com.example.angelitord.viewmodel.SettingsViewModel
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.remoteconfig.BuildConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import dagger.hilt.android.AndroidEntryPoint
import org.osmdroid.config.Configuration
import kotlin.getValue

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    val settingsViewModel: SettingsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Inicializar AdMob
        MobileAds.initialize(this) {}

        // Configurar OpenStreetMap
        Configuration.getInstance().apply {
            userAgentValue = "AngelitoRD/1.0"
            osmdroidBasePath = cacheDir
            osmdroidTileCache = cacheDir.resolve("osm_tiles")
        }

        setContent {
            val context = LocalContext.current
            val showUpdate by settingsViewModel.showForceUpdate.collectAsState()

            val settings by settingsViewModel.settings.collectAsStateWithLifecycle()

            if (showUpdate) {
                // Bloqueamos la app mostrando SOLO el diálogo
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ForceUpdateDialog(context)
                }
            } else {
                // Si la versión es correcta, cargamos la navegación normal de la App
                AngelitoRDTheme(
                    darkTheme = settings.darkThemeEnabled
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        AngelitoApp()
                    }
                }
            }

        }
    }
}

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

    val startDestination = if (currentUser != null) "home" else "login"

    LaunchedEffect(Unit){
        settingsViewModel.checkVersion(versionApp)
    }

    LaunchedEffect(currentUser) {
        if (currentUser == null) {
            navController.navigate("login") {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable("login") {
            LoginScreen(
                viewModel = authViewModel,
                onLoginSuccess = {
                    navController.navigate("home") {
                        popUpTo("login") { inclusive = true }
                    }
                },
                onNavigateToSignUp = {
                    navController.navigate("signup")
                }
            )
        }

        composable("signup") {
            SignUpScreen(
                viewModel = authViewModel,
                onSignUpSuccess = {
                    navController.navigate("home") {
                        popUpTo("login") { inclusive = true }
                    }
                },
                onNavigateToLogin = {
                    navController.popBackStack()
                },
                onNavigateToTerms = {
                    navController.navigate("terms")
                },
                onNavigateToPrivacy = {
                    navController.navigate("privacy")
                }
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
                onGroupJoined = { groupId ->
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
            GroupDetailScreen(
                groupId = groupId,
                viewModel = groupViewModel,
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
            val group by groupViewModel.currentGroup.collectAsState()

            group?.let { currentGroup ->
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
                }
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
                }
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
    onCreateGroupClick: () -> Unit,
    onJoinGroupClick: () -> Unit,
    onGroupClick: (String) -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    var showOptionsDialog by remember { mutableStateOf(false) }

    val currentUser = FirebaseAuth.getInstance().currentUser
    val userInfo by profileViewModel.userInfo.collectAsState()
    val groupCount by profileViewModel.groupCount.collectAsState()

    LaunchedEffect(currentUser?.uid) {
        currentUser?.uid?.let { profileViewModel.loadUserInfo(it) }
    }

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
            FloatingActionButton(
                onClick = { showOptionsDialog = true }
            ) {
                Icon(Icons.Default.Add, contentDescription = "Opciones")
            }
        }
    ) { padding ->
        HomeScreen(
            viewModel = groupViewModel,
            onGroupClick = onGroupClick,
            modifier = Modifier.padding(padding)
        )

        if (showOptionsDialog) {
            AlertDialog(
                onDismissRequest = { showOptionsDialog = false },
                title = { Text("¿Qué deseas hacer?") },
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
                                        text = "Crear Grupo",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                                    )
                                    Text(
                                        text = "Serás el administrador",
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
                                        text = "Unirse a Grupo",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                                    )
                                    Text(
                                        text = "Ingresa el código compartido",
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
                        Text("Cancelar")
                    }
                }
            )
        }
    }
}

@Composable
fun HomeScreen(
    viewModel: GroupViewModel,
    onGroupClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser = FirebaseAuth.getInstance().currentUser
    val groups by viewModel.userGroups.collectAsState()
    var groupToDelete by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(currentUser?.uid) {
        currentUser?.uid?.let { userId ->
            viewModel.loadUserGroups(userId)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f)) {
            if (groups.isEmpty()) {
                EmptyGroupsScreen()
            } else {
                GroupsList(
                    groups = groups,
                    onGroupClick = onGroupClick,
                    onDeleteGroup = { groupId ->
                        groupToDelete = groupId
                    }
                )
            }

            groupToDelete?.let { groupId ->
                AlertDialog(
                    onDismissRequest = { groupToDelete = null },
                    title = { Text("Eliminar Grupo") },
                    text = {
                        Column {
                            Text("¿Estás seguro de que deseas eliminar este grupo?")
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Esta acción no se puede deshacer.",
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
                            Text("Eliminar")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { groupToDelete = null }) {
                            Text("Cancelar")
                        }
                    }
                )
            }
        }
        
        // Banner de AdMob al final de la pantalla
        AdBanner(modifier = Modifier.padding(vertical = 8.dp))
    }
}

@Composable
fun AdBanner(modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { context ->
            AdView(context).apply {
                setAdSize(AdSize.BANNER)
                // ID de prueba de Google
                adUnitId = context.getString(R.string.ad_banner_id)
                loadAd(AdRequest.Builder().build())
            }
        }
    )
}

@Composable
fun EmptyGroupsScreen() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "🎁",
                style = MaterialTheme.typography.displayLarge
            )
            Spacer(modifier = Modifier.padding(16.dp))
            Text(
                text = "No tienes grupos aún",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "¡Crea uno usando el botón +!",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun GroupsList(
    groups: List<AngelitoGroup>,
    onGroupClick: (String) -> Unit,
    onDeleteGroup: (String) -> Unit
) {
    val currentUserId = FirebaseAuth.getInstance().currentUser?.uid

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(
            count = groups.size,
            key = { index -> groups[index].groupId }
        ) { index ->
            val group = groups[index]
            val isAdmin = group.adminId == currentUserId

            SwipeToDeleteGroupCard(
                group = group,
                isAdmin = isAdmin,
                onClick = { onGroupClick(group.groupId) },
                onDelete = { onDeleteGroup(group.groupId) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeToDeleteGroupCard(
    group: AngelitoGroup,
    isAdmin: Boolean,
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

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = isAdmin,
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
                        contentDescription = "Eliminar",
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }
    ) {
        GroupCard(group = group, onClick = onClick, isAdmin = isAdmin)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupCard(
    group: AngelitoGroup,
    onClick: () -> Unit,
    isAdmin: Boolean = false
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
                            text = "Admin",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.padding(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "${group.members.size} miembros",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "•",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = when (group.status) {
                        GroupStatus.PENDING -> "⏳ Esperando"
                        GroupStatus.READY -> "✅ Listo"
                        GroupStatus.ASSIGNED -> "🎁 Sorteado"
                        GroupStatus.REVEALED -> "👀 Revelado"
                        GroupStatus.COMPLETED -> "✨ Completado"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (group.eventDate != null) {
                Spacer(modifier = Modifier.padding(4.dp))
                Text(
                    text = "📅 ${java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault()).format(java.util.Date(group.eventDate))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun ForceUpdateDialog(context: Context) {
    AlertDialog(
        onDismissRequest = { /* No permitir cerrar */ },
        title = { Text("Actualización Obligatoria", fontWeight = FontWeight.Bold) },
        text = { Text("Para seguir usando AngelitoRD, debes instalar la versión más reciente. Esta versión ya no es compatible.") },
        confirmButton = {
            Button(
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        data = Uri.parse("market://details?id=${context.packageName}")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
            ) {
                Text("Actualizar ahora")
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    )
}
