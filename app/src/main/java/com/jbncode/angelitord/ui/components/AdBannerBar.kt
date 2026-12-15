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
 * Banner adaptable anclado: ocupa todo el ancho disponible y AdMob elige el alto según el
 * teléfono. Sin consentimiento, antes de iniciar AdMob o con tiempo sin anuncios ganado con
 * videos, no se muestra la franja ni se pide nada.
 */
@Composable
fun AdBannerBar(modifier: Modifier = Modifier) {
    // Sin consentimiento o con "Quitar anuncios" activo no hay franja [R-40, R-41]
    val adsAllowed by AdManager.adsAllowed.collectAsStateWithLifecycle()
    if (!adsAllowed) return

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
                // Reemplazo de getCurrentOrientationAnchoredAdaptiveBannerAdSize (obsoleta en
                // el SDK 25): misma orientación actual y ancho completo.
                val adSize = remember(widthDp) {
                    AdSize.getLargeAnchoredAdaptiveBannerAdSize(context, widthDp)
                }
                // Se reserva el alto antes de que llegue el anuncio: la pantalla no salta.
                // Mínimo 57 dp, como la franja del diseño.
                val reserved = maxOf(adSize.height, 57).dp
                // Un AdView nuevo si cambia el ancho (girar el teléfono, cambiar de panel)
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
