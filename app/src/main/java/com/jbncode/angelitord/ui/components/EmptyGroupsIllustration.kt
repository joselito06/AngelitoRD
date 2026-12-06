package com.jbncode.angelitord.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Surface
import com.jbncode.angelitord.ui.theme.AngelitoRDTheme
import androidx.compose.ui.unit.dp

/**
 * Regalo con lazo y destellos para la pantalla sin grupos. [UI-06]
 * Dibujado con los colores del tema (rojo, dorado y verde de marca [UI-01]): se adapta
 * solo al tema claro y oscuro y no agrega imágenes al APK. Es decorativo: TalkBack no lo lee.
 */
@Composable
fun EmptyGroupsIllustration(modifier: Modifier = Modifier, size: Dp = 160.dp) {
    val box = MaterialTheme.colorScheme.primary
    val lid = MaterialTheme.colorScheme.primaryContainer
    val ribbon = MaterialTheme.colorScheme.tertiary
    val sparkle = MaterialTheme.colorScheme.secondary

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val corner = CornerRadius(w * 0.04f)

        // Caja
        drawRoundRect(
            color = box,
            topLeft = Offset(w * 0.22f, h * 0.48f),
            size = Size(w * 0.56f, h * 0.40f),
            cornerRadius = corner
        )
        // Tapa
        drawRoundRect(
            color = lid,
            topLeft = Offset(w * 0.17f, h * 0.36f),
            size = Size(w * 0.66f, h * 0.14f),
            cornerRadius = corner
        )
        // Cinta vertical
        drawRect(
            color = ribbon,
            topLeft = Offset(w * 0.45f, h * 0.36f),
            size = Size(w * 0.10f, h * 0.52f)
        )
        // Lazo: dos lazadas y el nudo
        drawOval(color = ribbon, topLeft = Offset(w * 0.29f, h * 0.22f), size = Size(w * 0.20f, h * 0.14f))
        drawOval(color = ribbon, topLeft = Offset(w * 0.51f, h * 0.22f), size = Size(w * 0.20f, h * 0.14f))
        drawCircle(color = ribbon, radius = w * 0.06f, center = Offset(w * 0.50f, h * 0.31f))

        // Destellos
        drawSparkle(sparkle, Offset(w * 0.12f, h * 0.20f), w * 0.06f)
        drawSparkle(sparkle, Offset(w * 0.88f, h * 0.30f), w * 0.045f)
        drawSparkle(ribbon, Offset(w * 0.84f, h * 0.10f), w * 0.035f)
    }
}

@Preview(name = "Ilustración claro y oscuro")
@Composable
private fun EmptyGroupsIllustrationPreview() {
    Row {
        AngelitoRDTheme(darkTheme = false) { Surface { EmptyGroupsIllustration() } }
        AngelitoRDTheme(darkTheme = true) { Surface { EmptyGroupsIllustration() } }
    }
}

/** Estrella de cuatro puntas. */
private fun DrawScope.drawSparkle(color: androidx.compose.ui.graphics.Color, center: Offset, radius: Float) {
    val inner = radius * 0.3f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path, color)
}
