package com.jbncode.angelitord.ui.screens

import com.jbncode.angelitord.ui.components.formWidth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jbncode.angelitord.R
import com.jbncode.angelitord.ui.components.AppTopBar
import com.jbncode.angelitord.utils.AppInfo

/** Secciones en orden: título y texto, en strings.xml [UI-07] */
private val termsSections = listOf(
    R.string.terms_1_title to R.string.terms_1_body,
    R.string.terms_2_title to R.string.terms_2_body,
    R.string.terms_3_title to R.string.terms_3_body,
    R.string.terms_4_title to R.string.terms_4_body,
    R.string.terms_5_title to R.string.terms_5_body,
    R.string.terms_6_title to R.string.terms_6_body,
    R.string.terms_7_title to R.string.terms_7_body,
    R.string.terms_8_title to R.string.terms_8_body,
    R.string.terms_9_title to R.string.terms_9_body,
    R.string.terms_10_title to R.string.terms_10_body
)

/**
 * En los idiomas que no son español: "Esto es una traducción; si hay diferencias, vale la
 * versión en español". En español el texto está vacío y no se muestra. [R-30]
 */
@Composable
internal fun LegalTranslationNotice() {
    val notice = stringResource(R.string.legal_translation_notice)
    if (notice.isBlank()) return
    Text(
        text = notice,
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TermsAndConditionsScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lastUpdated = AppInfo.legalLastUpdated()

    Scaffold(
        topBar = {
            AppTopBar(
                title = stringResource(R.string.terms_title),
                onNavigationClick = onNavigateBack
            )
        }
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .formWidth() // máximo 600 dp en tablet [R-03]
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            Text(
                text = stringResource(R.string.legal_last_updated, lastUpdated),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LegalTranslationNotice()

            Spacer(modifier = Modifier.height(24.dp))

            termsSections.forEach { (title, content) ->
                TermsSection(
                    title = stringResource(title),
                    // La sección de contacto lleva el único correo de soporte
                    content = if (content == R.string.terms_10_body) {
                        stringResource(content, AppInfo.SUPPORT_EMAIL)
                    } else {
                        stringResource(content)
                    }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Text(
                    text = stringResource(R.string.terms_footer),
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
fun TermsSection(
    title: String,
    content: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            // TalkBack puede saltar de sección en sección [UI-08]
            modifier = Modifier.semantics { heading() }
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = content,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            lineHeight = MaterialTheme.typography.bodyMedium.lineHeight
        )
        Spacer(modifier = Modifier.height(16.dp))
    }
}
