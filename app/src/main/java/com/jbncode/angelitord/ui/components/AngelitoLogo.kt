package com.jbncode.angelitord.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jbncode.angelitord.R
import com.jbncode.angelitord.ui.theme.AngelitoRDTheme

/** Proporción del logo horizontal (882 × 373 px). */
private const val LOGO_ASPECT = 882f / 373f

/**
 * Logo horizontal de Angelito KLK (etiqueta + texto) [R-39]. En tema claro el azul y rojo;
 * en tema oscuro el de texto blanco (docs/diseno/logo/README.md). Se decide por el color de
 * fondo del tema, así también sigue al tema elegido dentro de la app.
 * TalkBack lo lee como título con el nombre de la app [UI-08].
 */
@Composable
fun AngelitoLogo(
    modifier: Modifier = Modifier,
    height: Dp = 40.dp
) {
    val appTitle = stringResource(R.string.common_app_title)
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    Image(
        painter = painterResource(if (dark) R.drawable.logo_horizontal_dark else R.drawable.logo_horizontal),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier
            .size(width = height * LOGO_ASPECT, height = height)
            .clearAndSetSemantics {
                contentDescription = appTitle
                heading()
            }
    )
}

/** Logo más pequeño para barras superiores de pantallas secundarias. */
@Composable
fun AngelitoLogoSimple(
    modifier: Modifier = Modifier
) {
    AngelitoLogo(modifier = modifier, height = 32.dp)
}

/**
 * Título estilizado para pantallas secundarias
 */
@Composable
fun StyledTitle(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
    )
}

@Composable
private fun LogoPreviewContent() {
    Surface {
        Column(Modifier.padding(16.dp)) {
            AngelitoLogo(height = 64.dp)
            // Ícono de notificaciones a tamaño grande, para revisar la silueta [R-39]
            Icon(
                painter = painterResource(R.drawable.ic_stat_notification),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 16.dp).size(96.dp)
            )
        }
    }
}

@Preview
@Composable
private fun AngelitoLogoPreview() {
    AngelitoRDTheme(darkTheme = false) { LogoPreviewContent() }
}

@Preview
@Composable
private fun AngelitoLogoDarkPreview() {
    AngelitoRDTheme(darkTheme = true) { LogoPreviewContent() }
}
