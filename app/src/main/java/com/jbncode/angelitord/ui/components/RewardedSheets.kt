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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jbncode.angelitord.R
import com.jbncode.angelitord.ui.theme.ColorTheme
import com.jbncode.angelitord.utils.AdAnalytics
import com.jbncode.angelitord.utils.AdManager
import com.jbncode.angelitord.utils.AdRules
import com.jbncode.angelitord.utils.AdStore
import com.jbncode.angelitord.utils.ExtraGroupGate
import com.jbncode.angelitord.utils.RewardSlot
import com.jbncode.angelitord.utils.RewardedAds
import com.jbncode.angelitord.utils.VideoStatus
import com.jbncode.angelitord.utils.appLocale
import com.jbncode.angelitord.utils.findActivity
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * "Quitar anuncios" [R-41, R-46]: bloques de videos (por defecto 5 bloques de 3). Solo al
 * terminar el último video de un bloque se suma su tiempo (1 h 30, 4 h, 8 h, 14 h y 24 h en
 * total). El avance del bloque se guarda hasta la medianoche aunque salga.
 *
 * @param place desde dónde se abrió (Analytics): Configuración, aviso del intersticial o banner.
 */
@Composable
fun RemoveAdsSheet(place: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val adState by AdStore.state.collectAsStateWithLifecycle()
    val status by RewardedAds.status.collectAsStateWithLifecycle()
    val config = remember { AdStore.blockConfig() }
    val progress = (adState?.progress ?: AdRules.RewardProgress()).forDay(AdStore.today()).fitTo(config)
    val dayDone = progress.blocksDone >= config.blockCount
    val nextVideo = progress.videosInBlock + 1

    LaunchedEffect(Unit) {
        AdStore.checkClock()
        RewardedAds.load(context, RewardSlot.NO_ADS)
        // Los avisos del intersticial y del banner ya cuentan al mostrarse
        if (place == AdAnalytics.PLACE_SETTINGS) {
            AdAnalytics.log(AdAnalytics.REWARDED_OFFER_SHOWN, "place" to place)
        }
    }

    // Tiempo sin anuncios que queda, en vivo
    val remaining by produceState(initialValue = AdManager.adFreeRemainingMs(), adState) {
        while (true) {
            value = AdManager.adFreeRemainingMs()
            delay(1_000)
        }
    }

    RewardedSheet(
        title = stringResource(R.string.remove_ads_title),
        body = stringResource(R.string.remove_ads_body, config.videosPerBlock, config.blockCount),
        watched = progress.videosInBlock,
        total = config.videosPerBlock,
        status = status[RewardSlot.NO_ADS] ?: VideoStatus.IDLE,
        canWatch = !dayDone,
        showProgressBar = false,
        unavailableText = stringResource(
            R.string.remove_ads_unavailable, progress.videosInBlock, config.videosPerBlock
        ),
        onUnavailable = {
            AdAnalytics.log(
                AdAnalytics.REWARDED_UNAVAILABLE,
                "block" to progress.blocksDone + 1,
                "video" to nextVideo
            )
        },
        onWatch = { activity -> RewardedAds.show(activity, RewardSlot.NO_ADS) { AdStore.rewardNoAdsVideo() } },
        onDismiss = onDismiss
    ) {
        BlockSteps(config = config, blocksDone = progress.blocksDone)

        if (!dayDone) {
            CurrentBlockCard(
                nextVideo = nextVideo,
                videosPerBlock = config.videosPerBlock,
                watched = progress.videosInBlock,
                earnText = adDuration(config.blockMinutes[progress.blocksDone])
            )
        }

        if (remaining > 0L) {
            val minutes = (remaining / 60_000L).toInt()
            Text(
                text = stringResource(
                    R.string.remove_ads_left,
                    if (minutes == 0) stringResource(R.string.remove_ads_less_than_minute) else adDuration(minutes)
                ),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
        if (dayDone) {
            Text(
                text = stringResource(R.string.remove_ads_done_today, config.blockCount),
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

/** Los bloques como pasos, con el total acumulado (1 h 30, 4 h, 8 h, 14 h, 24 h). */
@Composable
private fun BlockSteps(config: AdRules.BlockConfig, blocksDone: Int) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        config.cumulativeMinutes.forEachIndexed { index, total ->
            val done = index < blocksDone
            val current = index == blocksDone
            val label = adDuration(total, step = true)
            val description = if (done) {
                stringResource(R.string.remove_ads_block_done, index + 1, adDuration(total))
            } else {
                stringResource(R.string.remove_ads_block_pending, index + 1, adDuration(total))
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .weight(1f)
                    .clearAndSetSemantics { contentDescription = description }
            ) {
                Icon(
                    imageVector = if (done) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                    contentDescription = null,
                    tint = when {
                        done || current -> colors.primary
                        else -> colors.outline
                    },
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = if (current) FontWeight.Medium else FontWeight.Normal,
                    color = if (done || current) colors.onSurface else colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }
}

/** "Video 2 de 3 · al terminar ganas 2 h 30 min sin anuncios" con un punto por video. */
@Composable
private fun CurrentBlockCard(nextVideo: Int, videosPerBlock: Int, watched: Int, earnText: String) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceContainerHigh,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.clearAndSetSemantics { }
            ) {
                repeat(videosPerBlock) { index ->
                    Box(
                        Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(if (index < watched) colors.primary else colors.surfaceContainerHighest)
                    )
                }
            }
            Text(
                text = stringResource(R.string.remove_ads_current, nextVideo, videosPerBlock, earnText),
                fontSize = 15.sp,
                lineHeight = 21.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface
            )
        }
    }
}

/** "1 h 30" en los pasos; "2 h 30 min", "4 h" o "45 min" en el texto. */
@Composable
fun adDuration(minutes: Int, step: Boolean = false): String {
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours == 0 -> stringResource(R.string.duration_minutes, rest)
        rest == 0 -> stringResource(R.string.duration_hours, hours)
        step -> stringResource(R.string.duration_step, hours, rest)
        else -> stringResource(R.string.duration_hours_minutes, hours, rest)
    }
}

/**
 * Texto del aviso pequeño [R-46]: "Mira 3 videos cortos (+1 h 30 min)" o, con un bloque a
 * medias, "Te falta 1 video para 1 h 30 min sin anuncios". `null` si ya no hay nada hoy.
 */
@Composable
fun removeAdsOfferText(): String? {
    val adState by AdStore.state.collectAsStateWithLifecycle()
    val config = remember { AdStore.blockConfig() }
    val progress = (adState?.progress ?: return null).forDay(AdStore.today()).fitTo(config)
    if (progress.blocksDone >= config.blockCount) return null
    val earn = adDuration(config.blockMinutes[progress.blocksDone])
    return if (progress.videosInBlock > 0) {
        val left = config.videosPerBlock - progress.videosInBlock
        pluralStringResource(R.plurals.remove_ads_offer_partial, left, left, earn)
    } else {
        stringResource(R.string.remove_ads_offer_start, config.videosPerBlock, earn)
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

/**
 * "Ya organizas 3 grupos activos. Mira un video corto para crear uno más" [R-47]. Se muestra
 * al tocar "Crear grupo" con el video ya pedido (RewardedAds.load). Al terminar el video
 * (onUserEarnedReward) queda guardado en DataStore y se abre el formulario; si lo cierra antes,
 * no pasa nada. Sin video disponible, el grupo se crea igual: la app nunca se traba por falta
 * de anuncios.
 *
 * @param activeOrganized grupos activos que ya organiza (para el texto).
 * @param onUnlocked terminó el video: abrir el formulario.
 * @param onNoVideo no hay video: abrir el formulario sin pedirlo.
 */
@Composable
fun ExtraGroupSheet(
    activeOrganized: Int,
    onUnlocked: () -> Unit,
    onNoVideo: () -> Unit,
    onDismiss: () -> Unit
) {
    val status by RewardedAds.status.collectAsStateWithLifecycle()
    val slotStatus = status[RewardSlot.ORGANIZER] ?: VideoStatus.IDLE
    val noVideo = {
        AdAnalytics.log(AdAnalytics.REWARDED_UNAVAILABLE, "type" to ExtraGroupGate.ANALYTICS_TYPE)
        onNoVideo()
    }

    LaunchedEffect(Unit) {
        AdAnalytics.log(AdAnalytics.GATE_SHOWN, "type" to ExtraGroupGate.ANALYTICS_TYPE)
    }
    // El video no cargó (sin conexión, sin anuncios disponibles): crear igual
    LaunchedEffect(slotStatus) {
        if (slotStatus == VideoStatus.UNAVAILABLE) noVideo()
    }

    RewardedSheet(
        title = stringResource(R.string.extra_group_title),
        body = stringResource(R.string.extra_group_body, activeOrganized),
        watched = 0,
        total = 1,
        status = slotStatus,
        canWatch = true,
        showProgressBar = false,
        onUnavailable = noVideo,
        onWatch = { activity ->
            RewardedAds.show(activity, RewardSlot.ORGANIZER) {
                AdStore.addExtraGroupCredit()
                AdAnalytics.log(AdAnalytics.GATE_UNLOCKED, "type" to ExtraGroupGate.ANALYTICS_TYPE)
                onUnlocked()
            }
        },
        closeLabel = stringResource(R.string.common_cancel),
        onDismiss = onDismiss
    ) {
        Text(
            text = stringResource(R.string.extra_group_note),
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Hoja común: título, explicación, avance "1 de 3" (opcional), contenido propio y "Ver video". */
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
    showProgressBar: Boolean = true,
    unavailableText: String = stringResource(R.string.rewarded_unavailable),
    onUnavailable: () -> Unit = {},
    closeLabel: String = stringResource(R.string.rewarded_close),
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

            if (showProgressBar) {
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
            }

            content()

            if (canWatch) {
                val loading = status == VideoStatus.LOADING
                Button(
                    onClick = {
                        val activity = context.findActivity()
                        showUnavailable = activity == null || !onWatch(activity)
                        if (showUnavailable) onUnavailable()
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
                    text = unavailableText,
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
                Text(closeLabel)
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
