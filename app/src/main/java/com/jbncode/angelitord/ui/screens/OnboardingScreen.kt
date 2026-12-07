package com.jbncode.angelitord.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jbncode.angelitord.R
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
 * Introducción de 4 pantallas deslizables, la primera vez o desde Ayuda. [T-01]
 * "Saltar" y "Empezar" llaman a [onFinish]; quien la abre guarda que ya se vio.
 */
@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val pagerState = rememberPagerState(pageCount = { introPages.size })
    val scope = rememberCoroutineScope()
    val reduceMotion = rememberReduceMotion()
    val isLast = pagerState.currentPage == introPages.lastIndex

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            // "Saltar" arriba a la derecha, salvo en la última, donde "Empezar" ya hace lo mismo
            Box(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                if (!isLast) {
                    TextButton(onClick = onFinish, modifier = Modifier.align(Alignment.CenterEnd)) {
                        Text(stringResource(R.string.intro_skip))
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { index ->
                IntroPageContent(introPages[index])
            }

            PageDots(current = pagerState.currentPage, count = introPages.size)
            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    if (isLast) onFinish()
                    else scope.launch {
                        val next = pagerState.currentPage + 1
                        // Con "Quitar animaciones", sin deslizar [UI-08]
                        if (reduceMotion) pagerState.scrollToPage(next) else pagerState.animateScrollToPage(next)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
            ) {
                Text(stringResource(if (isLast) R.string.intro_start else R.string.intro_next))
            }
        }
    }
}

@Composable
private fun IntroPageContent(page: IntroPage) {
    // Con letra grande, el texto baja y se puede desplazar [UI-08]
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(140.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                page.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(72.dp)
            )
        }
        Spacer(modifier = Modifier.height(32.dp))
        Text(
            text = stringResource(page.title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(page.body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@androidx.compose.ui.tooling.preview.Preview(widthDp = 360, heightDp = 720)
@Composable
private fun OnboardingPreview() {
    com.jbncode.angelitord.ui.theme.AngelitoRDTheme(darkTheme = false) {
        OnboardingScreen(onFinish = {})
    }
}

/** Puntos de página. TalkBack lee "Página 2 de 4". */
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
                    .size(if (index == current) 12.dp else 8.dp)
                    .clip(CircleShape)
                    .background(
                        if (index == current) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant
                    )
                    .align(Alignment.CenterVertically)
            )
        }
    }
}
