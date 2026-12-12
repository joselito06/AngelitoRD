package com.jbncode.angelitord.ui.screens

import com.jbncode.angelitord.ui.components.formWidth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.jbncode.angelitord.R
import androidx.compose.ui.unit.dp
import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.EventLocation
import com.jbncode.angelitord.ui.components.AppTopBar
import com.jbncode.angelitord.ui.components.LocationDisplayCard
import com.jbncode.angelitord.ui.components.LocationPickerDialog
import com.jbncode.angelitord.viewmodel.GroupUiState
import com.jbncode.angelitord.viewmodel.GroupViewModel
import com.jbncode.angelitord.ui.components.GroupFormFields
import com.jbncode.angelitord.utils.currencyCode
import com.jbncode.angelitord.utils.zone
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditGroupScreen(
    group: AngelitoGroup,
    viewModel: GroupViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var groupName by remember { mutableStateOf(group.groupName) }
    var budget by remember { mutableStateOf(group.budget?.toInt()?.toString() ?: "") }
    // Grupos viejos sin moneda: RD$ [R-32]
    var currency by remember { mutableStateOf(group.currencyCode()) }
    var description by remember { mutableStateOf(group.description) }
    var eventDate by remember { mutableStateOf(group.eventDate) }
    var eventTime by remember { mutableStateOf(group.eventTime) }
    // Zona del evento [R-33]: la del grupo (los viejos, RD). Al cambiar la fecha pasa a la del
    // teléfono del admin, salvo que la haya elegido con "Cambiar".
    var timeZone by remember { mutableStateOf(group.zone().id) }
    var zoneChosen by remember { mutableStateOf(false) }

    // ✅ Estado para ubicación con OSM
    // Empieza con la del grupo: si empezaba vacía, guardar cualquier cambio la borraba
    var eventLocation by remember {
        mutableStateOf(
            group.locationLatitude?.let { latitude ->
                EventLocation(
                    address = group.locationAddress,
                    latitude = latitude,
                    longitude = group.locationLongitude ?: 0.0,
                    placeName = group.locationPlaceName,
                    placeId = group.locationName
                )
            }?.takeIf { it.latitude != 0.0 || it.longitude != 0.0 }
        )
    }
    var showLocationPicker by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState) {
        when (val state = uiState) {
            is GroupUiState.GroupUpdated -> {

                viewModel.resetState()
                onNavigateBack()
            }
            is GroupUiState.Error -> {
                snackbarHostState.showSnackbar(
                    message = state.message,
                    duration = SnackbarDuration.Long
                )
                viewModel.resetState()
            }
            else -> {}
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = stringResource(R.string.edit_title),
                onNavigationClick = onNavigateBack
            )

        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                // El teclado no tapa los campos [UI-02]
                .consumeWindowInsets(padding)
                .imePadding()
                .formWidth() // máximo 600 dp en tablet [R-03]
                .padding(16.dp)
                .verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.edit_heading),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .padding(bottom = 24.dp)
                    .semantics { heading() }
            )

            // Mismos campos que Crear grupo, estilo A [R-05, R-06]
            GroupFormFields(
                groupName = groupName,
                onGroupNameChange = { groupName = it },
                description = description,
                onDescriptionChange = { description = it },
                budget = budget,
                onBudgetChange = { budget = it },
                currency = currency,
                onCurrencyChange = { currency = it },
                eventDate = eventDate,
                onEventDateChange = {
                    eventDate = it
                    if (!zoneChosen && it != group.eventDate) timeZone = ZoneId.systemDefault().id
                },
                eventTime = eventTime,
                onEventTimeChange = { eventTime = it },
                timeZone = timeZone,
                onTimeZoneChange = {
                    timeZone = it
                    zoneChosen = true
                },
                enabled = uiState !is GroupUiState.Loading,
                modifier = Modifier.padding(bottom = 24.dp)
            )

            // ✅ UBICACIÓN CON OSM
            Column {
                Text(
                    text = stringResource(R.string.group_form_location),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { heading() }
                )

                Spacer(modifier = Modifier.height(8.dp))

                LocationDisplayCard(
                    location = eventLocation,
                    onEditClick = { showLocationPicker = true }
                )

                if (eventLocation != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = { /*eventLocation = null*/ }
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.group_form_remove_location))
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Botón guardar
            Button(
                onClick = {
                    viewModel.updateGroup(
                        groupId = group.groupId,
                        adminId = group.adminId,
                        groupName = groupName,
                        budget = budget.toDoubleOrNull(),
                        currency = currency,
                        timeZone = timeZone.takeIf { it != group.zone().id },
                        eventDate = eventDate,
                        eventTime = eventTime,
                        description = description,
                        locationName = eventLocation?.placeId ?: "",
                        locationLatitude = eventLocation?.latitude,
                        locationLongitude = eventLocation?.longitude,
                        locationAddress = eventLocation?.address ?: "",
                        locationPlaceName = eventLocation?.placeName ?: ""
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
                enabled = groupName.isNotBlank() && uiState !is GroupUiState.Loading
            ) {
                if (uiState is GroupUiState.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.edit_saving))
                } else {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.edit_save))
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Info card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.edit_info),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        // Elegir el lugar: MapLibre + OpenFreeMap (ElegirLugar) [R-20]
        if (showLocationPicker) {
            LocationPickerDialog(
                initialLocation = eventLocation,
                onDismiss = { showLocationPicker = false },
                onLocationSelected = { location ->
                    eventLocation = location
                    showLocationPicker = false
                }
            )
        }
    }
}