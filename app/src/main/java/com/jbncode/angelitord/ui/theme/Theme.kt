package com.jbncode.angelitord.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

/** Claro, Oscuro o el del sistema. Se guarda solo en el teléfono. [R-08] */
enum class ThemeMode { LIGHT, DARK, SYSTEM }

/**
 * Temas de color. Se guarda solo en el teléfono. [R-09]
 * Los [special] se desbloquean viendo 2 videos con premio y quedan así para siempre en
 * ese teléfono; los otros 4 son gratis. [R-41]
 */
enum class ColorTheme(val special: Boolean = false) {
    CLASSIC, PINE, GOLD_NIGHT, DEVICE,
    DOMINICAN_PARTY(special = true), NEW_YEAR(special = true);

    companion object {
        /** "Colores del teléfono" usa el color dinámico de Android 12 o más nuevo. */
        val deviceColorsAvailable: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    }
}

// ---------- Navidad clásica (predeterminado) [UI-01] ----------
// Valores exactos de la tabla de docs/diseno/README.md
val ClassicLight = lightColorScheme(
    primary = RedLight,
    onPrimary = OnRedLight,
    primaryContainer = RedContainerLight,
    onPrimaryContainer = OnRedContainerLight,
    inversePrimary = InversePrimaryLight,
    secondary = GreenLight,
    onSecondary = OnGreenLight,
    secondaryContainer = GreenContainerLight,
    onSecondaryContainer = OnGreenContainerLight,
    tertiary = GoldLight,
    onTertiary = OnGoldLight,
    tertiaryContainer = GoldContainerLight,
    onTertiaryContainer = OnGoldContainerLight,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = BackgroundLight,
    onSurface = OnBackgroundLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceTint = RedLight,
    inverseSurface = InverseSurfaceLight,
    inverseOnSurface = InverseOnSurfaceLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    surfaceDim = SurfaceDimLight,
    surfaceBright = SurfaceBrightLight,
    surfaceContainerLowest = SurfaceContainerLowestLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    surfaceContainerHighest = SurfaceContainerHighestLight,
)

val ClassicDark = darkColorScheme(
    primary = RedDark,
    onPrimary = OnRedDark,
    primaryContainer = RedContainerDark,
    onPrimaryContainer = OnRedContainerDark,
    inversePrimary = InversePrimaryDark,
    secondary = GreenDark,
    onSecondary = OnGreenDark,
    secondaryContainer = GreenContainerDark,
    onSecondaryContainer = OnGreenContainerDark,
    tertiary = GoldDark,
    onTertiary = OnGoldDark,
    tertiaryContainer = GoldContainerDark,
    onTertiaryContainer = OnGoldContainerDark,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = BackgroundDark,
    onSurface = OnBackgroundDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceTint = RedDark,
    inverseSurface = InverseSurfaceDark,
    inverseOnSurface = InverseOnSurfaceDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    surfaceDim = SurfaceDimDark,
    surfaceBright = SurfaceBrightDark,
    surfaceContainerLowest = SurfaceContainerLowestDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    surfaceContainerHighest = SurfaceContainerHighestDark,
)

// ---------- Pino y nieve: verde pino y azul hielo [R-09] ----------
val PineLight = lightColorScheme(
    primary = Color(0xFF1B6B3A), onPrimary = Color.White,               // 6.54:1
    primaryContainer = Color(0xFFD3E9F5), onPrimaryContainer = Color(0xFF0A2A36), // 12.9:1
    inversePrimary = Color(0xFF8AD79A),
    secondary = Color(0xFF0F5E73), onSecondary = Color.White,           // 7.2:1
    secondaryContainer = Color(0xFFBCE9FF), onSecondaryContainer = Color(0xFF001F29),
    tertiary = Color(0xFFA8102A), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDADB), onTertiaryContainer = Color(0xFF40000A),
    error = ErrorLight, onError = OnErrorLight,
    errorContainer = ErrorContainerLight, onErrorContainer = OnErrorContainerLight,
    background = Color(0xFFF6FBF7), onBackground = Color(0xFF171D19),
    surface = Color(0xFFF6FBF7), onSurface = Color(0xFF171D19),        // 16.9:1
    surfaceVariant = Color(0xFFDCE5DC), onSurfaceVariant = Color(0xFF414942), // 8.4:1
    surfaceTint = Color(0xFF1B6B3A),
    inverseSurface = Color(0xFF2C322D), inverseOnSurface = Color(0xFFEDF2EC),
    outline = Color(0xFF717971), outlineVariant = Color(0xFFC0C9C0),
    surfaceDim = Color(0xFFD6DBD6), surfaceBright = Color(0xFFF6FBF7),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFEFF5F0),
    surfaceContainer = Color(0xFFE9EFEA), surfaceContainerHigh = Color(0xFFE4EAE4),
    surfaceContainerHighest = Color(0xFFDEE4DE),
)

val PineDark = darkColorScheme(
    primary = Color(0xFF8AD79A), onPrimary = Color(0xFF003918),         // 7.67:1
    primaryContainer = Color(0xFF1E4D5C), onPrimaryContainer = Color(0xFFD3E9F5), // 7.5:1
    inversePrimary = Color(0xFF1B6B3A),
    secondary = Color(0xFF8ED0EA), onSecondary = Color(0xFF003545),
    secondaryContainer = Color(0xFF004D62), onSecondaryContainer = Color(0xFFBCE9FF),
    tertiary = Color(0xFFFFB3B6), onTertiary = Color(0xFF680017),
    tertiaryContainer = Color(0xFF8C0A22), onTertiaryContainer = Color(0xFFFFDADB),
    error = ErrorDark, onError = OnErrorDark,
    errorContainer = ErrorContainerDark, onErrorContainer = OnErrorContainerDark,
    background = Color(0xFF0F1511), onBackground = Color(0xFFDEE4DE),
    surface = Color(0xFF0F1511), onSurface = Color(0xFFDEE4DE),        // 14.6:1
    surfaceVariant = Color(0xFF414942), onSurfaceVariant = Color(0xFFC0C9C0), // 5.9:1
    surfaceTint = Color(0xFF8AD79A),
    inverseSurface = Color(0xFFDEE4DE), inverseOnSurface = Color(0xFF2C322D),
    outline = Color(0xFF8A938A), outlineVariant = Color(0xFF414942),
    surfaceDim = Color(0xFF0F1511), surfaceBright = Color(0xFF353B36),
    surfaceContainerLowest = Color(0xFF0A0F0C), surfaceContainerLow = Color(0xFF171D19),
    surfaceContainer = Color(0xFF1B211D), surfaceContainerHigh = Color(0xFF252B27),
    surfaceContainerHighest = Color(0xFF303631),
)

// ---------- Dorado de noche: elegante y oscuro [R-09] ----------
val GoldNightLight = lightColorScheme(
    primary = Color(0xFF7A5900), onPrimary = Color.White,               // 6.45:1
    primaryContainer = Color(0xFFFFDF9E), onPrimaryContainer = Color(0xFF261A00), // 13.25:1
    inversePrimary = Color(0xFFF0C048),
    secondary = Color(0xFFA8102A), onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDADB), onSecondaryContainer = Color(0xFF40000A),
    tertiary = Color(0xFF1B6B3A), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFA6F4B5), onTertiaryContainer = Color(0xFF00210C),
    error = ErrorLight, onError = OnErrorLight,
    errorContainer = ErrorContainerLight, onErrorContainer = OnErrorContainerLight,
    background = Color(0xFFFFF8F1), onBackground = Color(0xFF1F1B13),
    surface = Color(0xFFFFF8F1), onSurface = Color(0xFF1F1B13),        // 16.6:1
    surfaceVariant = Color(0xFFEDE1CF), onSurfaceVariant = Color(0xFF4D4639), // 7.6:1
    surfaceTint = Color(0xFF7A5900),
    inverseSurface = Color(0xFF353027), inverseOnSurface = Color(0xFFF8EFE2),
    outline = Color(0xFF7F7667), outlineVariant = Color(0xFFD0C5B4),
    surfaceDim = Color(0xFFE2D9CC), surfaceBright = Color(0xFFFFF8F1),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFBF2E6),
    surfaceContainer = Color(0xFFF5ECE0), surfaceContainerHigh = Color(0xFFEFE7DA),
    surfaceContainerHighest = Color(0xFFEAE1D5),
)

val GoldNightDark = darkColorScheme(
    primary = Color(0xFFF0C048), onPrimary = Color(0xFF402D00),         // 7.74:1
    primaryContainer = Color(0xFF3A3020), onPrimaryContainer = Color(0xFFFFDF9E), // 10.6:1
    inversePrimary = Color(0xFF7A5900),
    secondary = Color(0xFFFFB3B6), onSecondary = Color(0xFF680017),
    secondaryContainer = Color(0xFF8C0A22), onSecondaryContainer = Color(0xFFFFDADB),
    tertiary = Color(0xFF8AD79A), onTertiary = Color(0xFF003918),
    tertiaryContainer = Color(0xFF005226), onTertiaryContainer = Color(0xFFA6F4B5),
    error = ErrorDark, onError = OnErrorDark,
    errorContainer = ErrorContainerDark, onErrorContainer = OnErrorContainerDark,
    background = Color(0xFF1A1611), onBackground = Color(0xFFEDE1D4),
    surface = Color(0xFF1A1611), onSurface = Color(0xFFEDE1D4),        // 14.2:1
    surfaceVariant = Color(0xFF4D4639), onSurfaceVariant = Color(0xFFD0C5B4), // 5.6:1
    surfaceTint = Color(0xFFF0C048),
    inverseSurface = Color(0xFFEDE1D4), inverseOnSurface = Color(0xFF37302A),
    outline = Color(0xFF998F80), outlineVariant = Color(0xFF4D4639),
    surfaceDim = Color(0xFF1A1611), surfaceBright = Color(0xFF413B33),
    surfaceContainerLowest = Color(0xFF14110C), surfaceContainerLow = Color(0xFF221E18),
    surfaceContainer = Color(0xFF26221C), surfaceContainerHigh = Color(0xFF312C25),
    surfaceContainerHighest = Color(0xFF3C372F),
)

// ---------- Fiesta dominicana: azul y rojo de la bandera, verde palma [R-41] ----------
val DominicanPartyLight = lightColorScheme(
    primary = Color(0xFF00468C), onPrimary = Color.White,               // 9.4:1
    primaryContainer = Color(0xFFD6E3FF), onPrimaryContainer = Color(0xFF001B3E), // 14.6:1
    inversePrimary = Color(0xFFAAC7FF),
    secondary = Color(0xFFB3122B), onSecondary = Color.White,           // 6.6:1
    secondaryContainer = Color(0xFFFFDAD9), onSecondaryContainer = Color(0xFF410007),
    tertiary = Color(0xFF006C4C), onTertiary = Color.White,             // 6.3:1
    tertiaryContainer = Color(0xFF89F8C7), onTertiaryContainer = Color(0xFF002114),
    error = ErrorLight, onError = OnErrorLight,
    errorContainer = ErrorContainerLight, onErrorContainer = OnErrorContainerLight,
    background = Color(0xFFFDFBFF), onBackground = Color(0xFF1A1C1E),
    surface = Color(0xFFFDFBFF), onSurface = Color(0xFF1A1C1E),        // 16.9:1
    surfaceVariant = Color(0xFFE0E2EC), onSurfaceVariant = Color(0xFF43474E), // 7.9:1
    surfaceTint = Color(0xFF00468C),
    inverseSurface = Color(0xFF2F3033), inverseOnSurface = Color(0xFFF1F0F4),
    outline = Color(0xFF74777F), outlineVariant = Color(0xFFC4C6CF),
    surfaceDim = Color(0xFFDAD9DD), surfaceBright = Color(0xFFFDFBFF),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF6F5FA),
    surfaceContainer = Color(0xFFF1F0F4), surfaceContainerHigh = Color(0xFFEBEAEE),
    surfaceContainerHighest = Color(0xFFE3E2E6),
)

val DominicanPartyDark = darkColorScheme(
    primary = Color(0xFFAAC7FF), onPrimary = Color(0xFF002F65),         // 7.8:1
    primaryContainer = Color(0xFF00468C), onPrimaryContainer = Color(0xFFD6E3FF), // 7.6:1
    inversePrimary = Color(0xFF00468C),
    secondary = Color(0xFFFFB3B2), onSecondary = Color(0xFF680015),
    secondaryContainer = Color(0xFF920720), onSecondaryContainer = Color(0xFFFFDAD9),
    tertiary = Color(0xFF6CDBAC), onTertiary = Color(0xFF003826),
    tertiaryContainer = Color(0xFF005138), onTertiaryContainer = Color(0xFF89F8C7),
    error = ErrorDark, onError = OnErrorDark,
    errorContainer = ErrorContainerDark, onErrorContainer = OnErrorContainerDark,
    background = Color(0xFF111318), onBackground = Color(0xFFE2E2E9),
    surface = Color(0xFF111318), onSurface = Color(0xFFE2E2E9),        // 15.1:1
    surfaceVariant = Color(0xFF43474E), onSurfaceVariant = Color(0xFFC4C6CF), // 6.2:1
    surfaceTint = Color(0xFFAAC7FF),
    inverseSurface = Color(0xFFE2E2E9), inverseOnSurface = Color(0xFF2F3036),
    outline = Color(0xFF8E9099), outlineVariant = Color(0xFF43474E),
    surfaceDim = Color(0xFF111318), surfaceBright = Color(0xFF37393E),
    surfaceContainerLowest = Color(0xFF0C0E13), surfaceContainerLow = Color(0xFF1A1C20),
    surfaceContainer = Color(0xFF1E2025), surfaceContainerHigh = Color(0xFF282A2F),
    surfaceContainerHighest = Color(0xFF33353A),
)

// ---------- Año nuevo: morado de medianoche, rosa y dorado [R-41] ----------
val NewYearLight = lightColorScheme(
    primary = Color(0xFF5B3E96), onPrimary = Color.White,               // 8.3:1
    primaryContainer = Color(0xFFEBDDFF), onPrimaryContainer = Color(0xFF23005C), // 14.1:1
    inversePrimary = Color(0xFFD3BBFF),
    secondary = Color(0xFF7D5260), onSecondary = Color.White,           // 6.6:1
    secondaryContainer = Color(0xFFFFD8E4), onSecondaryContainer = Color(0xFF31111D),
    tertiary = Color(0xFF6B5E10), onTertiary = Color.White,             // 6.4:1
    tertiaryContainer = Color(0xFFF5E388), onTertiaryContainer = Color(0xFF211B00),
    error = ErrorLight, onError = OnErrorLight,
    errorContainer = ErrorContainerLight, onErrorContainer = OnErrorContainerLight,
    background = Color(0xFFFEF7FF), onBackground = Color(0xFF1D1B20),
    surface = Color(0xFFFEF7FF), onSurface = Color(0xFF1D1B20),        // 16.6:1
    surfaceVariant = Color(0xFFE7E0EB), onSurfaceVariant = Color(0xFF49454F), // 7.6:1
    surfaceTint = Color(0xFF5B3E96),
    inverseSurface = Color(0xFF322F35), inverseOnSurface = Color(0xFFF5EFF7),
    outline = Color(0xFF7A757F), outlineVariant = Color(0xFFCAC4CF),
    surfaceDim = Color(0xFFDED8E0), surfaceBright = Color(0xFFFEF7FF),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF8F2FA),
    surfaceContainer = Color(0xFFF2ECF4), surfaceContainerHigh = Color(0xFFECE6EE),
    surfaceContainerHighest = Color(0xFFE6E0E9),
)

val NewYearDark = darkColorScheme(
    primary = Color(0xFFD3BBFF), onPrimary = Color(0xFF3B1E75),         // 8.2:1
    primaryContainer = Color(0xFF53378C), onPrimaryContainer = Color(0xFFEBDDFF), // 7.4:1
    inversePrimary = Color(0xFF5B3E96),
    secondary = Color(0xFFEFB8C8), onSecondary = Color(0xFF4A2532),
    secondaryContainer = Color(0xFF633B48), onSecondaryContainer = Color(0xFFFFD8E4),
    tertiary = Color(0xFFD8C76F), onTertiary = Color(0xFF383000),
    tertiaryContainer = Color(0xFF524700), onTertiaryContainer = Color(0xFFF5E388),
    error = ErrorDark, onError = OnErrorDark,
    errorContainer = ErrorContainerDark, onErrorContainer = OnErrorContainerDark,
    background = Color(0xFF141218), onBackground = Color(0xFFE6E0E9),
    surface = Color(0xFF141218), onSurface = Color(0xFFE6E0E9),        // 15.0:1
    surfaceVariant = Color(0xFF49454F), onSurfaceVariant = Color(0xFFCAC4CF), // 5.9:1
    surfaceTint = Color(0xFFD3BBFF),
    inverseSurface = Color(0xFFE6E0E9), inverseOnSurface = Color(0xFF322F35),
    outline = Color(0xFF948F99), outlineVariant = Color(0xFF49454F),
    surfaceDim = Color(0xFF141218), surfaceBright = Color(0xFF3B383E),
    surfaceContainerLowest = Color(0xFF0F0D13), surfaceContainerLow = Color(0xFF1D1B20),
    surfaceContainer = Color(0xFF211F24), surfaceContainerHigh = Color(0xFF2B292F),
    surfaceContainerHighest = Color(0xFF36343A),
)

/**
 * Colores que Material 3 no trae [R-13, R-14, R-17]:
 * - cardBorder: borde de 1 dp de las tarjetas tonales;
 * - divider: separadores de las listas dentro de tarjetas;
 * - primaryContainerAccent: etiqueta "SIGUIENTE PASO" y acción secundaria sobre primaryContainer.
 */
@Immutable
data class AngelitoExtraColors(
    val cardBorder: Color,
    val divider: Color,
    val primaryContainerAccent: Color
)

private val ClassicLightExtra = AngelitoExtraColors(
    cardBorder = Color(0xFFEBD6D5),
    divider = Color(0xFFE3CECD),
    primaryContainerAccent = Color(0xFF8C0A22) // 7.1:1 sobre #FFDADB
)

// En oscuro el separador es igual al borde, como en GrupoOscuro.png
private val ClassicDarkExtra = AngelitoExtraColors(
    cardBorder = Color(0xFF3A2C2C),
    divider = Color(0xFF3A2C2C),
    primaryContainerAccent = OnRedContainerDark
)

/** Para los otros temas: salen del esquema, igual que en Navidad clásica. */
private fun derivedExtra(scheme: ColorScheme, dark: Boolean) = AngelitoExtraColors(
    cardBorder = lerp(scheme.outlineVariant, scheme.surface, if (dark) 0.45f else 0.4f),
    divider = if (dark) lerp(scheme.outlineVariant, scheme.surface, 0.45f)
    else lerp(scheme.outlineVariant, scheme.surface, 0.25f),
    primaryContainerAccent = if (dark) scheme.onPrimaryContainer
    else lerp(scheme.primary, scheme.onPrimaryContainer, 0.35f)
)

private val LocalAngelitoExtraColors = staticCompositionLocalOf { ClassicLightExtra }

/** Borde de 1 dp de las tarjetas tonales. Se usa como `MaterialTheme.colorScheme.cardBorder`. */
val ColorScheme.cardBorder: Color
    @Composable @ReadOnlyComposable get() = LocalAngelitoExtraColors.current.cardBorder

/** Separador de las listas dentro de tarjetas. Se usa como `MaterialTheme.colorScheme.divider`. */
val ColorScheme.divider: Color
    @Composable @ReadOnlyComposable get() = LocalAngelitoExtraColors.current.divider

/** Etiqueta y acción secundaria sobre `primaryContainer` (tarjeta "Siguiente paso"). */
val ColorScheme.primaryContainerAccent: Color
    @Composable @ReadOnlyComposable get() = LocalAngelitoExtraColors.current.primaryContainerAccent

/** Esquema de un tema y modo. "Colores del teléfono" en Android 11 o menos usa Navidad clásica. */
fun colorSchemeFor(theme: ColorTheme, dark: Boolean, context: Context): ColorScheme = when (theme) {
    ColorTheme.CLASSIC -> if (dark) ClassicDark else ClassicLight
    ColorTheme.PINE -> if (dark) PineDark else PineLight
    ColorTheme.GOLD_NIGHT -> if (dark) GoldNightDark else GoldNightLight
    ColorTheme.DOMINICAN_PARTY -> if (dark) DominicanPartyDark else DominicanPartyLight
    ColorTheme.NEW_YEAR -> if (dark) NewYearDark else NewYearLight
    ColorTheme.DEVICE ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            if (dark) ClassicDark else ClassicLight
        }
}

/**
 * Tema de la app. Las barras del sistema son transparentes (borde a borde [UI-02]):
 * el color de sus íconos lo decide MainActivity con enableEdgeToEdge, no este tema.
 */
@Composable
fun AngelitoRDTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    colorTheme: ColorTheme = ColorTheme.CLASSIC,
    content: @Composable () -> Unit
) {
    // Fechas y números (appLocale) en el mismo idioma que los textos de la pantalla [R-30].
    // La configuración de la actividad ya trae el idioma de la app (AppCompat o Android 13+);
    // Locale.getDefault no siempre lo sigue (Android 12 o menos, vistas previas). Es
    // idempotente: solo cambia algo cuando el idioma cambia.
    val screenLocale = LocalConfiguration.current.locales[0]
    if (Locale.getDefault() != screenLocale) Locale.setDefault(screenLocale)

    val scheme = colorSchemeFor(colorTheme, darkTheme, LocalContext.current)
    val extra = when {
        colorTheme == ColorTheme.CLASSIC || (colorTheme == ColorTheme.DEVICE && !ColorTheme.deviceColorsAvailable) ->
            if (darkTheme) ClassicDarkExtra else ClassicLightExtra
        else -> derivedExtra(scheme, darkTheme)
    }
    CompositionLocalProvider(LocalAngelitoExtraColors provides extra) {
        MaterialTheme(
            colorScheme = scheme,
            typography = Typography,
            content = content
        )
    }
}
