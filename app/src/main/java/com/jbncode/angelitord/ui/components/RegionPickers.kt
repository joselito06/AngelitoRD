package com.jbncode.angelitord.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jbncode.angelitord.R
import com.jbncode.angelitord.utils.AppLanguage
import com.jbncode.angelitord.utils.PickerOption
import com.jbncode.angelitord.utils.appLocale
import com.jbncode.angelitord.utils.countryOptions
import com.jbncode.angelitord.utils.currencyOptions
import com.jbncode.angelitord.utils.matches
import com.jbncode.angelitord.utils.timeZoneOptions

/*
 * Selectores de idioma, país y moneda [R-30, R-32]. Todo sale del teléfono (java.util.Locale
 * y Currency): cero lecturas de Firestore.
 */

/** "Según el teléfono" (traducido) o el nombre del idioma en su propio idioma ("English"). */
@Composable
fun AppLanguage.displayName(): String =
    nativeName ?: stringResource(R.string.language_system)

/**
 * Elegir el idioma de la app. Cada idioma se escribe en su propio idioma. Con
 * [includeSystem] = false (bienvenida) solo salen los 5 idiomas.
 */
@Composable
fun LanguagePickerDialog(
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    onDismiss: () -> Unit,
    includeSystem: Boolean = true
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_language)) },
        text = {
            Column(
                modifier = Modifier
                    .selectableGroup()
                    .verticalScroll(rememberScrollState())
            ) {
                AppLanguage.entries.filter { includeSystem || it != AppLanguage.SYSTEM }.forEach { language ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = language == selected,
                                onClick = { onSelect(language) },
                                role = Role.RadioButton
                            )
                    ) {
                        RadioButton(selected = language == selected, onClick = null)
                        Spacer(Modifier.width(12.dp))
                        Text(text = language.displayName(), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

/** Países con bandera y nombre en el idioma de la app: RD, EE. UU., España, Puerto Rico y el resto. */
@Composable
fun CountryPickerSheet(selected: String, onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val options = remember(locale) { countryOptions(appLocale()) }
    SearchablePickerSheet(
        title = stringResource(R.string.region_country),
        searchLabel = stringResource(R.string.region_country_search),
        options = options,
        selected = selected,
        onSelect = onSelect,
        onDismiss = onDismiss
    )
}

/** Monedas: RD$, US$, €, R$ y MX$ primero; el resto, por nombre. */
@Composable
fun CurrencyPickerSheet(selected: String, onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val options = remember(locale) { currencyOptions(appLocale()) }
    SearchablePickerSheet(
        title = stringResource(R.string.region_currency),
        searchLabel = stringResource(R.string.region_currency_search),
        options = options,
        selected = selected,
        onSelect = onSelect,
        onDismiss = onDismiss
    )
}

/**
 * Zonas horarias del evento [R-33]: la del teléfono primero y el resto de oeste a este. Se
 * busca por ciudad ("Madrid"), por nombre ("hora del Atlántico") o por el identificador.
 */
@Composable
fun TimeZonePickerSheet(selected: String, onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val options = remember(locale) { timeZoneOptions(appLocale()) }
    SearchablePickerSheet(
        title = stringResource(R.string.time_zone_title),
        searchLabel = stringResource(R.string.time_zone_search),
        options = options,
        selected = selected,
        onSelect = onSelect,
        onDismiss = onDismiss
    )
}

/**
 * Hoja inferior con buscador (AngelitoTextField) y lista de filas de 56 dp con separador
 * fino [R-14]. Busca sin tildes ni mayúsculas, por nombre o código.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchablePickerSheet(
    title: String,
    searchLabel: String,
    options: List<PickerOption>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var query by rememberSaveable { mutableStateOf("") }
    val visible = remember(options, query) { options.filter { it.matches(query) } }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .imePadding()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
                modifier = Modifier
                    .padding(start = 4.dp)
                    .semantics { heading() }
            )
            AngelitoTextField(
                value = query,
                onValueChange = { query = it },
                label = searchLabel,
                leadingIcon = Icons.Outlined.Search,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth()
            )
            if (visible.isEmpty()) {
                Text(
                    text = stringResource(R.string.region_no_results),
                    fontSize = 14.sp,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                )
            }
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .selectableGroup()
            ) {
                items(visible, key = { it.code }) { option ->
                    PickerRow(option, option.code == selected) { onSelect(option.code) }
                    HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(start = 64.dp))
                }
            }
        }
    }
}

@Composable
private fun PickerRow(option: PickerOption, isSelected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp)
    ) {
        // Bandera o símbolo de la moneda, en un espacio fijo para alinear los nombres
        Box(contentAlignment = Alignment.Center, modifier = Modifier.widthIn(min = 44.dp)) {
            Text(option.leading, fontSize = 20.sp, color = colors.onSurface, maxLines = 1)
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(option.title, fontSize = 16.sp, color = colors.onSurface)
            option.subtitle?.let { Text(it, fontSize = 13.sp, color = colors.onSurfaceVariant) }
        }
        if (isSelected) {
            Icon(Icons.Default.Check, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
        }
    }
}
