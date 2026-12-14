package com.jbncode.angelitord.ui.components

import android.content.Context
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jbncode.angelitord.R
import com.jbncode.angelitord.utils.AppNotice
import com.jbncode.angelitord.utils.AppNoticeRules
import com.jbncode.angelitord.utils.MaintenanceBlock
import com.jbncode.angelitord.utils.NoticeType
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/** Idioma de la app (el del teléfono si no eligió otro) para el "message" del JSON. [R-43] */
private fun noticeLanguage(): String = Locale.getDefault().language

/**
 * "sábado, 20 de diciembre, 2:00–4:00 a. m." en la zona y el idioma del teléfono. Si termina
 * otro día, con las dos fechas; sin fin, solo el inicio. [R-43]
 */
fun formatNoticeRange(context: Context, start: Long, end: Long?): String {
    val flags = DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_WEEKDAY or
        DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_NO_YEAR
    return if (end == null) DateUtils.formatDateTime(context, start, flags)
    else DateUtils.formatDateRange(context, start, end, flags)
}

/** Hora de regreso: "4:00 a. m." si es hoy; si no, "sábado, 20 de diciembre, 4:00 a. m.". */
private fun formatBackAt(context: Context, end: Long): Pair<Boolean, String> {
    val today = AppNoticeRules.inZone(end, ZoneId.systemDefault()).toLocalDate() == LocalDate.now()
    return if (today) {
        true to DateUtils.formatDateTime(context, end, DateUtils.FORMAT_SHOW_TIME)
    } else {
        false to DateUtils.formatDateTime(
            context, end,
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_SHOW_TIME or
                DateUtils.FORMAT_NO_YEAR
        )
    }
}

/**
 * Tarjeta del aviso arriba de Mis grupos [R-43]: estilo AngelitoCard en tertiaryContainer,
 * llave para mantenimiento y campana para novedades. Se cierra con la X (se recuerda por id).
 */
@Composable
fun AppNoticeCard(notice: AppNotice, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val isMaintenance = notice.type == NoticeType.MAINTENANCE
    val custom = notice.message(noticeLanguage())
    val body = custom ?: stringResource(
        when {
            !isMaintenance -> R.string.notice_info_body
            notice.block -> R.string.notice_maintenance_body
            else -> R.string.notice_maintenance_body_soft
        }
    )
    val range = notice.start?.let { formatNoticeRange(context, it, notice.end) }

    AngelitoCard(
        modifier = modifier,
        containerColor = colors.tertiaryContainer,
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                imageVector = if (isMaintenance) Icons.Filled.Build else Icons.Filled.Notifications,
                contentDescription = null,
                tint = colors.onTertiaryContainer,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(22.dp)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp, top = 2.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(if (isMaintenance) R.string.notice_maintenance_title else R.string.notice_info_title),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onTertiaryContainer,
                    modifier = Modifier.semantics { heading() }
                )
                if (range != null) {
                    Text(
                        text = range,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onTertiaryContainer
                    )
                }
                Text(text = body, fontSize = 14.sp, lineHeight = 20.sp, color = colors.onTertiaryContainer)
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = stringResource(R.string.notice_dismiss),
                    tint = colors.onTertiaryContainer
                )
            }
        }
    }
}

/**
 * Pantalla de mantenimiento [R-43]: cubre toda la app (no hay forma de saltarla). Logo,
 * "Estamos en mantenimiento", la hora de regreso y "Reintentar", que vuelve a pedir Remote Config.
 * @param onRetry devuelve true si sigue en mantenimiento.
 */
@Composable
fun MaintenanceScreen(block: MaintenanceBlock, onRetry: suspend () -> Boolean) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var retrying by remember { mutableStateOf(false) }
    var stillDown by remember { mutableStateOf(false) }
    val custom = block.notice?.message(noticeLanguage())
    val backText = block.until?.let { until ->
        val (today, text) = formatBackAt(context, until)
        stringResource(if (today) R.string.maintenance_back_at else R.string.maintenance_back_on, text)
    } ?: stringResource(R.string.maintenance_back_soon)

    Surface(modifier = Modifier.fillMaxSize(), color = colors.background) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AngelitoLogo(height = 48.dp)
                Spacer(Modifier.height(32.dp))
                Icon(
                    Icons.Filled.Build,
                    contentDescription = null,
                    tint = colors.tertiary,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.maintenance_title),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = backText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.primary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = custom ?: stringResource(R.string.maintenance_body),
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(32.dp))
                Button(
                    onClick = {
                        retrying = true
                        scope.launch {
                            stillDown = onRetry()
                            retrying = false
                        }
                    },
                    enabled = !retrying,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                ) {
                    if (retrying) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Text(stringResource(R.string.maintenance_retry))
                    }
                }
                if (stillDown) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.maintenance_still_down),
                        fontSize = 14.sp,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
            }
        }
    }
}
