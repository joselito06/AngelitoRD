package com.jbncode.angelitord.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.utils.avatarColorIndex
import com.jbncode.angelitord.utils.initialsOf

/**
 * Colores de los avatares [C-13, UI-04]. Todos con contraste >= 4.5:1 con las iniciales
 * en blanco (entre 5.6:1 y 10.4:1), en tema claro y oscuro.
 */
private val AvatarPalette = listOf(
    Color(0xFFA8102A), // rojo de marca   7.57
    Color(0xFF1B6B3A), // verde de marca  6.54
    Color(0xFF7A5900), // dorado de marca 6.45
    Color(0xFF1565C0), // azul            5.75
    Color(0xFF6A1B9A), // morado          9.39
    Color(0xFF00695C), // verde azulado   6.61
    Color(0xFFAD1457), // rosa            6.97
    Color(0xFF5D4037), // marrón          9.32
    Color(0xFF455A64), // gris azulado    7.24
    Color(0xFFBF360C)  // naranja         5.60
)

/** Usuario eliminado o sin nombre: gris neutro (4.61:1). */
private val DeletedAvatarColor = Color(0xFF757575)

fun avatarColorFor(uid: String, name: String): Color =
    if (name.isBlank()) DeletedAvatarColor else AvatarPalette[avatarColorIndex(uid, AvatarPalette.size)]

/**
 * Círculo con las iniciales y un color fijo por usuario (sale del uid, no se guarda nada).
 *
 * Es decorativo: TalkBack no lo lee, porque el nombre siempre va al lado. Por lo mismo
 * las iniciales no crecen con el tamaño de letra del teléfono (no cabrían en el círculo);
 * el nombre de al lado sí crece. [UI-08]
 *
 * @param name "" = usuario eliminado [C-07]: muestra "?" en gris.
 */
@Composable
fun UserAvatar(
    name: String,
    uid: String,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp
) {
    val fontSize = with(LocalDensity.current) { (size * 0.4f).toSp() }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(avatarColorFor(uid, name))
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initialsOf(name),
            color = Color.White,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

/**
 * Avatares de los primeros miembros, encimados, para la tarjeta del grupo. [UI-04, UI-05]
 * Usa memberNames del grupo que ya se escucha: 0 lecturas [P-01].
 */
@Composable
fun MemberAvatarStack(
    group: AngelitoGroup,
    modifier: Modifier = Modifier,
    max: Int = 4,
    size: Dp = 28.dp
) {
    val ringColor = MaterialTheme.colorScheme.surface
    Row(
        modifier = modifier.clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(-(size / 3))
    ) {
        group.members.take(max).forEach { uid ->
            UserAvatar(
                name = group.memberNames[uid].orEmpty(),
                uid = uid,
                size = size,
                // Borde del color del fondo para que se distingan al encimarse
                modifier = Modifier.border(2.dp, ringColor, CircleShape)
            )
        }
    }
}
