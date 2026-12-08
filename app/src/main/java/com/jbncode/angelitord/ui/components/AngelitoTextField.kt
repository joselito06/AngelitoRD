package com.jbncode.angelitord.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jbncode.angelitord.R

private val FieldShape = RoundedCornerShape(12.dp)

/**
 * Campo de texto de la app, estilo A del rediseño (`docs/diseno/html/Campos.dc.html`). [R-05]
 *
 * - Etiqueta arriba (12 sp, 500): `onSurfaceVariant`, `primary` con foco, `error` con error.
 * - Caja de 52 dp como mínimo (crece con letra grande), radio 12 dp; borde 1 dp `outline`,
 *   2 dp `primary` con foco y 2 dp `error` con error.
 * - Ícono al inicio y acción al final. Con [isPassword] la acción es mostrar/ocultar.
 * - Debajo, el texto de error (si hay) o de ayuda, y el contador si hay [maxLength].
 *
 * Las pantallas usan este campo, nunca `OutlinedTextField` directo.
 */
@Composable
fun AngelitoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    placeholder: String? = null,
    supportingText: String? = null,
    errorText: String? = null,
    maxLength: Int? = null,
    isPassword: Boolean = false,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val isError = errorText != null
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    val accent = when {
        isError -> colors.error
        focused -> colors.primary
        else -> null
    }
    val labelColor = accent ?: colors.onSurfaceVariant
    val iconColor = accent ?: colors.onSurfaceVariant

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            color = labelColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(start = 4.dp)
        )

        BasicTextField(
            value = value,
            onValueChange = { new ->
                onValueChange(if (maxLength != null) new.take(maxLength) else new)
            },
            enabled = enabled,
            singleLine = singleLine,
            textStyle = TextStyle(color = colors.onSurface, fontSize = 15.sp),
            cursorBrush = SolidColor(accent ?: colors.primary),
            visualTransformation = if (isPassword && !passwordVisible) {
                PasswordVisualTransformation()
            } else {
                VisualTransformation.None
            },
            keyboardOptions = if (isPassword && keyboardOptions.keyboardType == KeyboardType.Unspecified) {
                keyboardOptions.copy(keyboardType = KeyboardType.Password)
            } else {
                keyboardOptions
            },
            keyboardActions = keyboardActions,
            interactionSource = interaction,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { if (errorText != null) error(errorText) },
            decorationBox = { innerField ->
                Surface(
                    shape = FieldShape,
                    color = colors.surfaceContainerLowest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .border(
                            width = if (accent != null) 2.dp else 1.dp,
                            color = accent ?: colors.outline,
                            shape = FieldShape
                        )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(
                            start = 14.dp,
                            end = if (isPassword || trailing != null) 4.dp else 14.dp
                        )
                    ) {
                        leadingIcon?.let {
                            Icon(it, contentDescription = null, tint = iconColor, modifier = Modifier.size(20.dp))
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 14.dp)
                        ) {
                            if (value.isEmpty() && placeholder != null) {
                                Text(placeholder, color = colors.onSurfaceVariant, fontSize = 15.sp)
                            }
                            innerField()
                        }
                        when {
                            isPassword -> IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = stringResource(
                                        if (passwordVisible) R.string.common_password_hide else R.string.common_password_show
                                    ),
                                    tint = colors.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            trailing != null -> trailing()
                        }
                    }
                }
            }
        )

        val bottomText = errorText ?: supportingText
        if (bottomText != null || maxLength != null) {
            Row(modifier = Modifier.padding(horizontal = 4.dp)) {
                Text(
                    text = bottomText.orEmpty(),
                    color = if (isError) colors.error else colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f)
                )
                if (maxLength != null) {
                    Text(
                        text = "${value.length}/$maxLength",
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
