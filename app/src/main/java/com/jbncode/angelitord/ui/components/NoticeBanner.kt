package com.jbncode.angelitord.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jbncode.angelitord.R
import com.jbncode.angelitord.utils.GroupNotices

/** Aviso que se queda hasta que la persona toca "Entendido". */
@Composable
fun NoticeBanner(text: String, onDismiss: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.primary,
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 8.dp)
            )
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.admin_notice_dismiss),
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

/** Avisos de un grupo: "Ahora administras…" [N-07] y cambios después del sorteo [G-05]. */
@Composable
fun GroupNoticeBanners(groupId: String, notices: GroupNotices, onDismiss: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (groupId in notices.newAdmin) {
            NoticeBanner(stringResource(R.string.admin_notice), onDismiss)
        }
        notices.changed[groupId]?.let { details ->
            val labels = details.map { stringResource(it.label) }.joinToString()
            NoticeBanner(stringResource(R.string.group_changed_notice, labels), onDismiss)
        }
        // Antes del sorteo ya no alcanzan: alguien salió o eliminó su cuenta [R-23]
        if (groupId in notices.shortHanded) {
            NoticeBanner(stringResource(R.string.short_handed_notice), onDismiss)
        }
    }
}

/** ¿Hay avisos de este grupo que mostrar? */
fun GroupNotices.hasNoticesFor(groupId: String): Boolean =
    groupId in newAdmin || groupId in changed || groupId in shortHanded
