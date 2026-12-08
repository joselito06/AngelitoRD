package com.jbncode.angelitord.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jbncode.angelitord.R
import com.jbncode.angelitord.utils.RepairResult

/**
 * "Tu angelito cambió" (diseño `Etapa4-MiAngelito`) [R-21]: aviso dorado que se queda hasta
 * cerrarlo. No dice el nombre: se ve al tocar "Ver mi angelito".
 */
@Composable
fun CycleNoticeBanner(result: RepairResult, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val (title, body) = when (result) {
        RepairResult.Stuck -> R.string.cycle_stuck_title to R.string.cycle_stuck_body
        else -> R.string.cycle_changed_title to R.string.cycle_changed_body
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.tertiaryContainer)
            .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            Icons.Outlined.Info,
            null,
            tint = colors.onTertiaryContainer,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(stringResource(title)) }
                append(" ")
                append(stringResource(body))
            },
            fontSize = 14.sp,
            lineHeight = 19.sp,
            color = colors.onTertiaryContainer,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onDismiss, modifier = Modifier.size(40.dp)) {
            Icon(
                Icons.Default.Close,
                contentDescription = stringResource(R.string.cycle_close),
                tint = colors.onTertiaryContainer,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Para el admin, con el sorteo hecho y alguien eliminado [R-22]: explica que se repara solo y
 * ofrece rehacer el sorteo (disolver y volver a sortear).
 */
@Composable
fun DeletedMemberCard(count: Int, canRedo: Boolean, onRedo: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    AngelitoCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(stringResource(R.string.deleted_member_title), fontSize = 15.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
        Text(
            pluralStringResource(R.plurals.deleted_member_body, count, count),
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = colors.onSurfaceVariant
        )
        if (canRedo) {
            OutlinedButton(
                onClick = onRedo,
                border = BorderStroke(1.dp, colors.outline),
                modifier = Modifier.heightIn(min = 44.dp)
            ) {
                Text(stringResource(R.string.deleted_member_redo), fontSize = 14.sp, fontWeight = FontWeight.Medium, color = colors.primary)
            }
        }
    }
}
