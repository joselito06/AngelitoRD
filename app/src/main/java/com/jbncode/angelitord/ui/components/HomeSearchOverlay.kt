package com.jbncode.angelitord.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jbncode.angelitord.R
import com.jbncode.angelitord.utils.HomeSearchFilter
import com.jbncode.angelitord.utils.HomeSearchResult
import com.jbncode.angelitord.viewmodel.ArchivedGroupsState

/**
 * Buscador de Mis grupos a pantalla completa, encima de la lista [R-50].
 *
 * Campo redondeado de 52 dp (radio 26, surfaceContainerHigh) con flecha atrás y X, filtros de
 * una sola selección y los resultados en vivo (activos y archivados ya cargados, con su
 * etiqueta y las letras que coinciden resaltadas). Todo con lo que ya está en memoria o en la
 * caché: escribir no hace consultas. Si quedan archivados sin cargar, "Cargar más" usa la
 * paginación de 10 de siempre.
 */
@Composable
fun HomeSearchOverlay(
    query: String,
    onQueryChange: (String) -> Unit,
    filter: HomeSearchFilter,
    onFilterChange: (HomeSearchFilter) -> Unit,
    results: List<HomeSearchResult>,
    currentUserId: String?,
    archivedState: ArchivedGroupsState,
    onLoadMoreArchived: () -> Unit,
    onRetryArchived: () -> Unit,
    onGroupClick: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    // El teclado se abre solo al abrir el buscador (no al volver de un grupo con texto escrito)
    LaunchedEffect(Unit) {
        if (query.isEmpty()) {
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }

    Surface(modifier = modifier.fillMaxSize(), color = colors.surface) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
        ) {
            SearchField(
                query = query,
                onQueryChange = onQueryChange,
                onClose = onClose,
                onSearch = { focusManager.clearFocus() },
                focusRequester = focusRequester,
                modifier = Modifier
                    .formWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp)
            )
            FilterRow(
                selected = filter,
                onSelect = onFilterChange,
                modifier = Modifier
                    .formWidth()
                    .padding(top = 8.dp)
            )

            val moreArchived = !archivedState.loaded || archivedState.hasMore || archivedState.error
            val filtersOn = query.isNotBlank() || filter != HomeSearchFilter.ALL
            LazyColumn(
                modifier = Modifier
                    .formWidth()
                    .weight(1f),
                contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "count") {
                    Text(
                        text = pluralStringResource(R.plurals.home_search_results, results.size, results.size),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.4.sp,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .semantics {
                                heading()
                                liveRegion = LiveRegionMode.Polite
                            }
                    )
                }
                if (results.isEmpty()) {
                    item(key = "empty") {
                        NoResults(showClear = filtersOn, onClear = {
                            onQueryChange("")
                            onFilterChange(HomeSearchFilter.ALL)
                        })
                    }
                }
                items(results, key = { "result_${it.group.groupId}" }) { result ->
                    HomeGroupCard(
                        group = result.group,
                        isAdmin = result.group.adminId == currentUserId,
                        hasUnseenDraw = false,
                        onClick = { onGroupClick(result.group.groupId) },
                        archived = result.archived,
                        highlight = query,
                        matchedMember = result.matchedMember,
                        searchTagArchived = result.archived
                    )
                }
                if (moreArchived) {
                    item(key = "more_archived") {
                        MoreArchived(state = archivedState, onLoad = onLoadMoreArchived, onRetry = onRetryArchived)
                    }
                }
            }
        }
    }
}

/** Campo del buscador: 52 dp, radio 26, flecha atrás, texto y X para borrar. */
@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    onSearch: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val hint = stringResource(R.string.home_search_hint)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .background(colors.surfaceContainerHigh, RoundedCornerShape(26.dp))
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onClose) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.home_search_close),
                tint = colors.onSurface
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (query.isEmpty()) {
                // TalkBack ya lo lee como descripción del campo
                Text(
                    hint,
                    fontSize = 16.sp,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.clearAndSetSemantics {}
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(fontSize = 16.sp, color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .semantics { contentDescription = hint }
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = { onQueryChange("") }) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = stringResource(R.string.home_search_clear),
                    tint = colors.onSurfaceVariant
                )
            }
        } else {
            Icon(
                Icons.Default.Search,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier
                    .padding(12.dp)
                    .size(24.dp)
            )
        }
    }
}

/** Todos · Organizo · Sin sortear · Esta semana (una sola selección). */
@Composable
private fun FilterRow(
    selected: HomeSearchFilter,
    onSelect: (HomeSearchFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HomeSearchFilter.entries.forEach { option ->
            val isSelected = option == selected
            FilterChip(
                selected = isSelected,
                // Tocar el elegido otra vez vuelve a Todos
                onClick = { onSelect(if (isSelected) HomeSearchFilter.ALL else option) },
                label = { Text(stringResource(option.labelRes())) },
                leadingIcon = if (isSelected) {
                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                } else null
            )
        }
    }
}

private fun HomeSearchFilter.labelRes(): Int = when (this) {
    HomeSearchFilter.ALL -> R.string.home_filter_all
    HomeSearchFilter.ORGANIZER -> R.string.home_filter_organizer
    HomeSearchFilter.UNDRAWN -> R.string.home_filter_undrawn
    HomeSearchFilter.THIS_WEEK -> R.string.home_filter_this_week
}

/** "Ningún grupo coincide" y "Quitar filtros". */
@Composable
private fun NoResults(showClear: Boolean, onClear: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.home_search_no_results),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        if (showClear) {
            OutlinedButton(onClick = onClear, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.home_search_clear_filters))
            }
        }
    }
}

/** "Hay más grupos archivados" con "Cargar más" (paginación de 10 de siempre), cargando o error. */
@Composable
private fun MoreArchived(state: ArchivedGroupsState, onLoad: () -> Unit, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        when {
            state.loading -> CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            state.error -> {
                Text(
                    stringResource(R.string.home_archived_error),
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.home_archived_retry))
                }
            }
            else -> {
                Text(
                    stringResource(R.string.home_search_more_archived),
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                TextButton(onClick = onLoad, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.home_search_load_more))
                }
            }
        }
    }
}
