package com.jbncode.angelitord.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jbncode.angelitord.R

/** Igual en firestore.rules. */
private const val MAX_WISHLIST = 500

/** Mi lista de deseos en este grupo. [A-02] */
@Composable
fun MyWishlistCard(wishlist: String, onSave: (String) -> Unit) {
    var isEditing by rememberSaveable { mutableStateOf(false) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 4.dp)) {
            Text(
                text = stringResource(R.string.wishlist_mine),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = wishlist.ifBlank { stringResource(R.string.wishlist_mine_empty) },
                style = MaterialTheme.typography.bodyMedium
            )
            TextButton(onClick = { isEditing = true }, modifier = Modifier.align(Alignment.End)) {
                Text(stringResource(if (wishlist.isBlank()) R.string.wishlist_write else R.string.wishlist_edit))
            }
        }
    }

    if (isEditing) {
        var text by rememberSaveable { mutableStateOf(wishlist) }
        AlertDialog(
            onDismissRequest = { isEditing = false },
            title = { Text(stringResource(R.string.wishlist_mine)) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(MAX_WISHLIST) },
                    minLines = 4,
                    supportingText = {
                        Text(stringResource(R.string.wishlist_counter, text.length, MAX_WISHLIST))
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    isEditing = false
                    onSave(text)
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
    }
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
        Text(
            text = wishlist.ifBlank { stringResource(R.string.wishlist_receiver_empty) },
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
