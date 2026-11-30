package com.example.medicaseclinico.ui.screens.map.components

import com.example.medicaseclinico.ui.theme.FuturisticCardShape
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.medicaseclinico.R
import com.example.medicaseclinico.domain.geo.DistanceDisplay
import com.example.medicaseclinico.domain.geo.displayDistance
import com.example.medicaseclinico.domain.model.PhoneCaseDistance
import com.example.medicaseclinico.domain.model.Proximity
import com.example.medicaseclinico.ui.screens.map.MapPhoneState
import com.example.medicaseclinico.ui.theme.MediCaseTheme

private val CardShape = FuturisticCardShape
private val ButtonShape = RoundedCornerShape(12.dp)

/**
 * Tarjeta "Tu ubicación": dónde está la persona respecto al estuche.
 *
 * Cubre los cuatro casos del teléfono (sin permiso, ubicación apagada, buscando y
 * con posición) para que el mapa nunca deje un hueco sin explicar. Con posición,
 * dice la distancia y si el estuche está junto a la persona, cerca o lejos: eso no
 * depende de ver el mapa ni de distinguir colores.
 *
 * @param onEnable pide el permiso de ubicación.
 * @param onOpenLocationSettings abre los ajustes del sistema para encender la ubicación.
 */
@Composable
fun PhoneLocationCard(
    state: MapPhoneState,
    onEnable: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Del mismo color que el punto del mapa; el texto dice lo mismo para quien no distingue colores.
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(MediCaseTheme.statusColors.safe, CircleShape)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.map_phone_title),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            when (state) {
                is MapPhoneState.Located -> LocatedContent(distance = state.distance)

                MapPhoneState.PermissionMissing -> ActionContent(
                    message = stringResource(R.string.map_phone_permission_message),
                    actionLabel = stringResource(R.string.map_phone_permission_action),
                    onAction = onEnable,
                    filled = true
                )

                MapPhoneState.ProviderDisabled -> ActionContent(
                    message = stringResource(R.string.map_phone_disabled_message),
                    actionLabel = stringResource(R.string.map_phone_disabled_action),
                    onAction = onOpenLocationSettings,
                    filled = false
                )

                MapPhoneState.Searching -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.map_phone_searching),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun LocatedContent(distance: PhoneCaseDistance) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.map_phone_distance, distanceText(distance.meters)),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.map_phone_you_legend),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        ProximityChip(proximity = distance.proximity)
    }
}

/** Distancia con la unidad que corresponde: metros hasta el kilómetro, después kilómetros. */
@Composable
private fun distanceText(meters: Double): String = when (val display = displayDistance(meters)) {
    is DistanceDisplay.Meters -> stringResource(R.string.map_distance_meters, display.value)
    is DistanceDisplay.Kilometers -> stringResource(R.string.map_distance_kilometers, display.value)
}

@Composable
private fun ProximityChip(proximity: Proximity) {
    val status = MediCaseTheme.statusColors
    val (container, content) = when (proximity) {
        Proximity.WITH_YOU -> status.safeContainer to status.safe
        Proximity.NEARBY -> status.warningContainer to status.warning
        Proximity.FAR -> status.criticalContainer to status.critical
    }
    Surface(shape = RoundedCornerShape(50), color = container) {
        Text(
            text = stringResource(proximity.labelRes()),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = content,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun ActionContent(
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    filled: Boolean
) {
    Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(modifier = Modifier.height(12.dp))
    if (filled) {
        Button(
            onClick = onAction,
            shape = ButtonShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = actionLabel, fontWeight = FontWeight.SemiBold)
        }
    } else {
        OutlinedButton(
            onClick = onAction,
            shape = ButtonShape,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = actionLabel, fontWeight = FontWeight.SemiBold)
        }
    }
}

@StringRes
private fun Proximity.labelRes(): Int = when (this) {
    Proximity.WITH_YOU -> R.string.map_proximity_with_you
    Proximity.NEARBY -> R.string.map_proximity_nearby
    Proximity.FAR -> R.string.map_proximity_far
}

@Preview(showBackground = true, name = "Tu ubicación · cerca")
@Composable
private fun PhoneLocationCardNearbyPreview() {
    MediCaseTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            PhoneLocationCard(
                state = MapPhoneState.Located(
                    latitude = -16.4,
                    longitude = -71.5,
                    distance = PhoneCaseDistance(meters = 120.0, proximity = Proximity.NEARBY)
                ),
                onEnable = {},
                onOpenLocationSettings = {},
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

@Preview(showBackground = true, name = "Tu ubicación · sin permiso")
@Composable
private fun PhoneLocationCardPermissionPreview() {
    MediCaseTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            PhoneLocationCard(
                state = MapPhoneState.PermissionMissing,
                onEnable = {},
                onOpenLocationSettings = {},
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}
