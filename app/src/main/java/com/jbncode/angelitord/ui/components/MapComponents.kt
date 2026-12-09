package com.jbncode.angelitord.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jbncode.angelitord.R
import com.jbncode.angelitord.utils.MapSnapshotCache
import com.jbncode.angelitord.utils.MapStyle
import kotlin.math.roundToInt

/** Proporción del pin (viewBox 24×28 del diseño) y dónde queda la punta (y = 27 de 28). */
private const val PIN_RATIO = 28f / 24f
private const val PIN_TIP = 27f / 28f

/** El estilo de mapa que va con el tema actual (claro u oscuro), de Remote Config [R-20]. */
@Composable
fun rememberMapStyleUrl(): String {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return remember(dark) { MapStyle.url(dark) }
}

/**
 * Pin del diseño (`ElegirLugar`, `Grupo`): gota `primary` con borde y punto `onPrimary`, así se ve
 * bien en claro y en oscuro (`GrupoOscuro`). Se dibuja encima del mapa con la punta en el centro.
 */
@Composable
fun MapPin(width: Dp, modifier: Modifier = Modifier) {
    val fill = MaterialTheme.colorScheme.primary
    val on = MaterialTheme.colorScheme.onPrimary
    val height = width * PIN_RATIO
    val vector = remember(fill, on, width) {
        ImageVector.Builder(
            defaultWidth = width,
            defaultHeight = height,
            viewportWidth = 24f,
            viewportHeight = 28f
        ).addPath(
            pathData = addPathNodes("M12 27s9-8.7 9-15a9 9 0 0 0-18 0c0 6.3 9 15 9 15z"),
            fill = SolidColor(fill),
            stroke = SolidColor(on),
            strokeLineWidth = 1.5f
        ).addPath(
            pathData = addPathNodes("M12 8.8a3.2 3.2 0 1 0 0 6.4a3.2 3.2 0 1 0 0-6.4z"),
            fill = SolidColor(on)
        ).build()
    }
    Image(
        painter = rememberVectorPainter(vector),
        contentDescription = null,
        // Subir el pin para que la punta (no el centro) marque el lugar
        modifier = modifier
            .offset(y = -(height * PIN_TIP - height / 2))
            .size(width, height)
    )
}

/** Crédito obligatorio de los datos del mapa, siempre visible [R-24]. */
@Composable
fun MapCredit(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Text(
        text = stringResource(R.string.map_credit_osm),
        fontSize = 10.sp,
        color = colors.onSurfaceVariant,
        modifier = modifier
            .background(colors.surfaceContainerLowest.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

/**
 * Imagen fija del mapa con el pin en el centro [R-19, R-20]. La imagen se hace una sola vez con
 * MapSnapshotter y se guarda en el disco: al volver a abrir el grupo no se descarga nada.
 * Mientras carga (o sin conexión) se ve el fondo de la tarjeta con el pin.
 */
@Composable
fun StaticMapImage(latitude: Double, longitude: Double, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val pixelRatio = LocalDensity.current.density
    val styleUrl = rememberMapStyleUrl()
    BoxWithConstraints(modifier) {
        val widthDp = maxWidth.value.takeIf { it.isFinite() }?.roundToInt() ?: 0
        val heightDp = maxHeight.value.takeIf { it.isFinite() }?.roundToInt() ?: 0
        val image by produceState<ImageBitmap?>(null, latitude, longitude, widthDp, heightDp, styleUrl) {
            if (widthDp > 0 && heightDp > 0) {
                value = MapSnapshotCache.get(context, latitude, longitude, widthDp, heightDp, pixelRatio, styleUrl)
                    ?.asImageBitmap()
            }
        }
        image?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        MapPin(width = 26.dp, modifier = Modifier.align(Alignment.Center))
    }
}
