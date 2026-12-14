package com.jbncode.angelitord.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jbncode.angelitord.R
import com.jbncode.angelitord.utils.GroupStep
import com.jbncode.angelitord.ui.theme.cardBorder
import com.jbncode.angelitord.ui.theme.divider
import com.jbncode.angelitord.ui.theme.primaryContainerAccent

/** Ancho máximo de formularios y textos en tablet o plegable: 600 dp, centrado. [R-03] */
const val FORM_MAX_WIDTH_DP = 600

/** Ocupa todo el ancho en teléfono; en pantalla ancha, máximo 600 dp y centrado. [R-03] */
fun Modifier.formWidth(): Modifier = this
    .fillMaxWidth()
    .wrapContentWidth(Alignment.CenterHorizontally)
    .widthIn(max = FORM_MAX_WIDTH_DP.dp)

private val CardShape = RoundedCornerShape(16.dp)
private val HighlightShape = RoundedCornerShape(20.dp)

/**
 * Tarjeta tonal [R-13]: fondo `surfaceContainerLow`, borde de 1 dp `cardBorder`, radio 16 dp
 * y sin sombra (las sombras casi no se ven en modo oscuro). Con [onClick], toda la tarjeta
 * se puede tocar.
 */
@Composable
fun AngelitoCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    // Avisos de la app usan tertiaryContainer [R-43]
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(containerColor)
            .border(1.dp, MaterialTheme.colorScheme.cardBorder, CardShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding),
        verticalArrangement = verticalArrangement,
        content = content
    )
}

/** Acción de la tarjeta "Siguiente paso". */
data class NextStepAction(
    val text: String,
    val onClick: () -> Unit,
    val icon: ImageVector? = null,
    val enabled: Boolean = true,
)

/** Color de la tarjeta resaltada: rojo (lo normal) o verde (solo para el admin el día del evento). */
enum class NextStepTone { Primary, Secondary }

/**
 * La única tarjeta resaltada del detalle [R-17, R-18]: "SIGUIENTE PASO", título, texto,
 * botón principal de 52 dp y, si hay, una acción secundaria (botón de texto de 44 dp o con
 * contorno). [extra] va entre el texto y los botones (barra de progreso, código...).
 * Medidas de `docs/diseno/html/Grupo.dc.html`.
 */
@Composable
fun NextStepCard(
    title: String,
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.next_step_label),
    body: String? = null,
    primary: NextStepAction? = null,
    secondary: NextStepAction? = null,
    secondaryOutlined: Boolean = false,
    tone: NextStepTone = NextStepTone.Primary,
    primaryWrapper: @Composable (content: @Composable () -> Unit) -> Unit = { it() },
    extra: @Composable ColumnScope.() -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    val container = if (tone == NextStepTone.Primary) colors.primaryContainer else colors.secondaryContainer
    val onContainer = if (tone == NextStepTone.Primary) colors.onPrimaryContainer else colors.onSecondaryContainer
    val accent = if (tone == NextStepTone.Primary) colors.primaryContainerAccent else colors.secondary
    val buttonColor = if (tone == NextStepTone.Primary) colors.primary else colors.secondary
    val onButton = if (tone == NextStepTone.Primary) colors.onPrimary else colors.onSecondary
    val bottomPadding = if (secondary != null && !secondaryOutlined) 12.dp else 16.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(HighlightShape)
            .background(container)
            .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            color = accent
        )
        Text(
            text = title,
            fontSize = 20.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.Medium,
            color = onContainer,
            modifier = Modifier.semantics { heading() }
        )
        body?.let {
            Text(text = it, fontSize = 14.sp, lineHeight = 20.sp, color = onContainer)
        }
        extra()
        primary?.let { action ->
            primaryWrapper {
                Button(
                    onClick = action.onClick,
                    enabled = action.enabled,
                    colors = ButtonDefaults.buttonColors(containerColor = buttonColor, contentColor = onButton),
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                ) {
                    action.icon?.let {
                        Icon(it, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(action.text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        secondary?.let { action ->
            if (secondaryOutlined) {
                OutlinedButton(
                    onClick = action.onClick,
                    enabled = action.enabled,
                    border = BorderStroke(1.dp, accent),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                ) {
                    Text(action.text, fontSize = 14.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
                }
            } else {
                TextButton(
                    onClick = action.onClick,
                    enabled = action.enabled,
                    colors = ButtonDefaults.textButtonColors(contentColor = accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                ) {
                    Text(action.text, fontSize = 14.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

private val stepLabels = listOf(
    GroupStep.CREATE to R.string.steps_create,
    GroupStep.INVITE to R.string.steps_invite,
    GroupStep.DRAW to R.string.steps_draw,
    GroupStep.EXCHANGE to R.string.steps_exchange
)

/**
 * Crear → Invitar → Sortear → Intercambio, debajo de la barra superior. Círculos de 28 dp:
 * hecho = `secondary` con ✓; actual = `primary` con halo `primaryContainer` y etiqueta en
 * negrita; pendiente = contorno `outline`. TalkBack lo lee de una vez: "Paso 3 de 4: Sortear".
 *
 * @param current null = terminó (los cuatro hechos).
 */
@Composable
fun GroupStepper(current: GroupStep?, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val currentIndex = current?.ordinal ?: stepLabels.size
    val description = if (current == null) stringResource(R.string.steps_all_done)
    else stringResource(
        R.string.steps_description,
        currentIndex + 1,
        stepLabels.size,
        stringResource(stepLabels[currentIndex].second)
    )
    // El número no crece con la letra del teléfono para caber en el círculo [UI-08]
    val numberSize = with(LocalDensity.current) { 13.dp.toSp() }
    // Las etiquetas tampoco crecen: con letra al 130 % "Intercambio" no cabía en 360 dp.
    // TalkBack lee la descripción completa ("Paso 3 de 4: Sortear") [R-02, UI-08]
    val labelSize = with(LocalDensity.current) { 12.dp.toSp() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp)
            .clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        stepLabels.forEachIndexed { index, (_, label) ->
            val isDone = index < currentIndex
            val isCurrent = index == currentIndex
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val halo = colors.primaryContainer
                val circle = Modifier
                    .size(28.dp)
                    .then(
                        if (isCurrent) Modifier.drawBehind {
                            drawCircle(halo, radius = size.minDimension / 2 + 4.dp.toPx())
                        } else Modifier
                    )
                    .clip(CircleShape)
                when {
                    isDone -> Box(circle.background(colors.secondary), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Check, null, tint = colors.onSecondary, modifier = Modifier.size(16.dp))
                    }
                    isCurrent -> Box(circle.background(colors.primary), contentAlignment = Alignment.Center) {
                        Text("${index + 1}", color = colors.onPrimary, fontSize = numberSize, fontWeight = FontWeight.Medium)
                    }
                    else -> Box(circle.border(1.5.dp, colors.outline, CircleShape), contentAlignment = Alignment.Center) {
                        Text("${index + 1}", color = colors.onSurfaceVariant, fontSize = numberSize)
                    }
                }
                Text(
                    text = stringResource(label),
                    fontSize = labelSize,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                    color = if (isCurrent) colors.primary else colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Encabezado de sección dentro de una tarjeta [R-14]: 48 dp, título 15 sp/500 a la izquierda
 * y, a la derecha, un conteo o una acción.
 */
@Composable
fun CardSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(start = 16.dp, end = if (trailing != null) 8.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() }
        )
        trailing?.invoke(this)
    }
}

/** Conteo secundario del encabezado ("Solicitudes: 0"): 13 sp, `onSurfaceVariant`. */
@Composable
fun HeaderCount(text: String) {
    Text(
        text = text,
        fontSize = 13.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(end = 8.dp)
    )
}

/**
 * Separador de lista [R-14]: 1 dp `divider`, empieza en [start] (debajo del texto, no del
 * avatar) y termina a 16 dp del borde.
 */
@Composable
fun ListDivider(start: androidx.compose.ui.unit.Dp = 64.dp) {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.divider,
        modifier = Modifier.padding(start = start, end = 16.dp)
    )
}

/** Chip pequeño ("Admin", "Bloqueado"): 12 sp/500, radio 8. */
@Composable
fun SmallChip(text: String, container: Color, content: Color, modifier: Modifier = Modifier) {
    Text(
        text = text,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = content,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(container)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}
