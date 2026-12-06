package com.jbncode.angelitord.ui.screens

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
import com.jbncode.angelitord.ui.components.OSMLocationPickerDialog
import com.jbncode.angelitord.viewmodel.GroupUiState
import com.jbncode.angelitord.viewmodel.GroupViewModel
import com.jbncode.angelitord.ui.components.EventDates
import com.jbncode.angelitord.utils.MAX_GROUP_NAME
import com.jbncode.angelitord.utils.formatEventDate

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
    var description by remember { mutableStateOf(group.description) }
    var eventDate by remember { mutableStateOf(group.eventDate) }
    var showDatePicker by remember { mutableStateOf(false) }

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
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = eventDate,
        selectableDates = EventDates
    )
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

            // Nombre del grupo
            OutlinedTextField(
                value = groupName,
                onValueChange = { groupName = it.take(MAX_GROUP_NAME) },
                label = { Text(stringResource(R.string.group_form_name)) },
                leadingIcon = {
                    Icon(Icons.Default.Group, contentDescription = null)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                singleLine = true,
                enabled = uiState !is GroupUiState.Loading
            )

            // Presupuesto
            OutlinedTextField(
                value = budget,
                onValueChange = { budget = it.filter { char -> char.isDigit() } },
                label = { Text(stringResource(R.string.group_form_budget)) },
                placeholder = { Text(stringResource(R.string.group_form_budget_placeholder)) },
                prefix = { Text(stringResource(R.string.group_form_currency_prefix)) },
                leadingIcon = {
                    Icon(Icons.Default.AttachMoney, contentDescription = null)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                singleLine = true,
                enabled = uiState !is GroupUiState.Loading
            )

            // Fecha del evento
            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                enabled = uiState !is GroupUiState.Loading
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarToday,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Text(
                    text = eventDate?.let { formatEventDate(it) }
                        ?: stringResource(R.string.group_form_pick_date)
                )
            }

            /*// Lugar del evento
            OutlinedTextField(
                value = locationName,
                onValueChange = { locationName = it },
                label = { Text("Lugar del Evento (Opcional)") },
                placeholder = { Text("Ej: Casa de Juan, Plaza Central") },
                leadingIcon = {
                    Icon(Icons.Default.Place, contentDescription = null)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                singleLine = true,
                enabled = uiState !is GroupUiState.Loading
            )*/

            // Descripción
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(stringResource(R.string.group_form_description)) },
                placeholder = { Text(stringResource(R.string.group_form_description_placeholder_edit)) },
                leadingIcon = {
                    Icon(Icons.Default.Description, contentDescription = null)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp) // crece con letra grande [UI-08]
                    .padding(bottom = 24.dp),
                maxLines = 4,
                enabled = uiState !is GroupUiState.Loading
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
                        eventDate = eventDate,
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

        Spacer(modifier = Modifier.height(16.dp))

        // Date Picker Dialog
        if (showDatePicker) {
            DatePickerDialog(
                onDismissRequest = { showDatePicker = false },
                confirmButton = {
                    TextButton(
                        onClick = {
                            eventDate = datePickerState.selectedDateMillis
                            showDatePicker = false
                        }
                    ) {
                        Text(stringResource(R.string.common_accept))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDatePicker = false }) {
                        Text(stringResource(R.string.common_cancel))
                    }
                }
            ) {
                DatePicker(
                    state = datePickerState,
                    title = {
                        Text(
                            text = stringResource(R.string.group_form_pick_date),
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                )
            }
        }

        // ✅ Diálogo de ubicación con OSM
        if (showLocationPicker) {
            OSMLocationPickerDialog(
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