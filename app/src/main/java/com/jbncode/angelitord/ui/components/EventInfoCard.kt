package com.jbncode.angelitord.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import com.jbncode.angelitord.R
import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.ui.theme.cardBorder
import com.jbncode.angelitord.utils.daysUntilEvent
import com.jbncode.angelitord.utils.formatBudget
import com.jbncode.angelitord.utils.formatEventDay
import com.jbncode.angelitord.utils.formatEventTime
import com.jbncode.angelitord.utils.placeText
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

/**
 * Fecha, presupuesto, descripción y lugar en una tarjeta tonal (diseño `Grupo`) [R-13, R-19]:
 * mapa fijo (no se mueve) con el pin, nombre y dirección del lugar, y botones Google Maps y
 * Waze. Sin coordenadas (grupos viejos con el lugar escrito a mano), solo el texto. [U-03]
 * Todo sale del grupo que ya está en pantalla: 0 lecturas.
 */
@Composable
fun EventInfoCard(group: AngelitoGroup, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val hasMap = group.locationLatitude != null && group.locationLongitude != null &&
        (group.locationLatitude != 0.0 || group.locationLongitude != 0.0)
    val place = group.placeText()
    val hasFacts = group.eventDate != null || group.budget != null || group.description.isNotBlank()
    if (!hasFacts && !hasMap && place == null) return

    AngelitoCard(modifier = modifier) {
        if (hasFacts) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (group.eventDate != null || group.budget != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        group.eventDate?.let { date ->
                            Fact(
                                label = stringResource(R.string.info_date),
                                value = eventDayAndTime(date, group.eventTime),
                                // Cuenta regresiva antes del evento [V-05]
                                note = if (daysUntilEvent(date) >= 0) eventCountdownText(date) else null,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        group.budget?.let { budget ->
                            Fact(
                                label = stringResource(R.string.info_budget),
                                value = stringResource(R.string.info_budget_value, formatBudget(budget)),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        // Con un solo dato, que no ocupe todo el ancho
                        if (group.eventDate == null || group.budget == null) Box(Modifier.weight(1f))
                    }
                }
                if (group.description.isNotBlank()) {
                    Text(group.description, fontSize = 14.sp, lineHeight = 20.sp, color = colors.onSurface)
                }
            }
        }

        if (hasMap) {
            val lat = group.locationLatitude
            val lon = group.locationLongitude
            if (hasFacts) HorizontalDivider(color = colors.cardBorder)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .background(colors.surfaceContainerHigh)
                    .clearAndSetSemantics {}
            ) {
                StaticMap(lat, lon)
                // Encima del mapa: el mapa no recibe toques (es fijo) y la lista sí se
                // puede deslizar empezando sobre él
                Box(
                    Modifier
                        .matchParentSize()
                        .pointerInput(Unit) {
                            awaitPointerEventScope { while (true) awaitPointerEvent() }
                        }
                )
                // Crédito siempre visible: los datos de OpenStreetMap lo exigen [R-24]
                Text(
                    text = stringResource(R.string.map_credit_osm),
                    fontSize = 10.sp,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .background(colors.surface.copy(alpha = 0.85f))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }

        if (hasMap || place != null) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier.semantics(mergeDescendants = true) {},
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = group.locationPlaceName.ifBlank { place ?: stringResource(R.string.event_map_title) },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurface
                    )
                    group.locationAddress.takeIf { it.isNotBlank() && it != group.locationPlaceName }?.let {
                        Text(it, fontSize = 13.sp, color = colors.onSurfaceVariant)
                    }
                }
                if (hasMap) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MapButton(stringResource(R.string.info_google_maps), Modifier.weight(1f)) {
                            openGeo(context, group.locationLatitude!!, group.locationLongitude!!, group.locationPlaceName)
                        }
                        MapButton(stringResource(R.string.info_waze), Modifier.weight(1f)) {
                            openWaze(context, group.locationLatitude!!, group.locationLongitude!!)
                        }
                    }
                }
            }
        }
    }
}

/** "Mié 24 dic · 7:00 p. m.", o solo el día si no hay hora. */
fun eventDayAndTime(eventDate: Long, eventTime: Int?): String =
    eventTime?.let { "${formatEventDay(eventDate)} · ${formatEventTime(it)}" } ?: formatEventDay(eventDate)

@Composable
private fun Fact(label: String, value: String, modifier: Modifier = Modifier, note: String? = null) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, fontSize = 12.sp, color = colors.onSurfaceVariant)
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
        note?.let { Text(it, fontSize = 12.sp, color = colors.onSurfaceVariant) }
    }
}

/** Botón secundario de 44 dp con contorno `outline` y texto `primary`. */
@Composable
private fun MapButton(text: String, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.heightIn(min = 44.dp)
    ) {
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary)
    }
}

/**
 * Mapa fijo de OpenStreetMap con el pin. No se puede mover ni tocar. Pendiente: cambiarlo por
 * una imagen de MapLibre + OpenFreeMap guardada en caché [R-20].
 */
@Composable
private fun StaticMap(lat: Double, lon: Double) {
    AndroidView(
        factory = { ctx ->
            MapView(ctx).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(false)
                isClickable = false
                isFocusable = false
                zoomController.setVisibility(org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER)
                val point = GeoPoint(lat, lon)
                controller.setZoom(16.0)
                controller.setCenter(point)
                overlays.add(Marker(this).apply {
                    position = point
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    ResourcesCompat.getDrawable(resources, R.drawable.ic_location_pin, null)?.let { icon = it }
                    setInfoWindow(null)
                })
            }
        },
        update = { map ->
            val point = GeoPoint(lat, lon)
            map.controller.setCenter(point)
            (map.overlays.firstOrNull() as? Marker)?.position = point
        },
        onRelease = { it.onDetach() },
        modifier = Modifier.fillMaxSize()
    )
}

/** Cualquier app de mapas (intent geo:). Si no hay ninguna, OpenStreetMap en el navegador. */
private fun openGeo(context: Context, lat: Double, lon: Double, name: String) {
    val label = Uri.encode(name.ifBlank { context.getString(R.string.event_map_marker) })
    val geo = Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lon?q=$lat,$lon($label)"))
    try {
        context.startActivity(geo)
    } catch (_: ActivityNotFoundException) {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.openstreetmap.org/?mlat=$lat&mlon=$lon#map=16/$lat/$lon"))
        )
    }
}

/** Waze (muy usado en RD). Si no está instalado, el enlace abre la web de Waze. */
private fun openWaze(context: Context, lat: Double, lon: Double) {
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://waze.com/ul?ll=$lat,$lon&navigate=yes")))
}
