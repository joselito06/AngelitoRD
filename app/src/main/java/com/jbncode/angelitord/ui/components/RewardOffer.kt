package com.jbncode.angelitord.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jbncode.angelitord.R
import com.jbncode.angelitord.utils.AdAnalytics
import com.jbncode.angelitord.utils.AdStore
import com.jbncode.angelitord.utils.RewardOffers
import kotlinx.coroutines.delay

/** Pantallas donde puede salir el aviso del intersticial: nunca en formularios. [R-46] */
private val OFFER_ROUTES = setOf("home", "group_detail/{groupId}")

/** El aviso del intersticial se va solo a los 10 segundos. */
private const val OFFER_VISIBLE_MS = 10_000L

/**
 * "¿Quitar anuncios?" pequeño y la hoja del premio, para toda la app [R-46]. Va encima de la
 * navegación (MainActivity). El aviso sale al cerrar un intersticial, como máximo una vez cada
 * 2 horas, solo en Mis grupos y en el detalle, y nunca durante el sorteo ni la revelación.
 */
@Composable
fun BoxScope.RewardOfferHost(currentRoute: String?) {
    val pending by RewardOffers.afterInterstitial.collectAsStateWithLifecycle()
    val busy by RewardOffers.busy.collectAsStateWithLifecycle()
    val sheetPlace by RewardOffers.sheetPlace.collectAsStateWithLifecycle()
    val allowedHere = currentRoute in OFFER_ROUTES
    val text = removeAdsOfferText()
    val visible = pending && allowedHere && !busy && text != null

    LaunchedEffect(pending, allowedHere, busy, text != null) {
        if (!pending) return@LaunchedEffect
        if (!visible) {
            // Aquí no se puede (formulario, sorteo o ya no hay nada que ofrecer): se descarta
            delay(1_500)
            RewardOffers.dismissAfterInterstitial()
            return@LaunchedEffect
        }
        RewardOffers.onAfterInterstitialShown()
        delay(OFFER_VISIBLE_MS)
        RewardOffers.dismissAfterInterstitial()
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { -it },
        exit = fadeOut() + slideOutVertically { -it },
        modifier = Modifier
            .align(Alignment.TopCenter)
            .statusBarsPadding()
            .padding(top = 64.dp, start = 16.dp, end = 16.dp)
            .widthIn(max = 480.dp)
    ) {
        RemoveAdsOfferCard(
            text = text.orEmpty(),
            elevated = true,
            onWatch = { RewardOffers.openSheet(AdAnalytics.PLACE_INTERSTITIAL) },
            onClose = { RewardOffers.dismissAfterInterstitial() }
        )
    }

    sheetPlace?.let { place ->
        RemoveAdsSheet(place = place, onDismiss = { RewardOffers.closeSheet() })
    }
}

/**
 * Aviso junto al banner, una vez al día [R-46]. Se queda mientras la pantalla esté abierta o
 * hasta que lo cierre.
 */
@Composable
fun BannerRewardOffer() {
    val adState by AdStore.state.collectAsStateWithLifecycle()
    val busy by RewardOffers.busy.collectAsStateWithLifecycle()
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(adState != null) {
        if (adState != null && !show) show = RewardOffers.claimBannerOffer()
    }
    val text = removeAdsOfferText()
    if (!show || busy || text == null) return
    RemoveAdsOfferCard(
        text = text,
        elevated = false,
        onWatch = {
            show = false
            RewardOffers.openSheet(AdAnalytics.PLACE_BANNER)
        },
        onClose = { show = false },
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
    )
}

/** Tarjeta pequeña: título, texto, "Ver" y cerrar. */
@Composable
private fun RemoveAdsOfferCard(
    text: String,
    elevated: Boolean,
    onWatch: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.secondaryContainer,
        contentColor = colors.onSecondaryContainer,
        shape = RoundedCornerShape(16.dp),
        shadowElevation = if (elevated) 6.dp else 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp)
        ) {
            Icon(Icons.Filled.PlayCircle, contentDescription = null, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.remove_ads_offer_title),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(text = text, fontSize = 13.sp, lineHeight = 17.sp)
            }
            FilledTonalButton(onClick = onWatch, modifier = Modifier.heightIn(min = 40.dp)) {
                Text(stringResource(R.string.remove_ads_offer_action))
            }
            Box {
                IconButton(onClick = onClose) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(R.string.remove_ads_offer_close),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
