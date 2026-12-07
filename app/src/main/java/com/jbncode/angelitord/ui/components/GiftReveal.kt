package com.jbncode.angelitord.ui.components

import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.jbncode.angelitord.R
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * true si el teléfono pide no animar: "Quitar animaciones" en Accesibilidad (o la escala
 * de animaciones en 0 en Opciones de desarrollador), o TalkBack encendido, para que el
 * nombre se lea de inmediato. Compose no lo respeta solo. [A-04, UI-08]
 */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        val animatorScale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        val talkBack = context.getSystemService(AccessibilityManager::class.java)
            ?.isTouchExplorationEnabled == true
        animatorScale == 0f || talkBack
    }
}

private const val REVEAL_DURATION_MS = 2200

/**
 * Caja de regalo que se sacude, se abre y deja ver [content]. [A-04]
 *
 * Solo se anima si [animate] (la primera vez que abre su angelito en este sorteo) y el
 * teléfono no pide reducir animaciones; si no, muestra [content] directo. Tocar salta
 * la animación.
 */
@Composable
fun GiftReveal(
    animate: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val play = animate && !rememberReduceMotion()
    val progress = remember { Animatable(if (play) 0f else 1f) }
    LaunchedEffect(play) {
        if (play) progress.animateTo(1f, tween(REVEAL_DURATION_MS, easing = LinearEasing))
    }
    val p = progress.value
    val scope = rememberCoroutineScope()
    val skipLabel = stringResource(R.string.assignment_skip_animation)

    Box(
        modifier = modifier.then(
            if (p < 1f) Modifier.clickable(onClickLabel = skipLabel) {
                scope.launch { progress.snapTo(1f) }
            } else Modifier
        ),
        contentAlignment = Alignment.Center
    ) {
        // El nombre aparece al final, creciendo un poco. Ocupa su lugar desde el inicio
        // para que el diálogo no cambie de tamaño.
        val shown = ((p - 0.6f) / 0.4f).coerceIn(0f, 1f)
        val eased = FastOutSlowInEasing.transform(shown)
        Box(
            Modifier.graphicsLayer {
                alpha = eased
                scaleX = 0.7f + 0.3f * eased
                scaleY = 0.7f + 0.3f * eased
            }
        ) { content() }

        if (p < 1f) GiftBox(progress = p, modifier = Modifier.matchParentSize())
    }
}

@androidx.compose.ui.tooling.preview.Preview(widthDp = 640, heightDp = 180)
@Composable
private fun GiftBoxFramesPreview() {
    com.jbncode.angelitord.ui.theme.AngelitoRDTheme(darkTheme = false) {
        androidx.compose.material3.Surface {
            androidx.compose.foundation.layout.Row {
                listOf(0f, 0.15f, 0.5f, 0.7f).forEach { p ->
                    Box(androidx.compose.ui.Modifier.size(160.dp)) {
                        GiftBox(progress = p, modifier = Modifier.matchParentSize())
                    }
                }
            }
        }
    }
}

/** La caja: se sacude (0–0.35), la tapa sale volando (0.35–0.65) y todo se desvanece. */
@Composable
private fun GiftBox(progress: Float, modifier: Modifier) {
    val box = MaterialTheme.colorScheme.primary
    val lid = MaterialTheme.colorScheme.primaryContainer
    val ribbon = MaterialTheme.colorScheme.tertiary
    val sparkle = MaterialTheme.colorScheme.secondary

    Canvas(modifier = modifier) {
        val s = min(size.width, size.height) * 0.8f
        val left = (size.width - s) / 2
        val top = (size.height - s) / 2
        val corner = CornerRadius(s * 0.04f)

        val shakePhase = (progress / 0.35f).coerceIn(0f, 1f)
        val shake = if (progress < 0.35f) sin(shakePhase * 6 * PI).toFloat() * 6f * (1 - shakePhase) else 0f
        val lift = FastOutSlowInEasing.transform(((progress - 0.35f) / 0.3f).coerceIn(0f, 1f))
        val boxAlpha = 1f - ((progress - 0.55f) / 0.25f).coerceIn(0f, 1f)

        rotate(degrees = shake, pivot = Offset(left + s / 2, top + s * 0.9f)) {
            // Caja y cinta
            drawRoundRect(box, Offset(left + s * 0.22f, top + s * 0.48f), Size(s * 0.56f, s * 0.40f), corner, alpha = boxAlpha)
            drawRect(ribbon, Offset(left + s * 0.45f, top + s * 0.48f), Size(s * 0.10f, s * 0.40f), alpha = boxAlpha)

            // Tapa con el lazo: sube, gira y se desvanece
            translate(top = -lift * s * 0.55f) {
                rotate(degrees = -30f * lift, pivot = Offset(left + s / 2, top + s * 0.43f)) {
                    val lidAlpha = (1f - lift) * boxAlpha
                    drawRoundRect(lid, Offset(left + s * 0.17f, top + s * 0.36f), Size(s * 0.66f, s * 0.14f), corner, alpha = lidAlpha)
                    drawRect(ribbon, Offset(left + s * 0.45f, top + s * 0.36f), Size(s * 0.10f, s * 0.14f), alpha = lidAlpha)
                    drawOval(ribbon, Offset(left + s * 0.29f, top + s * 0.22f), Size(s * 0.20f, s * 0.14f), alpha = lidAlpha)
                    drawOval(ribbon, Offset(left + s * 0.51f, top + s * 0.22f), Size(s * 0.20f, s * 0.14f), alpha = lidAlpha)
                    drawCircle(ribbon, s * 0.06f, Offset(left + s * 0.50f, top + s * 0.31f), alpha = lidAlpha)
                }
            }
        }

        // Destellos que salen de la caja al abrirse
        if (lift > 0f) {
            val center = Offset(left + s / 2, top + s * 0.45f)
            val sparkleAlpha = (1f - ((progress - 0.75f) / 0.25f).coerceIn(0f, 1f)) * lift
            repeat(8) { i ->
                val angle = (i / 8f) * 2 * PI - PI / 2
                val distance = s * (0.1f + 0.4f * lift)
                drawCircle(
                    color = if (i % 2 == 0) sparkle else ribbon,
                    radius = s * 0.025f,
                    center = Offset(
                        center.x + cos(angle).toFloat() * distance,
                        center.y + sin(angle).toFloat() * distance
                    ),
                    alpha = sparkleAlpha
                )
            }
        }
    }
}
