package com.jbncode.angelitord.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jbncode.angelitord.R

/**
 * Logo animado de Angelito KLK para el TopAppBar
 */
@Composable
fun AngelitoLogo(
    modifier: Modifier = Modifier,
    animated: Boolean = true
) {
    // Animación sutil de rotación para el emoji
    val infiniteTransition = rememberInfiniteTransition(label = "logo_animation")
    val rotation by infiniteTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rotation"
    )

    // TalkBack lee "Angelito KLK" como título, sin el emoji [UI-08]
    val appTitle = stringResource(R.string.common_app_title)
    val angelito = stringResource(R.string.logo_angelito)
    val rd = stringResource(R.string.logo_rd)
    Row(
        modifier = modifier.clearAndSetSemantics {
            contentDescription = appTitle
            heading()
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        // Emoji de angelito con animación
        Text(
            text = "👼",
            fontSize = 28.sp,
            modifier = Modifier.rotate(if (animated) rotation else 0f)
        )

        Spacer(modifier = Modifier.width(8.dp))

        // Texto con gradiente
        Text(
            text = buildAnnotatedString {
                withStyle(
                    style = SpanStyle(
                        // Colores de marca: rojo navideño a dorado [UI-01]
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.tertiary
                            )
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 24.sp
                    )
                ) {
                    append(angelito)
                }
                withStyle(
                    style = SpanStyle(
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                ) {
                    append(rd)
                }
            },
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Logo simple sin animación para pantallas secundarias
 */
@Composable
fun AngelitoLogoSimple(
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "👼",
            fontSize = 24.sp,
            modifier = Modifier.clearAndSetSemantics {} // decorativo [UI-08]
        )

        Spacer(modifier = Modifier.width(6.dp))

        Text(
            text = stringResource(R.string.common_app_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

/**
 * Logo minimalista con solo el emoji
 */
@Composable
fun AngelitoLogoIcon(
    size: Int = 32,
    modifier: Modifier = Modifier
) {
    Text(
        text = "👼",
        fontSize = size.sp,
        modifier = modifier.clearAndSetSemantics {} // decorativo [UI-08]
    )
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