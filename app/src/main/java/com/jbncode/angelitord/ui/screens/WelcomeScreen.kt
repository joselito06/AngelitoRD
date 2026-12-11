package com.jbncode.angelitord.ui.screens

import android.content.res.Resources
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jbncode.angelitord.R
import com.jbncode.angelitord.ui.components.AngelitoTextField
import com.jbncode.angelitord.ui.components.CountryPickerSheet
import com.jbncode.angelitord.ui.components.LanguagePickerDialog
import com.jbncode.angelitord.ui.components.displayName
import com.jbncode.angelitord.ui.components.formWidth
import com.jbncode.angelitord.ui.theme.cardBorder
import com.jbncode.angelitord.utils.AppLanguage
import com.jbncode.angelitord.utils.LanguageManager
import com.jbncode.angelitord.utils.RegionManager
import com.jbncode.angelitord.utils.countryName
import com.jbncode.angelitord.utils.flagEmoji

/**
 * Bienvenida [R-32]: sale una sola vez, antes de la Introducción. Idioma y país ya vienen
 * llenos con lo del teléfono (sin pedir permiso de ubicación). El idioma se aplica al
 * instante (la pantalla cambia de idioma); el país se guarda al tocar Continuar. Todo
 * queda solo en el teléfono: cero lecturas y escrituras en Firestore.
 */
@Composable
fun WelcomeScreen(onContinue: () -> Unit) {
    val context = LocalContext.current
    // Al cambiar de idioma la actividad se vuelve a crear: el país elegido se conserva
    var country by rememberSaveable { mutableStateOf(RegionManager.current(context)) }
    val language = remember { welcomeLanguage(LanguageManager.current(context)) }
    var showLanguages by remember { mutableStateOf(false) }
    var showCountries by remember { mutableStateOf(false) }

    WelcomeContent(
        languageName = language.displayName(),
        countryFlag = flagEmoji(country),
        countryName = countryName(country),
        onLanguageClick = { showLanguages = true },
        onCountryClick = { showCountries = true },
        onContinue = {
            RegionManager.setCountry(context, country)
            RegionManager.markWelcomeSeen(context)
            onContinue()
        }
    )

    if (showLanguages) {
        LanguagePickerDialog(
            selected = language,
            includeSystem = false,
            onSelect = { chosen ->
                showLanguages = false
                if (chosen != language) LanguageManager.set(context, chosen)
            },
            onDismiss = { showLanguages = false }
        )
    }
    if (showCountries) {
        CountryPickerSheet(
            selected = country,
            onSelect = {
                country = it
                showCountries = false
            },
            onDismiss = { showCountries = false }
        )
    }
}

/** El idioma de la app; "según el teléfono" = el del teléfono si es uno de los 5, si no, español. */
private fun welcomeLanguage(current: AppLanguage): AppLanguage {
    if (current != AppLanguage.SYSTEM) return current
    val phone = AppLanguage.fromTag(Resources.getSystem().configuration.locales[0].toLanguageTag())
    return if (phone == AppLanguage.SYSTEM) AppLanguage.SPANISH else phone
}

/** Contenido sin estado (también para las vistas previas). */
@Composable
fun WelcomeContent(
    languageName: String,
    countryFlag: String,
    countryName: String,
    onLanguageClick: () -> Unit,
    onCountryClick: () -> Unit,
    onContinue: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .formWidth() // máximo 600 dp en tablet [R-03]
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp)
        ) {
            // Con letra grande, el contenido se desplaza y el botón sigue visible [R-02]
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Logo como en la Introducción: cuadrado primary con el regalo (decorativo)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .padding(top = 32.dp)
                        .size(96.dp)
                        .background(colors.primary, RoundedCornerShape(30.dp))
                        .clearAndSetSemantics {}
                ) {
                    Icon(Icons.Default.CardGiftcard, null, tint = colors.onPrimary, modifier = Modifier.size(52.dp))
                }
                Spacer(Modifier.height(28.dp))
                Text(
                    text = stringResource(R.string.welcome_title),
                    fontSize = 26.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.welcome_body),
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(28.dp))

                // Tarjeta tonal con los dos campos [R-13, R-05]
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surfaceContainerLow)
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    AngelitoTextField(
                        value = languageName,
                        onValueChange = {},
                        label = stringResource(R.string.settings_language),
                        leadingIcon = Icons.Outlined.Language,
                        trailing = { DropDownIcon() },
                        onClick = onLanguageClick,
                        modifier = Modifier.fillMaxWidth()
                    )
                    AngelitoTextField(
                        value = countryName,
                        onValueChange = {},
                        label = stringResource(R.string.region_country),
                        prefix = countryFlag,
                        trailing = { DropDownIcon() },
                        supportingText = stringResource(R.string.welcome_country_hint),
                        onClick = onCountryClick,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surfaceContainerLow)
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.welcome_storage_title),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurface
                    )
                    Text(
                        text = stringResource(R.string.welcome_storage_body),
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = colors.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(16.dp))
            }

            Button(
                onClick = onContinue,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
            ) {
                Text(stringResource(R.string.welcome_continue), fontSize = 16.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun DropDownIcon() {
    Icon(
        Icons.Default.ArrowDropDown,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(end = 10.dp)
    )
}

@androidx.compose.ui.tooling.preview.Preview(widthDp = 360, heightDp = 640, fontScale = 1.3f)
@Composable
private fun WelcomePreview() {
    com.jbncode.angelitord.ui.theme.AngelitoRDTheme(darkTheme = false) {
        WelcomeContent("Español", "🇩🇴", "República Dominicana", {}, {}, {})
    }
}

@androidx.compose.ui.tooling.preview.Preview(widthDp = 360, heightDp = 640)
@Composable
private fun WelcomeDarkPreview() {
    com.jbncode.angelitord.ui.theme.AngelitoRDTheme(darkTheme = true) {
        WelcomeContent("English", "🇺🇸", "United States", {}, {}, {})
    }
}
