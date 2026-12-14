package com.jbncode.angelitord.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jbncode.angelitord.R
import com.jbncode.angelitord.ui.theme.ColorTheme
import com.jbncode.angelitord.utils.AdManager
import com.jbncode.angelitord.utils.AdRules
import com.jbncode.angelitord.utils.AdStore
import com.jbncode.angelitord.utils.RewardSlot
import com.jbncode.angelitord.utils.RewardedAds
import com.jbncode.angelitord.utils.VideoStatus
import com.jbncode.angelitord.utils.appLocale
import com.jbncode.angelitord.utils.findActivity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * "Quitar anuncios" [R-41]: hasta 3 videos al día que suman tiempo sin anuncios
 * (3 h, 8 h y 24 h en total). Cada video da su premio al terminar.
 */
@Composable
fun RemoveAdsSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val adState by AdStore.state.collectAsStateWithLifecycle()
    val adFreeUntil by AdManager.adFreeUntil.collectAsStateWithLifecycle()
    val status by RewardedAds.status.collectAsStateWithLifecycle()
    val ladder = (adState?.noAds ?: AdRules.NoAdsLadder()).forDay(AdStore.today())
    val total = AdRules.MAX_NO_ADS_VIDEOS_PER_DAY
    val doneToday = ladder.videosToday >= total

    LaunchedEffect(Unit) { RewardedAds.load(context, RewardSlot.NO_ADS) }

    RewardedSheet(
        title = stringResource(R.string.remove_ads_title),
        body = stringResource(R.string.remove_ads_body),
        watched = ladder.videosToday,
        total = total,
        status = status[RewardSlot.NO_ADS] ?: VideoStatus.IDLE,
        canWatch = !doneToday,
        onWatch = { activity -> RewardedAds.show(activity, RewardSlot.NO_ADS) { AdStore.rewardNoAdsVideo() } },
        onDismiss = onDismiss
    ) {
        // Los 3 escalones, marcados los que ya ganó hoy
        listOf(R.string.remove_ads_step_1, R.string.remove_ads_step_2, R.string.remove_ads_step_3)
            .forEachIndexed { index, step ->
                val earned = index < ladder.videosToday
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (earned) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                        contentDescription = null,
                        tint = if (earned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(step),
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 12.dp)
                    )
                }
            }
        if (adFreeUntil > 0L) {
            Text(
                text = stringResource(R.string.remove_ads_until, formatAdFreeUntil(adFreeUntil)),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
        if (doneToday) {
            Text(
                text = stringResource(R.string.remove_ads_done_today),
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = stringResource(R.string.remove_ads_note),
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Desbloquear un tema especial [R-41]: 2 videos y queda desbloqueado para siempre en este
 * teléfono. Al ver el segundo se aplica el tema y se cierra la hoja.
 */
@Composable
fun UnlockThemeSheet(
    theme: ColorTheme,
    themeName: String,
    onUnlocked: (ColorTheme) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val adState by AdStore.state.collectAsStateWithLifecycle()
    val status by RewardedAds.status.collectAsStateWithLifecycle()
    val watched = adState?.themeVideos?.get(theme) ?: 0

    LaunchedEffect(Unit) { RewardedAds.load(context, RewardSlot.THEME) }
    LaunchedEffect(watched) {
        if (watched >= AdRules.THEME_VIDEOS_REQUIRED) onUnlocked(theme)
    }

    RewardedSheet(
        title = stringResource(R.string.unlock_theme_title, themeName),
        body = stringResource(R.string.unlock_theme_body),
        watched = watched,
        total = AdRules.THEME_VIDEOS_REQUIRED,
        status = status[RewardSlot.THEME] ?: VideoStatus.IDLE,
        canWatch = watched < AdRules.THEME_VIDEOS_REQUIRED,
        onWatch = { activity -> RewardedAds.show(activity, RewardSlot.THEME) { AdStore.rewardThemeVideo(theme) } },
        onDismiss = onDismiss
    )
}

/** Hoja común: título, explicación, avance "1 de 3", contenido propio y "Ver video". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RewardedSheet(
    title: String,
    body: String,
    watched: Int,
    total: Int,
    status: VideoStatus,
    canWatch: Boolean,
    onWatch: (android.app.Activity) -> Boolean,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showUnavailable by remember { mutableStateOf(false) }
    LaunchedEffect(status) { if (status == VideoStatus.READY) showUnavailable = false }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.outline)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(text = title, fontSize = 22.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
            Text(text = body, fontSize = 15.sp, lineHeight = 21.sp, color = colors.onSurfaceVariant)

            // Avance "1 de 3"
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.rewarded_progress, watched, total),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface
                )
                LinearProgressIndicator(
                    progress = { watched.toFloat() / total },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(3.dp)),
                    color = colors.primary,
                    trackColor = colors.surfaceContainerHighest,
                    drawStopIndicator = {}
                )
            }

            content()

            if (canWatch) {
                val loading = status == VideoStatus.LOADING
                Button(
                    onClick = {
                        val activity = context.findActivity()
                        showUnavailable = activity == null || !onWatch(activity)
                    },
                    enabled = !loading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                ) {
                    if (loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = colors.onSurfaceVariant
                        )
                        Box(Modifier.width(10.dp))
                        Text(stringResource(R.string.rewarded_loading))
                    } else {
                        Icon(Icons.Filled.PlayCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                        Box(Modifier.width(8.dp))
                        Text(stringResource(R.string.rewarded_watch))
                    }
                }
            }
            if (showUnavailable) {
                Text(
                    text = stringResource(R.string.rewarded_unavailable),
                    fontSize = 14.sp,
                    color = colors.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .heightIn(min = 44.dp)
            ) {
                Text(stringResource(R.string.rewarded_close))
            }
        }
    }
}

/** "9:30 p. m." si es hoy; si no, fecha y hora cortas. */
fun formatAdFreeUntil(millis: Long): String {
    val time = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
    val locale = appLocale()
    return if (time.toLocalDate() == LocalDate.now()) {
        DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).format(time)
    } else {
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withLocale(locale).format(time)
    }
}
