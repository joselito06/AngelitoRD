package com.jbncode.angelitord.ui.screens

import com.jbncode.angelitord.ui.components.formWidth

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.jbncode.angelitord.R
import androidx.compose.ui.unit.dp
import com.jbncode.angelitord.models.EventLocation
import com.jbncode.angelitord.ui.components.AppTopBar
import com.jbncode.angelitord.ui.components.LocationDisplayCard
import com.jbncode.angelitord.ui.components.LocationPickerDialog
import com.jbncode.angelitord.viewmodel.GroupUiState
import com.jbncode.angelitord.viewmodel.GroupViewModel
import com.google.firebase.auth.FirebaseAuth
import com.jbncode.angelitord.ui.components.GroupFormFields
import com.jbncode.angelitord.utils.RegionManager
import com.jbncode.angelitord.utils.defaultCurrencyFor
import java.time.ZoneId
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.saveable.rememberSaveable

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateGroupScreen(
    viewModel: GroupViewModel,
    onGroupCreated: (String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var groupName by remember { mutableStateOf("") }
    var budget by remember { mutableStateOf("") }
    // Moneda por defecto según el país elegido; el creador la puede cambiar [R-32]
    val context = LocalContext.current
    var currency by rememberSaveable { mutableStateOf(defaultCurrencyFor(RegionManager.current(context))) }
    var description by remember { mutableStateOf("") }
    var eventDate by remember { mutableStateOf<Long?>(null) }
    var eventTime by remember { mutableStateOf<Int?>(null) }
    // Zona del evento: la del teléfono del admin; se puede cambiar con "Cambiar" [R-33]
    var timeZone by rememberSaveable { mutableStateOf(ZoneId.systemDefault().id) }

    // ✅ Estado para ubicación con OSM
    var eventLocation by remember { mutableStateOf<EventLocation?>(null) }
    var showLocationPicker by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    val eventLocationFlow = viewModel.locationModel.collectAsState(initial = null)


    // Observar el estado y navegar cuando se cree el grupo
    LaunchedEffect(uiState) {
        when (val state = uiState) {
            is GroupUiState.GroupCreated -> {
                viewModel.resetState()
                onGroupCreated(state.groupId) // Navegar automáticamente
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
                title = stringResource(R.string.create_title),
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
            horizontalAlignment = Alignment.CenterHorizontally,
            //verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            // Campos estilo A, en el orden del diseño CrearGrupo [R-05, R-06]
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
                onEventDateChange = { eventDate = it },
                eventTime = eventTime,
                onEventTimeChange = { eventTime = it },
                timeZone = timeZone,
                onTimeZoneChange = { timeZone = it },
                enabled = uiState !is GroupUiState.Loading,
                modifier = Modifier.padding(bottom = 16.dp)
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

            // Botón crear
            Button(
                onClick = {
                    val currentUserId = FirebaseAuth.getInstance().currentUser?.uid
                    if (currentUserId != null && groupName.isNotBlank()) {
                        viewModel.createGroup(
                            groupName = groupName,
                            adminId = currentUserId,
                            budget = budget.toDoubleOrNull(),
                            currency = currency,
                            timeZone = timeZone,
                            eventDate = eventDate,
                            eventTime = eventTime,
                            description = description,
                            locationName = eventLocation?.placeId ?: "",
                            locationLatitude = eventLocation?.latitude,
                            locationLongitude = eventLocation?.longitude,
                            locationAddress = eventLocation?.address ?: "",
                            locationPlaceName = eventLocation?.placeName ?: ""
                        )
                    }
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
                    Text(stringResource(R.string.create_loading))
                } else {
                    Text(
                        text = stringResource(R.string.create_button),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = stringResource(R.string.create_info_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    Text(
                        text = stringResource(R.string.create_info_body),
                        style = MaterialTheme.typography.bodyMedium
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