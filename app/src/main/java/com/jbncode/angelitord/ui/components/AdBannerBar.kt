package com.jbncode.angelitord.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.jbncode.angelitord.R
import com.jbncode.angelitord.utils.AdManager

/**
 * Franja del anuncio para el `bottomBar` del Scaffold. [R-16, R-40]
 *
 * En el bottomBar, el Scaffold pone el botón flotante y el contenido arriba de la franja,
 * así que el anuncio nunca tapa nada ni queda tapado. Borde superior y fondo del diseño
 * `Inicio`; debajo deja el espacio de la barra de navegación (borde a borde).
 *
 * Tamaño según la pantalla [R-50] (no según el ancho del espacio): en teléfonos pequeños
 * (alto < 700 dp o ancho < 360 dp, en la orientación actual) un banner normal de 50 dp; en los
 * demás, el banner adaptable anclado grande, que ocupa todo el ancho disponible y AdMob elige
 * el alto. Al girar se recalcula. Mismo componente en Mis grupos y en el detalle.
 *
 * Sin consentimiento, antes de iniciar AdMob o con tiempo sin anuncios ganado con videos, no se
 * muestra la franja ni se pide nada.
 */
@Composable
fun AdBannerBar(modifier: Modifier = Modifier) {
    // Sin consentimiento o con "Quitar anuncios" activo no hay franja [R-40, R-41]
    val adsAllowed by AdManager.adsAllowed.collectAsStateWithLifecycle()
    if (!adsAllowed) return
    val configuration = LocalConfiguration.current
    val smallScreen = isSmallScreenForBanner(configuration.screenWidthDp, configuration.screenHeightDp)

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerHighest
    ) {
        Column(Modifier.navigationBarsPadding()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            // "¿Quitar anuncios?" junto al banner, una vez al día [R-46]
            BannerRewardOffer()
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                // Ancho real del espacio del banner (en teléfono, el de la pantalla)
                val widthDp = maxWidth.value.toInt()
                val context = LocalContext.current
                // ID de prueba en debug, real en release (build.gradle.kts)
                val adUnitId = stringResource(R.string.ad_banner_id)
                val adSize = remember(widthDp, smallScreen) {
                    when {
                        // Banner normal de 320×50 (no obsoleto); si el espacio es más angosto,
                        // uno de 50 dp con ese ancho
                        smallScreen && widthDp >= AdSize.BANNER.width -> AdSize.BANNER
                        smallScreen -> AdSize(widthDp, SMALL_BANNER_HEIGHT_DP)
                        // Reemplazo de getCurrentOrientationAnchoredAdaptiveBannerAdSize (obsoleta
                        // en el SDK 25): misma orientación actual y ancho completo.
                        else -> AdSize.getLargeAnchoredAdaptiveBannerAdSize(context, widthDp)
                    }
                }
                // Se reserva el alto antes de que llegue el anuncio: la pantalla no salta.
                // 50 dp en pantallas pequeñas; en las demás, mínimo 57 dp como la franja del diseño.
                val reserved = if (smallScreen) SMALL_BANNER_HEIGHT_DP.dp else maxOf(adSize.height, 57).dp
                // Un AdView nuevo si cambia el tamaño (girar el teléfono, cambiar de panel)
                key(adSize) {
                    val adView = remember {
                        AdView(context).apply {
                            setAdSize(adSize)
                            this.adUnitId = adUnitId
                            loadAd(AdRequest.Builder().build())
                        }
                    }
                    DisposableEffect(adView) { onDispose { adView.destroy() } }
                    AndroidView(
                        factory = { adView },
                        modifier = Modifier.heightIn(min = reserved)
                    )
                }
            }
        }
    }
}

/** Alto del banner normal en pantallas pequeñas [R-50]. */
const val SMALL_BANNER_HEIGHT_DP = 50

/**
 * Pantalla pequeña para el banner [R-50]: menos de 700 dp de alto o menos de 360 dp de ancho,
 * con el tamaño de la pantalla en la orientación actual (LocalConfiguration).
 */
fun isSmallScreenForBanner(screenWidthDp: Int, screenHeightDp: Int): Boolean =
    screenHeightDp < 700 || screenWidthDp < 360
