package com.jbncode.angelitord.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldLayout
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jbncode.angelitord.R

/** Destinos principales: Grupos, Unirme, Perfil y Ayuda (diseño `Tablet`). [R-03] */
data class TopDestination(val route: String, @param:StringRes val label: Int, val icon: ImageVector)

val TopDestinations = listOf(
    TopDestination("home", R.string.nav_groups, Icons.AutoMirrored.Filled.List),
    TopDestination("join_group", R.string.nav_join, Icons.Outlined.QrCodeScanner),
    TopDestination("profile", R.string.nav_profile, Icons.Outlined.Person),
    TopDestination("help", R.string.nav_help, Icons.AutoMirrored.Outlined.HelpOutline),
)

/**
 * Barra abajo en teléfono y riel a la izquierda en pantalla ancha (tablet, plegable abierto,
 * horizontal), según el tamaño de la ventana. [R-03]
 */
fun navigationTypeFor(adaptiveInfo: WindowAdaptiveInfo, show: Boolean): NavigationSuiteType =
    if (!show) NavigationSuiteType.None
    else NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo(adaptiveInfo)

/**
 * NavigationSuiteScaffold con nuestro riel: arriba lleva el botón "+" de nuevo grupo, como en
 * el diseño `Tablet`. El contenido no repite el espacio de la barra del sistema que ya
 * ocupan la barra o el riel.
 */
@Composable
fun AngelitoNavigationSuite(
    layoutType: NavigationSuiteType,
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    onNewGroup: () -> Unit,
    content: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    NavigationSuiteScaffoldLayout(
        layoutType = layoutType,
        navigationSuite = {
            when (layoutType) {
                NavigationSuiteType.None -> Unit
                NavigationSuiteType.NavigationBar -> NavigationBar(containerColor = colors.surfaceContainer) {
                    TopDestinations.forEach { dest ->
                        NavigationBarItem(
                            selected = currentRoute == dest.route,
                            onClick = { onNavigate(dest.route) },
                            icon = { Icon(dest.icon, contentDescription = null) },
                            label = { Text(stringResource(dest.label)) },
                            // Indicador rosado como en el diseño Tablet
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = colors.primaryContainer,
                                selectedIconColor = colors.onPrimaryContainer
                            )
                        )
                    }
                }
                else -> NavigationRail(
                    containerColor = colors.surfaceContainerLow,
                    header = {
                        FloatingActionButton(
                            onClick = onNewGroup,
                            containerColor = colors.primaryContainer,
                            contentColor = colors.onPrimaryContainer,
                            shape = RoundedCornerShape(16.dp),
                            elevation = FloatingActionButtonDefaults.bottomAppBarFabElevation(),
                            modifier = Modifier.padding(top = 8.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = stringResource(R.string.home_new_group))
                        }
                    }
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(Modifier.height(12.dp))
                        TopDestinations.forEach { dest ->
                            NavigationRailItem(
                                selected = currentRoute == dest.route,
                                onClick = { onNavigate(dest.route) },
                                icon = { Icon(dest.icon, contentDescription = null, modifier = Modifier.size(22.dp)) },
                                label = { Text(stringResource(dest.label)) },
                                colors = NavigationRailItemDefaults.colors(
                                    indicatorColor = colors.primaryContainer,
                                    selectedIconColor = colors.onPrimaryContainer
                                )
                            )
                        }
                    }
                }
            }
        }
    ) {
        val consumed = when (layoutType) {
            NavigationSuiteType.None -> Modifier
            NavigationSuiteType.NavigationBar -> Modifier.consumeWindowInsets(WindowInsets.navigationBars)
            else -> Modifier.consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start))
        }
        Box(Modifier.fillMaxSize().then(consumed)) { content() }
    }
}

/** Panel derecho vacío: todavía no se eligió un grupo. */
@Composable
fun EmptyDetailPane(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(R.string.detail_pick_group),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(32.dp)
        )
    }
}
