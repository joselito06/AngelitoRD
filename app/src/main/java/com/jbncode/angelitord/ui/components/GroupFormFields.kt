package com.jbncode.angelitord.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.jbncode.angelitord.utils.currencySymbol
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.jbncode.angelitord.R
import com.jbncode.angelitord.utils.MAX_GROUP_NAME
import com.jbncode.angelitord.utils.hasEventPassed

/**
 * Campos de Crear y Editar grupo, en el orden del diseño `CrearGrupo`: nombre (con contador),
 * descripción, presupuesto + fecha lado a lado, y moneda + hora. [R-05, R-06]
 * La moneda viene del país elegido al crear y se puede cambiar aquí. [R-32]
 */
@Composable
fun GroupFormFields(
    groupName: String,
    onGroupNameChange: (String) -> Unit,
    description: String,
    onDescriptionChange: (String) -> Unit,
    budget: String,
    onBudgetChange: (String) -> Unit,
    currency: String,
    onCurrencyChange: (String) -> Unit,
    eventDate: Long?,
    onEventDateChange: (Long?) -> Unit,
    eventTime: Int?,
    onEventTimeChange: (Int?) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    var showCurrencies by remember { mutableStateOf(false) }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        AngelitoTextField(
            value = groupName,
            onValueChange = onGroupNameChange,
            label = stringResource(R.string.group_form_name),
            placeholder = stringResource(R.string.group_form_name_placeholder),
            maxLength = MAX_GROUP_NAME,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next
            ),
            modifier = Modifier.fillMaxWidth()
        )

        AngelitoLongTextField(
            value = description,
            onValueChange = onDescriptionChange,
            label = stringResource(R.string.group_form_description),
            placeholder = stringResource(R.string.group_form_description_placeholder),
            minLines = 2,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AngelitoBudgetField(
                value = budget,
                onValueChange = onBudgetChange,
                currency = currency,
                enabled = enabled,
                modifier = Modifier.weight(1f)
            )
            AngelitoDateField(
                dateMillis = eventDate,
                onDateChange = onEventDateChange,
                label = stringResource(R.string.group_form_date),
                // Al editar un grupo viejo la fecha puede haber pasado [G-03]
                errorText = if (hasEventPassed(eventDate)) stringResource(R.string.field_date_past) else null,
                enabled = enabled,
                modifier = Modifier.weight(1f)
            )
        }

        // Moneda del grupo (todos los miembros la ven igual) y hora del intercambio, opcional:
        // se ve en el detalle como "Mié 24 dic · 7:00 p. m."
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AngelitoTextField(
                value = currency,
                onValueChange = {},
                label = stringResource(R.string.region_currency),
                prefix = currencySymbol(currency),
                trailing = {
                    Icon(
                        Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 10.dp)
                    )
                },
                enabled = enabled,
                onClick = { showCurrencies = true },
                modifier = Modifier.weight(1f)
            )
            AngelitoTimeField(
                minutes = eventTime,
                onTimeChange = onEventTimeChange,
                enabled = enabled,
                modifier = Modifier.weight(1f)
            )
        }
    }

    if (showCurrencies) {
        CurrencyPickerSheet(
            selected = currency,
            onSelect = {
                onCurrencyChange(it)
                showCurrencies = false
            },
            onDismiss = { showCurrencies = false }
        )
    }
}
