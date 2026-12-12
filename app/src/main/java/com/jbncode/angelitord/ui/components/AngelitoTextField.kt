package com.jbncode.angelitord.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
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
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import com.jbncode.angelitord.utils.formatEventTime
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jbncode.angelitord.R
import com.jbncode.angelitord.utils.formatEventDate
import com.jbncode.angelitord.utils.DEFAULT_CURRENCY
import com.jbncode.angelitord.utils.currencySymbol

private val FieldShape = RoundedCornerShape(12.dp)

/**
 * Campo de texto de la app, estilo A del rediseño (`docs/diseno/html/Campos.dc.html`). [R-05]
 *
 * - Etiqueta arriba (12 sp, 500): `onSurfaceVariant`, `primary` con foco, `error` con error.
 * - Caja de 52 dp como mínimo (crece con letra grande y en texto largo), radio 12 dp; borde
 *   1 dp `outline`, 2 dp `primary` con foco y 2 dp `error` con error.
 * - Ícono al inicio, prefijo (RD$) y acción al final. Con [isPassword], mostrar/ocultar.
 * - Debajo, el error (con texto, no solo color) o la ayuda, y el contador si hay [maxLength].
 * - Con [onClick] el campo es de solo lectura y abre algo al tocarlo (fecha).
 *
 * Variantes listas: [AngelitoEmailField], [AngelitoPasswordField], [AngelitoBudgetField],
 * [AngelitoDateField] y [AngelitoLongTextField]. Las pantallas nunca usan `OutlinedTextField`.
 */
@Composable
fun AngelitoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    prefix: String? = null,
    placeholder: String? = null,
    supportingText: String? = null,
    errorText: String? = null,
    maxLength: Int? = null,
    isPassword: Boolean = false,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val isError = errorText != null
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    // Campo de solo lectura que abre algo (calendario) al soltar el dedo
    if (onClick != null) {
        LaunchedEffect(interaction, enabled) {
            interaction.interactions.collect {
                if (it is PressInteraction.Release && enabled) onClick()
            }
        }
    }

    val accent = when {
        isError -> colors.error
        focused && onClick == null -> colors.primary
        else -> null
    }
    val contentAlpha = if (enabled) 1f else 0.38f
    val labelColor = (accent ?: colors.onSurfaceVariant).copy(alpha = contentAlpha)
    val iconColor = (accent ?: colors.onSurfaceVariant).copy(alpha = contentAlpha)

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
            readOnly = onClick != null,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            textStyle = TextStyle(
                color = colors.onSurface.copy(alpha = contentAlpha),
                fontSize = 15.sp,
                lineHeight = 21.sp
            ),
            cursorBrush = SolidColor(accent ?: colors.primary),
            visualTransformation = when {
                isPassword && !passwordVisible -> PasswordVisualTransformation()
                else -> visualTransformation
            },
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            interactionSource = interaction,
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    if (errorText != null) error(errorText)
                    if (onClick != null) role = Role.Button
                },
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
                        verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(if (prefix != null) 8.dp else 10.dp),
                        modifier = Modifier.padding(
                            start = 14.dp,
                            end = if (isPassword || trailing != null) 4.dp else 14.dp
                        )
                    ) {
                        leadingIcon?.let {
                            Icon(
                                it,
                                contentDescription = null,
                                tint = iconColor,
                                modifier = Modifier
                                    .padding(vertical = if (singleLine) 0.dp else 15.dp)
                                    .size(20.dp)
                            )
                        }
                        prefix?.let {
                            Text(it, color = colors.onSurfaceVariant, fontSize = 15.sp)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 15.dp)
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
                        text = stringResource(R.string.field_counter, value.length, maxLength),
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

/** Correo: teclado de correo, sin espacios y con ícono de sobre. */
@Composable
fun AngelitoEmailField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.login_email),
    errorText: String? = null,
    enabled: Boolean = true,
    imeAction: ImeAction = ImeAction.Next,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) = AngelitoTextField(
    value = value,
    onValueChange = { onValueChange(it.trim()) },
    label = label,
    leadingIcon = Icons.Outlined.Email,
    errorText = errorText,
    enabled = enabled,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = imeAction),
    keyboardActions = keyboardActions,
    modifier = modifier
)

/** Contraseña: oculta, con el botón mostrar/ocultar. */
@Composable
fun AngelitoPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.common_password),
    supportingText: String? = null,
    errorText: String? = null,
    enabled: Boolean = true,
    imeAction: ImeAction = ImeAction.Done,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) = AngelitoTextField(
    value = value,
    onValueChange = onValueChange,
    label = label,
    leadingIcon = Icons.Outlined.Lock,
    isPassword = true,
    supportingText = supportingText,
    errorText = errorText,
    enabled = enabled,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction),
    keyboardActions = keyboardActions,
    modifier = modifier
)

/**
 * Presupuesto: prefijo con el símbolo de la moneda del grupo (RD$, US$, €…) [R-32], teclado
 * numérico, solo dígitos y separador de miles al mostrar ("1500" se ve "1,500"). [value]
 * guarda solo los dígitos.
 */
@Composable
fun AngelitoBudgetField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    currency: String = DEFAULT_CURRENCY,
    label: String = stringResource(R.string.group_form_budget),
    supportingText: String? = null,
    errorText: String? = null,
    enabled: Boolean = true,
    imeAction: ImeAction = ImeAction.Next,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) = AngelitoTextField(
    value = value,
    onValueChange = { onValueChange(it.filter(Char::isDigit).take(MAX_BUDGET_DIGITS)) },
    label = label,
    prefix = currencySymbol(currency),
    supportingText = supportingText,
    errorText = errorText,
    enabled = enabled,
    visualTransformation = ThousandsTransformation,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = imeAction),
    keyboardActions = keyboardActions,
    modifier = modifier
)

/** Hasta 9 dígitos (cientos de millones de pesos). */
private const val MAX_BUDGET_DIGITS = 9

/** Agrega comas cada tres dígitos solo al mostrar. */
internal object ThousandsTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val digits = text.text
        val formatted = digits.reversed().chunked(3).joinToString(",").reversed()
        val mapping = object : OffsetMapping {
            // Posición justo después del dígito número [offset]
            override fun originalToTransformed(offset: Int): Int {
                if (offset <= 0) return 0
                var seen = 0
                formatted.forEachIndexed { i, c ->
                    if (c != ',' && ++seen == offset) return i + 1
                }
                return formatted.length
            }

            override fun transformedToOriginal(offset: Int): Int =
                formatted.take(offset).count { it != ',' }
        }
        return TransformedText(AnnotatedString(formatted), mapping)
    }
}

/**
 * Fecha: muestra [dateMillis] con formatEventDate y abre el DatePicker de Material 3 al tocar.
 * [dateMillis] es la medianoche UTC del día elegido (como lo guarda la app).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AngelitoDateField(
    dateMillis: Long?,
    onDateChange: (Long?) -> Unit,
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.field_date),
    placeholder: String = stringResource(R.string.field_date_placeholder),
    supportingText: String? = null,
    errorText: String? = null,
    enabled: Boolean = true,
    timeZone: String? = null, // zona del evento: hasta cuándo se puede elegir hoy [R-33]
) {
    var showPicker by rememberSaveable { mutableStateOf(false) }

    AngelitoTextField(
        value = dateMillis?.let { formatEventDate(it) }.orEmpty(),
        onValueChange = {},
        label = label,
        placeholder = placeholder,
        leadingIcon = Icons.Outlined.CalendarMonth,
        supportingText = supportingText,
        errorText = errorText,
        enabled = enabled,
        onClick = { showPicker = true },
        modifier = modifier
    )

    if (showPicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = dateMillis,
            selectableDates = EventDates(timeZone) // solo de hoy en adelante [G-03, R-33]
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    onDateChange(state.selectedDateMillis)
                    showPicker = false
                }) { Text(stringResource(R.string.common_accept)) }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        ) {
            DatePicker(state = state)
        }
    }
}

/**
 * Hora: muestra [minutes] ("7:00 p. m.") y abre el reloj de Material 3 al tocar. Con
 * [minutes] null queda vacía; el botón "Quitar" del reloj la borra. [G-03]
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AngelitoTimeField(
    minutes: Int?,
    onTimeChange: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.field_time),
    enabled: Boolean = true,
) {
    var showPicker by rememberSaveable { mutableStateOf(false) }

    AngelitoTextField(
        value = minutes?.let { formatEventTime(it) }.orEmpty(),
        onValueChange = {},
        label = label,
        placeholder = stringResource(R.string.field_time_placeholder),
        leadingIcon = Icons.Outlined.Schedule,
        enabled = enabled,
        onClick = { showPicker = true },
        modifier = modifier
    )

    if (showPicker) {
        val state = rememberTimePickerState(
            initialHour = (minutes ?: (19 * 60)) / 60,
            initialMinute = (minutes ?: 0) % 60,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showPicker = false },
            title = { Text(label) },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    onTimeChange(state.hour * 60 + state.minute)
                    showPicker = false
                }) { Text(stringResource(R.string.common_accept)) }
            },
            dismissButton = {
                Row {
                    if (minutes != null) {
                        TextButton(onClick = {
                            onTimeChange(null)
                            showPicker = false
                        }) { Text(stringResource(R.string.field_time_clear)) }
                    }
                    TextButton(onClick = { showPicker = false }) { Text(stringResource(R.string.common_cancel)) }
                }
            }
        )
    }
}

/** Texto largo (descripción, lista de deseos): varias líneas y contador. */
@Composable
fun AngelitoLongTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    supportingText: String? = null,
    maxLength: Int? = null,
    minLines: Int = 3,
    enabled: Boolean = true,
) = AngelitoTextField(
    value = value,
    onValueChange = onValueChange,
    label = label,
    placeholder = placeholder,
    supportingText = supportingText,
    maxLength = maxLength,
    enabled = enabled,
    singleLine = false,
    minLines = minLines,
    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
    modifier = modifier
)
