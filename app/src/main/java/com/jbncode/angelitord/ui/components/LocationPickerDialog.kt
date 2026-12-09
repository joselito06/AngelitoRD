package com.jbncode.angelitord.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.location.LocationServices
import com.jbncode.angelitord.R
import com.jbncode.angelitord.models.EventLocation
import com.jbncode.angelitord.ui.theme.cardBorder
import com.jbncode.angelitord.utils.MapStyle
import com.jbncode.angelitord.utils.PlaceResult
import com.jbncode.angelitord.utils.PlaceSearch
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

/** Santo Domingo, cuando el grupo todavía no tiene lugar. */
private val DEFAULT_CENTER = LatLng(18.4861, -69.9312)

/** Dos puntos a menos de ~20 m se consideran el mismo (para no pisar la dirección buscada). */
private const val SAME_POINT = 0.0002

/**
 * Elegir el lugar del evento (diseño `ElegirLugar`) [R-20, R-24, R-25]: mapa de MapLibre +
 * OpenFreeMap a pantalla completa con el pin fijo en el centro (se mueve el mapa, no el pin),
 * búsqueda arriba (solo al tocar Buscar), botón de mi ubicación, crédito visible y el panel de
 * abajo con el nombre del lugar, la dirección del punto y "Usar este lugar".
 */
@Composable
fun LocationPickerDialog(
    initialLocation: EventLocation? = null,
    onDismiss: () -> Unit,
    onLocationSelected: (EventLocation) -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current

    val hasInitial = initialLocation != null &&
        (initialLocation.latitude != 0.0 || initialLocation.longitude != 0.0)
    val start = if (hasInitial) LatLng(initialLocation.latitude, initialLocation.longitude) else DEFAULT_CENTER

    var center by remember { mutableStateOf(start) }
    var query by remember { mutableStateOf(initialLocation?.address.orEmpty()) }
    var placeName by remember { mutableStateOf(initialLocation?.placeName.orEmpty()) }
    var address by remember { mutableStateOf(initialLocation?.address.orEmpty()) }
    // Punto cuya dirección ya se conoce (el inicial o un resultado de búsqueda): no se recalcula
    var knownAddressAt by remember { mutableStateOf<LatLng?>(if (hasInitial && address.isNotBlank()) start else null) }
    var results by remember { mutableStateOf<List<PlaceResult>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var panelHeightPx by remember { mutableIntStateOf(0) }

    val notFound = stringResource(R.string.location_search_empty)
    val searchError = stringResource(R.string.location_search_error)
    val styleUrl = rememberMapStyleUrl()

    fun moveTo(point: LatLng, zoom: Double = 16.0) {
        map?.animateCamera(CameraUpdateFactory.newLatLngZoom(point, zoom))
            ?: run { center = point }
    }

    fun choose(result: PlaceResult) {
        val point = LatLng(result.latitude, result.longitude)
        results = emptyList()
        message = null
        address = result.address
        knownAddressAt = point
        if (placeName.isBlank()) placeName = result.name
        moveTo(point)
    }

    fun search() {
        val text = query.trim()
        if (text.length < 3 || searching) return
        focusManager.clearFocus()
        searching = true
        message = null
        results = emptyList()
        scope.launch {
            PlaceSearch.search(context, text)
                .onSuccess { found ->
                    when {
                        found.isEmpty() -> message = notFound
                        found.size == 1 -> choose(found.first())
                        else -> results = found
                    }
                }
                .onFailure { message = searchError }
            searching = false
        }
    }

    fun goToMyLocation() {
        if (!hasLocationPermission(context)) return
        try {
            LocationServices.getFusedLocationProviderClient(context).lastLocation
                .addOnSuccessListener { location ->
                    location?.let { moveTo(LatLng(it.latitude, it.longitude), 17.0) }
                }
        } catch (_: SecurityException) {
            // Se quitó el permiso mientras tanto
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.any { it }) goToMyLocation()
    }

    // Dirección del punto elegido, solo con el Geocoder del teléfono (nada de red al mover el mapa)
    LaunchedEffect(center) {
        val known = knownAddressAt
        if (known != null && kotlin.math.abs(known.latitude - center.latitude) < SAME_POINT &&
            kotlin.math.abs(known.longitude - center.longitude) < SAME_POINT
        ) return@LaunchedEffect
        knownAddressAt = null
        delay(600)
        address = PlaceSearch.addressAt(context, center.latitude, center.longitude).orEmpty()
    }

    // Cambiar a claro/oscuro sin cerrar
    LaunchedEffect(map, styleUrl) {
        map?.setStyle(Style.Builder().fromUri(styleUrl))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(colors.surfaceContainerHigh)
        ) {
            // El mapa sigue 24 dp debajo del panel, para que se vean sus esquinas redondeadas
            val mapBottom = with(density) { panelHeightPx.toDp() } - 24.dp
            val mapDescription = stringResource(R.string.location_map_description)
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(bottom = mapBottom.coerceAtLeast(0.dp))
            ) {
                MapLibreView(
                    start = start,
                    startZoom = if (hasInitial) 16.0 else 13.0,
                    onReady = { map = it },
                    onCameraIdle = { center = it },
                    modifier = Modifier
                        .fillMaxSize()
                        .semantics { contentDescription = mapDescription }
                )
                MapPin(width = 40.dp, modifier = Modifier.align(Alignment.Center))
                // Sombra bajo la punta del pin
                Box(
                    Modifier
                        .align(Alignment.Center)
                        .offset(y = 6.dp)
                        .size(width = 12.dp, height = 5.dp)
                        .background(colors.onSurface.copy(alpha = 0.3f), CircleShape)
                )

                Column(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(bottom = 24.dp + 12.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Surface(
                        onClick = {
                            if (hasLocationPermission(context)) goToMyLocation()
                            else permissionLauncher.launch(
                                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surfaceContainerLowest,
                        border = BorderStroke(1.dp, colors.outlineVariant),
                        modifier = Modifier
                            .padding(end = 16.dp)
                            .size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.GpsFixed,
                                contentDescription = stringResource(R.string.location_go_my_location),
                                tint = colors.onSurface,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(40.dp))
                    MapCredit(
                        Modifier
                            .align(Alignment.Start)
                            .padding(start = 8.dp)
                    )
                }
            }

            // Buscador arriba
            Column(
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(12.dp)
            ) {
                SearchPill(
                    query = query,
                    onQueryChange = { query = it; message = null },
                    searching = searching,
                    onBack = onDismiss,
                    onSearch = ::search
                )
                if (results.isNotEmpty() || message != null) {
                    Spacer(Modifier.height(8.dp))
                    SearchResults(results = results, message = message, onChoose = ::choose)
                }
            }

            // Panel de abajo
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .onSizeChanged { panelHeightPx = it.height }
                    .background(colors.background, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .border(
                        BorderStroke(1.dp, colors.cardBorder),
                        RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                    )
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(width = 36.dp, height = 4.dp)
                        .background(colors.outline, RoundedCornerShape(2.dp))
                )
                AngelitoTextField(
                    value = placeName,
                    onValueChange = { placeName = it },
                    label = stringResource(R.string.location_place_name),
                    placeholder = stringResource(R.string.location_place_name_placeholder),
                    supportingText = address.ifBlank {
                        stringResource(R.string.location_coordinates, center.latitude, center.longitude)
                    },
                    maxLength = 60,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onLocationSelected(
                            EventLocation(
                                latitude = center.latitude,
                                longitude = center.longitude,
                                address = address.ifBlank {
                                    context.getString(R.string.location_coordinates, center.latitude, center.longitude)
                                },
                                placeName = placeName.trim()
                            )
                        )
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                ) {
                    Text(stringResource(R.string.location_use_place), fontSize = 16.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

/** Barra de búsqueda en píldora del diseño: volver, texto y botón Buscar (52 dp). */
@Composable
private fun SearchPill(
    query: String,
    onQueryChange: (String) -> Unit,
    searching: Boolean,
    onBack: () -> Unit,
    onSearch: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val placeholder = stringResource(R.string.location_search_placeholder)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .background(colors.surfaceContainerLowest, RoundedCornerShape(26.dp))
            .border(1.dp, colors.outlineVariant, RoundedCornerShape(26.dp))
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.location_back),
                tint = colors.onSurface,
                modifier = Modifier.size(22.dp)
            )
        }
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = TextStyle(fontSize = 15.sp, color = colors.onSurface),
            cursorBrush = SolidColor(colors.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
            modifier = Modifier
                .weight(1f)
                .semantics { contentDescription = placeholder },
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text(placeholder, fontSize = 15.sp, color = colors.onSurfaceVariant)
                    inner()
                }
            }
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .background(colors.primaryContainer, CircleShape)
                .clickable(enabled = !searching, onClick = onSearch)
        ) {
            if (searching) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = colors.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Icon(
                    Icons.Default.Search,
                    contentDescription = stringResource(R.string.location_search),
                    tint = colors.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/** Resultados de la búsqueda (cuando hay más de uno) o el aviso de que no se encontró nada. */
@Composable
private fun SearchResults(results: List<PlaceResult>, message: String?, onChoose: (PlaceResult) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceContainerLowest,
        border = BorderStroke(1.dp, colors.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (message != null) {
            Text(message, fontSize = 14.sp, color = colors.onSurfaceVariant, modifier = Modifier.padding(16.dp))
        } else {
            Column(Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState())) {
                results.forEachIndexed { index, result ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onChoose(result) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(result.name, fontSize = 15.sp, color = colors.onSurface)
                        if (result.address != result.name) {
                            Text(result.address, fontSize = 13.sp, color = colors.onSurfaceVariant, maxLines = 2)
                        }
                    }
                    if (index < results.lastIndex) {
                        HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(start = 16.dp))
                    }
                }
            }
        }
    }
}

/**
 * Mapa interactivo de MapLibre (solo para elegir el lugar). Sin logo ni botón de atribución de la
 * librería: el crédito va en [MapCredit]. Sin girar ni inclinar, para que no se desoriente nadie.
 */
@Composable
private fun MapLibreView(
    start: LatLng,
    startZoom: Double,
    onReady: (MapLibreMap) -> Unit,
    onCameraIdle: (LatLng) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val mapView = remember {
        MapStyle.ensureInitialized(context)
        MapView(context).apply { onCreate(null) }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, mapView) {
        var started = false
        var resumed = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> if (!started) { mapView.onStart(); started = true }
                Lifecycle.Event.ON_RESUME -> if (!resumed) { mapView.onResume(); resumed = true }
                Lifecycle.Event.ON_PAUSE -> if (resumed) { mapView.onPause(); resumed = false }
                Lifecycle.Event.ON_STOP -> if (started) { mapView.onStop(); started = false }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (resumed) mapView.onPause()
            if (started) mapView.onStop()
            mapView.onDestroy()
        }
    }
    AndroidView(
        factory = {
            mapView.apply {
                getMapAsync { map ->
                    map.uiSettings.apply {
                        isLogoEnabled = false
                        isAttributionEnabled = false
                        isCompassEnabled = false
                        isRotateGesturesEnabled = false
                        isTiltGesturesEnabled = false
                    }
                    map.cameraPosition = CameraPosition.Builder().target(start).zoom(startZoom).build()
                    map.addOnCameraIdleListener { map.cameraPosition.target?.let(onCameraIdle) }
                    onReady(map)
                }
            }
        },
        modifier = modifier
    )
}

private fun hasLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
