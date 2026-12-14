package com.jbncode.angelitord.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jbncode.angelitord.R
import com.jbncode.angelitord.ui.theme.ColorTheme
import com.jbncode.angelitord.ui.theme.ThemeMode
import com.jbncode.angelitord.ui.theme.cardBorder
import com.jbncode.angelitord.ui.theme.colorSchemeFor
import com.jbncode.angelitord.viewmodel.SettingsViewModel
import com.jbncode.angelitord.ui.components.UnlockThemeSheet
import com.jbncode.angelitord.utils.AdRules
import com.jbncode.angelitord.utils.AdStore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Apariencia: modo Claro/Oscuro/Sistema y tema de color. [R-08, R-09]
 * Diseño: `docs/diseno/pantallas/Temas.png` (medidas en `html/Temas.dc.html`).
 * Todo se guarda solo en el teléfono y se aplica al instante (cero lecturas de Firebase).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit
) {
    val mode by viewModel.themeMode.collectAsStateWithLifecycle()
    val colorTheme by viewModel.colorTheme.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    // Temas especiales: se desbloquean con 2 videos, guardado solo en el teléfono [R-41]
    val adState by AdStore.state.collectAsStateWithLifecycle()
    var unlocking by remember { mutableStateOf<ColorTheme?>(null) }
    val freeThemes = remember {
        ColorTheme.entries.filter { !it.special && (it != ColorTheme.DEVICE || ColorTheme.deviceColorsAvailable) }
    }
    val specialThemes = remember { ColorTheme.entries.filter { it.special } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(R.string.appearance_title), fontSize = 20.sp, fontWeight = FontWeight.Medium)
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.common_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionLabel(stringResource(R.string.appearance_mode))
                ModeSelector(selected = mode, onSelect = viewModel::setThemeMode)
                Text(
                    text = stringResource(R.string.appearance_mode_note),
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp)
                )

                SectionLabel(stringResource(R.string.appearance_color), Modifier.padding(top = 8.dp))
                ThemeGrid(themes = freeThemes, selected = colorTheme, onSelect = viewModel::setColorTheme)

                SectionLabel(stringResource(R.string.appearance_special), Modifier.padding(top = 8.dp))
                Text(
                    text = stringResource(R.string.appearance_special_note),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp)
                )
                ThemeGrid(
                    themes = specialThemes,
                    selected = colorTheme,
                    onSelect = { theme ->
                        if (adState?.isUnlocked(theme) == true) viewModel.setColorTheme(theme)
                        else unlocking = theme
                    },
                    // Mientras no se lee DataStore, se muestran bloqueados
                    lockedProgress = { theme ->
                        if (adState?.isUnlocked(theme) == true) null
                        else adState?.themeVideos?.get(theme) ?: 0
                    }
                )

                // Tarjeta tonal informativa [R-13]
                Column(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surfaceContainerLow)
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.appearance_storage_title),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurface
                    )
                    Text(
                        text = stringResource(R.string.appearance_storage_body),
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        }
    }

    unlocking?.let { theme ->
        UnlockThemeSheet(
            theme = theme,
            themeName = stringResource(theme.labelRes()),
            onUnlocked = {
                viewModel.setColorTheme(it)
                unlocking = null
            },
            onDismiss = { unlocking = null }
        )
    }
}

/** Nombre del tema de color. */
@StringRes
fun ColorTheme.labelRes(): Int = when (this) {
    ColorTheme.CLASSIC -> R.string.theme_classic
    ColorTheme.PINE -> R.string.theme_pine
    ColorTheme.GOLD_NIGHT -> R.string.theme_gold
    ColorTheme.DEVICE -> R.string.theme_device
    ColorTheme.DOMINICAN_PARTY -> R.string.theme_dominican
    ColorTheme.NEW_YEAR -> R.string.theme_new_year
}

@StringRes
private fun ColorTheme.noteRes(): Int = when (this) {
    ColorTheme.CLASSIC -> R.string.theme_classic_note
    ColorTheme.PINE -> R.string.theme_pine_note
    ColorTheme.GOLD_NIGHT -> R.string.theme_gold_note
    ColorTheme.DEVICE -> R.string.theme_device_note
    ColorTheme.DOMINICAN_PARTY -> R.string.theme_dominican_note
    ColorTheme.NEW_YEAR -> R.string.theme_new_year_note
}

/** "modo claro", "modo oscuro", "según el teléfono" (resumen en Configuración). */
@StringRes
fun ThemeMode.summaryRes(): Int = when (this) {
    ThemeMode.LIGHT -> R.string.appearance_summary_light
    ThemeMode.DARK -> R.string.appearance_summary_dark
    ThemeMode.SYSTEM -> R.string.appearance_summary_system
}

/** "MODO", "TEMA DE COLOR": 13 sp, 500, espaciado 0.4. */
@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.4.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .padding(start = 4.dp)
            .semantics { heading() }
    )
}

/** Claro · Oscuro · Sistema: píldora de 44 dp con tres partes iguales. */
@Composable
private fun ModeSelector(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val options = listOf<Pair<ThemeMode, Int>>(
        ThemeMode.LIGHT to R.string.appearance_mode_light,
        ThemeMode.DARK to R.string.appearance_mode_dark,
        ThemeMode.SYSTEM to R.string.appearance_mode_system
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .border(1.dp, colors.outline, CircleShape)
            .selectableGroup()
    ) {
        options.forEachIndexed { index, (mode, label) ->
            if (index > 0) VerticalDivider(color = colors.outline, modifier = Modifier.fillMaxHeight())
            val isSelected = mode == selected
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 44.dp)
                    .background(if (isSelected) colors.primaryContainer else Color.Transparent)
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(mode) })
                    .padding(horizontal = 4.dp)
            ) {
                Text(
                    text = stringResource(label),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isSelected) colors.onPrimaryContainer else colors.onSurface
                )
            }
        }
    }
}

/**
 * Tarjetas de los temas, dos por fila. "Colores del teléfono" solo en Android 12 o más.
 * [lockedProgress] devuelve los videos vistos de un tema bloqueado, o null si se puede usar.
 */
@Composable
private fun ThemeGrid(
    themes: List<ColorTheme>,
    selected: ColorTheme,
    onSelect: (ColorTheme) -> Unit,
    lockedProgress: (ColorTheme) -> Int? = { null }
) {
    Column(
        modifier = Modifier.selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        themes.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                row.forEach { theme ->
                    ThemeCard(
                        theme = theme,
                        selected = theme == selected,
                        lockedProgress = lockedProgress(theme),
                        onClick = { onSelect(theme) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ThemeCard(
    theme: ColorTheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    lockedProgress: Int? = null
) {
    val colors = MaterialTheme.colorScheme
    val name = theme.labelRes()
    val note = theme.noteRes()
    // Vista previa con los colores reales de ese tema ("Dorado de noche" en su versión oscura)
    val context = LocalContext.current
    val preview = remember(theme) {
        colorSchemeFor(theme, dark = theme == ColorTheme.GOLD_NIGHT || theme == ColorTheme.NEW_YEAR, context = context)
    }
    val shape = RoundedCornerShape(16.dp)

    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.surfaceContainerLow)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) colors.primary else colors.cardBorder,
                shape = shape
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(10.dp)
    ) {
        ThemePreview(preview)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (lockedProgress != null) {
                Icon(
                    Icons.Filled.Lock,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .size(14.dp)
                )
            }
            Text(
                text = stringResource(name),
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (lockedProgress != null) {
                stringResource(R.string.theme_locked, lockedProgress, AdRules.THEME_VIDEOS_REQUIRED)
            } else {
                stringResource(note)
            },
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = colors.onSurfaceVariant
        )
    }
}

/** Mini pantalla de 74 dp: barra primaria, tarjeta y tres puntos de color. */
@Composable
private fun ThemePreview(scheme: ColorScheme) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(74.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(scheme.background)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth(0.6f)
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(scheme.primary)
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(scheme.primaryContainer)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(scheme.primary, scheme.secondary, scheme.tertiary).forEach {
                Box(
                    Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(it)
                )
            }
        }
    }
}
