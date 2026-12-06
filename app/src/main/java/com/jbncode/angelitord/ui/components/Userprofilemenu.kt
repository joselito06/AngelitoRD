package com.jbncode.angelitord.ui.components


import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jbncode.angelitord.R
import com.jbncode.angelitord.models.User

// El avatar con iniciales y color por usuario está en UserAvatar.kt [C-13]

/**
 * Menú de usuario con avatar y opciones
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProfileMenu(
    user: User?,
    email: String,
    groupCount: Int,
    onProfileClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        // Avatar clickeable. TalkBack dice qué hace, no las iniciales [UI-08]
        val menuDescription = stringResource(R.string.menu_profile_description)
        IconButton(
            onClick = { showMenu = true },
            modifier = Modifier.semantics { contentDescription = menuDescription }
        ) {
            if (user != null) {
                UserAvatar(name = user.name, uid = user.userId, size = 36.dp)
            } else {
                Icon(
                    Icons.Default.AccountCircle,
                    contentDescription = null,
                    modifier = Modifier.size(36.dp)
                )
            }
        }

        // Menú desplegable
        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
            modifier = Modifier.width(280.dp)
        ) {
            // Header con información del usuario
            UserMenuHeader(
                name = user?.name ?: stringResource(R.string.menu_user_fallback),
                uid = user?.userId.orEmpty(),
                email = email,
                groupCount = groupCount
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            // Opción: Mi Perfil
            DropdownMenuItem(
                text = {
                    Column {
                        Text(
                            stringResource(R.string.menu_profile),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            stringResource(R.string.menu_profile_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                onClick = {
                    onProfileClick()
                    showMenu = false
                },
                leadingIcon = {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            )

            // Opción: Configuración (para futuro)
            DropdownMenuItem(
                text = {
                    Column {
                        Text(
                            stringResource(R.string.menu_settings),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            stringResource(R.string.menu_settings_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                onClick = {
                    onSettingsClick()
                    showMenu = false
                },
                leadingIcon = {
                    Icon(
                        Icons.Default.Settings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            // Opción: Cerrar Sesión
            DropdownMenuItem(
                text = {
                    Column {
                        Text(
                            stringResource(R.string.menu_sign_out),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            stringResource(R.string.menu_sign_out_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                onClick = {
                    onSignOut()
                    showMenu = false
                },
                leadingIcon = {
                    Icon(
                        Icons.Default.ExitToApp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            )
        }
    }
}

/**
 * Header del menú con información del usuario
 */
@Composable
private fun UserMenuHeader(
    name: String,
    uid: String,
    email: String,
    groupCount: Int
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            // Avatar grande
            UserAvatar(name = name, uid = uid, size = 56.dp)

            Spacer(modifier = Modifier.width(12.dp))

            // Información del usuario
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = email,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Estadísticas rápidas
        Spacer(modifier = Modifier.height(12.dp))

        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = MaterialTheme.shapes.small
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                QuickStat(
                    icon = Icons.Default.Group,
                    value = groupCount.toString(),
                    label = stringResource(R.string.menu_stat_groups)
                )
                QuickStat(
                    icon = Icons.Default.CardGiftcard,
                    value = "🎁",
                    label = stringResource(R.string.menu_stat_angelito)
                )
            }
        }
    }
}

/**
 * Componente de estadística rápida
 */
@Composable
private fun RowScope.QuickStat(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String
) {
    Row(
        modifier = Modifier.weight(1f),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSecondaryContainer
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

/**
 * Versión simplificada para TopBar
 */
@Composable
fun UserAvatarButton(
    user: User?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val menuDescription = stringResource(R.string.menu_profile_description)
    IconButton(
        onClick = onClick,
        modifier = modifier.semantics { contentDescription = menuDescription }
    ) {
        if (user != null) {
            UserAvatar(name = user.name, uid = user.userId, size = 36.dp)
        } else {
            Icon(
                Icons.Default.AccountCircle,
                contentDescription = null,
                modifier = Modifier.size(36.dp)
            )
        }
    }
}
