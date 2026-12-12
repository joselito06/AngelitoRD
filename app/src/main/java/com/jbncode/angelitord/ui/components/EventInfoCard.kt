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
import com.jbncode.angelitord.R
import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.ui.theme.cardBorder
import com.jbncode.angelitord.utils.daysUntilEvent
import com.jbncode.angelitord.utils.budgetText
import com.jbncode.angelitord.utils.formatEventDay
import com.jbncode.angelitord.utils.formatEventTime
import com.jbncode.angelitord.utils.eventTimeInZone
import com.jbncode.angelitord.utils.zone
import com.jbncode.angelitord.utils.zoneCity
import com.jbncode.angelitord.utils.placeText

/**
 * Fecha, presupuesto, descripción y lugar en una tarjeta tonal (diseño `Grupo`) [R-13, R-19]:
 * imagen fija del mapa (MapLibre + OpenFreeMap, en caché) con el pin, nombre y dirección del lugar, y botones Google Maps y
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
                                value = eventDayAndTime(group) ?: formatEventDay(date),
                                // Cuenta regresiva antes del evento [V-05], en la zona del grupo [R-33]
                                note = if ((group.daysUntilEvent() ?: -1) >= 0) group.countdownText() else null,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        group.budgetText()?.let { budget ->
                            Fact(
                                label = stringResource(R.string.info_budget),
                                value = budget, // con la moneda del grupo [R-32]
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
            if (hasFacts) HorizontalDivider(color = colors.cardBorder)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .background(colors.surfaceContainerHigh)
                    .clearAndSetSemantics {}
            ) {
                // Imagen fija (MapLibre + OpenFreeMap) guardada en caché: no se mueve ni
                // vuelve a descargarse [R-19, R-20]
                StaticMapImage(group.locationLatitude!!, group.locationLongitude!!, Modifier.fillMaxSize())
                // Crédito siempre visible: los datos de OpenStreetMap lo exigen [R-24]
                MapCredit(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(4.dp)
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

/**
 * "Mié 24 dic · 7:00 p. m.", o solo el día si no hay hora. Si quien mira está en otra zona:
 * "Mié 24 dic · 7:00 p. m. hora de Santo Domingo (6:00 p. m. tu hora)" [R-33]. null sin fecha.
 */
@Composable
fun eventDayAndTime(group: AngelitoGroup): String? {
    val date = group.eventDate ?: return null
    val day = formatEventDay(date)
    val minutes = group.eventTime ?: return day
    val time = formatEventTime(minutes)
    val mine = group.eventTimeInZone() ?: return "$day · $time"
    return "$day · " + stringResource(R.string.time_zone_event_time, time, zoneCity(group.zone().id), mine)
}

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
