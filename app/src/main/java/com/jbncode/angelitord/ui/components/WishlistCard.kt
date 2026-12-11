package com.jbncode.angelitord.ui.components

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import com.jbncode.angelitord.utils.WishlistLinks
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jbncode.angelitord.R
import com.jbncode.angelitord.utils.WishlistText

/** Igual en firestore.rules. */
private const val MAX_WISHLIST = WishlistText.MAX_LENGTH

/** Largo máximo de un dato útil ("M", "9½", "Azul marino"). */
private const val MAX_DETAIL = 30

/** Datos útiles [R-28]: texto del chip y etiqueta que se guarda ("Talla de ropa: M"). */
private enum class WishlistDetail(@param:StringRes val chip: Int, @param:StringRes val label: Int) {
    CLOTHES(R.string.wishlist_detail_clothes_chip, R.string.wishlist_detail_clothes),
    SHOES(R.string.wishlist_detail_shoes_chip, R.string.wishlist_detail_shoes),
    COLOR(R.string.wishlist_detail_color_chip, R.string.wishlist_detail_color)
}

/** Mi lista de deseos en este grupo. [A-02] */
@Composable
fun MyWishlistCard(wishlist: String, onSave: (String) -> Unit) {
    var isEditing by rememberSaveable { mutableStateOf(false) }

    AngelitoCard {
        Column(modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 4.dp)) {
            Text(
                text = stringResource(R.string.wishlist_mine),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            WishlistBody(wishlist = wishlist, emptyText = stringResource(R.string.wishlist_mine_empty))
            TextButton(onClick = { isEditing = true }, modifier = Modifier.align(Alignment.End)) {
                Text(stringResource(if (wishlist.isBlank()) R.string.wishlist_write else R.string.wishlist_edit))
            }
        }
    }

    if (isEditing) {
        var text by rememberSaveable { mutableStateOf(wishlist) }
        // Un chip no cupo en los 500 caracteres: error en el campo hasta que cambie el texto
        var tooLong by rememberSaveable { mutableStateOf(false) }
        var editingDetail by rememberSaveable { mutableStateOf<WishlistDetail?>(null) }
        // Un enlace que no cumple o más de 3: no se guarda [R-29]
        var linkError by rememberSaveable { mutableStateOf<WishlistLinks.SaveError?>(null) }
        val domains = rememberAllowedDomains()
        val tooLongMessage = stringResource(R.string.wishlist_too_long, MAX_WISHLIST)
        val linkErrorMessage = when (linkError) {
            WishlistLinks.SaveError.INVALID_LINK -> stringResource(R.string.wishlist_link_invalid)
            WishlistLinks.SaveError.TOO_MANY_LINKS ->
                stringResource(R.string.wishlist_link_too_many, WishlistLinks.MAX_LINKS)
            null -> null
        }

        /** Aplica un cambio de un chip solo si cabe. */
        fun applyChip(newText: String) {
            if (newText.length > MAX_WISHLIST) {
                tooLong = true
            } else {
                text = newText
                tooLong = false
            }
        }

        AlertDialog(
            onDismissRequest = { isEditing = false },
            title = { Text(stringResource(R.string.wishlist_mine)) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    AngelitoTextField(
                        value = text,
                        onValueChange = {
                            text = it
                            tooLong = false
                            linkError = null
                        },
                        label = stringResource(R.string.wishlist_label),
                        errorText = linkErrorMessage ?: if (tooLong) tooLongMessage else null,
                        maxLength = MAX_WISHLIST,
                        singleLine = false,
                        minLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Ideas [R-28]: tocar agrega "• Perfume"; otra vez lo quita
                    ChipSectionTitle(stringResource(R.string.wishlist_suggestions))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        stringArrayResource(R.array.wishlist_suggestions).forEach { item ->
                            WishlistChip(
                                label = item,
                                selected = WishlistText.hasSuggestion(text, item),
                                onClick = { applyChip(WishlistText.toggleSuggestion(text, item)) }
                            )
                        }
                    }

                    // Datos útiles: abren un campo corto y se guardan como "Talla de ropa: M"
                    ChipSectionTitle(stringResource(R.string.wishlist_details))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        WishlistDetail.entries.forEach { detail ->
                            val label = stringResource(detail.label)
                            WishlistChip(
                                label = stringResource(detail.chip),
                                selected = WishlistText.detailValue(text, label) != null,
                                onClick = { editingDetail = detail }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    linkError = WishlistLinks.checkForSave(text, domains)
                    if (linkError == null) {
                        isEditing = false
                        onSave(text)
                    }
                }) {
                    Text(stringResource(R.string.wishlist_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { isEditing = false }) {
                    Text(stringResource(R.string.delete_account_cancel))
                }
            }
        )

        editingDetail?.let { detail ->
            val label = stringResource(detail.label)
            DetailDialog(
                title = stringResource(detail.chip),
                label = label,
                initial = WishlistText.detailValue(text, label).orEmpty(),
                onDismiss = { editingDetail = null },
                onDone = { value ->
                    editingDetail = null
                    applyChip(WishlistText.setDetail(text, label, value))
                }
            )
        }
    }
}

@Composable
private fun ChipSectionTitle(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp)
    )
}

/**
 * Chip de la lista de deseos [R-28]: 32 dp, radio 8, borde outlineVariant; marcado con
 * secondaryContainer y ✓. Colores del tema, así queda igual en modo oscuro.
 */
@Composable
private fun WishlistChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 13.sp) },
        leadingIcon = if (selected) {
            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
        } else null,
        shape = RoundedCornerShape(8.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.Transparent,
            labelColor = colors.onSurfaceVariant,
            selectedContainerColor = colors.secondaryContainer,
            selectedLabelColor = colors.onSecondaryContainer,
            selectedLeadingIconColor = colors.onSecondaryContainer
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = colors.outlineVariant,
            selectedBorderColor = Color.Transparent
        ),
        modifier = Modifier.height(32.dp)
    )
}

/** Campo corto para un dato útil ("Talla de ropa"). Vacío = quitarlo de la lista. [R-28] */
@Composable
private fun DetailDialog(
    title: String,
    label: String,
    initial: String,
    onDismiss: () -> Unit,
    onDone: (String) -> Unit
) {
    var value by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            AngelitoTextField(
                value = value,
                onValueChange = { value = it.replace("\n", " ") },
                label = label,
                supportingText = stringResource(R.string.wishlist_detail_hint),
                maxLength = MAX_DETAIL,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { onDone(value) }) {
                Text(stringResource(R.string.wishlist_detail_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}

/** La lista de deseos de mi angelito, junto a su nombre. [A-02] */
@Composable
fun ReceiverWishlist(wishlist: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.wishlist_receiver),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        WishlistBody(wishlist = wishlist, emptyText = stringResource(R.string.wishlist_receiver_empty))
    }
}

/** Dominios permitidos (Remote Config o los de por defecto), leídos una vez por pantalla. [R-29] */
@Composable
private fun rememberAllowedDomains(): List<String> = remember { WishlistLinks.allowedDomains() }

/**
 * Texto de una lista de deseos [R-29]. Cada enlace se vuelve a validar AL DIBUJAR (alguien
 * pudo escribir el texto sin la app): los válidos salen como chip "Ver en Amazon" (máximo 3);
 * los demás quedan como texto normal, que no se puede tocar (Text no convierte enlaces).
 */
@Composable
private fun WishlistBody(wishlist: String, emptyText: String) {
    val domains = rememberAllowedDomains()
    val display = remember(wishlist, domains) { WishlistLinks.forDisplay(wishlist, domains) }
    var confirmLink by remember { mutableStateOf<WishlistLinks.StoreLink?>(null) }

    if (display.text.isNotBlank() || display.links.isEmpty()) {
        Text(
            text = display.text.ifBlank { emptyText },
            style = MaterialTheme.typography.bodyMedium
        )
    }
    if (display.links.isNotEmpty()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .padding(top = 8.dp)
                .horizontalScroll(rememberScrollState())
        ) {
            display.links.forEach { link ->
                StoreLinkChip(link, onClick = { confirmLink = link })
            }
        }
    }

    confirmLink?.let { link ->
        OpenLinkDialog(link = link, onDismiss = { confirmLink = null })
    }
}

/** Chip de un enlace válido: "Ver en Amazon", nunca la URL entera. Mismo estilo que los de ideas. */
@Composable
private fun StoreLinkChip(link: WishlistLinks.StoreLink, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    AssistChip(
        onClick = onClick,
        label = { Text(stringResource(R.string.wishlist_link_chip, link.storeName), fontSize = 13.sp) },
        leadingIcon = {
            Icon(
                Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(18.dp)
            )
        },
        shape = RoundedCornerShape(8.dp),
        colors = AssistChipDefaults.assistChipColors(labelColor = colors.onSurface),
        border = BorderStroke(1.dp, colors.outlineVariant),
        modifier = Modifier.height(32.dp)
    )
}

/**
 * "Vas a abrir amazon.com fuera de la app" [R-29]. Abre en el navegador con Custom Tabs
 * (androidx.browser), nunca en un WebView dentro de la app. Se valida una vez más antes de abrir.
 */
@Composable
private fun OpenLinkDialog(link: WishlistLinks.StoreLink, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val domains = rememberAllowedDomains()
    val noBrowser = stringResource(R.string.wishlist_link_no_browser)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.wishlist_link_title, link.displayHost)) },
        text = { Text(stringResource(R.string.wishlist_link_body)) },
        confirmButton = {
            Button(onClick = {
                onDismiss()
                val safe = WishlistLinks.validate(link.url, domains) ?: return@Button
                try {
                    CustomTabsIntent.Builder()
                        .setShowTitle(true)
                        .build()
                        .launchUrl(context, safe.url.toUri())
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(context, noBrowser, Toast.LENGTH_LONG).show()
                }
            }) {
                Text(stringResource(R.string.wishlist_link_open))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}
