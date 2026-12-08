package com.jbncode.angelitord.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.jbncode.angelitord.R

/**
 * Franja del anuncio para el `bottomBar` del Scaffold. [R-16]
 *
 * En el bottomBar, el Scaffold pone el botón flotante y el contenido arriba de la franja,
 * así que el anuncio nunca tapa nada ni queda tapado. Franja de 58 dp con borde superior
 * (diseño `Inicio`); debajo deja el espacio de la barra de navegación (borde a borde).
 */
@Composable
fun AdBannerBar(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerHighest
    ) {
        Column(Modifier.navigationBarsPadding()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(57.dp),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { context ->
                        AdView(context).apply {
                            setAdSize(AdSize.BANNER)
                            // ID de prueba en debug, real en release (build.gradle.kts)
                            adUnitId = context.getString(R.string.ad_banner_id)
                            loadAd(AdRequest.Builder().build())
                        }
                    }
                )
            }
        }
    }
}
