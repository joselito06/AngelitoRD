package com.jbncode.angelitord.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jbncode.angelitord.R
import com.jbncode.angelitord.ui.components.formWidth
import com.jbncode.angelitord.ui.components.rememberReduceMotion
import kotlinx.coroutines.launch

private data class IntroPage(val icon: ImageVector, @param:StringRes val title: Int, @param:StringRes val body: Int)

/** Crea o únete → Invita con el código → Sortea → Mira tu angelito y regala. [T-01] */
private val introPages = listOf(
    IntroPage(Icons.Default.GroupAdd, R.string.intro_1_title, R.string.intro_1_body),
    IntroPage(Icons.Default.Share, R.string.intro_2_title, R.string.intro_2_body),
    IntroPage(Icons.Default.Shuffle, R.string.intro_3_title, R.string.intro_3_body),
    IntroPage(Icons.Default.CardGiftcard, R.string.intro_4_title, R.string.intro_4_body)
)

/**
 * Avatares de ejemplo de la ilustración (diseño `Introduccion`): iniciales en blanco sobre
 * colores de avatar con contraste >= 4.5:1, iguales en claro y oscuro (como los de UserAvatar).
 * Posición dentro del círculo de 220 dp: desde la izquierda o la derecha y desde arriba o abajo.
 */
private data class IntroAvatar(
    val initials: String,
    val color: Color,
    val alignment: Alignment,
    val x: Dp,
    val y: Dp
)

private val introAvatars = listOf(
    IntroAvatar("JR", Color(0xFF1B6B3A), Alignment.TopStart, 8.dp, 40.dp),
    IntroAvatar("MC", Color(0xFF7A5900), Alignment.TopEnd, (-4).dp, 70.dp),
    IntroAvatar("CG", Color(0xFF0F5E73), Alignment.BottomStart, 40.dp, (-6).dp),
    IntroAvatar("LP", Color(0xFF6B4E8A), Alignment.BottomEnd, (-36).dp, 0.dp)
)

/**
 * Introducción de 4 pantallas deslizables (diseño `Introduccion`), la primera vez o desde
 * Configuración → Cómo funciona. [T-01] "Saltar" y "Empezar" llaman a [onFinish]; quien la
 * abre guarda que ya se vio.
 */
@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val pagerState = rememberPagerState(pageCount = { introPages.size })
    val scope = rememberCoroutineScope()
    val reduceMotion = rememberReduceMotion()
    val isLast = pagerState.currentPage == introPages.lastIndex
    val colors = MaterialTheme.colorScheme

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .formWidth() // máximo 600 dp en tablet [R-03]
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp)
        ) {
            // "Saltar" arriba a la derecha, salvo en la última, donde "Empezar" ya hace lo mismo.
            // El espacio se mantiene para que la página no salte.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
            ) {
                if (!isLast) {
                    TextButton(onClick = onFinish, modifier = Modifier.align(Alignment.CenterEnd)) {
                        Text(
                            stringResource(R.string.intro_skip),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { index ->
                IntroPageContent(index, introPages[index])
            }

            Spacer(Modifier.height(16.dp))
            PageDots(current = pagerState.currentPage, count = introPages.size)
            Spacer(Modifier.height(16.dp))

            Button(
                onClick = {
                    if (isLast) onFinish()
                    else scope.launch {
                        val next = pagerState.currentPage + 1
                        // Con "Quitar animaciones", sin deslizar [UI-08]
                        if (reduceMotion) pagerState.scrollToPage(next) else pagerState.animateScrollToPage(next)
                    }
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
            ) {
                Text(
                    stringResource(if (isLast) R.string.intro_start else R.string.intro_next),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun IntroPageContent(index: Int, page: IntroPage) {
    val colors = MaterialTheme.colorScheme
    // Con letra grande, el texto baja y se puede desplazar [UI-08]
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        IntroIllustration(page.icon, Modifier.padding(top = 12.dp))
        Column(
            modifier = Modifier.padding(top = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.intro_step, index + 1, introPages.size),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = colors.primary
            )
            Text(
                text = stringResource(page.title),
                fontSize = 26.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = stringResource(page.body),
                fontSize = 15.sp,
                lineHeight = 22.sp,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Círculo de 220 dp `primaryContainer`, cuadrado de 96 dp (esquinas de 30) `primary` con el
 * ícono de 52 dp en `onPrimary` (se ve en claro y en oscuro) y 4 avatares de 44 dp con borde de
 * 3 dp del color del fondo. Es decorativa: TalkBack no la lee.
 */
@Composable
private fun IntroIllustration(icon: ImageVector, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    // Las iniciales no crecen con la letra del teléfono: no cabrían en el círculo
    val initialsSize = with(LocalDensity.current) { 14.dp.toSp() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(220.dp)
            .background(colors.primaryContainer, CircleShape)
            .clearAndSetSemantics {}
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(96.dp)
                .background(colors.primary, RoundedCornerShape(30.dp))
        ) {
            Icon(icon, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(52.dp))
        }
        introAvatars.forEach { avatar ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(avatar.alignment)
                    .offset(x = avatar.x, y = avatar.y)
                    // 44 dp más el borde de 3 dp a cada lado, como en el HTML
                    .size(50.dp)
                    .border(3.dp, colors.background, CircleShape)
                    .padding(3.dp)
                    .background(avatar.color, CircleShape)
            ) {
                Text(avatar.initials, color = Color.White, fontSize = initialsSize, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(widthDp = 360, heightDp = 640, fontScale = 1.3f)
@Composable
private fun OnboardingPreview() {
    com.jbncode.angelitord.ui.theme.AngelitoRDTheme(darkTheme = false) {
        OnboardingScreen(onFinish = {})
    }
}

@androidx.compose.ui.tooling.preview.Preview(widthDp = 360, heightDp = 640)
@Composable
private fun OnboardingDarkPreview() {
    com.jbncode.angelitord.ui.theme.AngelitoRDTheme(darkTheme = true) {
        OnboardingScreen(onFinish = {})
    }
}

/** Puntos de página: el actual de 24×8 dp. TalkBack lee "Página 2 de 4". */
@Composable
private fun PageDots(current: Int, count: Int) {
    val description = stringResource(R.string.intro_page_description, current + 1, count)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        repeat(count) { index ->
            Box(
                modifier = Modifier
                    .size(width = if (index == current) 24.dp else 8.dp, height = 8.dp)
                    .background(
                        if (index == current) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(4.dp)
                    )
            )
        }
    }
}
